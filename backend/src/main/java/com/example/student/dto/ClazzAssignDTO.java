package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

@Schema(description = "分班 / 调班请求")
public record ClazzAssignDTO(
        @NotEmpty(message = "请选择要操作的学生")
        List<Long> studentIds
) {
}
