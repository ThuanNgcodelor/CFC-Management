package com.booking.system.hr.api.dto;

import com.booking.system.hr.enums.HrHealthPortalBatchStatus;
import com.booking.system.hr.enums.HrHealthPortalEmailStatus;
import com.booking.system.hr.enums.HrHealthPortalMatchStatus;

import java.time.LocalDateTime;
import java.util.List;

public final class HrHealthPortalDtos {

    private HrHealthPortalDtos() {
    }

    public record PreviewRowResult(
            int rowNumber,
            String employeeCode,
            String fullName,
            String department,
            String username,
            String pin,
            String webUrl,
            HrHealthPortalMatchStatus matchStatus,
            String employeeId,
            String resolvedEmail,
            LocalDateTime previouslySentAt
    ) {
        @Override
        public String toString() {
            return "PreviewRowResult[rowNumber=" + rowNumber
                    + ", employeeCode=" + employeeCode
                    + ", pin=[REDACTED], matchStatus=" + matchStatus + "]";
        }
    }

    public record PreviewResponse(
            String fileName,
            int totalRows,
            int matchedCount,
            int employeeNotFoundCount,
            int noEmailCount,
            int duplicateCount,
            List<PreviewRowResult> rows
    ) {
        public PreviewResponse {
            rows = List.copyOf(rows);
        }
    }

    public record ConfirmResponse(
            BatchSummary batch,
            List<RowSummary> rows
    ) {
        public ConfirmResponse {
            rows = List.copyOf(rows);
        }
    }

    public record BatchSummary(
            String id,
            String fileName,
            String uploadedBy,
            LocalDateTime uploadedAt,
            int totalRows,
            int matchedCount,
            int sentCount,
            int failedCount,
            HrHealthPortalBatchStatus status,
            long rowVersion
    ) {
    }

    public record RowSummary(
            String id,
            int rowNumber,
            String employeeCode,
            String fullNameInFile,
            String departmentInFile,
            String username,
            String webUrl,
            HrHealthPortalMatchStatus matchStatus,
            String employeeId,
            String resolvedEmail,
            HrHealthPortalEmailStatus emailStatus,
            String emailError,
            LocalDateTime sentAt
    ) {
    }
}
