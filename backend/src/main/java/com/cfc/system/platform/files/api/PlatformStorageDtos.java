package com.cfc.system.platform.files.api;

import com.cfc.system.platform.files.PlatformStorageMigrationJob;
import com.cfc.system.platform.files.PlatformStorageRootService.StorageUsage;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;

public final class PlatformStorageDtos {
    private PlatformStorageDtos() {
    }

    public record ChangeRootRequest(@NotBlank(message = "Đường dẫn ổ lưu trữ mới không được để trống.") String newRootPath) {
    }

    public record JobResponse(String id, String fromRoot, String toRoot, PlatformStorageMigrationJob.Status status,
                              int totalFiles, int copiedFiles, int failedFiles, String errorMessage,
                              LocalDateTime startedAt, LocalDateTime finishedAt) {
        public static JobResponse from(PlatformStorageMigrationJob value) {
            return new JobResponse(value.getId(), value.getFromRoot(), value.getToRoot(), value.getStatus(),
                    value.getTotalFiles(), value.getCopiedFiles(), value.getFailedFiles(), value.getErrorMessage(),
                    value.getStartedAt(), value.getFinishedAt());
        }
    }

    public record StatusResponse(String rootPath, long usedBytes, long fileCount, long diskTotalBytes,
                                 long diskUsableBytes, List<JobResponse> jobs) {
        public static StatusResponse from(StorageUsage usage, List<PlatformStorageMigrationJob> jobs) {
            return new StatusResponse(usage.rootPath(), usage.usedBytes(), usage.fileCount(), usage.diskTotalBytes(),
                    usage.diskUsableBytes(), jobs.stream().map(JobResponse::from).toList());
        }
    }
}
