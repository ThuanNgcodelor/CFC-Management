package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.office.api.OfficeConfigDtos.*;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeApprovalPolicy;
import com.cfc.system.office.entity.OfficeCatalog;
import com.cfc.system.office.entity.OfficeCatalogMember;
import com.cfc.system.office.entity.OfficeDocumentBook;
import com.cfc.system.office.entity.OfficeStorage;
import com.cfc.system.office.entity.OfficeStorageMember;
import com.cfc.system.office.entity.OfficeTypes.CatalogCategory;
import com.cfc.system.office.entity.OfficeTypes.EntityType;
import com.cfc.system.office.repository.OfficeApprovalPolicyRepository;
import com.cfc.system.office.repository.OfficeCatalogMemberRepository;
import com.cfc.system.office.repository.OfficeCatalogRepository;
import com.cfc.system.office.repository.OfficeDocumentBookRepository;
import com.cfc.system.office.repository.OfficeStorageMemberRepository;
import com.cfc.system.office.repository.OfficeStorageRepository;
import com.cfc.system.office.service.OfficeAccess.Viewer;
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
    private final OfficeCatalogMemberRepository catalogMembers;
    private final OfficeApprovalPolicyRepository policies;
    private final OfficeDocumentBookRepository books;

    /** Members see their own storages; ADMIN sees the whole tree. */
    @Transactional(readOnly = true)
    public ConfigResponse config(User user) {
        Viewer viewer = access.viewer(user);
        List<StorageResponse> visible = storages.findAllByOrderByNameAsc().stream()
                .filter(storage -> viewer.admin() || viewer.visibleStorageIds().contains(storage.getId()))
                .map(storage -> response(storage, viewer)).toList();
        List<OfficeDocumentBook> visibleBooks = books.findAllByOrderByNameAsc().stream()
                .filter(book -> viewer.admin() || viewer.visibleStorageIds().contains(book.getStorageId())).toList();
        List<OfficeCatalog> allCatalogs = catalogs.findAllByOrderByCategoryAscNameAsc();
        Map<String, Person> heads = directory.byIds(allCatalogs.stream()
                .filter(row -> row.getCategory() == CatalogCategory.DEPARTMENT_IN_CHARGE)
                .map(OfficeCatalog::getHeadUserId).filter(Objects::nonNull).toList());
        return new ConfigResponse(visible,
                allCatalogs.stream().map(row -> CatalogResponse.from(row, heads.get(row.getHeadUserId()))).toList(),
                visibleBooks.stream().map(OfficeConfigService::bookResponse).toList(),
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
        storage.setIssuingUnitCode(blankToNull(request.issuingUnitCode()));
        storage = storages.saveAndFlush(storage);
        history.record(EntityType.STORAGE, storage.getId(), id == null ? "CREATED" : "UPDATED", viewer.userId(), null,
                storage.getName());
        return response(storage, viewer);
    }

    @Transactional
    public BookResponse saveBook(User user, String id, BookRequest request) {
        Viewer viewer = admin(user);
        OfficeDocumentBook book = id == null ? new OfficeDocumentBook() : books.findById(id)
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy sổ văn bản."));
        if (id != null) {
            requireVersion(book.getRowVersion(), request.rowVersion());
        }
        requireStorage(request.storageId());
        String typeId = blankToNull(request.typeId());
        if (typeId != null) {
            requireCatalog(typeId, CatalogCategory.DOCUMENT_TYPE);
        }
        book.setStorageId(request.storageId());
        book.setTypeId(typeId);
        book.setName(request.name().trim());
        book.setActive(request.active());
        book = books.saveAndFlush(book);
        history.record(EntityType.STORAGE, book.getStorageId(),
                id == null ? "BOOK_CREATED" : "BOOK_UPDATED", viewer.userId(), null, book.getName());
        return bookResponse(book);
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
        String parentId = blankToNull(request.parentId());
        if (catalog.getCategory() == CatalogCategory.CONTENT_GROUP && parentId != null) {
            requireCatalog(parentId, CatalogCategory.CONTENT_GROUP);
            if (id != null && catalogDescendants(Set.of(id)).contains(parentId)) {
                throw OfficeException.badRequest("Thư mục cha không được là chính thư mục này hoặc thư mục con của nó.");
            }
        }
        catalog.setParentId(catalog.getCategory() == CatalogCategory.CONTENT_GROUP ? parentId : null);
        catalog.setRestricted(catalog.getCategory() == CatalogCategory.CONTENT_GROUP && request.restricted());
        // Mặc định tắt đánh số tự động với mọi loại trừ DOCUMENT_TYPE; admin phải chủ động điền mẫu.
        boolean isDocType = catalog.getCategory() == CatalogCategory.DOCUMENT_TYPE;
        catalog.setNumberingTemplate(isDocType ? blankToNull(request.numberingTemplate()) : null);
        catalog.setManualOverrideAllowed(!isDocType || request.manualOverrideAllowed());
        boolean isDept = catalog.getCategory() == CatalogCategory.DEPARTMENT_IN_CHARGE;
        String headUserId = blankToNull(request.headUserId());
        if (isDept) {
            if (headUserId == null) {
                throw OfficeException.badRequest("Phòng ban phải có đúng một trưởng phòng.");
            }
            directory.requireOfficeUsers(List.of(headUserId));
        }
        catalog.setHeadUserId(isDept ? headUserId : null);
        catalog = catalogs.saveAndFlush(catalog);
        history.record(EntityType.CATALOG, catalog.getId(), id == null ? "CREATED" : "UPDATED", viewer.userId(), null,
                catalog.getName());
        Person head = catalog.getHeadUserId() == null ? null
                : directory.byIds(List.of(catalog.getHeadUserId())).get(catalog.getHeadUserId());
        return CatalogResponse.from(catalog, head);
    }

    @Transactional(readOnly = true)
    public List<CatalogMemberResponse> catalogMembers(User user, String catalogId) {
        admin(user);
        requireCatalog(catalogId, CatalogCategory.CONTENT_GROUP);
        List<OfficeCatalogMember> rows = catalogMembers.findByCatalogId(catalogId);
        Map<String, Person> people = directory.byIds(rows.stream().map(OfficeCatalogMember::getUserId).toList());
        return rows.stream().filter(row -> people.containsKey(row.getUserId()))
                .map(row -> new CatalogMemberResponse(people.get(row.getUserId()))).toList();
    }

    @Transactional
    public List<CatalogMemberResponse> replaceCatalogMembers(User user, String catalogId, CatalogMembersRequest request) {
        Viewer viewer = admin(user);
        requireCatalog(catalogId, CatalogCategory.CONTENT_GROUP);
        Set<String> wanted = request.members().stream().map(CatalogMemberRequest::userId).collect(Collectors.toSet());
        Map<String, OfficeCatalogMember> current = catalogMembers.findByCatalogId(catalogId).stream()
                .collect(Collectors.toMap(OfficeCatalogMember::getUserId, Function.identity()));
        directory.requireOfficeUsers(wanted.stream().filter(id -> !current.containsKey(id)).toList());
        catalogMembers.deleteAll(current.values().stream().filter(row -> !wanted.contains(row.getUserId())).toList());
        List<OfficeCatalogMember> saved = wanted.stream().map(userId -> {
            OfficeCatalogMember row = current.getOrDefault(userId, new OfficeCatalogMember());
            row.setCatalogId(catalogId);
            row.setUserId(userId);
            return row;
        }).collect(Collectors.toList());
        catalogMembers.saveAll(saved);
        catalogMembers.flush();
        history.record(EntityType.CATALOG, catalogId, "MEMBERS_REPLACED", viewer.userId(), null,
                String.join(",", wanted));
        return catalogMembers(user, catalogId);
    }

    /** Same idea as OfficeAccess.withDescendants, kept local since it only ever runs for catalogs here. */
    private Set<String> catalogDescendants(Set<String> roots) {
        List<OfficeCatalog> tree = catalogs.findAll();
        java.util.ArrayDeque<String> pending = new java.util.ArrayDeque<>(roots);
        Set<String> result = new java.util.HashSet<>();
        while (!pending.isEmpty()) {
            String current = pending.pop();
            if (result.add(current)) {
                tree.stream().filter(row -> current.equals(row.getParentId()))
                        .forEach(row -> pending.push(row.getId()));
            }
        }
        return result;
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
                viewer.manages(storage.getId()), storage.getIssuingUnitCode(), storage.getRowVersion());
    }

    private static BookResponse bookResponse(OfficeDocumentBook book) {
        return new BookResponse(book.getId(), book.getStorageId(), book.getTypeId(), book.getName(),
                book.getCounter(), book.isActive(), book.getRowVersion());
    }

    private Viewer admin(User user) {
        Viewer viewer = access.viewer(user);
        viewer.requireAdmin();
        return viewer;
    }
}
