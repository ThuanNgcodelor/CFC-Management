package com.cfc.system.hr.api;

import com.cfc.system.dto.ApiResponse;
import com.cfc.system.account.entity.User;
import com.cfc.system.hr.api.dto.HrEmploymentContractDtos;
import com.cfc.system.hr.dto.HrApiDtos;
import com.cfc.system.hr.service.HrEmploymentContractDocumentService;
import com.cfc.system.hr.service.HrEmploymentContractService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/hr")
@RequiredArgsConstructor
public class HrEmploymentContractController {

    private static final MediaType DOCX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private final HrEmploymentContractDocumentService documentService;
    private final HrEmploymentContractService contractService;
    private final HrActorResolver actorResolver;

    @PatchMapping("/employees/{employeeId}/employment-contract")
    public ApiResponse<HrApiDtos.EmploymentContractSummary> correctContractNumber(
            @AuthenticationPrincipal User principal,
            @PathVariable String employeeId,
            @Valid @RequestBody HrApiDtos.CorrectContractNumberRequest request
    ) {
        return ApiResponse.success(
                contractService.correctContractNumber(employeeId, request, actorResolver.fromPrincipal(principal)),
                "Đã sửa số hợp đồng lao động."
        );
    }

    @PostMapping(value = "/employment-contract-documents/{documentId}/revisions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<HrEmploymentContractDtos.DocumentSummary> uploadRevision(
            @PathVariable String documentId, @AuthenticationPrincipal User principal,
            @org.springframework.web.bind.annotation.RequestPart("file") org.springframework.web.multipart.MultipartFile file,
            @org.springframework.web.bind.annotation.RequestParam String note) throws java.io.IOException {
        if (file.getSize() > 15 * 1024 * 1024) throw HrApiException.badRequest("DOCUMENT_TOO_LARGE", "File tối đa 15 MB.");
        return ApiResponse.success(documentService.uploadRevision(documentId, file.getOriginalFilename(), file.getBytes(), note,
                actorResolver.fromPrincipal(principal)), "Đã lưu bản chỉnh sửa; hồ sơ nhân sự không thay đổi");
    }

    @PostMapping("/employment-contracts/{contractId}/documents")
    public ResponseEntity<ApiResponse<HrEmploymentContractDtos.DocumentSummary>> generateDocument(
            @AuthenticationPrincipal User principal,
            @PathVariable String contractId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                documentService.generate(contractId, actorResolver.fromPrincipal(principal)),
                "Tạo file hợp đồng lao động thành công"
        ));
    }

    @GetMapping("/employment-contract-documents/{documentId}/download")
    public ResponseEntity<byte[]> downloadDocument(@PathVariable String documentId) {
        HrEmploymentContractDtos.DocumentFile file = documentService.download(documentId);
        return ResponseEntity.ok()
                .contentType(DOCX_MEDIA_TYPE)
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(file.bytes());
    }
}
