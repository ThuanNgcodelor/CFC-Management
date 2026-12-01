package com.booking.system.account.dto;

import com.booking.system.account.enums.AppPermission;
import com.booking.system.account.enums.RoleEnum;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AdminCreateUserRequest(
        @Email(message = "Email không hợp lệ")
        @NotBlank(message = "Email không được để trống")
        String email,

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 6, max = 100, message = "Mật khẩu phải từ 6 đến 100 ký tự")
        String password,

        RoleEnum role,

        String departmentId,

        String fullName,

        String jobPosition,

        // Quyền ứng dụng (Booking...). Null hoặc rỗng: không cấp quyền nào ngoài vai trò HR.
        List<AppPermission> permissions
) {
}
