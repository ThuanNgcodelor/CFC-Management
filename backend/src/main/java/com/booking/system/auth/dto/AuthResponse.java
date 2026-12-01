package com.booking.system.auth.dto;

import com.booking.system.account.entity.User;
import com.booking.system.account.service.AppAccessService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {
    private String accessToken;
    private String refreshToken;
    private UserDto user;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class UserDto {
        private String id;
        private String email;
        private String fullName;
        private String role;
        private String avatarUrl;
        private String departmentId;
        private String departmentName;
        private String position;
        private boolean hasPassword;
        // Ứng dụng được vào (HR, BOOKING) và quyền chi tiết; frontend chỉ dùng để hiển thị,
        // backend vẫn kiểm tra quyền ở mỗi request.
        private List<String> apps;
        private List<String> permissions;

        public static UserDto from(User user, AppAccessService.AccessSnapshot access) {
            return new UserDto(
                    user.getId(),
                    user.getEmail(),
                    user.getFullName(),
                    user.getRole() == null ? null : user.getRole().name(),
                    user.getAvatarUrl(),
                    user.getDepartment() == null ? null : user.getDepartment().getId(),
                    user.getDepartment() == null ? null : user.getDepartment().getName(),
                    user.getJobPosition(),
                    user.getPassword() != null,
                    access.apps().stream().map(Enum::name).sorted().toList(),
                    access.permissions().stream().map(Enum::name).sorted().toList());
        }
    }
}
