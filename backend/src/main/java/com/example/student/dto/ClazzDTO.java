package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "班级新增/修改请求")
public record ClazzDTO(
        @NotBlank(message = "班级编号不能为空")
        @Size(max = 30, message = "班级编号长度不能超过 30")
        String classNo,

        @NotBlank(message = "班级名称不能为空")
        @Size(max = 50, message = "班级名称长度不能超过 50")
        String className,

        @NotBlank(message = "专业不能为空")
        @Size(max = 50, message = "专业长度不能超过 50")
        String major,

        @NotNull(message = "入学年份不能为空")
        @Min(value = 2000, message = "入学年份不合法")
        @Max(value = 2100, message = "入学年份不合法")
        Integer grade,

        Long headTeacherId
) {
}
