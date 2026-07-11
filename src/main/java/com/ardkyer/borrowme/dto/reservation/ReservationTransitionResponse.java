package com.ardkyer.borrowme.dto.reservation;

import com.ardkyer.borrowme.entity.Reservation;

import java.time.LocalDateTime;

public record ReservationTransitionResponse(
        Long id,
        Long actorId,
        String actorUsername,
        Reservation.ReservationStatus fromStatus,
        Reservation.ReservationStatus toStatus,
        String action,
        String reason,
        LocalDateTime createdAt
) {
}
