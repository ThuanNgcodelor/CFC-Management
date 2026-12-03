package com.cfc.system.office.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.dto.ApiResponse;
import com.cfc.system.office.service.OfficeImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/v1/office/import")
@RequiredArgsConstructor
public class OfficeImportController {

    private final OfficeImportService importService;

    @PostMapping(value = "/preview", consumes = "multipart/form-data")
    public ApiResponse<OfficeImportDtos.PreviewResponse> preview(@AuthenticationPrincipal User user,
                                                                  @RequestPart("workbook") MultipartFile workbook,
                                                                  @RequestPart("files") List<MultipartFile> files) throws IOException {
        OfficeImportService.PreviewResult result = importService.preview(user, workbook, files);
        return ok(new OfficeImportDtos.PreviewResponse(result.rows(), result.validCount(), result.errorCount()));
    }

    @PostMapping(value = "/confirm", consumes = "multipart/form-data")
    public ApiResponse<OfficeImportDtos.ConfirmResponse> confirm(@AuthenticationPrincipal User user,
                                                                  @RequestPart("workbook") MultipartFile workbook,
                                                                  @RequestPart("files") List<MultipartFile> files) throws IOException {
        return ok(OfficeImportDtos.ConfirmResponse.from(importService.confirm(user, workbook, files)));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.success(data, "Thành công");
    }
}
