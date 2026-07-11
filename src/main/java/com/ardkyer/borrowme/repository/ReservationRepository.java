package com.ardkyer.borrowme.repository;

import com.ardkyer.borrowme.entity.Reservation;
import com.ardkyer.borrowme.entity.User;
import com.ardkyer.borrowme.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    List<Reservation> findByProductAndUser(Product product, User user);
    List<Reservation> findByProduct(Product product);
    List<Reservation> findByUser(User user);

    @Query("""
            SELECT DISTINCT r
            FROM Reservation r
            JOIN FETCH r.product p
            JOIN FETCH p.user
            JOIN FETCH r.user
            WHERE r.user = :user
            ORDER BY r.createdAt DESC
            """)
    List<Reservation> findBorrowerReservations(@Param("user") User user);

    @Query("""
            SELECT DISTINCT r
            FROM Reservation r
            JOIN FETCH r.product p
            JOIN FETCH p.user
            JOIN FETCH r.user
            WHERE p.user = :owner
            ORDER BY r.createdAt DESC
            """)
    List<Reservation> findOwnerReservations(@Param("owner") User owner);

    @Query("""
            SELECT DISTINCT r
            FROM Reservation r
            JOIN FETCH r.product p
            JOIN FETCH p.user
            JOIN FETCH r.user
            LEFT JOIN FETCH r.transitions
            WHERE r.id = :id
            """)
    Optional<Reservation> findDetailsById(@Param("id") Long id);

    @Query("""
            SELECT COALESCE(SUM(r.quantity), 0)
            FROM Reservation r
            WHERE r.product.id = :productId
              AND r.status IN :statuses
            """)
    long sumQuantityByProductIdAndStatuses(
            @Param("productId") Long productId,
            @Param("statuses") List<Reservation.ReservationStatus> statuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reservation r JOIN FETCH r.product p JOIN FETCH p.user JOIN FETCH r.user WHERE r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);
}
