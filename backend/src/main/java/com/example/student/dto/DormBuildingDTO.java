package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "楼栋新增/修改入参")
public record DormBuildingDTO(
        @Schema(description = "楼栋编号")
        @NotBlank(message = "楼栋编号不能为空")
        @Size(max = 30, message = "楼栋编号不能超过 30 字")
        String buildingNo,

        @Schema(description = "楼栋名称")
        @NotBlank(message = "楼栋名称不能为空")
        @Size(max = 50, message = "楼栋名称不能超过 50 字")
        String name,

        @Schema(description = "楼栋性别：1 男 2 女")
        @NotNull(message = "请选择楼栋性别")
        @Min(value = 1, message = "楼栋性别不合法")
        @Max(value = 2, message = "楼栋性别不合法")
        Integer gender,

        @Schema(description = "层数，>=1")
        @NotNull(message = "层数不能为空")
        @Min(value = 1, message = "层数不能小于 1")
        Integer floors,

        @Schema(description = "备注")
        @Size(max = 200, message = "备注不能超过 200 字")
        String remark
) {
}
