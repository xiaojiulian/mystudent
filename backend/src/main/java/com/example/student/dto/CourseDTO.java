package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
        Integer courseType,

        /** 选课容量，0 或不填表示不限 */
        @Min(value = 0, message = "选课容量不能为负数")
        Integer capacity,

        LocalDateTime enrollStart,

        LocalDateTime enrollEnd,

        /** 开放年级（入学年份逗号分隔），空表示全部 */
        @Size(max = 200, message = "开放年级长度不能超过 200")
        String openGrades,

        @Valid
        List<ScheduleItem> schedules
) {

    @Schema(description = "上课时间段")
    public record ScheduleItem(
            @NotNull(message = "星期不能为空")
            @Min(value = 1, message = "星期取值不合法")
            @Max(value = 7, message = "星期取值不合法")
            Integer weekday,

            @NotNull(message = "起始节不能为空")
            @Min(value = 1, message = "起始节取值不合法")
            @Max(value = 20, message = "起始节取值不合法")
            Integer startSection,

            @NotNull(message = "结束节不能为空")
            @Min(value = 1, message = "结束节取值不合法")
            @Max(value = 20, message = "结束节取值不合法")
            Integer endSection
    ) {
    }
}
