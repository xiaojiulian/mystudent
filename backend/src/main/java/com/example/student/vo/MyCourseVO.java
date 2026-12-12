package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 小程序「本人已选课程」视图。
 * <p>
 * 刻意不复用 {@link CourseVO} / {@link EnrollableCourseVO}：二者都带管理侧字段
 * （capacity / selectedCount / openGrades / enrollStart / enrollEnd），
 * 复用会把全校选课人数泄露给学生端。本 record 的字段即对外契约。
 */
@Schema(description = "本人已选课程（含上课时间段）")
public record MyCourseVO(
        @Schema(description = "课程 id") Long courseId,
        @Schema(description = "课程编号") String courseNo,
        @Schema(description = "课程名称") String courseName,
        @Schema(description = "学分") BigDecimal credit,
        @Schema(description = "学时") Integer hours,
        @Schema(description = "教师 id") Long teacherId,
        @Schema(description = "教师姓名") String teacherName,
        @Schema(description = "学期") String semester,
        @Schema(description = "课程类型：1 必修 2 选修") Integer courseType,
        @Schema(description = "课程类型标签") String courseTypeLabel,
        @Schema(description = "本人选课时间") LocalDateTime enrollTime,
        @Schema(description = "上课时间段（weekday / startSection / endSection）") List<CourseScheduleVO> schedules
) {
}
