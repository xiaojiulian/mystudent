package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "选课记录视图")
public record EnrollmentVO(
        Long id,
        Long studentId,
        String studentNo,
        String studentName,
        String clazzName,
        Long courseId,
        String courseNo,
        String courseName,
        LocalDateTime enrollTime,
        Integer status,
        String statusLabel
) {
}
