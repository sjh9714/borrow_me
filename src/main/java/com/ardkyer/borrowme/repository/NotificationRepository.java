package com.ardkyer.borrowme.repository;

import com.ardkyer.borrowme.entity.Notification;
import com.ardkyer.borrowme.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserOrderByCreatedAtDesc(User user); // 읽지 않은 알림만 가져오는 메서드
    int countByUserAndIsReadFalse(User user); // 읽지 않은 알림 개수 카운트
    List<Notification> findByUserAndIsReadTrue(User user); // 읽은 알림 가져오기
    void deleteByCommentId(Long commentId);
    void deleteByReplyId(Long replyId);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.comment.id = :commentId")
    void deleteAllByCommentId(@Param("commentId") Long commentId);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.reply.id IN (SELECT r.id FROM Reply r WHERE r.parentComment.id = :commentId)")
    void deleteAllByParentCommentId(@Param("commentId") Long commentId);

    Optional<Notification> findByReservationIdAndReservationEventKey(Long reservationId, String reservationEventKey);

    long countByReservationId(Long reservationId);
}
