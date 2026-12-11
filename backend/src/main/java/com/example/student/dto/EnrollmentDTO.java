package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "选课请求")
public record EnrollmentDTO(
        @NotNull(message = "课程不能为空")
        Long courseId
) {
}
