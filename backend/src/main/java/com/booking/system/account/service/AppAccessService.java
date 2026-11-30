package com.booking.system.account.service;

import com.booking.system.account.dto.PermissionAuditResponse;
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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Single place that answers "which apps and permissions does this account have".
 * ADMIN implicitly holds every permission; HR access comes from users.role.
 */
@Service
@RequiredArgsConstructor
public class AppAccessService {

    private static final Set<RoleEnum> HR_ROLES = EnumSet.of(RoleEnum.ADMIN, RoleEnum.MANAGER, RoleEnum.HR_STAFF);

    private final UserAppPermissionRepository permissionRepository;
    private final PermissionAuditEventRepository auditRepository;
    private final UserRepository userRepository;

    public record AccessSnapshot(
            boolean loginAllowed,
            Set<AppPermission> permissions,
            Set<PlatformApp> apps,
            List<SimpleGrantedAuthority> authorities) {

        public boolean has(AppPermission permission) {
            return permissions.contains(permission);
        }
    }

    @Transactional(readOnly = true)
    public AccessSnapshot snapshot(User user) {
        if (user == null || user.getId() == null) {
            return new AccessSnapshot(false, Set.of(), Set.of(), List.of());
        }
        Set<AppPermission> permissions = user.getRole() == RoleEnum.ADMIN
                ? EnumSet.allOf(AppPermission.class)
                : storedPermissions(user.getId());
        return build(user, permissions);
    }

    /** Whether the account can use at least one app, regardless of its status. */
    @Transactional(readOnly = true)
    public boolean hasAnyApp(User user) {
        return !snapshot(user).apps().isEmpty();
    }

    @Transactional(readOnly = true)
    public boolean has(User user, AppPermission permission) {
        return snapshot(user).has(permission);
    }

    @Transactional(readOnly = true)
    public Map<String, Set<AppPermission>> permissionsByUser(Collection<String> userIds) {
        Map<String, Set<AppPermission>> result = new HashMap<>();
        if (userIds.isEmpty()) {
            return result;
        }
        for (UserAppPermission row : permissionRepository.findByUserIdIn(userIds)) {
            result.computeIfAbsent(row.getUserId(), ignored -> EnumSet.noneOf(AppPermission.class))
                    .add(row.getPermission());
        }
        return result;
    }

    /** Active ADMINs plus active holders of the permission; used to notify approvers. */
    @Transactional(readOnly = true)
    public List<User> activeHolders(AppPermission permission) {
        Map<String, User> holders = new LinkedHashMap<>();
        userRepository.findByRole(RoleEnum.ADMIN).forEach(user -> holders.put(user.getId(), user));
        List<String> grantedIds = permissionRepository.findUserIdsByPermission(permission);
        if (!grantedIds.isEmpty()) {
            userRepository.findAllById(grantedIds).forEach(user -> holders.putIfAbsent(user.getId(), user));
        }
        return holders.values().stream()
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .toList();
    }

    /** Replaces the stored permissions of {@code target}; must run inside the caller's transaction. */
    @Transactional
    public void replacePermissions(User actor, User target, Collection<AppPermission> requested) {
        Set<AppPermission> wanted = requested == null || requested.isEmpty()
                ? EnumSet.noneOf(AppPermission.class)
                : EnumSet.copyOf(requested);
        List<UserAppPermission> current = permissionRepository.findByUserId(target.getId());
        Set<AppPermission> existing = current.stream()
                .map(UserAppPermission::getPermission)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(AppPermission.class)));

        LocalDateTime now = LocalDateTime.now();
        List<UserAppPermission> removed = current.stream()
                .filter(row -> !wanted.contains(row.getPermission()))
                .toList();
        List<UserAppPermission> added = wanted.stream()
                .filter(permission -> !existing.contains(permission))
                .map(permission -> new UserAppPermission(target.getId(), permission, actor.getId(), now))
                .toList();

        List<PermissionAuditEvent> events = new ArrayList<>();
        removed.forEach(row -> events.add(new PermissionAuditEvent(
                actor.getId(), target.getId(), PermissionAuditEvent.REVOKE, row.getPermission().name(), now)));
        added.forEach(row -> events.add(new PermissionAuditEvent(
                actor.getId(), target.getId(), PermissionAuditEvent.GRANT, row.getPermission().name(), now)));

        if (!removed.isEmpty()) {
            permissionRepository.deleteAll(removed);
            // Flush deletes before inserts so re-granting never collides with the unique key.
            permissionRepository.flush();
        }
        if (!added.isEmpty()) {
            permissionRepository.saveAll(added);
        }
        if (!events.isEmpty()) {
            auditRepository.saveAll(events);
        }
    }

    @Transactional
    public void recordAccountEvent(User actor, User target, String action, String detail) {
        auditRepository.save(new PermissionAuditEvent(actor.getId(), target.getId(), action, detail, LocalDateTime.now()));
    }

    @Transactional(readOnly = true)
    public Page<PermissionAuditResponse> audit(String targetUserId, Pageable pageable) {
        Page<PermissionAuditEvent> page = targetUserId == null || targetUserId.isBlank()
                ? auditRepository.findAllByOrderByCreatedAtDesc(pageable)
                : auditRepository.findByTargetUserIdOrderByCreatedAtDesc(targetUserId.trim(), pageable);
        Set<String> userIds = new HashSet<>();
        page.forEach(event -> {
            userIds.add(event.getActorUserId());
            userIds.add(event.getTargetUserId());
        });
        Map<String, User> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return page.map(event -> PermissionAuditResponse.from(
                event, users.get(event.getActorUserId()), users.get(event.getTargetUserId())));
    }

    private Set<AppPermission> storedPermissions(String userId) {
        return permissionRepository.findByUserId(userId).stream()
                .map(UserAppPermission::getPermission)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(AppPermission.class)));
    }

    private AccessSnapshot build(User user, Set<AppPermission> permissions) {
        Set<PlatformApp> apps = EnumSet.noneOf(PlatformApp.class);
        if (user.getRole() != null && HR_ROLES.contains(user.getRole())) {
            apps.add(PlatformApp.HR);
        }
        permissions.forEach(permission -> apps.add(permission.app()));

        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        if (user.getRole() != null) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        }
        apps.forEach(app -> authorities.add(new SimpleGrantedAuthority("APP_" + app.name())));
        permissions.forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission.name())));

        boolean loginAllowed = user.getStatus() == UserStatus.ACTIVE && !apps.isEmpty();
        return new AccessSnapshot(loginAllowed, permissions, apps, List.copyOf(authorities));
    }
}
