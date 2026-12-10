package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "班级视图")
public record ClazzVO(
        Long id,
        String classNo,
        String className,
        String major,
        Integer grade,
        Long headTeacherId,
        String headTeacherName,
        Long studentCount,
        LocalDateTime createdAt
) {
}
