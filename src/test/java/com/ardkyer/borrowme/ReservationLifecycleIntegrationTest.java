package com.ardkyer.borrowme;

import com.ardkyer.borrowme.dto.reservation.CreateReservationRequest;
import com.ardkyer.borrowme.dto.reservation.ReservationAction;
import com.ardkyer.borrowme.dto.reservation.ReservationPerspective;
import com.ardkyer.borrowme.dto.reservation.ReservationResponse;
import com.ardkyer.borrowme.entity.Product;
import com.ardkyer.borrowme.entity.Reservation;
import com.ardkyer.borrowme.entity.User;
import com.ardkyer.borrowme.exception.DomainConflictException;
import com.ardkyer.borrowme.exception.ForbiddenOperationException;
import com.ardkyer.borrowme.repository.NotificationRepository;
import com.ardkyer.borrowme.repository.ProductRepository;
import com.ardkyer.borrowme.repository.ReservationRepository;
import com.ardkyer.borrowme.repository.ReservationTransitionRepository;
import com.ardkyer.borrowme.service.ProductService;
import com.ardkyer.borrowme.service.ReservationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReservationLifecycleIntegrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("testdb")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.MySQLDialect");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
    }

    @Autowired
    ReservationService reservationService;

    @Autowired
    ProductService productService;

    @Autowired
    ProductRepository productRepository;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    ReservationTransitionRepository transitionRepository;

    @Autowired
    NotificationRepository notificationRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @PersistenceContext
    EntityManager entityManager;

    private User owner;
    private User borrower;
    private User outsider;
    private Long productId;

    @BeforeEach
    void setUp() {
        transactionTemplate.executeWithoutResult(status -> {
            entityManager.createQuery("DELETE FROM Notification").executeUpdate();
            entityManager.createQuery("DELETE FROM ReservationTransition").executeUpdate();
            entityManager.createQuery("DELETE FROM Reservation").executeUpdate();
            entityManager.createQuery("DELETE FROM Product").executeUpdate();
            entityManager.createQuery("DELETE FROM User").executeUpdate();
            entityManager.clear();
        });

        owner = createUser("owner@test.com");
        borrower = createUser("borrower@test.com");
        outsider = createUser("outsider@test.com");
        productId = transactionTemplate.execute(status -> {
            Product product = new Product();
            product.setUser(entityManager.find(User.class, owner.getId()));
            product.setTitle("카메라");
            product.setDescription("팀 촬영용 카메라");
            product.setImageUrl("camera.jpg");
            product.setTotalQuantity(5);
            product.setAvailableQuantity(5);
            product.setReservationStatus(Product.ReservationStatus.AVAILABLE);
            entityManager.persist(product);
            return product.getId();
        });
    }

    @Test
    @DisplayName("요청-승인-인도-반납이 이력·알림·재고와 함께 전이")
    void completeLifecycle() {
        ReservationResponse requested = createReservation(2);

        assertThat(requested.status()).isEqualTo(Reservation.ReservationStatus.REQUESTED);
        assertThat(requested.availableQuantity()).isEqualTo(3);
        assertThat(requested.allowedActions()).containsExactly(ReservationAction.CANCEL);
        assertThat(notificationRepository.countByReservationId(requested.id())).isEqualTo(1);

        ReservationResponse approved = reservationService.performAction(
                requested.id(), owner, ReservationAction.APPROVE, "일정 확인"
        );
        assertThat(approved.status()).isEqualTo(Reservation.ReservationStatus.APPROVED);
        assertThat(approved.allowedActions()).containsExactly(ReservationAction.MARK_BORROWED);

        reservationService.performAction(requested.id(), owner, ReservationAction.MARK_BORROWED, null);
        ReservationResponse returned = reservationService.performAction(
                requested.id(), owner, ReservationAction.MARK_RETURNED, "상태 확인"
        );

        assertThat(returned.status()).isEqualTo(Reservation.ReservationStatus.RETURNED);
        assertThat(returned.availableQuantity()).isEqualTo(5);
        assertThat(returned.transitions())
                .extracting(transition -> transition.toStatus())
                .containsExactly(
                        Reservation.ReservationStatus.REQUESTED,
                        Reservation.ReservationStatus.APPROVED,
                        Reservation.ReservationStatus.BORROWED,
                        Reservation.ReservationStatus.RETURNED
                );
        assertThat(notificationRepository.countByReservationId(requested.id())).isEqualTo(4);
        assertThat(reservationService.getReservations(owner, ReservationPerspective.OWNER)).hasSize(1);
        assertThat(reservationService.getReservations(borrower, ReservationPerspective.BORROWER)).hasSize(1);
    }

    @Test
    @DisplayName("관계없는 사용자와 역할이 다른 사용자의 작업을 차단")
    void rejectsUnauthorizedReadsAndActions() {
        ReservationResponse requested = createReservation(1);

        assertThatThrownBy(() -> reservationService.getReservation(requested.id(), outsider))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> reservationService.performAction(
                requested.id(), borrower, ReservationAction.APPROVE, null
        )).isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> reservationService.performAction(
                requested.id(), owner, ReservationAction.CANCEL, null
        )).isInstanceOf(ForbiddenOperationException.class);

        assertThat(reservationRepository.findById(requested.id()).orElseThrow().getStatus())
                .isEqualTo(Reservation.ReservationStatus.REQUESTED);
    }

    @Test
    @DisplayName("허용되지 않은 전이는 409이며 재고·이력·알림을 바꾸지 않음")
    void invalidTransitionHasNoSideEffects() {
        ReservationResponse requested = createReservation(2);

        assertThatThrownBy(() -> reservationService.performAction(
                requested.id(), owner, ReservationAction.MARK_BORROWED, null
        )).isInstanceOf(DomainConflictException.class);

        Product product = productRepository.findById(productId).orElseThrow();
        assertThat(product.getAvailableQuantity()).isEqualTo(3);
        assertThat(transitionRepository.countByReservationId(requested.id())).isEqualTo(1);
        assertThat(notificationRepository.countByReservationId(requested.id())).isEqualTo(1);
    }

    @Test
    @DisplayName("전체 재고 변경은 활성 hold를 보존하고 상품 보관 후에도 기존 대여 반납을 허용")
    void quantityInvariantAndArchive() {
        ReservationResponse requested = createReservation(2);

        Product tooSmall = productRepository.findById(productId).orElseThrow();
        tooSmall.setTotalQuantity(1);
        assertThatThrownBy(() -> productService.updateProduct(tooSmall))
                .isInstanceOf(DomainConflictException.class);

        Product expanded = productRepository.findById(productId).orElseThrow();
        expanded.setTotalQuantity(8);
        Product updated = productService.updateProduct(expanded);
        assertThat(updated.getAvailableQuantity()).isEqualTo(6);

        productService.archiveProduct(productId, owner);
        assertThatThrownBy(() -> createReservation(1))
                .isInstanceOf(DomainConflictException.class)
                .hasMessageContaining("보관된 상품");

        reservationService.performAction(requested.id(), owner, ReservationAction.APPROVE, null);
        reservationService.performAction(requested.id(), owner, ReservationAction.MARK_BORROWED, null);
        ReservationResponse returned = reservationService.performAction(
                requested.id(), owner, ReservationAction.MARK_RETURNED, null
        );
        assertThat(returned.availableQuantity()).isEqualTo(8);
    }

    @Test
    @DisplayName("같은 반납을 동시에 재시도해도 재고·이력·알림은 한 번만 반영")
    void concurrentDuplicateReturnIsIdempotent() throws Exception {
        ReservationResponse requested = createReservation(2);
        reservationService.performAction(requested.id(), owner, ReservationAction.APPROVE, null);
        reservationService.performAction(requested.id(), owner, ReservationAction.MARK_BORROWED, null);

        int threads = 16;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                reservationService.performAction(
                        requested.id(), owner, ReservationAction.MARK_RETURNED, null
                );
                return null;
            }));
        }

        ready.await();
        start.countDown();
        for (Future<?> future : futures) {
            future.get();
        }
        executor.shutdown();

        Product product = productRepository.findById(productId).orElseThrow();
        assertThat(product.getAvailableQuantity()).isEqualTo(5);
        assertThat(transitionRepository.countByReservationId(requested.id())).isEqualTo(4);
        assertThat(notificationRepository.countByReservationId(requested.id())).isEqualTo(4);
    }

    private ReservationResponse createReservation(int quantity) {
        return reservationService.createReservation(
                productId,
                borrower,
                new CreateReservationRequest(quantity, null, null, null, null)
        );
    }

    private User createUser(String username) {
        return transactionTemplate.execute(status -> {
            User user = new User();
            user.setUsername(username);
            user.setEmail(username);
            user.setPasswordHash("$2a$10$dummyhash");
            user.setEmailVerified(true);
            entityManager.persist(user);
            return user;
        });
    }
}
