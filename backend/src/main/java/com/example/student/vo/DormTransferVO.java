package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "调宿申请视图")
public record DormTransferVO(
        Long id,
        Long studentId,
        String studentNo,
        String studentName,
        String clazzName,
        Long fromBedId,
        String fromBedLabel,
        Long toBedId,
        String toBedLabel,
        String reason,
        Integer status,
        String statusLabel,
        Long applicantId,
        String applicantName,
        LocalDateTime createdAt,
        Long approverId,
        String approverName,
        String approveRemark,
        LocalDateTime approvedAt
) {
}
