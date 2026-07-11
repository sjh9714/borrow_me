package com.ardkyer.borrowme.repository;

import com.ardkyer.borrowme.entity.ReservationTransition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationTransitionRepository extends JpaRepository<ReservationTransition, Long> {
    long countByReservationId(Long reservationId);
}
