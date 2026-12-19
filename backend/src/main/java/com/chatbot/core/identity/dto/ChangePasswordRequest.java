package com.chatbot.core.identity.dto;

import com.chatbot.core.identity.constants.IdentityConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;

@Builder
public record ChangePasswordRequest(
        @NotBlank(message = "Mật khẩu cũ không được để trống")
        String oldPassword,
        @NotBlank(message = "Mật khẩu mới không được để trống")
        @Size(min = IdentityConstants.MIN_PASSWORD_LENGTH, message = "Mật khẩu phải có ít nhất 8 ký tự")
        @Pattern(regexp = IdentityConstants.PASSWORD_PATTERN,
                message = "Mật khẩu phải chứa ít nhất 1 số, 1 chữ thường, 1 chữ hoa và 1 ký tự đặc biệt")
        String newPassword,
        @NotBlank(message = "Xác nhận mật khẩu không được để trống")
        String confirmPassword
) {}
