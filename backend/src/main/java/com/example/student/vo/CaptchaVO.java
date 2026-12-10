package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "验证码")
public record CaptchaVO(
        @Schema(description = "验证码标识，登录时回传") String captchaId,
        @Schema(description = "验证码图片（Base64 Data URL）") String image,
        @Schema(description = "有效期（秒）") long expireSeconds
) {
}
