package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
        LocalDateTime createdAt
) {
}
