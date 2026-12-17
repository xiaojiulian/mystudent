package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "床位新增入参")
public record DormBedCreateDTO(
        @Schema(description = "所属房间")
        @NotNull(message = "请选择房间")
        Long roomId,

        @Schema(description = "床位号")
        @NotBlank(message = "床位号不能为空")
        @Size(max = 10, message = "床位号不能超过 10 字")
        String bedNo
) {
}
