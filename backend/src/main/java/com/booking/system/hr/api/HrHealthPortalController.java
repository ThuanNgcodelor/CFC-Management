package com.booking.system.hr.api;

import com.booking.system.account.entity.User;
import com.booking.system.dto.ApiResponse;
import com.booking.system.hr.api.dto.HrHealthPortalDtos;
import com.booking.system.hr.api.dto.HrPageResponse;
import com.booking.system.hr.importer.HrImportActor;
import com.booking.system.hr.service.HrHealthPortalImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/hr/health-portal")
@RequiredArgsConstructor
public class HrHealthPortalController {

    private final HrHealthPortalImportService importService;
    private final HrActorResolver actorResolver;

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Object>> importAccounts(
            @AuthenticationPrincipal User principal,
            @RequestPart("file") MultipartFile file,
            @RequestParam boolean dryRun,
            @RequestParam(required = false) List<Integer> rowNumbers
    ) throws IOException {
        HrImportActor actor = actorResolver.fromPrincipal(principal);
        Set<Integer> selectedRowNumbers = rowNumbers == null ? null : Set.copyOf(rowNumbers);
        Object result = dryRun
                ? importService.preview(file, actor)
                : importService.confirm(file, selectedRowNumbers, actor);
        String message = dryRun
                ? "Đã đọc file tài khoản Sổ sức khỏe, vui lòng kiểm tra bản xem trước"
                : "Đã hoàn tất gửi email tài khoản Sổ sức khỏe";
        return ResponseEntity.ok(ApiResponse.success(result, message));
    }

    @GetMapping("/batches")
    public ResponseEntity<ApiResponse<HrPageResponse<HrHealthPortalDtos.BatchSummary>>> batches(
            @AuthenticationPrincipal User principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        actorResolver.fromPrincipal(principal);
        return ResponseEntity.ok(ApiResponse.success(
                importService.batches(page, size),
                "Lấy lịch sử gửi tài khoản Sổ sức khỏe thành công"));
    }

    @GetMapping("/batches/{id}/rows")
    public ResponseEntity<ApiResponse<HrPageResponse<HrHealthPortalDtos.RowSummary>>> rows(
            @AuthenticationPrincipal User principal,
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        actorResolver.fromPrincipal(principal);
        return ResponseEntity.ok(ApiResponse.success(
                importService.rows(id, page, size),
                "Lấy chi tiết lần gửi tài khoản Sổ sức khỏe thành công"));
    }
}
