package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "宿舍床位视图（含当前住客）")
public record DormBedVO(
        Long id,
        Long roomId,
        String bedNo,
        Integer status,
        String statusLabel,
        Long assignmentId,
        Long studentId,
        String studentNo,
        String studentName,
        String clazzName,
        LocalDateTime checkInAt
) {
}
