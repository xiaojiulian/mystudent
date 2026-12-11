package com.example.student.controller;

import com.example.student.dto.AttendanceTakeDTO;
import com.example.student.security.RequireRole;
import com.example.student.security.UserContext;
import com.example.student.service.AttendanceService;
import com.example.student.vo.AttendanceStatsVO;
import com.example.student.vo.AttendanceVO;
import com.example.student.vo.PageResult;
import com.example.student.vo.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@Tag(name = "考勤管理")
@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @Operation(summary = "点名提交（按课程 / 日期）")
    @PostMapping("/take")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<Integer> take(@Valid @RequestBody AttendanceTakeDTO dto) {
        return Result.ok(attendanceService.take(dto));
    }

    @Operation(summary = "考勤记录查询")
    @GetMapping
    public Result<PageResult<AttendanceVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) Long clazzId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(attendanceService.pageQuery(page, size, courseId, studentId, clazzId, status, start, end));
    }

    @Operation(summary = "考勤统计（D-1 口径）")
    @GetMapping("/stats")
    public Result<AttendanceStatsVO> stats(
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) Long clazzId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(attendanceService.stats(studentId, courseId, clazzId, start, end));
    }

    @Operation(summary = "个人出勤统计")
    @GetMapping("/stats/student")
    public Result<AttendanceStatsVO> studentStats(
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(attendanceService.stats(studentId, null, null, start, end));
    }

    @Operation(summary = "班级考勤汇总")
    @GetMapping("/stats/class")
    @RequireRole({UserContext.ADMIN, UserContext.TEACHER})
    public Result<AttendanceStatsVO> classStats(
            @RequestParam Long clazzId,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.ok(attendanceService.stats(null, courseId, clazzId, start, end));
    }
}
