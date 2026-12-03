package com.cfc.system.platform.files.api;

import com.cfc.system.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Covers the whole package, so a new controller here cannot be forgotten. */
@RestControllerAdvice(basePackageClasses = PlatformStorageExceptionHandler.class)
public class PlatformStorageExceptionHandler {

    @ExceptionHandler(PlatformStorageException.class)
    public ResponseEntity<ApiResponse<Void>> storage(PlatformStorageException exception) {
        return ResponseEntity.status(exception.status())
                .body(ApiResponse.error(exception.status().value(), exception.getMessage()));
    }

    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> stale() {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiResponse.error(HttpStatus.CONFLICT.value(), "Dữ liệu đã được người khác cập nhật. Vui lòng tải lại."));
    }
}
