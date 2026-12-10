package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "登录请求")
public record LoginDTO(
        @Schema(description = "用户名", example = "admin")
        @NotBlank(message = "用户名不能为空")
        String username,

        @Schema(description = "密码", example = "123456")
        @NotBlank(message = "密码不能为空")
        String password,

        @Schema(description = "验证码标识")
        @NotBlank(message = "验证码标识不能为空")
        String captchaId,

        @Schema(description = "验证码")
        @NotBlank(message = "验证码不能为空")
        String captchaCode
) {
}
