package com.cfc.system.office.api;

import com.cfc.system.office.api.OfficeConfigDtos.Person;
import com.cfc.system.office.entity.OfficeTypes.Kind;
import com.cfc.system.office.entity.OfficeTypes.ParticipantRole;
import com.cfc.system.office.entity.OfficeTypes.ParticipantSource;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.entity.OfficeTypes.TaskPriority;
import com.cfc.system.office.service.OfficeDocumentQueries.Queue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class OfficeDocumentDtos {
    private OfficeDocumentDtos() {
    }

    public record PageResult<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public PageResult(List<T> content, int page, int size, long totalElements) {
            this(content, page, size, totalElements, (int) ((totalElements + size - 1) / size));
        }
    }

    public record DocumentRequest(
            @NotNull(message = "Chưa chọn kiểu văn bản.") Kind kind,
            @NotBlank(message = "Chưa chọn loại văn bản.") String typeId,
            @NotBlank(message = "Chưa chọn kho văn bản.") String storageId,
            String groupId,
            @NotBlank(message = "Tiêu đề không được để trống.") @Size(max = 500, message = "Tiêu đề tối đa 500 ký tự.") String title,
            @Size(max = 100, message = "Mã số tối đa 100 ký tự.") String documentNumber,
            // Chỉ cần khi loại văn bản có bật mẫu sinh số tự động (mặc định tắt với mọi loại).
            String bookId,
            @Size(max = 255, message = "Đơn vị gửi tối đa 255 ký tự.") String senderUnit,
            @Size(max = 255, message = "Phòng ban gửi tối đa 255 ký tự.") String senderDepartment,
            // Tag quản lý được, tuỳ chọn; senderDepartment ở trên vẫn là text tự do song song.
            String senderGroupId,
            LocalDate senderDate,
            @Size(max = 32, message = "Điện thoại tối đa 32 ký tự.") String senderPhone,
            @Email(message = "Email nơi gửi không hợp lệ.") @Size(max = 255) String senderEmail,
            @Size(max = 500, message = "Địa chỉ tối đa 500 ký tự.") String senderAddress,
            @Size(max = 100, message = "Mã văn bản nguồn tối đa 100 ký tự.") String sourceNumber,
            @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự.") String note,
            @Size(max = 15000, message = "Nội dung tối đa 15000 ký tự.") String content,
            LocalDate issueDate, LocalDate effectiveDate, LocalDate expiryDate,
            boolean urgent, boolean confidential, boolean notifyEmail,
            String approverUserId,
            @NotNull @Size(max = 100, message = "Tối đa 100 người nhận.") List<@NotBlank String> recipientIds,
            @NotNull @Size(max = 100, message = "Tối đa 100 người theo dõi.") List<@NotBlank String> followerIds,
            Long rowVersion) {
    }

    public record VersionRequest(@NotNull(message = "Thiếu phiên bản dữ liệu.") Long rowVersion) {
    }

    /** Empty documentIds means "export by the current filter" instead of a manual selection. */
    public record ExportRequest(Queue queue, String storageId, Kind kind, Status status, String typeId,
                                String groupId, String senderGroupId, String q,
                                @Size(max = 5000, message = "Tối đa 5000 văn bản mỗi lần xuất.") List<String> documentIds,
                                com.cfc.system.office.service.OfficeExportService.Mode mode) {
        public List<String> documentIds() {
            return documentIds == null ? List.of() : documentIds;
        }

        public com.cfc.system.office.service.OfficeExportService.Mode mode() {
            return mode == null ? com.cfc.system.office.service.OfficeExportService.Mode.EXCEL : mode;
        }
    }

    /** Mentions are explicit user ids; the text is never parsed for names. */
    public record DecisionRequest(
            @NotNull(message = "Thiếu phiên bản dữ liệu.") Long rowVersion,
            @Size(max = 1500, message = "Ý kiến tối đa 1500 ký tự.") String comment,
            @Size(max = 50, message = "Tối đa 50 người được nhắc.") List<@NotBlank String> mentionUserIds) {
        public List<String> mentions() {
            return mentionUserIds == null ? List.of() : mentionUserIds;
        }
    }

    public record ParticipantsRequest(
            @NotNull(message = "Chưa chọn vai trò.") ParticipantRole role,
            @NotNull @Size(min = 1, max = 100, message = "Chọn từ 1 đến 100 người.") List<@NotBlank String> userIds) {
    }

    public record CommentRequest(
            @NotBlank(message = "Nội dung thảo luận không được để trống.") @Size(max = 4000, message = "Nội dung tối đa 4000 ký tự.") String body,
            @Size(max = 50, message = "Tối đa 50 người được nhắc.") List<@NotBlank String> mentionUserIds) {
        public List<String> mentions() {
            return mentionUserIds == null ? List.of() : mentionUserIds;
        }
    }

    public record TaskRequest(
            @NotBlank(message = "Tên công việc không được để trống.") @Size(max = 500, message = "Tên công việc tối đa 500 ký tự.") String title,
            @NotBlank(message = "Chưa chọn người thực hiện.") String assigneeUserId, LocalDate dueDate,
            TaskPriority priority, String departmentId, LocalDate startDate,
            @Min(0) @Max(100) Integer progressPercent, @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự.") String note) {
        public TaskPriority priority() {
            return priority == null ? TaskPriority.MEDIUM : priority;
        }

        public int effectiveProgressPercent() {
            return progressPercent == null ? 0 : progressPercent;
        }
    }

    public record TaskUpdateRequest(
            @NotNull(message = "Thiếu phiên bản dữ liệu.") Long rowVersion,
            @NotNull(message = "Chưa chọn mức ưu tiên.") TaskPriority priority,
            LocalDate startDate, LocalDate dueDate,
            @NotNull(message = "Chưa nhập tiến độ.") @Min(0) @Max(100) Integer progressPercent,
            @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự.") String note) {
    }

    public record TaskStateRequest(boolean done) {
    }

    /** "Tình trạng" is never stored — always derived from progress so the two can't drift apart. */
    public static String deriveTaskStatus(int progressPercent) {
        return progressPercent <= 0 ? "NOT_STARTED" : progressPercent >= 100 ? "DONE" : "IN_PROGRESS";
    }

    public record FavoriteRequest(boolean favorite) {
    }

    public record DocumentRow(String id, Kind kind, String typeName, String storageName, String title,
                              String documentNumber, String senderUnit, Status status, boolean urgent,
                              boolean confidential, LocalDate issueDate, LocalDate expiryDate, Person createdBy,
                              Person approver, LocalDateTime createdAt, long viewCount, boolean favorite) {
    }

    public record ParticipantResponse(Person person, ParticipantRole role, ParticipantSource source) {
    }

    public record AttachmentResponse(String id, String fileName, String contentType, long sizeBytes) {
    }

    public record CommentResponse(String id, Person author, String body, LocalDateTime createdAt) {
    }

    public record TaskResponse(String id, String title, Person assignee, LocalDate dueDate, boolean done,
                               boolean canToggle, TaskPriority priority, String departmentId, String departmentName,
                               Person departmentHead, LocalDate startDate, int progressPercent, String status,
                               String note, long rowVersion) {
    }

    public record EventResponse(String action, Person actor, Person onBehalfOf, String detail,
                                LocalDateTime createdAt) {
    }

    public record ViewerResponse(Person person, LocalDateTime firstViewedAt, LocalDateTime lastViewedAt) {
    }

    /** What the current user may do now; every endpoint checks again on its own. */
    public record Actions(boolean edit, boolean submit, boolean withdraw, boolean decide, boolean tag,
                          boolean revoke, boolean archive, boolean unarchive, boolean trash, boolean restore) {
    }

    public record DocumentDetail(String id, Kind kind, String typeId, String typeName, String storageId,
                                 String storageName, String groupId, String groupName, String senderGroupId,
                                 String senderGroupName, String title,
                                 String documentNumber, String bookId, String bookName,
                                 String senderUnit, String senderDepartment,
                                 LocalDate senderDate, String senderPhone, String senderEmail, String senderAddress,
                                 String sourceNumber, String note, String content, LocalDate issueDate,
                                 LocalDate effectiveDate, LocalDate expiryDate, boolean urgent, boolean confidential,
                                 boolean notifyEmail, Status status, boolean archived, LocalDateTime deletedAt,
                                 Person approver, Person createdBy,
                                 LocalDateTime createdAt, boolean favorite, long rowVersion,
                                 List<ParticipantResponse> participants, List<AttachmentResponse> attachments,
                                 List<TaskResponse> tasks, List<EventResponse> events, List<ViewerResponse> viewers,
                                 Actions actions) {
    }
}
