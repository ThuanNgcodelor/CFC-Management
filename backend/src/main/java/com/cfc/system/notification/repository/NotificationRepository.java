package com.cfc.system.notification.repository;

import com.cfc.system.notification.entity.Notification;
import com.cfc.system.notification.enums.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, String> {
    // :types null means every category; kept as one query so sort/unread/category combine without a method per combination.
    // No OrderBy in the method name: the Sort carried on Pageable (built per `sort` request param) controls ordering.
    @Query("SELECT n FROM Notification n WHERE n.recipient.id = :recipientId AND (:types IS NULL OR n.type IN :types)"
            + " AND (:unreadOnly = false OR n.isRead = false)")
    Page<Notification> search(@Param("recipientId") String recipientId, @Param("types") List<NotificationType> types,
                               @Param("unreadOnly") boolean unreadOnly, Pageable pageable);

    List<Notification> findByRecipientIdOrderByCreatedAtDesc(String recipientId);

    long countByRecipientIdAndIsReadFalse(String recipientId);

    Optional<Notification> findByIdAndRecipientId(String id, String recipientId);

    boolean existsByRecipientIdAndTypeAndSourceTypeAndSourceId(String recipientId, NotificationType type, String sourceType, String sourceId);

    @Query("SELECT n FROM Notification n WHERE n.recipient.id = :recipientId AND n.isRead = false AND n.createdAt > :since ORDER BY n.createdAt DESC")
    List<Notification> findUnreadSince(@Param("recipientId") String recipientId, @Param("since") LocalDateTime since);

    @Query("UPDATE Notification n SET n.isRead = true, n.readAt = :readAt WHERE n.recipient.id = :recipientId AND n.isRead = false")
    @org.springframework.data.jpa.repository.Modifying
    int markAllAsRead(@Param("recipientId") String recipientId, @Param("readAt") LocalDateTime readAt);
}
