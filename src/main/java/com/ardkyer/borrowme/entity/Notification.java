package com.ardkyer.borrowme.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "notification",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_notification_reservation_event",
                columnNames = {"reservation_id", "reservation_event_key"}
        )
)
@Getter
@Setter
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    private NotificationType type;

    private String postTitle;  // 게시글 제목
    private String commenterName;  // 댓글 작성자 이름
    private String commentContent;  // 댓글 내용

    private boolean isRead;  // 알림 읽음 여부
    private String message;
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id")
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reply_id")
    private Reply reply;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @Column(name = "reservation_event_key", length = 64)
    private String reservationEventKey;

    public Long getProductId() {
        return product != null ? product.getId() : null;
    }

    // 기본 생성자
    public Notification() {
        this.isRead = false;
        this.createdAt = LocalDateTime.now();
    }
}
