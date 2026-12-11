package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "账号视图（不含密码）")
public record AccountVO(
        Long id,
        String username,
        String realName,
        String role,
        String roleLabel,
        Integer status,
        Long teacherId,
        String teacherName,
        Long studentId,
        String studentName,
        LocalDateTime createdAt
) {
}
