package com.cfc.system.office.api;

import com.cfc.system.account.entity.User;
import com.cfc.system.dto.ApiResponse;
import com.cfc.system.office.service.OfficeCaptureService;
import com.cfc.system.office.service.OfficeCaptureService.ImageFile;
import com.cfc.system.office.service.OfficeCaptureService.Snapshot;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Phone-capture sessions ("quét trực tiếp"): software-only, bound to one already-created document. */
@RestController
@RequestMapping("/api/v1/office/captures")
@RequiredArgsConstructor
public class OfficeCaptureController {

    private final OfficeCaptureService captures;

    public record OpenRequest(String documentId) {
    }

    public record ConfirmRequest(List<String> imageIds) {
    }

    @ModelAttribute
    public void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store, private");
    }

    @PostMapping
    public ApiResponse<Snapshot> open(@AuthenticationPrincipal User user, @RequestBody OpenRequest request) {
        return ok(captures.open(user, request.documentId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<Snapshot> get(@AuthenticationPrincipal User user, @PathVariable String id) {
        return ok(captures.get(user, id));
    }

    @PostMapping(value = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Snapshot> upload(@AuthenticationPrincipal User user, @PathVariable String id,
                                        @RequestParam String clientId, @RequestParam MultipartFile file) throws IOException {
        return ok(captures.upload(user, id, clientId, file));
    }

    @GetMapping("/{id}/images/{imageId}")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal User user, @PathVariable String id,
                                        @PathVariable String imageId) {
        ImageFile image = captures.image(user, id, imageId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.contentType())).body(image.bytes());
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public ApiResponse<Snapshot> remove(@AuthenticationPrincipal User user, @PathVariable String id,
                                        @PathVariable String imageId) {
        return ok(captures.remove(user, id, imageId));
    }

    @PostMapping("/{id}/confirm")
    public ApiResponse<Snapshot> confirm(@AuthenticationPrincipal User user, @PathVariable String id,
                                         @RequestBody ConfirmRequest request) throws IOException {
        return ok(captures.confirm(user, id, request.imageIds()));
    }

    @PostMapping("/{id}/close")
    public ApiResponse<Snapshot> close(@AuthenticationPrincipal User user, @PathVariable String id) {
        return ok(captures.close(user, id));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.success(data, "Thành công");
    }
}
