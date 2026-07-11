package com.ardkyer.borrowme.dto.reservation;

import com.ardkyer.borrowme.entity.Reservation;

public enum ReservationAction {
    APPROVE(Reservation.ReservationStatus.APPROVED),
    REJECT(Reservation.ReservationStatus.REJECTED),
    MARK_BORROWED(Reservation.ReservationStatus.BORROWED),
    MARK_RETURNED(Reservation.ReservationStatus.RETURNED),
    CANCEL(Reservation.ReservationStatus.CANCELED);

    private final Reservation.ReservationStatus targetStatus;

    ReservationAction(Reservation.ReservationStatus targetStatus) {
        this.targetStatus = targetStatus;
    }

    public Reservation.ReservationStatus targetStatus() {
        return targetStatus;
    }
}
