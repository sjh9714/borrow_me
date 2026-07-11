package com.ardkyer.borrowme.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reservations")
@Getter @Setter
public class Reservation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private ReservationStatus status = ReservationStatus.REQUESTED;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "contact")
    private String contact;  // 연락처 정보

    @Column(name = "rental_start_date")
    private LocalDateTime rentalStartDate;  // 대여 시작일

    @Column(name = "rental_end_date")
    private LocalDateTime rentalEndDate;    // 대여 종료일

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;    // 예약 메모나 특이사항

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<ReservationTransition> transitions = new ArrayList<>();

    public enum ReservationStatus {
        REQUESTED,
        APPROVED,
        BORROWED,
        RETURNED,
        REJECTED,
        CANCELED
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // 예약 가능 여부 확인 메서드
    public boolean isActive() {
        return status == ReservationStatus.REQUESTED ||
                status == ReservationStatus.APPROVED ||
                status == ReservationStatus.BORROWED;
    }

    // 예약 취소 가능 여부 확인 메서드
    public boolean isCancelable() {
        return status == ReservationStatus.REQUESTED ||
                status == ReservationStatus.APPROVED;
    }

    // 대여 기간 유효성 검사 메서드
    public boolean isValidRentalPeriod() {
        if (rentalStartDate == null || rentalEndDate == null) {
            return false;
        }
        return !rentalStartDate.isAfter(rentalEndDate) &&
                !rentalStartDate.isBefore(LocalDateTime.now());
    }

    // 남은 대여 일수 계산 메서드
    public long getRemainingDays() {
        if (rentalEndDate == null || status != ReservationStatus.BORROWED) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        return java.time.Duration.between(now, rentalEndDate).toDays();
    }
}
