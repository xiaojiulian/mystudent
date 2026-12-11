package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "可选课程（含是否可选与原因）")
public record EnrollableCourseVO(
        Long courseId,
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
        @Schema(description = "本人该课程的选课记录 id；为空表示未选（用于退课，PG-10）") Long enrollmentId,
        boolean enrollable,
        String reason
) {
}
