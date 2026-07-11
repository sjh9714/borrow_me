package com.ardkyer.borrowme.service;

import com.ardkyer.borrowme.dto.reservation.CreateReservationRequest;
import com.ardkyer.borrowme.dto.reservation.ReservationAction;
import com.ardkyer.borrowme.dto.reservation.ReservationPerspective;
import com.ardkyer.borrowme.dto.reservation.ReservationResponse;
import com.ardkyer.borrowme.dto.reservation.ReservationTransitionResponse;
import com.ardkyer.borrowme.entity.Product;
import com.ardkyer.borrowme.entity.Reservation;
import com.ardkyer.borrowme.entity.ReservationTransition;
import com.ardkyer.borrowme.entity.User;
import com.ardkyer.borrowme.exception.DomainConflictException;
import com.ardkyer.borrowme.exception.ForbiddenOperationException;
import com.ardkyer.borrowme.exception.ResourceNotFoundException;
import com.ardkyer.borrowme.repository.ProductRepository;
import com.ardkyer.borrowme.repository.ReservationRepository;
import com.ardkyer.borrowme.repository.ReservationTransitionRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final ReservationTransitionRepository transitionRepository;
    private final ProductRepository productRepository;
    private final NotificationService notificationService;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional
    public ReservationResponse createReservation(Long productId, User actor, CreateReservationRequest request) {
        return toResponse(createReservationEntity(productId, actor, request), actor);
    }

    private Reservation createReservationEntity(Long productId, User actor, CreateReservationRequest request) {
        validateRequest(request);

        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("상품을 찾을 수 없습니다."));

        if (product.isArchived()) {
            throw new DomainConflictException("보관된 상품은 새로 대여할 수 없습니다.");
        }
        if (sameUser(product.getUser(), actor)) {
            throw new IllegalArgumentException("본인의 상품은 대여할 수 없습니다.");
        }
        if (product.getAvailableQuantity() == null || product.getAvailableQuantity() < request.quantity()) {
            throw new DomainConflictException("재고가 부족합니다.");
        }

        Reservation reservation = new Reservation();
        reservation.setProduct(product);
        reservation.setUser(actor);
        reservation.setQuantity(request.quantity());
        reservation.setStatus(Reservation.ReservationStatus.REQUESTED);
        reservation.setContact(request.contact());
        reservation.setRentalStartDate(request.rentalStartDate());
        reservation.setRentalEndDate(request.rentalEndDate());
        reservation.setNote(request.note());

        product.setAvailableQuantity(product.getAvailableQuantity() - request.quantity());
        product.updateReservationStatus();
        reservationRepository.saveAndFlush(reservation);

        recordTransition(reservation, actor, null, Reservation.ReservationStatus.REQUESTED,
                "REQUEST", "REQUEST", null);
        notificationService.createReservationNotification(
                product.getUser(),
                reservation,
                "REQUEST",
                String.format("[%s] %s님이 %d개 대여를 요청했습니다.",
                        product.getTitle(), actor.getUsername(), request.quantity())
        );

        return reservation;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservationResponse> getReservations(User actor, ReservationPerspective perspective) {
        List<Reservation> reservations = perspective == ReservationPerspective.BORROWER
                ? reservationRepository.findBorrowerReservations(actor)
                : reservationRepository.findOwnerReservations(actor);
        return reservations.stream().map(reservation -> toResponse(reservation, actor)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReservationResponse getReservation(Long reservationId, User actor) {
        Reservation reservation = reservationRepository.findDetailsById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("대여 요청을 찾을 수 없습니다."));
        requireParticipant(reservation, actor);
        return toResponse(reservation, actor);
    }

    @Override
    @Transactional
    public ReservationResponse performAction(
            Long reservationId,
            User actor,
            ReservationAction action,
            String reason
    ) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("대여 요청을 찾을 수 없습니다."));
        return performActionLocked(reservation, actor, action, reason);
    }

    private ReservationResponse performActionLocked(
            Reservation reservation,
            User actor,
            ReservationAction action,
            String reason
    ) {
        requireParticipant(reservation, actor);
        requireActionRole(reservation, actor, action);

        Reservation.ReservationStatus current = reservation.getStatus();
        Reservation.ReservationStatus target = action.targetStatus();
        if (current == target) {
            return toResponse(reservation, actor);
        }
        if (!isAllowedTransition(current, action)) {
            throw new DomainConflictException(
                    current + " 상태에서 " + action + " 작업을 수행할 수 없습니다."
            );
        }

        Product product = productRepository.findByIdForUpdate(reservation.getProduct().getId())
                .orElseThrow(() -> new ResourceNotFoundException("상품을 찾을 수 없습니다."));

        if (restoresStock(action)) {
            int restored = product.getAvailableQuantity() + reservation.getQuantity();
            if (restored > product.getTotalQuantity()) {
                throw new DomainConflictException("복원된 재고가 전체 재고를 초과합니다.");
            }
            product.setAvailableQuantity(restored);
            product.updateReservationStatus();
        }

        reservation.setStatus(target);
        reservation.setUpdatedAt(LocalDateTime.now());
        recordTransition(reservation, actor, current, target, action.name(), action.name(), reason);
        notificationService.createReservationNotification(
                notificationRecipient(reservation, actor),
                reservation,
                action.name(),
                transitionMessage(reservation, action)
        );

        return toResponse(reservation, actor);
    }

    @Override
    @Deprecated
    @Transactional
    public Reservation reserve(Product product, User user, int quantity) {
        if (entityManager.contains(product)) {
            entityManager.detach(product);
        }
        return createReservationEntity(
                product.getId(),
                user,
                new CreateReservationRequest(quantity, null, null, null, null)
        );
    }

    @Override
    @Deprecated
    @Transactional
    public void cancelReservation(Long reservationId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("대여 요청을 찾을 수 없습니다."));
        performActionLocked(reservation, reservation.getUser(), ReservationAction.CANCEL, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> getUserReservations(User user) {
        return reservationRepository.findByUser(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> getProductReservations(Product product) {
        return reservationRepository.findByProduct(product);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> getReservationByProductAndUser(Product product, User user) {
        return reservationRepository.findByProductAndUser(product, user);
    }

    @Override
    @Deprecated
    @Transactional
    public Reservation updateReservationStatus(Long reservationId, Reservation.ReservationStatus status) {
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("대여 요청을 찾을 수 없습니다."));
        ReservationAction action = switch (status) {
            case APPROVED -> ReservationAction.APPROVE;
            case BORROWED -> ReservationAction.MARK_BORROWED;
            case RETURNED -> ReservationAction.MARK_RETURNED;
            case REJECTED -> ReservationAction.REJECT;
            case CANCELED -> ReservationAction.CANCEL;
            case REQUESTED -> throw new DomainConflictException("REQUESTED 상태로 되돌릴 수 없습니다.");
        };
        User actor = action == ReservationAction.CANCEL
                ? reservation.getUser()
                : reservation.getProduct().getUser();
        performActionLocked(reservation, actor, action, null);
        return reservation;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canReserve(Product product, int quantity) {
        return quantity > 0 && product.isAvailableForReservation()
                && product.getAvailableQuantity() >= quantity;
    }

    private void validateRequest(CreateReservationRequest request) {
        if (request == null || request.quantity() == null || request.quantity() <= 0) {
            throw new IllegalArgumentException("대여 수량은 1개 이상이어야 합니다.");
        }
        if (request.rentalStartDate() != null && request.rentalEndDate() != null
                && request.rentalStartDate().isAfter(request.rentalEndDate())) {
            throw new IllegalArgumentException("반납 예정 시각은 대여 시작 시각보다 빠를 수 없습니다.");
        }
    }

    private void requireParticipant(Reservation reservation, User actor) {
        if (!sameUser(reservation.getUser(), actor)
                && !sameUser(reservation.getProduct().getUser(), actor)) {
            throw new ForbiddenOperationException("이 대여 요청을 볼 권한이 없습니다.");
        }
    }

    private void requireActionRole(Reservation reservation, User actor, ReservationAction action) {
        boolean borrowerAction = action == ReservationAction.CANCEL;
        boolean allowed = borrowerAction
                ? sameUser(reservation.getUser(), actor)
                : sameUser(reservation.getProduct().getUser(), actor);
        if (!allowed) {
            throw new ForbiddenOperationException("이 작업을 수행할 권한이 없습니다.");
        }
    }

    private boolean isAllowedTransition(Reservation.ReservationStatus current, ReservationAction action) {
        return switch (action) {
            case APPROVE, REJECT -> current == Reservation.ReservationStatus.REQUESTED;
            case MARK_BORROWED -> current == Reservation.ReservationStatus.APPROVED;
            case MARK_RETURNED -> current == Reservation.ReservationStatus.BORROWED;
            case CANCEL -> current == Reservation.ReservationStatus.REQUESTED
                    || current == Reservation.ReservationStatus.APPROVED;
        };
    }

    private boolean restoresStock(ReservationAction action) {
        return action == ReservationAction.REJECT
                || action == ReservationAction.CANCEL
                || action == ReservationAction.MARK_RETURNED;
    }

    private void recordTransition(
            Reservation reservation,
            User actor,
            Reservation.ReservationStatus from,
            Reservation.ReservationStatus to,
            String action,
            String eventKey,
            String reason
    ) {
        ReservationTransition transition = new ReservationTransition();
        transition.setReservation(reservation);
        transition.setActor(actor);
        transition.setFromStatus(from);
        transition.setToStatus(to);
        transition.setAction(action);
        transition.setEventKey(eventKey);
        transition.setReason(reason);
        transitionRepository.save(transition);
        reservation.getTransitions().add(transition);
    }

    private User notificationRecipient(Reservation reservation, User actor) {
        return sameUser(reservation.getUser(), actor)
                ? reservation.getProduct().getUser()
                : reservation.getUser();
    }

    private String transitionMessage(Reservation reservation, ReservationAction action) {
        String result = switch (action) {
            case APPROVE -> "요청을 승인했습니다.";
            case REJECT -> "요청을 거절했습니다.";
            case MARK_BORROWED -> "물건 인도를 확인했습니다.";
            case MARK_RETURNED -> "반납을 확인했습니다.";
            case CANCEL -> "대여 요청을 취소했습니다.";
        };
        return String.format("[%s] %s", reservation.getProduct().getTitle(), result);
    }

    private ReservationResponse toResponse(Reservation reservation, User actor) {
        Product product = reservation.getProduct();
        User owner = product.getUser();
        User borrower = reservation.getUser();
        List<ReservationAction> allowedActions = allowedActions(reservation, actor);
        List<ReservationTransitionResponse> transitions = reservation.getTransitions().stream()
                .map(transition -> new ReservationTransitionResponse(
                        transition.getId(),
                        transition.getActor().getId(),
                        transition.getActor().getUsername(),
                        transition.getFromStatus(),
                        transition.getToStatus(),
                        transition.getAction(),
                        transition.getReason(),
                        transition.getCreatedAt()
                ))
                .toList();

        return new ReservationResponse(
                reservation.getId(),
                product.getId(),
                product.getTitle(),
                borrower.getId(),
                borrower.getUsername(),
                owner.getId(),
                owner.getUsername(),
                reservation.getQuantity(),
                reservation.getStatus(),
                product.getAvailableQuantity(),
                reservation.getContact(),
                reservation.getRentalStartDate(),
                reservation.getRentalEndDate(),
                reservation.getNote(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt(),
                allowedActions,
                transitions
        );
    }

    private List<ReservationAction> allowedActions(Reservation reservation, User actor) {
        Reservation.ReservationStatus status = reservation.getStatus();
        if (sameUser(reservation.getUser(), actor)) {
            return status == Reservation.ReservationStatus.REQUESTED
                    || status == Reservation.ReservationStatus.APPROVED
                    ? List.of(ReservationAction.CANCEL)
                    : List.of();
        }
        if (!sameUser(reservation.getProduct().getUser(), actor)) {
            return List.of();
        }
        return switch (status) {
            case REQUESTED -> List.of(ReservationAction.APPROVE, ReservationAction.REJECT);
            case APPROVED -> List.of(ReservationAction.MARK_BORROWED);
            case BORROWED -> List.of(ReservationAction.MARK_RETURNED);
            case RETURNED, REJECTED, CANCELED -> List.of();
        };
    }

    private boolean sameUser(User left, User right) {
        return left != null && right != null && left.getId() != null && left.getId().equals(right.getId());
    }
}
