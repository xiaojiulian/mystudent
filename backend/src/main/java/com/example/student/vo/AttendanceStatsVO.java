package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "考勤统计（D-1 口径）")
public record AttendanceStatsVO(
        long attend,
        long late,
        long leaveCount,
        long absent,
        long total,
        @Schema(description = "出勤率（%），无数据为 null") BigDecimal rate,
        @Schema(description = "按日期趋势（name=日期, value=出勤+迟到人数）") List<ChartItemVO> trend
) {
}
