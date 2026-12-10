package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "教师视图")
public record TeacherVO(
        Long id,
        String teacherNo,
        String name,
        Integer gender,
        String title,
        String department,
        String phone,
        String email,
        LocalDateTime createdAt
) {
}
