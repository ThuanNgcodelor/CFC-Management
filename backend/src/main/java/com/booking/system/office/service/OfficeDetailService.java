package com.booking.system.office.service;

import com.booking.system.account.entity.User;
import com.booking.system.office.api.OfficeConfigDtos.Person;
import com.booking.system.office.api.OfficeDocumentDtos.*;
import com.booking.system.office.entity.OfficeAttachment;
import com.booking.system.office.entity.OfficeAuditEvent;
import com.booking.system.office.entity.OfficeDocument;
import com.booking.system.office.entity.OfficeParticipant;
import com.booking.system.office.entity.OfficeTask;
import com.booking.system.office.entity.OfficeTypes.EntityType;
import com.booking.system.office.entity.OfficeTypes.Status;
import com.booking.system.office.repository.OfficeAttachmentRepository;
import com.booking.system.office.repository.OfficeCatalogRepository;
import com.booking.system.office.repository.OfficeParticipantRepository;
import com.booking.system.office.repository.OfficeStorageRepository;
import com.booking.system.office.repository.OfficeTaskRepository;
import com.booking.system.office.service.OfficeAccess.Viewer;
import com.booking.system.office.service.OfficeDocumentGuard.Loaded;
import com.booking.system.platform.files.PlatformFile;
import com.booking.system.platform.files.PlatformFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OfficeDetailService {

    private final OfficeDocumentGuard guard;
    private final OfficeDocumentQueries queries;
    private final OfficeDirectory directory;
    private final OfficeHistory history;
    private final OfficePersonalStore personal;
    private final OfficeParticipantRepository participants;
    private final OfficeAttachmentRepository attachments;
    private final OfficeTaskRepository tasks;
    private final OfficeStorageRepository storages;
    private final OfficeCatalogRepository catalogs;
    private final PlatformFileRepository files;

    @Transactional
    public void recordView(User user, String id) {
        Loaded loaded = guard.view(user, id);
        personal.recordView(id, loaded.viewer().userId());
    }

    @Transactional
    public void setFavorite(User user, String id, boolean favorite) {
        Loaded loaded = guard.view(user, id);
        personal.setFavorite(id, loaded.viewer().userId(), favorite);
    }

    @Transactional(readOnly = true)
    public DocumentDetail detail(User user, String id) {
        Loaded loaded = guard.view(user, id);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        List<OfficeParticipant> people = participants.findByDocumentIdOrderByCreatedAtAsc(id);
        List<OfficeTask> taskRows = tasks.findByDocumentIdOrderByCreatedAtAsc(id);
        List<OfficeAuditEvent> events = history.recent(EntityType.DOCUMENT, id);
        List<OfficePersonalStore.View> views = personal.views(id);
        Map<String, Person> names = directory.byIds(personIds(document, people, taskRows, events, views));
        boolean manages = guard.manages(document, viewer);
        return new DocumentDetail(id, document.getKind(), document.getTypeId(), catalogName(document.getTypeId()),
                document.getStorageId(), storages.findById(document.getStorageId()).map(s -> s.getName()).orElse(null),
                document.getGroupId(), catalogName(document.getGroupId()), document.getTitle(),
                document.getDocumentNumber(), document.getSenderUnit(), document.getSenderDepartment(),
                document.getSenderDate(), document.getSenderPhone(), document.getSenderEmail(),
                document.getSenderAddress(), document.getSourceNumber(), document.getNote(), document.getContent(),
                document.getIssueDate(), document.getEffectiveDate(), document.getExpiryDate(), document.isUrgent(),
                document.isConfidential(), document.isNotifyEmail(), document.getStatus(),
                names.get(document.getApproverUserId()), names.get(document.getCreatedBy()), document.getCreatedAt(),
                !personal.favorites(List.of(id), viewer.userId()).isEmpty(), document.getRowVersion(),
                people.stream().map(row -> new ParticipantResponse(names.get(row.getUserId()), row.getRole(),
                        row.getSource())).toList(),
                attachmentResponses(id),
                taskRows.stream().map(row -> new TaskResponse(row.getId(), row.getTitle(),
                        names.get(row.getAssigneeUserId()), row.getDueDate(), row.isDone(),
                        OfficeInteractionService.canToggle(row, viewer, manages))).toList(),
                events.stream().map(row -> new EventResponse(row.getAction(), names.get(row.getActorUserId()),
                        names.get(row.getOnBehalfOf()), row.getDetail(), row.getCreatedAt())).toList(),
                views.stream().map(row -> new ViewerResponse(names.get(row.userId()), row.firstViewedAt(),
                        row.lastViewedAt())).toList(),
                actions(document, viewer, manages));
    }

    private Actions actions(OfficeDocument document, Viewer viewer, boolean manages) {
        Status status = document.getStatus();
        boolean edit = guard.canEdit(document, viewer);
        return new Actions(edit, edit, status == Status.PENDING_APPROVAL && manages,
                queries.mayDecide(viewer, document.getId()), guard.canTag(document, viewer),
                status == Status.ISSUED && manages);
    }

    private List<AttachmentResponse> attachmentResponses(String documentId) {
        List<OfficeAttachment> rows = attachments.findByDocumentIdOrderByCreatedAtAsc(documentId);
        Map<String, PlatformFile> metadata = files.findAllById(rows.stream().map(OfficeAttachment::getFileId).toList())
                .stream().collect(Collectors.toMap(PlatformFile::getId, Function.identity()));
        return rows.stream().map(row -> {
            PlatformFile file = metadata.get(row.getFileId());
            return new AttachmentResponse(row.getId(), file.getFileName(), file.getContentType(), file.getSizeBytes());
        }).toList();
    }

    private String catalogName(String id) {
        return id == null ? null : catalogs.findById(id).map(value -> value.getName()).orElse(null);
    }

    private static Set<String> personIds(OfficeDocument document, List<OfficeParticipant> people,
                                         List<OfficeTask> tasks, List<OfficeAuditEvent> events,
                                         List<OfficePersonalStore.View> views) {
        Set<String> ids = new HashSet<>();
        ids.add(document.getApproverUserId());
        ids.add(document.getCreatedBy());
        people.forEach(row -> ids.add(row.getUserId()));
        tasks.forEach(row -> ids.add(row.getAssigneeUserId()));
        views.forEach(row -> ids.add(row.userId()));
        events.forEach(row -> {
            ids.add(row.getActorUserId());
            ids.add(row.getOnBehalfOf());
        });
        return ids;
    }
}
