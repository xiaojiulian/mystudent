package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录结果")
public record LoginVO(
        String token,
        String tokenType,
        long expiresIn,
        UserInfoVO user
) {
    public static LoginVO of(String token, long expiresIn, UserInfoVO user) {
        return new LoginVO(token, "Bearer", expiresIn, user);
    }
}
