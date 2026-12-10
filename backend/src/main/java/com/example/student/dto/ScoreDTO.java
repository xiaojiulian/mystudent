package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "成绩新增/修改请求")
public record ScoreDTO(
        @NotNull(message = "学生不能为空")
        Long studentId,

        @NotNull(message = "课程不能为空")
        Long courseId,

        @NotNull(message = "成绩不能为空")
        @DecimalMin(value = "0", message = "成绩不能小于 0")
        @DecimalMax(value = "100", message = "成绩不能大于 100")
        BigDecimal score,

        @NotBlank(message = "考试学期不能为空")
        @Size(max = 30, message = "考试学期长度不能超过 30")
        String examTerm,

        @Size(max = 200, message = "备注长度不能超过 200")
        String remark
) {
}
