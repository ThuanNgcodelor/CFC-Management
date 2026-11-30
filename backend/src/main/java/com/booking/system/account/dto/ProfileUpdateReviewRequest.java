package com.booking.system.account.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ProfileUpdateReviewRequest {
    @NotBlank(message = "ID người duyệt không được để trống")
    private String approverId;

    private String reason;
}
