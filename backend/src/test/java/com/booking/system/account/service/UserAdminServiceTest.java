package com.booking.system.account.service;

import com.booking.system.account.dto.AdminCreateUserRequest;
import com.booking.system.account.dto.AdminResetPasswordRequest;
import com.booking.system.account.dto.AdminUpdateUserRequest;
import com.booking.system.account.entity.User;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.account.repository.DepartmentRepository;
import com.booking.system.account.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.booking.system.auth.service.AuthService;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthService authService;
    @Mock private AppAccessService appAccessService;

    @InjectMocks private UserAdminService service;

    @Test
    void adminCanResetPasswordAndOldSessionsAreRevoked() {
        User admin = user("admin-id", "admin@example.test", RoleEnum.ADMIN, UserStatus.ACTIVE);
        User target = user("manager-id", "manager@example.test", RoleEnum.MANAGER, UserStatus.ACTIVE);
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(passwordEncoder.encode("new-password")).thenReturn("encoded-password");

        service.resetPassword(admin, target.getId(), new AdminResetPasswordRequest("new-password"));

        assertThat(target.getPassword()).isEqualTo("encoded-password");
        verify(userRepository).save(target);
        verify(authService).revokeAllSessions(target.getEmail());
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = RoleEnum.class, names = {"MANAGER", "HR_STAFF", "EMPLOYEE"})
    void nonAdminCannotManageOtherAccounts(RoleEnum role) {
        User manager = user("manager-id", "manager@example.test", role, UserStatus.ACTIVE);

        assertThatThrownBy(() -> service.resetPassword(
                manager,
                "someone-id",
                new AdminResetPasswordRequest("new-password")))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> service.get(manager, "target")).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void adminCannotLockOrDemoteOwnAccount() {
        User admin = user("admin-id", "admin@example.test", RoleEnum.ADMIN, UserStatus.ACTIVE);
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

        AdminUpdateUserRequest request = new AdminUpdateUserRequest(
                "Admin",
                RoleEnum.MANAGER,
                UserStatus.ACTIVE,
                null,
                null,
                null);

        assertThatThrownBy(() -> service.update(admin, admin.getId(), request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Không thể tự hạ quyền");
    }

    @Test
    void adminCanAssignHrStaffAndRevokePreviousSessions() {
        User admin = user("admin-id", "admin@example.test", RoleEnum.ADMIN, UserStatus.ACTIVE);
        User target = user("target-id", "target@example.test", RoleEnum.MANAGER, UserStatus.ACTIVE);
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(userRepository.save(target)).thenReturn(target);
        service.update(admin, target.getId(), new AdminUpdateUserRequest(
                "Nhân viên nhân sự", RoleEnum.HR_STAFF, UserStatus.ACTIVE, null, null, null));
        assertThat(target.getRole()).isEqualTo(RoleEnum.HR_STAFF);
        verify(authService).revokeAllSessions(target.getEmail());
    }

    @Test
    void adminCreatesBookingOnlyAccountAndGrantsPermissionsInSameCall() {
        User admin = user("admin-id", "admin@example.test", RoleEnum.ADMIN, UserStatus.ACTIVE);
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.existsByEmail("driver.lead@example.test")).thenReturn(false);
        when(passwordEncoder.encode("secret1")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId("new-id");
            return saved;
        });

        var created = service.create(admin, new AdminCreateUserRequest(
                " Driver.Lead@Example.test ", "secret1", RoleEnum.EMPLOYEE, null, "Trưởng phòng Tổ chức", null,
                List.of(AppPermission.BOOKING_CAR_ADMIN)));

        assertThat(created.email()).isEqualTo("driver.lead@example.test");
        assertThat(created.role()).isEqualTo(RoleEnum.EMPLOYEE);
        assertThat(created.permissions()).containsExactly(AppPermission.BOOKING_CAR_ADMIN);
        verify(appAccessService).replacePermissions(eq(admin), any(User.class), anyCollection());
    }

    @Test
    void accountWithoutHrRoleOrAnyPermissionIsRejected() {
        User admin = user("admin-id", "admin@example.test", RoleEnum.ADMIN, UserStatus.ACTIVE);
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.existsByEmail("nobody@example.test")).thenReturn(false);

        assertThatThrownBy(() -> service.create(admin, new AdminCreateUserRequest(
                "nobody@example.test", "secret1", RoleEnum.EMPLOYEE, null, null, null, List.of())))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("ít nhất một quyền");
        verify(userRepository, never()).save(any());
    }

    @Test
    void updateWithoutPermissionsFieldKeepsExistingGrants() {
        User admin = user("admin-id", "admin@example.test", RoleEnum.ADMIN, UserStatus.ACTIVE);
        User target = user("target-id", "target@example.test", RoleEnum.MANAGER, UserStatus.ACTIVE);
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(userRepository.save(target)).thenReturn(target);

        service.update(admin, target.getId(), new AdminUpdateUserRequest(
                "Quản lý", RoleEnum.MANAGER, UserStatus.ACTIVE, null, null, null));

        verify(appAccessService, never()).replacePermissions(any(), any(), any());
        verify(authService, never()).revokeAllSessions(any());
    }

    @Test
    void updateWithPermissionsReplacesGrants() {
        User admin = user("admin-id", "admin@example.test", RoleEnum.ADMIN, UserStatus.ACTIVE);
        User target = user("target-id", "target@example.test", RoleEnum.EMPLOYEE, UserStatus.ACTIVE);
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
        when(userRepository.save(target)).thenReturn(target);

        service.update(admin, target.getId(), new AdminUpdateUserRequest(
                "Nhân viên", RoleEnum.EMPLOYEE, UserStatus.ACTIVE, null, null,
                List.of(AppPermission.BOOKING_USER)));

        verify(appAccessService).replacePermissions(admin, target, List.of(AppPermission.BOOKING_USER));
    }

    private static User user(String id, String email, RoleEnum role, UserStatus status) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setFullName(role.name());
        user.setRole(role);
        user.setStatus(status);
        return user;
    }
}
