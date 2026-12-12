package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 小程序登录请求（免图形验证码）。
 * <p>
 * 与 {@link LoginDTO} 的唯一结构差异是<b>不含</b> captchaId / captchaCode：
 * 小程序通道不做图形验证码校验，改由登录风控（连续失败锁定）兜底。
 */
@Schema(description = "小程序登录请求（免验证码）")
public record MiniLoginDTO(
        @Schema(description = "用户名", example = "student01")
        @NotBlank(message = "用户名不能为空")
        @Size(max = 50, message = "用户名长度不能超过50")
        String username,

        @Schema(description = "密码", example = "123456")
        @NotBlank(message = "密码不能为空")
        String password
) {
}
