package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "考勤记录视图")
public record AttendanceVO(
        Long id,
        Long studentId,
        String studentNo,
        String studentName,
        Long courseId,
        String courseName,
        LocalDate attendanceDate,
        Integer status,
        String statusLabel,
        String remark,
        LocalDateTime createdAt
) {
}
