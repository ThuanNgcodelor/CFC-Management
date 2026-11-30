package com.booking.system.office.service;

import com.booking.system.account.entity.User;
import com.booking.system.office.api.OfficeConfigDtos.*;
import com.booking.system.office.api.OfficeException;
import com.booking.system.office.entity.OfficeApprovalPolicy;
import com.booking.system.office.entity.OfficeCatalog;
import com.booking.system.office.entity.OfficeStorage;
import com.booking.system.office.entity.OfficeStorageMember;
import com.booking.system.office.entity.OfficeTypes.CatalogCategory;
import com.booking.system.office.entity.OfficeTypes.EntityType;
import com.booking.system.office.repository.OfficeApprovalPolicyRepository;
import com.booking.system.office.repository.OfficeCatalogRepository;
import com.booking.system.office.repository.OfficeStorageMemberRepository;
import com.booking.system.office.repository.OfficeStorageRepository;
import com.booking.system.office.service.OfficeAccess.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OfficeConfigService {

    private final OfficeAccess access;
    private final OfficeDirectory directory;
    private final OfficeHistory history;
    private final OfficeStorageRepository storages;
    private final OfficeStorageMemberRepository members;
    private final OfficeCatalogRepository catalogs;
    private final OfficeApprovalPolicyRepository policies;

    /** Members see their own storages; ADMIN sees the whole tree. */
    @Transactional(readOnly = true)
    public ConfigResponse config(User user) {
        Viewer viewer = access.viewer(user);
        List<StorageResponse> visible = storages.findAllByOrderByNameAsc().stream()
                .filter(storage -> viewer.admin() || viewer.visibleStorageIds().contains(storage.getId()))
                .map(storage -> response(storage, viewer)).toList();
        return new ConfigResponse(visible,
                catalogs.findAllByOrderByCategoryAscNameAsc().stream().map(CatalogResponse::from).toList(),
                visible.stream().anyMatch(storage -> storage.active() && storage.manageable()), viewer.admin());
    }

    @Transactional
    public StorageResponse saveStorage(User user, String id, StorageRequest request) {
        Viewer viewer = admin(user);
        OfficeStorage storage = id == null ? new OfficeStorage() : requireStorage(id);
        if (id != null) {
            requireVersion(storage.getRowVersion(), request.rowVersion());
        }
        String parentId = blankToNull(request.parentId());
        if (parentId != null) {
            requireStorage(parentId);
            if (id != null && OfficeAccess.withDescendants(storages.findAll(), Set.of(id)).contains(parentId)) {
                throw OfficeException.badRequest("Kho cha không được là chính kho này hoặc kho con của nó.");
            }
        }
        storage.setName(request.name().trim());
        storage.setParentId(parentId);
        storage.setActive(request.active());
        storage = storages.saveAndFlush(storage);
        history.record(EntityType.STORAGE, storage.getId(), id == null ? "CREATED" : "UPDATED", viewer.userId(), null,
                storage.getName());
        return response(storage, viewer);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> members(User user, String storageId) {
        admin(user);
        requireStorage(storageId);
        List<OfficeStorageMember> rows = members.findByStorageId(storageId);
        Map<String, Person> people = directory.byIds(rows.stream().map(OfficeStorageMember::getUserId).toList());
        return rows.stream().filter(row -> people.containsKey(row.getUserId()))
                .map(row -> new MemberResponse(people.get(row.getUserId()), row.getAccessLevel())).toList();
    }

    @Transactional
    public List<MemberResponse> replaceMembers(User user, String storageId, MembersRequest request) {
        Viewer viewer = admin(user);
        requireStorage(storageId);
        Map<String, MemberRequest> wanted = new LinkedHashMap<>();
        request.members().forEach(member -> wanted.put(member.userId(), member));
        Map<String, OfficeStorageMember> current = members.findByStorageId(storageId).stream()
                .collect(Collectors.toMap(OfficeStorageMember::getUserId, Function.identity()));
        // Người đã mất quyền Office vẫn được giữ lại trong danh sách cũ, chỉ kiểm tra người mới thêm.
        directory.requireOfficeUsers(wanted.keySet().stream().filter(id -> !current.containsKey(id)).toList());
        members.deleteAll(current.values().stream().filter(row -> !wanted.containsKey(row.getUserId())).toList());
        List<OfficeStorageMember> saved = new ArrayList<>();
        wanted.values().forEach(member -> {
            OfficeStorageMember row = current.getOrDefault(member.userId(), new OfficeStorageMember());
            row.setStorageId(storageId);
            row.setUserId(member.userId());
            row.setAccessLevel(member.accessLevel());
            saved.add(row);
        });
        members.saveAll(saved);
        members.flush();
        history.record(EntityType.STORAGE, storageId, "MEMBERS_REPLACED", viewer.userId(), null,
                saved.stream().map(row -> row.getUserId() + ":" + row.getAccessLevel()).collect(Collectors.joining(",")));
        return members(user, storageId);
    }

    @Transactional
    public CatalogResponse saveCatalog(User user, String id, CatalogRequest request) {
        Viewer viewer = admin(user);
        OfficeCatalog catalog = id == null ? new OfficeCatalog() : catalogs.findById(id)
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy danh mục."));
        if (id == null) {
            catalog.setCategory(request.category());
        } else {
            requireVersion(catalog.getRowVersion(), request.rowVersion());
        }
        catalog.setName(request.name().trim());
        catalog.setActive(request.active());
        catalog = catalogs.saveAndFlush(catalog);
        history.record(EntityType.CATALOG, catalog.getId(), id == null ? "CREATED" : "UPDATED", viewer.userId(), null,
                catalog.getName());
        return CatalogResponse.from(catalog);
    }

    @Transactional(readOnly = true)
    public List<PolicyResponse> policies(User user) {
        admin(user);
        List<OfficeApprovalPolicy> rows = policies.findAll();
        Map<String, Person> people = directory.byIds(rows.stream().map(OfficeApprovalPolicy::getApproverUserId).toList());
        return rows.stream().map(row -> PolicyResponse.from(row, people.get(row.getApproverUserId()))).toList();
    }

    @Transactional
    public List<PolicyResponse> savePolicy(User user, PolicyRequest request) {
        Viewer viewer = admin(user);
        String storageId = blankToNull(request.storageId());
        String typeId = blankToNull(request.typeId());
        String approverId = blankToNull(request.approverUserId());
        if (storageId != null) {
            requireStorage(storageId);
        }
        if (typeId != null) {
            requireCatalog(typeId, CatalogCategory.DOCUMENT_TYPE);
        }
        String key = scopeKey(storageId, typeId);
        OfficeApprovalPolicy policy = policies.findByScopeKeyIn(List.of(key)).stream().findFirst().orElse(null);
        if (approverId == null) {
            if (policy != null) {
                policies.delete(policy);
                policies.flush();
                history.record(EntityType.POLICY, policy.getId(), "REMOVED", viewer.userId(), null, key);
            }
            return policies(user);
        }
        directory.requireOfficeUsers(List.of(approverId));
        if (policy == null) {
            policy = new OfficeApprovalPolicy();
            policy.setStorageId(storageId);
            policy.setTypeId(typeId);
            policy.setScopeKey(key);
        }
        policy.setApproverUserId(approverId);
        policy = policies.saveAndFlush(policy);
        history.record(EntityType.POLICY, policy.getId(), "SET", viewer.userId(), null, key + " -> " + approverId);
        return policies(user);
    }

    /** Most specific first: storage + type, storage, type, then the global default. */
    @Transactional(readOnly = true)
    public Optional<String> defaultApprover(String storageId, String typeId) {
        List<String> keys = List.of(scopeKey(storageId, typeId), scopeKey(storageId, null), scopeKey(null, typeId),
                scopeKey(null, null));
        Map<String, String> found = policies.findByScopeKeyIn(keys).stream()
                .collect(Collectors.toMap(OfficeApprovalPolicy::getScopeKey, OfficeApprovalPolicy::getApproverUserId));
        return keys.stream().map(found::get).filter(Objects::nonNull).findFirst();
    }

    @Transactional(readOnly = true)
    public DefaultApproverResponse defaultApproverPerson(String storageId, String typeId) {
        String id = defaultApprover(storageId, typeId).orElse(null);
        return new DefaultApproverResponse(id == null ? null : directory.byIds(List.of(id)).get(id));
    }

    OfficeStorage requireStorage(String id) {
        return storages.findById(id).orElseThrow(() -> OfficeException.notFound("Không tìm thấy kho văn bản."));
    }

    OfficeCatalog requireCatalog(String id, CatalogCategory category) {
        return catalogs.findById(id).filter(value -> value.getCategory() == category)
                .orElseThrow(() -> OfficeException.badRequest("Loại văn bản hoặc nhóm nội dung không hợp lệ."));
    }

    static void requireVersion(long current, Long expected) {
        if (expected == null || expected != current) {
            throw OfficeException.conflict("Dữ liệu đã được người khác cập nhật. Vui lòng tải lại.");
        }
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String scopeKey(String storageId, String typeId) {
        return (storageId == null ? "*" : storageId) + "|" + (typeId == null ? "*" : typeId);
    }

    private static StorageResponse response(OfficeStorage storage, Viewer viewer) {
        return new StorageResponse(storage.getId(), storage.getParentId(), storage.getName(), storage.isActive(),
                viewer.manages(storage.getId()), storage.getRowVersion());
    }

    private Viewer admin(User user) {
        Viewer viewer = access.viewer(user);
        viewer.requireAdmin();
        return viewer;
    }
}
