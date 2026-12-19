package com.chatbot.core.identity.dto;

import lombok.Builder;
import com.chatbot.core.identity.constants.IdentityConstants;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Builder
public record LoginRequest(
        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không hợp lệ")
        @Pattern(regexp = IdentityConstants.EMAIL_PATTERN, message = "Email không đúng định dạng")
        String email,
        @NotBlank(message = "Mật khẩu không được để trống")
        String password,
        String totpCode
) {}
