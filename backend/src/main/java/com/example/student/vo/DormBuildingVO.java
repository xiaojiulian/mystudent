package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "宿舍楼栋视图")
public record DormBuildingVO(
        Long id,
        String buildingNo,
        String name,
        Integer gender,
        String genderLabel,
        Integer floors,
        Integer status,
        String statusLabel,
        String remark,
        LocalDateTime createdAt
) {
}
