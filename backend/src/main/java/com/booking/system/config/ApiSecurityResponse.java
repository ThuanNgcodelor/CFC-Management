package com.booking.system.config;

import com.booking.system.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Writes 401/403 for API requests directly as {@link ApiResponse} JSON. Using sendError() lets the
 * servlet container re-dispatch to /error as an anonymous request, which turns a 403 for a
 * signed-in user without the app permission into a misleading 401 ("session expired").
 */
public final class ApiSecurityResponse {

    private static final ObjectMapper JSON = new ObjectMapper();

    private ApiSecurityResponse() {
    }

    public static boolean writeIfApi(HttpServletRequest request, HttpServletResponse response, int status)
            throws IOException {
        if (!request.getRequestURI().startsWith("/api/")) {
            return false;
        }
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        String message = status == HttpServletResponse.SC_FORBIDDEN
                ? "Bạn không có quyền thực hiện thao tác này. Liên hệ quản trị viên để được cấp quyền."
                : "Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại.";
        JSON.writeValue(response.getWriter(), ApiResponse.error(status, message));
        return true;
    }
}
