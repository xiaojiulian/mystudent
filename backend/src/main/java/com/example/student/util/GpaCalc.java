package com.example.student.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * GPA 换算（Q-5 / D-默认）：4.0 制、按学分加权、保留 2 位。
 * 换算表为默认口径，最终以校方为准（design §9.3）。
 */
public final class GpaCalc {

    private GpaCalc() {
    }

    /**
     * 百分制成绩 -> 绩点（4.0 制）。
     */
    public static BigDecimal point(BigDecimal score) {
        if (score == null) {
            return null;
        }
        double value = score.doubleValue();
        double point;
        if (value >= 90) {
            point = 4.0;
        } else if (value >= 85) {
            point = 3.7;
        } else if (value >= 82) {
            point = 3.3;
        } else if (value >= 78) {
            point = 3.0;
        } else if (value >= 75) {
            point = 2.7;
        } else if (value >= 72) {
            point = 2.3;
        } else if (value >= 68) {
            point = 2.0;
        } else if (value >= 64) {
            point = 1.5;
        } else if (value >= 60) {
            point = 1.0;
        } else {
            point = 0.0;
        }
        return BigDecimal.valueOf(point);
    }

    /**
     * 加权 GPA：Σ(学分 × 绩点) / Σ学分，保留 2 位；无有效数据返回 null。
     */
    public static BigDecimal gpa(List<BigDecimal> credits, List<BigDecimal> scores) {
        if (credits == null || scores == null || credits.size() != scores.size()) {
            return null;
        }
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        for (int i = 0; i < credits.size(); i++) {
            BigDecimal credit = credits.get(i);
            BigDecimal score = scores.get(i);
            if (credit == null || score == null || credit.signum() <= 0) {
                continue;
            }
            BigDecimal point = point(score);
            if (point == null) {
                continue;
            }
            weighted = weighted.add(credit.multiply(point));
            totalCredit = totalCredit.add(credit);
        }
        if (totalCredit.signum() == 0) {
            return null;
        }
        return weighted.divide(totalCredit, 2, RoundingMode.HALF_UP);
    }
}
