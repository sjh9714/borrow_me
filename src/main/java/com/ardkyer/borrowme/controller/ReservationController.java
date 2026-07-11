package com.ardkyer.borrowme.controller;

import com.ardkyer.borrowme.dto.reservation.CreateReservationRequest;
import com.ardkyer.borrowme.dto.reservation.ReservationActionRequest;
import com.ardkyer.borrowme.dto.reservation.ReservationPerspective;
import com.ardkyer.borrowme.dto.reservation.ReservationResponse;
import com.ardkyer.borrowme.entity.User;
import com.ardkyer.borrowme.service.ReservationService;
import com.ardkyer.borrowme.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReservationController {
    private final ReservationService reservationService;
    private final UserService userService;

    @PostMapping("/products/{productId}/reservations")
    public ResponseEntity<ReservationResponse> createReservation(
            @PathVariable Long productId,
            @Valid @RequestBody CreateReservationRequest request,
            Authentication authentication
    ) {
        User actor = currentUser(authentication);
        ReservationResponse response = reservationService.createReservation(productId, actor, request);
        return ResponseEntity
                .created(URI.create("/api/reservations/" + response.id()))
                .body(response);
    }

    @GetMapping("/reservations")
    public ResponseEntity<List<ReservationResponse>> getReservations(
            @RequestParam ReservationPerspective perspective,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                reservationService.getReservations(currentUser(authentication), perspective)
        );
    }

    @GetMapping("/reservations/{reservationId}")
    public ResponseEntity<ReservationResponse> getReservation(
            @PathVariable Long reservationId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                reservationService.getReservation(reservationId, currentUser(authentication))
        );
    }

    @PostMapping("/reservations/{reservationId}/actions")
    public ResponseEntity<ReservationResponse> performAction(
            @PathVariable Long reservationId,
            @Valid @RequestBody ReservationActionRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                reservationService.performAction(
                        reservationId,
                        currentUser(authentication),
                        request.action(),
                        request.reason()
                )
        );
    }

    private User currentUser(Authentication authentication) {
        return userService.findByUsername(authentication.getName());
    }
}
