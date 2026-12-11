package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "看板概览")
public record DashboardOverviewVO(
        long studentCount,
        long teacherCount,
        long courseCount,
        long clazzCount,
        long scoreCount,
        BigDecimal averageScore,
        BigDecimal passRate,
        @Schema(description = "今日出勤率（%），无数据为 null") BigDecimal todayAttendanceRate,
        @Schema(description = "数据范围：SCHOOL / TEACHER / STUDENT") String scope
) {
}
