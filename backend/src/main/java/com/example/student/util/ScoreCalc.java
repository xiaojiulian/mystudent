package com.example.student.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 成绩 / 考勤聚合的纯计算口径（FR-STAT-01/03/08）。
 * 聚合 SQL 与看板、统计接口、导出复用这里的同一口径；纯函数便于单测。
 */
public final class ScoreCalc {

    /** 分数段边界（与 ScoreMapper.scoreDistribution 保持一致）。 */
    public static final String[] BUCKETS = {"90-100", "80-89", "70-79", "60-69", "0-59"};

    private ScoreCalc() {
    }

    /**
     * 出勤率（D-1）：应到 = 出勤+迟到+请假+缺勤；出勤率 =（出勤+迟到）/应到 ×100%，保留 1 位。
     * 分母为 0 返回 {@code null}（前端显示「—」），不返回 0%。
     */
    public static BigDecimal attendanceRate(long attend, long late, long leave, long absent) {
        long should = attend + late + leave + absent;
        if (should == 0) {
            return null;
        }
        return BigDecimal.valueOf((attend + late) * 100.0 / should)
                .setScale(1, RoundingMode.HALF_UP);
    }

    /** 及格率：分数 ≥60 占比，保留 1 位；无数据返回 null。 */
    public static BigDecimal passRate(long passed, long total) {
        if (total == 0) {
            return null;
        }
        return BigDecimal.valueOf(passed * 100.0 / total).setScale(1, RoundingMode.HALF_UP);
    }

    /** 平均分：保留 2 位；无数据返回 null。 */
    public static BigDecimal average(BigDecimal sum, long count) {
        if (count == 0 || sum == null) {
            return null;
        }
        return sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    /** 分数段标签（0-59 / 60-69 / 70-79 / 80-89 / 90-100）。 */
    public static String bucket(BigDecimal score) {
        if (score == null) {
            return null;
        }
        double value = score.doubleValue();
        if (value >= 90) {
            return "90-100";
        }
        if (value >= 80) {
            return "80-89";
        }
        if (value >= 70) {
            return "70-79";
        }
        if (value >= 60) {
            return "60-69";
        }
        return "0-59";
    }

    /**
     * 并列同名次排名（FR-STAT-03）：按分数降序，同分同名次（1,2,2,4）。
     * 返回与输入等长的名次数组。
     */
    public static int[] ranks(List<BigDecimal> scores) {
        int size = scores.size();
        int[] ranks = new int[size];
        List<Integer> order = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            order.add(i);
        }
        order.sort(Comparator.comparing((Integer i) -> scores.get(i)).reversed());
        for (int position = 0; position < size; position++) {
            int index = order.get(position);
            if (position > 0 && sameScore(scores.get(index), scores.get(order.get(position - 1)))) {
                ranks[index] = ranks[order.get(position - 1)];
            } else {
                ranks[index] = position + 1;
            }
        }
        return ranks;
    }

    private static boolean sameScore(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.compareTo(b) == 0;
    }
}
