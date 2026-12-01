package com.booking.system.account.dto;

import com.booking.system.account.entity.User;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public record AdminUserResponse(
        String id,
        String email,
        String fullName,
        RoleEnum role,
        UserStatus status,
        String departmentId,
        String departmentName,
        String jobPosition,
        boolean hasPassword,
        LocalDateTime createdAt,
        List<AppPermission> permissions
) {
    public static AdminUserResponse from(User user, Set<AppPermission> permissions) {
        return new AdminUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getStatus(),
                user.getDepartment() == null ? null : user.getDepartment().getId(),
                user.getDepartment() == null ? null : user.getDepartment().getName(),
                user.getJobPosition(),
                user.getPassword() != null,
                user.getCreatedAt(),
                permissions == null ? List.of() : permissions.stream().sorted().toList());
    }
}
