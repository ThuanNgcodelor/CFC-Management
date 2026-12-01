package com.booking.system.office.api;

import com.booking.system.dto.ApiResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/** Covers the whole package, so a new Office controller cannot be forgotten. */
@RestControllerAdvice(basePackageClasses = OfficeExceptionHandler.class)
public class OfficeExceptionHandler {

    @ExceptionHandler(OfficeException.class)
    public ResponseEntity<ApiResponse<Void>> office(OfficeException exception) {
        return error(exception.status(), exception.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ApiResponse<Void>> stale() {
        return error(HttpStatus.CONFLICT, "Dữ liệu đã được người khác cập nhật. Vui lòng tải lại.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> duplicate() {
        return error(HttpStatus.CONFLICT, "Dữ liệu bị trùng hoặc đang được sử dụng.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> invalid(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getAllErrors().stream().findFirst()
                .map(error -> error.getDefaultMessage()).orElse("Dữ liệu yêu cầu không hợp lệ.");
        return error(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class, MultipartException.class,
            MissingServletRequestPartException.class})
    public ResponseEntity<ApiResponse<Void>> unreadable() {
        return error(HttpStatus.BAD_REQUEST, "Dữ liệu yêu cầu không hợp lệ hoặc tệp vượt dung lượng cho phép.");
    }

    private static ResponseEntity<ApiResponse<Void>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ApiResponse.error(status.value(), message));
    }
}
