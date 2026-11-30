package com.booking.system.office.api;

import com.booking.system.office.entity.OfficeApprovalPolicy;
import com.booking.system.office.entity.OfficeCatalog;
import com.booking.system.office.entity.OfficeDelegation;
import com.booking.system.office.entity.OfficeTypes.AccessLevel;
import com.booking.system.office.entity.OfficeTypes.CatalogCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class OfficeConfigDtos {
    private OfficeConfigDtos() {
    }

    public record Person(String id, String fullName, String email, String jobPosition) {
    }

    public record StorageRequest(
            @NotBlank(message = "Tên kho không được để trống.") @Size(max = 160, message = "Tên kho tối đa 160 ký tự.") String name,
            String parentId, boolean active, Long rowVersion) {
    }

    /** manageable: the current user may draft documents in this storage. */
    public record StorageResponse(String id, String parentId, String name, boolean active, boolean manageable,
                                  long rowVersion) {
    }

    public record MemberRequest(@NotBlank(message = "Chưa chọn người dùng.") String userId,
                                @NotNull(message = "Chưa chọn quyền.") AccessLevel accessLevel) {
    }

    public record MembersRequest(@NotNull @Size(max = 500, message = "Tối đa 500 thành viên.") List<@Valid MemberRequest> members) {
    }

    public record MemberResponse(Person person, AccessLevel accessLevel) {
    }

    public record CatalogRequest(
            @NotNull(message = "Chưa chọn nhóm danh mục.") CatalogCategory category,
            @NotBlank(message = "Tên không được để trống.") @Size(max = 160, message = "Tên tối đa 160 ký tự.") String name,
            boolean active, Long rowVersion) {
    }

    public record CatalogResponse(String id, CatalogCategory category, String name, boolean active, long rowVersion) {
        public static CatalogResponse from(OfficeCatalog value) {
            return new CatalogResponse(value.getId(), value.getCategory(), value.getName(), value.isActive(),
                    value.getRowVersion());
        }
    }

    /** Null approver removes the default, leaving the clerk to choose. */
    public record PolicyRequest(String storageId, String typeId, String approverUserId) {
    }

    public record PolicyResponse(String id, String storageId, String typeId, Person approver) {
        public static PolicyResponse from(OfficeApprovalPolicy value, Person approver) {
            return new PolicyResponse(value.getId(), value.getStorageId(), value.getTypeId(), approver);
        }
    }

    public record DefaultApproverResponse(Person approver) {
    }

    public record DelegationRequest(
            String delegatorUserId,
            @NotBlank(message = "Chưa chọn người được ủy quyền.") String delegateUserId,
            @NotNull(message = "Chưa chọn ngày bắt đầu.") LocalDate startDate,
            @NotNull(message = "Chưa chọn ngày kết thúc.") LocalDate endDate,
            @Size(max = 500, message = "Lý do tối đa 500 ký tự.") String reason) {
    }

    public record DelegationResponse(String id, Person delegator, Person delegate, LocalDate startDate,
                                     LocalDate endDate, String reason, LocalDateTime revokedAt, boolean canRevoke) {
        public static DelegationResponse from(OfficeDelegation value, Person delegator, Person delegate,
                                              boolean canRevoke) {
            return new DelegationResponse(value.getId(), delegator, delegate, value.getStartDate(), value.getEndDate(),
                    value.getReason(), value.getRevokedAt(), canRevoke);
        }
    }

    public record ConfigResponse(List<StorageResponse> storages, List<CatalogResponse> catalogs,
                                 boolean canDraft, boolean canConfigure) {
    }
}
