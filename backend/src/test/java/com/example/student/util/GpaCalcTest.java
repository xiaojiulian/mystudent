package com.example.student.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GpaCalcTest {

    @Test
    void pointFollowsDefaultConversionTable() {
        assertEquals(new BigDecimal("4.0"), GpaCalc.point(new BigDecimal("95")));
        assertEquals(new BigDecimal("3.7"), GpaCalc.point(new BigDecimal("85")));
        assertEquals(new BigDecimal("3.0"), GpaCalc.point(new BigDecimal("78")));
        assertEquals(new BigDecimal("1.0"), GpaCalc.point(new BigDecimal("60")));
        assertEquals(new BigDecimal("0.0"), GpaCalc.point(new BigDecimal("59")));
        assertNull(GpaCalc.point(null));
    }

    @Test
    void gpaIsCreditWeighted() {
        // (4.0×4 + 3.0×3) / 7 = 25/7 = 3.57
        BigDecimal gpa = GpaCalc.gpa(
                List.of(new BigDecimal("4.0"), new BigDecimal("3.0")),
                List.of(new BigDecimal("95"), new BigDecimal("78")));
        assertEquals(new BigDecimal("3.57"), gpa);
    }

    @Test
    void gpaIsNullWithoutValidData() {
        assertNull(GpaCalc.gpa(List.of(), List.of()));
        assertNull(GpaCalc.gpa(null, null));
        assertNull(GpaCalc.gpa(List.of(new BigDecimal("0")), List.of(new BigDecimal("90"))));
    }
}
