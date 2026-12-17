package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "宿舍分配入参")
public record DormAssignmentDTO(
        @Schema(description = "学生 id")
        @NotNull(message = "请选择学生")
        Long studentId,

        @Schema(description = "床位 id")
        @NotNull(message = "请选择床位")
        Long bedId
) {
}
