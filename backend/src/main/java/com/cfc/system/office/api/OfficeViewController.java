package com.cfc.system.office.api;

import com.cfc.system.dto.ApiResponse;
import com.cfc.system.office.api.OfficeViewDtos.OfficePublicDocumentView;
import com.cfc.system.office.service.OfficeAttachmentService;
import com.cfc.system.office.service.OfficeViewLinkService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Public, read-only — reachable without authentication (see SecurityConfig permitAll for /api/v1/office-view/**). */
@RestController
@RequestMapping("/api/v1/office-view")
@RequiredArgsConstructor
public class OfficeViewController {

    private final OfficeViewLinkService viewLinks;

    @GetMapping("/{token}")
    public ApiResponse<OfficePublicDocumentView> view(@PathVariable String token) {
        return ApiResponse.success(viewLinks.view(token), "Thành công");
    }

    @GetMapping("/{token}/attachments/{attachmentId}")
    public ResponseEntity<Resource> attachment(@PathVariable String token, @PathVariable String attachmentId)
            throws IOException {
        OfficeAttachmentService.Download file = viewLinks.downloadAttachment(token, attachmentId);
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(file.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.sizeBytes())
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(file.path()));
    }
}
