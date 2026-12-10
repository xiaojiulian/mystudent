package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "看板概览")
public record DashboardOverviewVO(
        long studentCount,
        long teacherCount,
        long courseCount,
        long clazzCount,
        long scoreCount,
        BigDecimal averageScore,
        BigDecimal passRate
) {
}
