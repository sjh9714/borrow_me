package com.ardkyer.borrowme.dto.reservation;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateReservationRequest(
        @NotNull @Min(1) Integer quantity,
        @Size(max = 255) String contact,
        @FutureOrPresent LocalDateTime rentalStartDate,
        @FutureOrPresent LocalDateTime rentalEndDate,
        @Size(max = 2000) String note
) {
}
