package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "课程视图")
public record CourseVO(
        Long id,
        String courseNo,
        String courseName,
        BigDecimal credit,
        Integer hours,
        Long teacherId,
        String teacherName,
        String semester,
        Integer courseType,
        String courseTypeLabel,
        Integer capacity,
        Long selectedCount,
        LocalDateTime enrollStart,
        LocalDateTime enrollEnd,
        String openGrades,
        List<CourseScheduleVO> schedules,
        LocalDateTime createdAt
) {
}
