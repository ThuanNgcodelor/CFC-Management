package com.cfc.system.office.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.dto.ApiResponse;
import com.cfc.system.office.api.OfficeDocumentDtos.*;
import com.cfc.system.office.entity.OfficeTypes.Kind;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.service.OfficeAttachmentService;
import com.cfc.system.office.service.OfficeDetailService;
import com.cfc.system.office.service.OfficeDocumentQueries.Queue;
import com.cfc.system.office.service.OfficeDocumentService;
import com.cfc.system.office.service.OfficeExportService;
import com.cfc.system.office.service.OfficeInteractionService;
import com.cfc.system.office.service.OfficeLifecycleService;
import com.cfc.system.office.service.OfficeWorkflowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/v1/office/documents")
@RequiredArgsConstructor
public class OfficeDocumentController {

    private final OfficeDocumentService documents;
    private final OfficeDetailService details;
    private final OfficeWorkflowService workflow;
    private final OfficeInteractionService interactions;
    private final OfficeAttachmentService attachments;
    private final OfficeExportService export;
    private final OfficeLifecycleService lifecycle;

    @GetMapping
    public ApiResponse<PageResult<DocumentRow>> list(
            @AuthenticationPrincipal User user, @RequestParam(defaultValue = "ALL") Queue queue,
            @RequestParam(required = false) String storageId, @RequestParam(required = false) Kind kind,
            @RequestParam(required = false) Status status, @RequestParam(required = false) String typeId,
            @RequestParam(required = false) String groupId, @RequestParam(required = false) String senderGroupId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate from,
            @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(documents.list(user, queue, storageId, kind, status, typeId, groupId, senderGroupId, q, from, to,
                OfficePaging.page(page), OfficePaging.size(size)));
    }

    @PostMapping
    public ApiResponse<String> create(@AuthenticationPrincipal User user, @Valid @RequestBody DocumentRequest request) {
        return ok(documents.create(user, request));
    }

