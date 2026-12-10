package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录用户信息")
public record UserInfoVO(
        Long id,
        String username,
        String realName,
        String role
) {
}
