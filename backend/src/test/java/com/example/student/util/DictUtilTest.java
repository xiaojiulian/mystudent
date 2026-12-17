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

        // 宿舍状态字典（前后端取值必须一致，AC-17）
        assertEquals("启用", DictUtil.dormBuildingStatus(1));
        assertEquals("停用", DictUtil.dormBuildingStatus(0));
        assertEquals("启用", DictUtil.dormRoomStatus(1));
        assertEquals("停用", DictUtil.dormRoomStatus(0));
        assertEquals("维修", DictUtil.dormRoomStatus(2));
        assertEquals("空闲", DictUtil.dormBedStatus(0));
        assertEquals("已占用", DictUtil.dormBedStatus(1));
        assertEquals("维修停用", DictUtil.dormBedStatus(2));
        assertEquals("在住", DictUtil.dormAssignmentStatus(1));
        assertEquals("已退宿", DictUtil.dormAssignmentStatus(2));
        assertEquals("已调出", DictUtil.dormAssignmentStatus(3));
        assertEquals("待审批", DictUtil.dormTransferStatus(0));
        assertEquals("已通过", DictUtil.dormTransferStatus(1));
        assertEquals("已驳回", DictUtil.dormTransferStatus(2));
        assertEquals("已撤销", DictUtil.dormTransferStatus(3));
        assertEquals("未知", DictUtil.dormTransferStatus(99));
        assertNull(DictUtil.dormTransferStatus(null));
    }
}