    @PostMapping("/export")
    public ResponseEntity<Resource> export(@AuthenticationPrincipal User user, @Valid @RequestBody ExportRequest request) {
        OfficeExportService.ExportFile file = export.export(user, request.mode(), request.queue(), request.storageId(),
                request.kind(), request.status(), request.typeId(), request.groupId(), request.senderGroupId(),
                request.q(), request.documentIds());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        String contentType = request.mode() == OfficeExportService.Mode.ZIP ? "application/zip"
                : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new org.springframework.core.io.ByteArrayResource(file.content()));
    }

    @GetMapping("/{id}")
    public ApiResponse<DocumentDetail> detail(@AuthenticationPrincipal User user, @PathVariable String id) {
        return ok(details.detail(user, id));
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@AuthenticationPrincipal User user, @PathVariable String id,
                                    @Valid @RequestBody DocumentRequest request) {
        documents.update(user, id, request);
        return ok(null);
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<Void> submit(@AuthenticationPrincipal User user, @PathVariable String id,
                                    @Valid @RequestBody VersionRequest request) {
        workflow.submit(user, id, request.rowVersion());
        return ok(null);
    }

    @PostMapping("/{id}/withdraw")
    public ApiResponse<Void> withdraw(@AuthenticationPrincipal User user, @PathVariable String id,
                                      @Valid @RequestBody VersionRequest request) {
        workflow.withdraw(user, id, request.rowVersion());
        return ok(null);
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<Void> approve(@AuthenticationPrincipal User user, @PathVariable String id,
                                     @Valid @RequestBody DecisionRequest request) {
        workflow.approve(user, id, request);
        return ok(null);
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<Void> reject(@AuthenticationPrincipal User user, @PathVariable String id,
                                    @Valid @RequestBody DecisionRequest request) {
        workflow.reject(user, id, request);
        return ok(null);
    }

    @PostMapping("/{id}/revoke")
    public ApiResponse<Void> revoke(@AuthenticationPrincipal User user, @PathVariable String id,
                                    @Valid @RequestBody DecisionRequest request) {
        workflow.revoke(user, id, request);
        return ok(null);
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<Void> archive(@AuthenticationPrincipal User user, @PathVariable String id,
                                     @Valid @RequestBody VersionRequest request) {
        lifecycle.archive(user, id, request.rowVersion());
        return ok(null);
    }

    @PostMapping("/{id}/unarchive")
    public ApiResponse<Void> unarchive(@AuthenticationPrincipal User user, @PathVariable String id,
                                       @Valid @RequestBody VersionRequest request) {
        lifecycle.unarchive(user, id, request.rowVersion());
        return ok(null);
    }

    @PostMapping("/{id}/trash")
    public ApiResponse<Void> trash(@AuthenticationPrincipal User user, @PathVariable String id,
                                   @Valid @RequestBody VersionRequest request) {
        lifecycle.trash(user, id, request.rowVersion());
        return ok(null);
    }

    @PostMapping("/{id}/restore")
    public ApiResponse<Void> restore(@AuthenticationPrincipal User user, @PathVariable String id,
                                     @Valid @RequestBody VersionRequest request) {
        lifecycle.restore(user, id, request.rowVersion());
        return ok(null);
    }

    @PostMapping("/{id}/participants")
    public ApiResponse<Void> addPeople(@AuthenticationPrincipal User user, @PathVariable String id,
                                       @Valid @RequestBody ParticipantsRequest request) {
        workflow.addPeople(user, id, request);
        return ok(null);
    }

    @PostMapping("/{id}/views")
    public ApiResponse<Void> view(@AuthenticationPrincipal User user, @PathVariable String id) {
        details.recordView(user, id);
        return ok(null);
    }

    @PutMapping("/{id}/favorite")
    public ApiResponse<Void> favorite(@AuthenticationPrincipal User user, @PathVariable String id,
                                      @Valid @RequestBody FavoriteRequest request) {
        details.setFavorite(user, id, request.favorite());
        return ok(null);
    }

    @GetMapping("/{id}/comments")
    public ApiResponse<PageResult<CommentResponse>> comments(@AuthenticationPrincipal User user, @PathVariable String id,
                                                             @RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size) {
        return ok(interactions.comments(user, id, OfficePaging.page(page), OfficePaging.size(size)));
    }

    @PostMapping("/{id}/comments")
    public ApiResponse<Void> comment(@AuthenticationPrincipal User user, @PathVariable String id,
                                     @Valid @RequestBody CommentRequest request) {
        interactions.comment(user, id, request);
        return ok(null);
    }

    @PostMapping("/{id}/tasks")
    public ApiResponse<Void> createTask(@AuthenticationPrincipal User user, @PathVariable String id,
                                        @Valid @RequestBody TaskRequest request) {
        interactions.createTask(user, id, request);
        return ok(null);
    }

    @PutMapping("/{id}/tasks/{taskId}/state")
    public ApiResponse<Void> taskState(@AuthenticationPrincipal User user, @PathVariable String id,
                                       @PathVariable String taskId, @Valid @RequestBody TaskStateRequest request) {
        interactions.setTaskDone(user, id, taskId, request.done());
        return ok(null);
    }

    @PutMapping("/{id}/tasks/{taskId}")
    public ApiResponse<Void> updateTask(@AuthenticationPrincipal User user, @PathVariable String id,
                                        @PathVariable String taskId, @Valid @RequestBody TaskUpdateRequest request) {
        interactions.updateTask(user, id, taskId, request);
        return ok(null);
    }

    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> upload(@AuthenticationPrincipal User user, @PathVariable String id,
                                    @RequestPart("files") List<MultipartFile> files) throws IOException {
        attachments.upload(user, id, files);
        return ok(null);
    }

    @DeleteMapping("/{id}/attachments/{attachmentId}")
    public ApiResponse<Void> removeAttachment(@AuthenticationPrincipal User user, @PathVariable String id,
                                              @PathVariable String attachmentId) {
        attachments.remove(user, id, attachmentId);
        return ok(null);
    }

    @GetMapping("/{id}/attachments/{attachmentId}/content")
    public ResponseEntity<Resource> content(@AuthenticationPrincipal User user, @PathVariable String id,
                                            @PathVariable String attachmentId,
                                            @RequestParam(defaultValue = "false") boolean download) throws IOException {
        OfficeAttachmentService.Download file = attachments.open(user, id, attachmentId, download);
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.sizeBytes())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(file.path()));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.success(data, "Thành công");
    }
}
