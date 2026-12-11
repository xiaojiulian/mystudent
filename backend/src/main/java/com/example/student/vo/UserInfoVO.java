package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录用户信息")
public record UserInfoVO(
        Long id,
        String username,
        String realName,
        String role,
        @Schema(description = "绑定档案 id（教师为 teacherId，学生为 studentId，管理员为空）") Long refId
) {
}
