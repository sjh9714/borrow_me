package com.ardkyer.borrowme.dto.reservation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReservationActionRequest(
        @NotNull ReservationAction action,
        @Size(max = 500) String reason
) {
}
