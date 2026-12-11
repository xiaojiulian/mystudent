package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "学生本人成绩单与 GPA")
public record ScoreReportVO(
        @Schema(description = "GPA（4.0 制，按学分加权，2 位小数），无数据为 null") BigDecimal gpa,
        @Schema(description = "总学分") BigDecimal totalCredit,
        List<ScoreVO> scores
) {
}
