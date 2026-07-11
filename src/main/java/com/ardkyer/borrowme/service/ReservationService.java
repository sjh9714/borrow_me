package com.ardkyer.borrowme.service;

import com.ardkyer.borrowme.dto.reservation.CreateReservationRequest;
import com.ardkyer.borrowme.dto.reservation.ReservationAction;
import com.ardkyer.borrowme.dto.reservation.ReservationPerspective;
import com.ardkyer.borrowme.dto.reservation.ReservationResponse;
import com.ardkyer.borrowme.entity.Product;
import com.ardkyer.borrowme.entity.Reservation;
import com.ardkyer.borrowme.entity.User;

import java.util.List;

public interface ReservationService {
    ReservationResponse createReservation(Long productId, User actor, CreateReservationRequest request);

    List<ReservationResponse> getReservations(User actor, ReservationPerspective perspective);

    ReservationResponse getReservation(Long reservationId, User actor);

    ReservationResponse performAction(Long reservationId, User actor, ReservationAction action, String reason);

    /**
     * 기존 reserve endpoint를 위한 호환 경계. 신규 API와 같은 생명주기 서비스로 위임한다.
     */
    @Deprecated
    Reservation reserve(Product product, User user, int quantity);

    @Deprecated
    void cancelReservation(Long reservationId);

    List<Reservation> getUserReservations(User user);

    List<Reservation> getProductReservations(Product product);

    List<Reservation> getReservationByProductAndUser(Product product, User user);

    @Deprecated
    Reservation updateReservationStatus(Long reservationId, Reservation.ReservationStatus status);

    boolean canReserve(Product product, int quantity);
}
