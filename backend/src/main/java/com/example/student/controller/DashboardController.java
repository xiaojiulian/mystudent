package com.example.student.controller;

import com.example.student.service.DashboardService;
import com.example.student.vo.ChartItemVO;
import com.example.student.vo.DashboardOverviewVO;
import com.example.student.vo.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "数据看板")
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @Operation(summary = "概览指标")
    @GetMapping("/overview")
    public Result<DashboardOverviewVO> overview() {
        return Result.ok(dashboardService.overview());
    }

    @Operation(summary = "成绩分段分布")
    @GetMapping("/score-distribution")
    public Result<List<ChartItemVO>> scoreDistribution() {
        return Result.ok(dashboardService.scoreDistribution());
    }

    @Operation(summary = "班级人数分布")
    @GetMapping("/class-distribution")
    public Result<List<ChartItemVO>> classDistribution() {
        return Result.ok(dashboardService.classDistribution());
    }

    @Operation(summary = "入学年份趋势")
    @GetMapping("/enrollment-trend")
    public Result<List<ChartItemVO>> enrollmentTrend() {
        return Result.ok(dashboardService.enrollmentTrend());
    }

    @Operation(summary = "课程类型分布")
    @GetMapping("/course-type-distribution")
    public Result<List<ChartItemVO>> courseTypeDistribution() {
        return Result.ok(dashboardService.courseTypeDistribution());
    }
}
