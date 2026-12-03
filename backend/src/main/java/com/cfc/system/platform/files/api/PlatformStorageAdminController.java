package com.cfc.system.platform.files.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.dto.ApiResponse;
import com.cfc.system.platform.files.PlatformStorageMigrationJob;
import com.cfc.system.platform.files.PlatformStorageMigrationService;
import com.cfc.system.platform.files.PlatformStorageRootService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ADMIN-only; enforced in {@link PlatformStorageRootService#changeRoot}, the same service-level
 * pattern Office uses (see {@code OfficeAccess.Viewer#requireAdmin}) rather than a new
 * SecurityConfig URL rule — the existing {@code /api/v1/**} fallback already requires at least
 * ADMIN or MANAGER here, and the service rejects anyone but ADMIN with a 403.
 */
@RestController
@RequestMapping("/api/v1/admin/storage")
@RequiredArgsConstructor
public class PlatformStorageAdminController {

    private final PlatformStorageRootService rootService;
    private final PlatformStorageMigrationService migrationService;

    @GetMapping
    public ApiResponse<PlatformStorageDtos.StatusResponse> status() {
        return ok(PlatformStorageDtos.StatusResponse.from(rootService.usage(), rootService.jobs()));
    }

    @PostMapping("/change-root")
    public ApiResponse<PlatformStorageDtos.JobResponse> changeRoot(@AuthenticationPrincipal User user,
                                                                   @Valid @RequestBody PlatformStorageDtos.ChangeRootRequest request) {
        PlatformStorageMigrationJob job = rootService.changeRoot(user, request.newRootPath());
        migrationService.migrateAsync(job.getId());
        return ok(PlatformStorageDtos.JobResponse.from(job));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.success(data, "Thành công");
    }
}
