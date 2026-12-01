package com.booking.system.account.service;

import com.booking.system.account.dto.AdminCreateUserRequest;
import com.booking.system.account.dto.AdminResetPasswordRequest;
import com.booking.system.account.dto.AdminUpdateUserRequest;
import com.booking.system.account.dto.AdminUserResponse;
import com.booking.system.account.dto.PermissionAuditResponse;
import com.booking.system.account.entity.Department;
import com.booking.system.account.entity.PermissionAuditEvent;
import com.booking.system.account.entity.User;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.account.repository.DepartmentRepository;
import com.booking.system.account.repository.UserRepository;
import com.booking.system.auth.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final AppAccessService appAccessService;

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> list(
            User principal,
            String query,
            RoleEnum role,
            UserStatus status,
            Pageable pageable) {
        requireAdmin(principal);
        String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
        Page<User> users = userRepository.searchForAdmin(normalizedQuery, role, status, pageable);
        // Một truy vấn cho cả trang thay vì mỗi tài khoản một truy vấn.
        Map<String, Set<AppPermission>> permissions = appAccessService.permissionsByUser(
                users.map(User::getId).getContent());
        return users.map(user -> AdminUserResponse.from(user, permissions.get(user.getId())));
    }

    @Transactional(readOnly = true)
    public AdminUserResponse get(User principal, String userId) {
        requireAdmin(principal);
        User account = findUser(userId);
        return AdminUserResponse.from(account, appAccessService.permissionsByUser(List.of(account.getId()))
                .getOrDefault(account.getId(), Set.of()));
    }

    @Transactional
    public AdminUserResponse create(User principal, AdminCreateUserRequest request) {
        User admin = requireAdmin(principal);
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email đã tồn tại trong hệ thống");
        }
        RoleEnum role = request.role() == null ? RoleEnum.MANAGER : request.role();
        Set<AppPermission> permissions = toSet(request.permissions());
        requireSomeAccess(role, permissions);

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setFullName(resolveFullName(request.fullName(), email));
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setDepartment(resolveDepartment(request.departmentId()));
        user.setJobPosition(normalizeOptional(request.jobPosition()));
        User saved = userRepository.save(user);

        appAccessService.recordAccountEvent(admin, saved, PermissionAuditEvent.ACCOUNT_CREATED, "role=" + role.name());
        appAccessService.replacePermissions(admin, saved, permissions);
        return AdminUserResponse.from(saved, permissions);
    }

    @Transactional
    public AdminUserResponse update(User principal, String userId, AdminUpdateUserRequest request) {
        User admin = requireAdmin(principal);
        User account = findUser(userId);

        if (admin.getId().equals(account.getId())
                && (request.role() != RoleEnum.ADMIN || request.status() != UserStatus.ACTIVE)) {
            throw new RuntimeException("Không thể tự hạ quyền hoặc khóa tài khoản Admin đang đăng nhập");
        }

        RoleEnum previousRole = account.getRole();
        UserStatus previousStatus = account.getStatus();
        account.setFullName(request.fullName().trim());
        account.setRole(request.role());
        account.setStatus(request.status());
        account.setDepartment(resolveDepartment(request.departmentId()));
        account.setJobPosition(normalizeOptional(request.jobPosition()));

        User saved = userRepository.save(account);
        if (previousRole != saved.getRole()) {
            appAccessService.recordAccountEvent(admin, saved, PermissionAuditEvent.ROLE_CHANGE,
                    previousRole + " -> " + saved.getRole());
        }
        if (previousStatus != saved.getStatus()) {
            appAccessService.recordAccountEvent(admin, saved, PermissionAuditEvent.STATUS_CHANGE,
                    previousStatus + " -> " + saved.getStatus());
        }
        if (request.permissions() != null) {
            appAccessService.replacePermissions(admin, saved, request.permissions());
        }
        if (previousRole != saved.getRole() || previousStatus != saved.getStatus()) {
            authService.revokeAllSessions(saved.getEmail());
        }
        Set<AppPermission> current = appAccessService.permissionsByUser(List.of(saved.getId()))
                .getOrDefault(saved.getId(), Set.of());
        return AdminUserResponse.from(saved, current);
    }

    @Transactional
    public void resetPassword(User principal, String userId, AdminResetPasswordRequest request) {
        requireAdmin(principal);
        User account = findUser(userId);
        account.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(account);
        authService.revokeAllSessions(account.getEmail());
    }

    @Transactional(readOnly = true)
    public Page<PermissionAuditResponse> permissionAudit(User principal, String targetUserId, Pageable pageable) {
        requireAdmin(principal);
        return appAccessService.audit(targetUserId, pageable);
    }

    private void requireSomeAccess(RoleEnum role, Set<AppPermission> permissions) {
        if (!role.canLogin() && permissions.isEmpty()) {
            throw new RuntimeException("Tài khoản cần ít nhất một quyền: vai trò HR hoặc một quyền ứng dụng");
        }
    }

    private User requireAdmin(User principal) {
        if (principal == null || principal.getId() == null || principal.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException("Chỉ quản trị viên được quản lý tài khoản");
        }
        return userRepository.findById(principal.getId())
                .filter(user -> user.getRole() == RoleEnum.ADMIN && user.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản quản trị viên không còn hợp lệ"));
    }

    private User findUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy tài khoản"));
    }

    private Department resolveDepartment(String departmentId) {
        if (departmentId == null || departmentId.isBlank()) {
            return null;
        }
        return departmentRepository.findById(departmentId.trim())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy phòng ban"));
    }

    private static Set<AppPermission> toSet(List<AppPermission> permissions) {
        return permissions == null || permissions.isEmpty()
                ? EnumSet.noneOf(AppPermission.class)
                : EnumSet.copyOf(permissions);
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private static String resolveFullName(String fullName, String email) {
        if (fullName != null && !fullName.isBlank()) {
            return fullName.trim();
        }
        return email.substring(0, email.indexOf('@'));
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
