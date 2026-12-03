package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.account.enums.AppPermission;
import com.cfc.system.account.service.AppAccessService;
import com.cfc.system.account.service.AppAccessService.AccessSnapshot;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeCatalog;
import com.cfc.system.office.entity.OfficeCatalogMember;
import com.cfc.system.office.entity.OfficeStorage;
import com.cfc.system.office.entity.OfficeStorageMember;
import com.cfc.system.office.entity.OfficeTypes.AccessLevel;
import com.cfc.system.office.entity.OfficeTypes.CatalogCategory;
import com.cfc.system.office.repository.OfficeCatalogMemberRepository;
import com.cfc.system.office.repository.OfficeCatalogRepository;
import com.cfc.system.office.repository.OfficeStorageMemberRepository;
import com.cfc.system.office.repository.OfficeStorageRepository;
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
import java.util.stream.Collectors;

/** Resolves what one user may reach in Office. Membership of a storage includes its descendants. */
@Component
@RequiredArgsConstructor
public class OfficeAccess {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AppAccessService appAccessService;
    private final OfficeStorageRepository storages;
    private final OfficeStorageMemberRepository members;
    private final OfficeCatalogRepository catalogs;
    private final OfficeCatalogMemberRepository catalogMembers;

    public record Viewer(String userId, boolean admin, boolean clerk, Set<String> visibleStorageIds,
                         Set<String> managedStorageIds, Set<String> blockedGroupIds, LocalDate today) {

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
        boolean admin = access.has(AppPermission.OFFICE_ADMIN);
        return new Viewer(user.getId(), admin, access.has(AppPermission.OFFICE_CLERK), visible, managed,
                admin ? Set.of() : blockedGroupIds(user.getId()), today());
    }

    /** Restricted CONTENT_GROUP folders the user is not a member of; ADMIN never has any. */
    private Set<String> blockedGroupIds(String userId) {
        List<OfficeCatalog> restricted = catalogs.findByCategoryAndRestrictedTrue(CatalogCategory.CONTENT_GROUP);
        if (restricted.isEmpty()) {
            return Set.of();
        }
        Set<String> allowed = catalogMembers.findByUserId(userId).stream()
                .map(OfficeCatalogMember::getCatalogId).collect(Collectors.toSet());
        return restricted.stream().map(OfficeCatalog::getId).filter(id -> !allowed.contains(id))
                .collect(Collectors.toSet());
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
