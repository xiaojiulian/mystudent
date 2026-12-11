package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

@Schema(description = "点名提交请求")
public record AttendanceTakeDTO(
        @NotNull(message = "课程不能为空")
        Long courseId,

        @NotNull(message = "考勤日期不能为空")
        LocalDate attendanceDate,

        @NotEmpty(message = "点名名单不能为空")
        @Valid
        List<Item> records
) {

    @Schema(description = "单个学生的考勤")
    public record Item(
            @NotNull(message = "学生不能为空")
            Long studentId,

            @NotNull(message = "考勤状态不能为空")
            @Min(value = 1, message = "考勤状态取值不合法")
            @Max(value = 4, message = "考勤状态取值不合法")
            Integer status,

            String remark
    ) {
    }
}
