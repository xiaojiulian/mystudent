package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "房间新增/修改入参")
public record DormRoomDTO(
        @Schema(description = "所属楼栋")
        @NotNull(message = "请选择楼栋")
        Long buildingId,

        @Schema(description = "房号")
        @NotBlank(message = "房号不能为空")
        @Size(max = 20, message = "房号不能超过 20 字")
        String roomNo,

        @Schema(description = "楼层")
        @NotNull(message = "楼层不能为空")
        @Min(value = 1, message = "楼层不能小于 1")
        Integer floor,

        @Schema(description = "床位容量上限")
        @NotNull(message = "容量不能为空")
        @Min(value = 1, message = "容量不能小于 1")
        Integer capacity,

        @Schema(description = "备注")
        @Size(max = 200, message = "备注不能超过 200 字")
        String remark
) {
}
