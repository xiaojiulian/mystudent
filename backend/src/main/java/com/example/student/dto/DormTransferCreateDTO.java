package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "调宿申请入参")
public record DormTransferCreateDTO(
        @Schema(description = "学生 id")
        @NotNull(message = "请选择学生")
        Long studentId,

        @Schema(description = "目标床位 id")
        @NotNull(message = "请选择目标床位")
        Long toBedId,

        @Schema(description = "调宿原因")
        @NotBlank(message = "调宿原因不能为空")
        @Size(max = 200, message = "调宿原因不能超过 200 字")
        String reason
) {
}
