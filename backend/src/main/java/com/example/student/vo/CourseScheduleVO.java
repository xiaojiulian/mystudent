package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "上课时间段")
public record CourseScheduleVO(
        Integer weekday,
        Integer startSection,
        Integer endSection
) {
}
