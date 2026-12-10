package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "图表数据项")
public record ChartItemVO(
        String name,
        BigDecimal value
) {
    public static ChartItemVO of(String name, Number value) {
        return new ChartItemVO(name, new BigDecimal(value.toString()));
    }
}
