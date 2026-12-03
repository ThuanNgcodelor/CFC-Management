package com.cfc.system.notification.controller;

import com.cfc.system.dto.ApiResponse;
import com.cfc.system.notification.dto.NotificationResponse;
import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.account.entity.User;
import com.cfc.system.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<NotificationResponse>>> getMyNotifications(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "DATE_DESC") String sort,
            @RequestParam(defaultValue = "ALL") String category) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), resolveSort(sort));
        return ResponseEntity.ok(ApiResponse.success(
                notificationService.getNotificationsForUserPaged(requireUser(user).getId(), unreadOnly,
                        resolveCategory(category), pageable),
                "Lấy danh sách thông báo thành công"
        ));
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<ApiResponse<Page<NotificationResponse>>> getNotificationsCompat(
            @AuthenticationPrincipal User user,
            @PathVariable String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "DATE_DESC") String sort,
            @RequestParam(defaultValue = "ALL") String category) {
        User currentUser = requireUser(user);
        if (!currentUser.getId().equals(userId)) {
            return ResponseEntity.status(403).body(ApiResponse.error(403, "Không có quyền xem thông báo của người dùng khác"));
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50), resolveSort(sort));
        return ResponseEntity.ok(ApiResponse.success(
                notificationService.getNotificationsForUserPaged(currentUser.getId(), unreadOnly,
                        resolveCategory(category), pageable),
                "Lấy danh sách thông báo thành công"
        ));
    }

    // Sorting is resolved server-side from a fixed set of keys (never a client-sent field/direction pair)
    // so the request can't be used to sort by an unindexed column.
    private Sort resolveSort(String sort) {
        return switch (sort == null ? "" : sort.toUpperCase()) {
            case "DATE_ASC" -> Sort.by(Sort.Direction.ASC, "createdAt");
            case "TYPE" -> Sort.by(Sort.Direction.ASC, "type").and(Sort.by(Sort.Direction.DESC, "createdAt"));
            case "UNREAD_FIRST" -> Sort.by(Sort.Direction.ASC, "isRead").and(Sort.by(Sort.Direction.DESC, "createdAt"));
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    // null means every type (no filter). Grouped by the app area the notification came from.
    private List<NotificationType> resolveCategory(String category) {
        return switch (category == null ? "" : category.toUpperCase()) {
            case "OFFICE" -> List.of(NotificationType.OFFICE_APPROVAL_REQUESTED, NotificationType.OFFICE_APPROVED,
                    NotificationType.OFFICE_REJECTED, NotificationType.OFFICE_ISSUED, NotificationType.OFFICE_REVOKED,
                    NotificationType.OFFICE_MENTIONED, NotificationType.OFFICE_PARTICIPANT_ADDED,
                    NotificationType.OFFICE_TASK_ASSIGNED, NotificationType.OFFICE_DELEGATED,
                    NotificationType.OFFICE_EXPIRING_SOON, NotificationType.OFFICE_EXPIRED);
            case "BOOKING" -> List.of(NotificationType.BOOKING_CREATED, NotificationType.BOOKING_PENDING_APPROVAL,
                    NotificationType.BOOKING_APPROVED, NotificationType.BOOKING_REJECTED,
                    NotificationType.BOOKING_CANCELLED, NotificationType.BOOKING_UPDATED,
                    NotificationType.BOOKING_REMINDER, NotificationType.ROOM_CHANGED, NotificationType.VEHICLE_CHANGED);
            case "ACCOUNT" -> List.of(NotificationType.PROFILE_UPDATE_REQUESTED, NotificationType.PROFILE_UPDATE_APPROVED,
                    NotificationType.PROFILE_UPDATE_REJECTED, NotificationType.ACCOUNT_REGISTRATION_PENDING,
                    NotificationType.ACCOUNT_REGISTRATION_REQUESTED, NotificationType.ACCOUNT_REGISTRATION_APPROVED,
                    NotificationType.ACCOUNT_REGISTRATION_REJECTED);
            case "SYSTEM" -> List.of(NotificationType.SYSTEM);
            default -> null;
        };
    }

    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getUnreadCount(@AuthenticationPrincipal User user) {
        long count = notificationService.getUnreadCount(requireUser(user).getId());
        return ResponseEntity.ok(ApiResponse.success(Map.of("count", count), "OK"));
    }

    @GetMapping("/unread-since")
    public ResponseEntity<ApiResponse<List<NotificationResponse>>> getUnreadSince(
            @AuthenticationPrincipal User user,
            @RequestParam String since) {
        LocalDateTime sinceTime = LocalDateTime.parse(since);
        return ResponseEntity.ok(ApiResponse.success(
                notificationService.getUnreadSince(requireUser(user).getId(), sinceTime),
                "OK"
        ));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsRead(
            @AuthenticationPrincipal User user,
            @PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success(
                notificationService.markAsRead(id, requireUser(user).getId()),
                "Đánh dấu đã đọc thành công"
        ));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationResponse>> markAsReadCompat(
            @AuthenticationPrincipal User user,
            @PathVariable String id) {
        return markAsRead(user, id);
    }

    @PatchMapping("/read-all")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> markAllAsRead(@AuthenticationPrincipal User user) {
        int updated = notificationService.markAllAsRead(requireUser(user).getId());
        return ResponseEntity.ok(ApiResponse.success(Map.of("updated", updated), "Đánh dấu tất cả là đã đọc thành công"));
    }

    private User requireUser(User user) {
        if (user == null) {
            throw new RuntimeException("Chưa đăng nhập");
        }
        return user;
    }
}
