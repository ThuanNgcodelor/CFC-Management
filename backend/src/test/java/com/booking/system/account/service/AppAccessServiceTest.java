package com.booking.system.account.service;

import com.booking.system.account.entity.PermissionAuditEvent;
import com.booking.system.account.entity.User;
import com.booking.system.account.entity.UserAppPermission;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.PlatformApp;
import com.booking.system.account.enums.RoleEnum;
import com.booking.system.account.enums.UserStatus;
import com.booking.system.account.repository.PermissionAuditEventRepository;
import com.booking.system.account.repository.UserAppPermissionRepository;
import com.booking.system.account.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppAccessServiceTest {

    @Mock private UserAppPermissionRepository permissionRepository;
    @Mock private PermissionAuditEventRepository auditRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks private AppAccessService service;

    @Test
    void employeeWithoutGrantsCannotLogIn() {
        var access = service.snapshot(user("e1", RoleEnum.EMPLOYEE, UserStatus.ACTIVE));

        assertThat(access.loginAllowed()).isFalse();
        assertThat(access.apps()).isEmpty();
    }

    @Test
    void employeeWithBookingGrantGetsOnlyBookingAuthorities() {
        User user = user("e1", RoleEnum.EMPLOYEE, UserStatus.ACTIVE);
        stubGrants(user, AppPermission.BOOKING_CAR_ADMIN);

        var access = service.snapshot(user);

        assertThat(access.loginAllowed()).isTrue();
        assertThat(access.apps()).containsExactly(PlatformApp.BOOKING);
        assertThat(access.authorities()).extracting(SimpleGrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_EMPLOYEE", "APP_BOOKING", "BOOKING_CAR_ADMIN");
    }

    @Test
    void hrManagerKeepsHrAccessWithoutAnyStoredGrant() {
        var access = service.snapshot(user("m1", RoleEnum.MANAGER, UserStatus.ACTIVE));

        assertThat(access.loginAllowed()).isTrue();
        assertThat(access.apps()).containsExactly(PlatformApp.HR);
        assertThat(access.has(AppPermission.BOOKING_ROOM_ADMIN)).isFalse();
    }

    @Test
    void adminHoldsEveryPermissionWithoutQueryingTheGrantTable() {
        var access = service.snapshot(user("a1", RoleEnum.ADMIN, UserStatus.ACTIVE));

        assertThat(access.apps()).containsExactlyInAnyOrder(PlatformApp.values());
        assertThat(access.permissions()).containsExactlyInAnyOrder(AppPermission.values());
        verifyNoInteractions(permissionRepository);
    }

    @Test
    void lockedAccountIsRefusedEvenWithGrants() {
        User user = user("e1", RoleEnum.EMPLOYEE, UserStatus.INACTIVE);
        stubGrants(user, AppPermission.BOOKING_USER);

        assertThat(service.snapshot(user).loginAllowed()).isFalse();
        assertThat(service.hasAnyApp(user)).isTrue();
    }

    @Test
    void replacePermissionsWritesOnlyTheDifferenceAndAuditsEachChange() {
        User admin = user("a1", RoleEnum.ADMIN, UserStatus.ACTIVE);
        User target = user("e1", RoleEnum.EMPLOYEE, UserStatus.ACTIVE);
        UserAppPermission kept = grant(target, AppPermission.BOOKING_USER);
        UserAppPermission removed = grant(target, AppPermission.BOOKING_ROOM_ADMIN);
        when(permissionRepository.findByUserId(target.getId())).thenReturn(List.of(kept, removed));

        service.replacePermissions(admin, target, List.of(AppPermission.BOOKING_USER, AppPermission.BOOKING_CAR_ADMIN));

        verify(permissionRepository).deleteAll(List.of(removed));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<UserAppPermission>> added = ArgumentCaptor.forClass(List.class);
        verify(permissionRepository).saveAll(added.capture());
        assertThat(added.getValue()).extracting(UserAppPermission::getPermission)
                .containsExactly(AppPermission.BOOKING_CAR_ADMIN);
        assertThat(added.getValue()).allSatisfy(row -> assertThat(row.getGrantedBy()).isEqualTo(admin.getId()));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PermissionAuditEvent>> audit = ArgumentCaptor.forClass(List.class);
        verify(auditRepository).saveAll(audit.capture());
        assertThat(audit.getValue()).extracting(PermissionAuditEvent::getAction, PermissionAuditEvent::getDetail)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(PermissionAuditEvent.REVOKE, "BOOKING_ROOM_ADMIN"),
                        org.assertj.core.groups.Tuple.tuple(PermissionAuditEvent.GRANT, "BOOKING_CAR_ADMIN"));
    }

    @Test
    void replacingWithTheSamePermissionsWritesNothing() {
        User admin = user("a1", RoleEnum.ADMIN, UserStatus.ACTIVE);
        User target = user("e1", RoleEnum.EMPLOYEE, UserStatus.ACTIVE);
        when(permissionRepository.findByUserId(target.getId())).thenReturn(List.of(grant(target, AppPermission.BOOKING_USER)));

        service.replacePermissions(admin, target, List.of(AppPermission.BOOKING_USER));

        verify(permissionRepository, never()).deleteAll(anyIterable());
        verify(permissionRepository, never()).saveAll(anyIterable());
        verify(auditRepository, never()).saveAll(anyIterable());
    }

    @Test
    void approversAreActiveAdminsPlusActiveHoldersOfThePermission() {
        User admin = user("a1", RoleEnum.ADMIN, UserStatus.ACTIVE);
        User lockedAdmin = user("a2", RoleEnum.ADMIN, UserStatus.INACTIVE);
        User carAdmin = user("c1", RoleEnum.EMPLOYEE, UserStatus.ACTIVE);
        when(userRepository.findByRole(RoleEnum.ADMIN)).thenReturn(List.of(admin, lockedAdmin));
        when(permissionRepository.findUserIdsByPermission(AppPermission.BOOKING_CAR_ADMIN)).thenReturn(List.of("c1"));
        when(userRepository.findAllById(List.of("c1"))).thenReturn(List.of(carAdmin));

        assertThat(service.activeHolders(AppPermission.BOOKING_CAR_ADMIN))
                .extracting(User::getId).containsExactly("a1", "c1");
    }

    private void stubGrants(User user, AppPermission... permissions) {
        when(permissionRepository.findByUserId(user.getId())).thenReturn(
                java.util.Arrays.stream(permissions).map(permission -> grant(user, permission)).toList());
    }

    private static UserAppPermission grant(User user, AppPermission permission) {
        return new UserAppPermission(user.getId(), permission, "a1", LocalDateTime.now());
    }

    private static User user(String id, RoleEnum role, UserStatus status) {
        User user = new User();
        user.setId(id);
        user.setEmail(id + "@example.test");
        user.setFullName(id);
        user.setRole(role);
        user.setStatus(status);
        return user;
    }
}
