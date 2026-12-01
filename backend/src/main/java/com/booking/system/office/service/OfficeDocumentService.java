package com.booking.system.office.service;

import com.booking.system.account.entity.User;
import com.booking.system.office.api.OfficeConfigDtos.Person;
import com.booking.system.office.api.OfficeDocumentDtos.*;
import com.booking.system.office.api.OfficeException;
import com.booking.system.office.entity.OfficeCatalog;
import com.booking.system.office.entity.OfficeDocument;
import com.booking.system.office.entity.OfficeParticipant;
import com.booking.system.office.entity.OfficeStorage;
import com.booking.system.office.entity.OfficeTypes.CatalogCategory;
import com.booking.system.office.entity.OfficeTypes.EntityType;
import com.booking.system.office.entity.OfficeTypes.Kind;
import com.booking.system.office.entity.OfficeTypes.ParticipantRole;
import com.booking.system.office.entity.OfficeTypes.ParticipantSource;
import com.booking.system.office.entity.OfficeTypes.Status;
import com.booking.system.office.repository.OfficeCatalogRepository;
import com.booking.system.office.repository.OfficeDocumentRepository;
import com.booking.system.office.repository.OfficeParticipantRepository;
import com.booking.system.office.repository.OfficeStorageRepository;
import com.booking.system.office.service.OfficeAccess.Viewer;
import com.booking.system.office.service.OfficeDocumentGuard.Loaded;
import com.booking.system.office.service.OfficeDocumentQueries.Filter;
import com.booking.system.office.service.OfficeDocumentQueries.Queue;
import com.booking.system.office.service.OfficeDocumentQueries.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.booking.system.office.service.OfficeConfigService.blankToNull;

@Service
@RequiredArgsConstructor
public class OfficeDocumentService {

    private final OfficeAccess access;
    private final OfficeDocumentGuard guard;
    private final OfficeDocumentQueries queries;
    private final OfficeConfigService config;
    private final OfficeDirectory directory;
    private final OfficeHistory history;
    private final OfficePersonalStore personal;
    private final OfficeDocumentRepository documents;
    private final OfficeParticipantRepository participants;
    private final OfficeStorageRepository storages;
    private final OfficeCatalogRepository catalogs;

    @Transactional(readOnly = true)
    public PageResult<DocumentRow> list(User user, Queue queue, String storageId, Kind kind, Status status,
                                        String typeId, String keyword, int page, int size) {
        Viewer viewer = access.viewer(user);
        Set<String> scope = blankToNull(storageId) == null ? null
                : OfficeAccess.withDescendants(storages.findAll(), List.of(storageId));
        Result result = queries.search(viewer, new Filter(queue, scope, kind, status, typeId, keyword), page, size);
        List<OfficeDocument> rows = result.content();
        List<String> ids = rows.stream().map(OfficeDocument::getId).toList();
        Set<String> personIds = new HashSet<>();
        rows.forEach(row -> {
            personIds.add(row.getCreatedBy());
            personIds.add(row.getApproverUserId());
        });
        Map<String, Person> people = directory.byIds(personIds);
        Map<String, Long> views = personal.viewCounts(ids);
        Set<String> favorites = personal.favorites(ids, viewer.userId());
        Map<String, String> typeNames = names(catalogs.findAllById(rows.stream().map(OfficeDocument::getTypeId).distinct().toList()),
                OfficeCatalog::getId, OfficeCatalog::getName);
        Map<String, String> storageNames = names(storages.findAllById(rows.stream().map(OfficeDocument::getStorageId).distinct().toList()),
                OfficeStorage::getId, OfficeStorage::getName);
        return new PageResult<>(rows.stream().map(row -> new DocumentRow(row.getId(), row.getKind(),
                typeNames.get(row.getTypeId()), storageNames.get(row.getStorageId()), row.getTitle(),
                row.getDocumentNumber(), row.getSenderUnit(), row.getStatus(), row.isUrgent(), row.isConfidential(),
                row.getIssueDate(), row.getExpiryDate(), people.get(row.getCreatedBy()),
                people.get(row.getApproverUserId()), row.getCreatedAt(), views.getOrDefault(row.getId(), 0L),
                favorites.contains(row.getId()))).toList(), page, size, result.total());
    }

    @Transactional
    public String create(User user, DocumentRequest request) {
        Viewer viewer = access.viewer(user);
        OfficeDocument document = new OfficeDocument();
        document.setStatus(Status.DRAFT);
        document.setCreatedBy(viewer.userId());
        document.setCreatedAt(LocalDateTime.now());
        apply(document, request, viewer);
        document = documents.saveAndFlush(document);
        guard.addParticipants(document.getId(), List.of(viewer.userId()), ParticipantRole.DRAFTER,
                ParticipantSource.SYSTEM, viewer.userId());
        guard.addParticipants(document.getId(), request.recipientIds(), ParticipantRole.RECIPIENT,
                ParticipantSource.MANUAL, viewer.userId());
        guard.addParticipants(document.getId(), request.followerIds(), ParticipantRole.FOLLOWER,
                ParticipantSource.MANUAL, viewer.userId());
        history.record(EntityType.DOCUMENT, document.getId(), "CREATED", viewer.userId(), null, null);
        return document.getId();
    }

