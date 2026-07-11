package com.ardkyer.borrowme.dto.reservation;

import com.ardkyer.borrowme.entity.Reservation;

import java.time.LocalDateTime;
import java.util.List;

public record ReservationResponse(
        Long id,
        Long productId,
        String productTitle,
        Long borrowerId,
        String borrowerUsername,
        Long ownerId,
        String ownerUsername,
        Integer quantity,
        Reservation.ReservationStatus status,
        Integer availableQuantity,
        String contact,
        LocalDateTime rentalStartDate,
        LocalDateTime rentalEndDate,
        String note,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<ReservationAction> allowedActions,
        List<ReservationTransitionResponse> transitions
) {
}
