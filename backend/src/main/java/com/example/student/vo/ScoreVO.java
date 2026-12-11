package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "成绩视图")
public record ScoreVO(
        Long id,
        Long studentId,
        String studentNo,
        String studentName,
        Long courseId,
        String courseNo,
        String courseName,
        BigDecimal credit,
        BigDecimal score,
        String examTerm,
        String remark,
        String updatedByName,
        LocalDateTime createdAt
) {
}
