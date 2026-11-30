package com.booking.system.account.dto;

import com.booking.system.account.entity.PermissionAuditEvent;
import com.booking.system.account.entity.User;

import java.time.LocalDateTime;

public record PermissionAuditResponse(
        String id,
        String action,
        String detail,
        LocalDateTime createdAt,
        String actorId,
        String actorName,
        String targetId,
        String targetName,
        String targetEmail
) {
    public static PermissionAuditResponse from(PermissionAuditEvent event, User actor, User target) {
        return new PermissionAuditResponse(
                event.getId(),
                event.getAction(),
                event.getDetail(),
                event.getCreatedAt(),
                event.getActorUserId(),
                actor == null ? null : actor.getFullName(),
                event.getTargetUserId(),
                target == null ? null : target.getFullName(),
                target == null ? null : target.getEmail());
    }
}
