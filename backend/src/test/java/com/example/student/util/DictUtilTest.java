package com.example.student.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * BR-11：状态语义在服务端统一。
 */
class DictUtilTest {

    @Test
    void labelsCoverAllDocumentedStates() {
        assertEquals("在读", DictUtil.studentStatus(1));
        assertEquals("休学", DictUtil.studentStatus(2));
        assertEquals("毕业", DictUtil.studentStatus(3));
        assertEquals("退学", DictUtil.studentStatus(4));

        assertEquals("已选", DictUtil.enrollmentStatus(1));
        assertEquals("已退", DictUtil.enrollmentStatus(2));

        assertEquals("待审批", DictUtil.leaveStatus(0));
        assertEquals("已通过", DictUtil.leaveStatus(1));
        assertEquals("已驳回", DictUtil.leaveStatus(2));
        assertEquals("已撤销", DictUtil.leaveStatus(3));

        assertEquals("出勤", DictUtil.attendanceStatus(1));
        assertEquals("迟到", DictUtil.attendanceStatus(2));
        assertEquals("请假", DictUtil.attendanceStatus(3));
        assertEquals("缺勤", DictUtil.attendanceStatus(4));
        assertNull(DictUtil.attendanceStatus(null));
    }
}
