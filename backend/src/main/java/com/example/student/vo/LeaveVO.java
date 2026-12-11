package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "请假申请视图")
public record LeaveVO(
        Long id,
        Long studentId,
        String studentNo,
        String studentName,
        String clazzName,
        Long courseId,
        String courseName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String reason,
        Integer status,
        String statusLabel,
        String approverName,
        String approveRemark,
        LocalDateTime approvedAt,
        LocalDateTime createdAt
) {
}
