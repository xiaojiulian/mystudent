package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "学生视图")
public record StudentVO(
        Long id,
        String studentNo,
        String name,
        Integer gender,
        LocalDate birthday,
        Long clazzId,
        String clazzName,
        String phone,
        String email,
        LocalDate enrollmentDate,
        Integer status,
        String address,
        LocalDateTime createdAt
) {
}
