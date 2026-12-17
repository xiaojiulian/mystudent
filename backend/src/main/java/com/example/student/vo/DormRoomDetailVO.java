package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "房间详情（房间信息 + 床位网格）")
public record DormRoomDetailVO(
        DormRoomVO room,
        List<DormBedVO> beds
) {
}