    @Transactional
    public void update(User user, String id, DocumentRequest request) {
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        OfficeDocumentGuard.require(guard.canEdit(document, viewer));
        OfficeConfigService.requireVersion(document.getRowVersion(), request.rowVersion());
        apply(document, request, viewer);
        replaceParticipants(document.getId(), request.recipientIds(), ParticipantRole.RECIPIENT, viewer);
        replaceParticipants(document.getId(), request.followerIds(), ParticipantRole.FOLLOWER, viewer);
        history.record(EntityType.DOCUMENT, id, "UPDATED", viewer.userId(), null, null);
    }

    private void apply(OfficeDocument document, DocumentRequest request, Viewer viewer) {
        validate(document, request, viewer);
        document.setKind(request.kind());
        document.setTypeId(request.typeId());
        document.setStorageId(request.storageId());
        document.setGroupId(blankToNull(request.groupId()));
        document.setTitle(request.title().trim());
        document.setDocumentNumber(blankToNull(request.documentNumber()));
        document.setSenderUnit(blankToNull(request.senderUnit()));
        document.setSenderDepartment(blankToNull(request.senderDepartment()));
        document.setSenderDate(request.senderDate());
        document.setSenderPhone(blankToNull(request.senderPhone()));
        document.setSenderEmail(blankToNull(request.senderEmail()));
        document.setSenderAddress(blankToNull(request.senderAddress()));
        document.setSourceNumber(blankToNull(request.sourceNumber()));
        document.setNote(blankToNull(request.note()));
        document.setContent(blankToNull(request.content()));
        document.setIssueDate(request.issueDate());
        document.setEffectiveDate(request.effectiveDate());
        document.setExpiryDate(request.expiryDate());
        document.setUrgent(request.urgent());
        document.setConfidential(request.confidential());
        document.setNotifyEmail(request.notifyEmail());
        document.setApproverUserId(blankToNull(request.approverUserId()));
        document.setUpdatedAt(LocalDateTime.now());
    }

    private void validate(OfficeDocument document, DocumentRequest request, Viewer viewer) {
        OfficeDocumentGuard.require(viewer.manages(request.storageId()));
        boolean sameStorage = request.storageId().equals(document.getStorageId());
        if (!sameStorage && !config.requireStorage(request.storageId()).isActive()) {
            throw OfficeException.badRequest("Kho văn bản đã ngưng sử dụng.");
        }
        requireUsableCatalog(request.typeId(), CatalogCategory.DOCUMENT_TYPE, document.getTypeId());
        if (blankToNull(request.groupId()) != null) {
            requireUsableCatalog(request.groupId(), CatalogCategory.CONTENT_GROUP, document.getGroupId());
        }
        if (request.effectiveDate() != null && request.expiryDate() != null
                && request.expiryDate().isBefore(request.effectiveDate())) {
            throw OfficeException.badRequest("Ngày hết hiệu lực phải từ ngày hiệu lực trở đi.");
        }
        Set<String> people = new HashSet<>(request.recipientIds());
        people.addAll(request.followerIds());
        if (document.getId() != null) {
            // Người đã gắn từ trước mà nay mất quyền không được chặn việc sửa văn bản.
            participants.findByDocumentIdOrderByCreatedAtAsc(document.getId())
                    .forEach(row -> people.remove(row.getUserId()));
        }
        directory.requireOfficeUsers(people);
    }

    private void requireUsableCatalog(String id, CatalogCategory category, String currentId) {
        OfficeCatalog catalog = config.requireCatalog(id, category);
        if (!catalog.isActive() && !id.equals(currentId)) {
            throw OfficeException.badRequest("Loại văn bản hoặc nhóm nội dung đã ngưng sử dụng.");
        }
    }

    private void replaceParticipants(String documentId, Collection<String> wanted, ParticipantRole role,
                                     Viewer viewer) {
        List<OfficeParticipant> removed = participants.findByDocumentIdOrderByCreatedAtAsc(documentId).stream()
                .filter(row -> row.getRole() == role && !wanted.contains(row.getUserId())).toList();
        participants.deleteAll(removed);
        guard.addParticipants(documentId, wanted, role, ParticipantSource.MANUAL, viewer.userId());
    }

    private static <T> Map<String, String> names(List<T> rows, Function<T, String> id, Function<T, String> name) {
        return rows.stream().collect(Collectors.toMap(id, name));
    }
}
