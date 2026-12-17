package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "宿舍房间视图")
public record DormRoomVO(
        Long id,
        Long buildingId,
        String buildingNo,
        String buildingName,
        String roomNo,
        Integer floor,
        Integer capacity,
        Integer bedCount,
        Integer occupiedCount,
        Integer gender,
        String genderLabel,
        Integer status,
        String statusLabel,
        String remark,
        LocalDateTime createdAt
) {
}
