package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "课程新增/修改请求")
public record CourseDTO(
        @NotBlank(message = "课程编号不能为空")
        @Size(max = 30, message = "课程编号长度不能超过 30")
        String courseNo,

        @NotBlank(message = "课程名称不能为空")
        @Size(max = 80, message = "课程名称长度不能超过 80")
        String courseName,

        @NotNull(message = "学分不能为空")
        @DecimalMin(value = "0.5", message = "学分不能小于 0.5")
        @DecimalMax(value = "20", message = "学分不能大于 20")
        BigDecimal credit,

        @NotNull(message = "学时不能为空")
        @Min(value = 1, message = "学时必须大于 0")
        Integer hours,

        Long teacherId,

        @NotBlank(message = "学期不能为空")
        @Size(max = 30, message = "学期长度不能超过 30")
        String semester,

        @NotNull(message = "课程类型不能为空")
        @Min(value = 1, message = "课程类型取值不合法")
        @Max(value = 2, message = "课程类型取值不合法")
        Integer courseType
) {
}
