package com.booking.system.office.service;

import com.booking.system.account.entity.User;
import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.service.AppAccessService;
import com.booking.system.account.service.AppAccessService.AccessSnapshot;
import com.booking.system.office.api.OfficeException;
import com.booking.system.office.entity.OfficeStorage;
import com.booking.system.office.entity.OfficeStorageMember;
import com.booking.system.office.entity.OfficeTypes.AccessLevel;
import com.booking.system.office.repository.OfficeStorageMemberRepository;
import com.booking.system.office.repository.OfficeStorageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Resolves what one user may reach in Office. Membership of a storage includes its descendants. */
@Component
@RequiredArgsConstructor
public class OfficeAccess {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AppAccessService appAccessService;
    private final OfficeStorageRepository storages;
    private final OfficeStorageMemberRepository members;

    public record Viewer(String userId, boolean admin, boolean clerk, Set<String> visibleStorageIds,
                         Set<String> managedStorageIds, LocalDate today) {

        /** Drafting, editing and tagging need the clerk permission plus MANAGE on the storage. */
        public boolean manages(String storageId) {
            return admin || (clerk && managedStorageIds.contains(storageId));
        }

        public void requireAdmin() {
            if (!admin) {
                throw OfficeException.forbidden("Chỉ quản trị Office được thực hiện thao tác này.");
            }
        }
    }

    @Transactional(readOnly = true)
    public Viewer viewer(User user) {
        AccessSnapshot access = appAccessService.snapshot(user);
        List<OfficeStorage> tree = storages.findAll();
        List<OfficeStorageMember> own = members.findByUserId(user.getId());
        Set<String> visible = withDescendants(tree, own.stream().map(OfficeStorageMember::getStorageId).toList());
        Set<String> managed = withDescendants(tree, own.stream()
                .filter(member -> member.getAccessLevel() == AccessLevel.MANAGE)
                .map(OfficeStorageMember::getStorageId).toList());
        return new Viewer(user.getId(), access.has(AppPermission.OFFICE_ADMIN),
                access.has(AppPermission.OFFICE_CLERK), visible, managed, today());
    }

    public static LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    static Set<String> withDescendants(List<OfficeStorage> tree, Collection<String> roots) {
        Set<String> result = new HashSet<>();
        Deque<String> pending = new ArrayDeque<>(roots);
        while (!pending.isEmpty()) {
            String id = pending.pop();
            if (result.add(id)) {
                tree.stream().filter(storage -> id.equals(storage.getParentId()))
                        .forEach(storage -> pending.push(storage.getId()));
            }
        }
        return result;
    }
}
