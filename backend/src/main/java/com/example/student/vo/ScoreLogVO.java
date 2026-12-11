package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "成绩变更留痕")
public record ScoreLogVO(
        Long id,
        Long scoreId,
        BigDecimal beforeValue,
        BigDecimal afterValue,
        Long operatorId,
        String operatorName,
        LocalDateTime createdAt
) {
}
