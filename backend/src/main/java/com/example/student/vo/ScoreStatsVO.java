package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "成绩统计")
public record ScoreStatsVO(
        @Schema(description = "平均分，2 位小数，无数据为 null") BigDecimal average,
        @Schema(description = "及格率（%），1 位小数，无数据为 null") BigDecimal passRate,
        long total,
        long passed,
        @Schema(description = "分数段分布") List<ChartItemVO> distribution,
        @Schema(description = "排名（按分数降序，并列同名次）") List<RankItem> ranking
) {

    @Schema(description = "排名项")
    public record RankItem(
            Long studentId,
            String studentNo,
            String studentName,
            BigDecimal score,
            int rank
    ) {
    }
}
