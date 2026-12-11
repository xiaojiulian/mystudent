package com.example.student.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ScoreCalcTest {

    @Test
    void attendanceRateCountsLateAsPresentAndKeepsNullWhenNoData() {
        // 出勤 8、迟到 1、请假 2、缺勤 1 → 应到 12，出勤率 = 9/12 = 75.0%（D-1）
        assertEquals(new BigDecimal("75.0"), ScoreCalc.attendanceRate(8, 1, 2, 1));

        // 请假不计缺勤，但计入应到
        assertEquals(new BigDecimal("80.0"), ScoreCalc.attendanceRate(4, 0, 1, 0));

        // 无数据返回 null（不得返回 0%）
        assertNull(ScoreCalc.attendanceRate(0, 0, 0, 0));
    }

    @Test
    void passRateAndAverageFollowDocumentedScale() {
        assertNull(ScoreCalc.passRate(0, 0));
        assertEquals(new BigDecimal("66.7"), ScoreCalc.passRate(2, 3));
        assertNull(ScoreCalc.average(null, 0));
        assertEquals(new BigDecimal("76.67"), ScoreCalc.average(new BigDecimal("230"), 3));
    }

    @Test
    void bucketsMatchDashboardSegmentation() {
        assertEquals("90-100", ScoreCalc.bucket(new BigDecimal("90")));
        assertEquals("80-89", ScoreCalc.bucket(new BigDecimal("80")));
        assertEquals("70-79", ScoreCalc.bucket(new BigDecimal("79.9")));
        assertEquals("60-69", ScoreCalc.bucket(new BigDecimal("60")));
        assertEquals("0-59", ScoreCalc.bucket(new BigDecimal("59.9")));
        assertNull(ScoreCalc.bucket(null));
    }

    @Test
    void ranksAreDenseOnTies() {
        int[] ranks = ScoreCalc.ranks(List.of(
                new BigDecimal("90"), new BigDecimal("85"), new BigDecimal("85"), new BigDecimal("60")));
        assertEquals(1, ranks[0]);
        assertEquals(2, ranks[1]);
        assertEquals(2, ranks[2]);
        assertEquals(4, ranks[3]);
    }
}
