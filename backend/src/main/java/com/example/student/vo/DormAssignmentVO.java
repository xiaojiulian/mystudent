package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "住宿记录视图（实时 / 历史）")
public record DormAssignmentVO(
        Long id,
        Long studentId,
        String studentNo,
        String studentName,
        Integer gender,
        String genderLabel,
        Long clazzId,
        String clazzName,
        Long buildingId,
        String buildingNo,
        String buildingName,
        Long roomId,
        String roomNo,
        Long bedId,
        String bedNo,
        String bedLabel,
        LocalDateTime checkInAt,
        LocalDateTime checkOutAt,
        Integer status,
        String statusLabel,
        String operatorName,
        Boolean studentDeleted,
        LocalDateTime createdAt
) {
}
