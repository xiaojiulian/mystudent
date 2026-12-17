package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "床位修改入参（仅床号）")
public record DormBedUpdateDTO(
        @Schema(description = "床位号")
        @NotBlank(message = "床位号不能为空")
        @Size(max = 10, message = "床位号不能超过 10 字")
        String bedNo
) {
}
