package com.example.student.service;

import com.example.student.dto.AttendanceTakeDTO;
import com.example.student.entity.LeaveRequest;
import com.example.student.vo.AttendanceStatsVO;
import com.example.student.vo.AttendanceVO;
import com.example.student.vo.PageResult;

import java.time.LocalDate;

public interface AttendanceService {

    /** 教师按课程 / 日期点名（A/T，教师限所授课程）。 */
    int take(AttendanceTakeDTO dto);

    /** 考勤记录查询（组合条件 + 分页 + 数据范围）。 */
    PageResult<AttendanceVO> pageQuery(long page, long size, Long courseId, Long studentId,
                                       Long clazzId, Integer status, LocalDate start, LocalDate end);

    /** 考勤统计（D-1 口径）。 */
    AttendanceStatsVO stats(Long studentId, Long courseId, Long clazzId,
                            LocalDate start, LocalDate end);

    /** 请假审批通过后：把区间内已有考勤记录刷成「请假」。 */
    void applyLeave(LeaveRequest leave);

    /** 请假被驳回 / 撤销后：把区间内标记为「请假」的记录恢复为「缺勤」。 */
    void revertLeave(LeaveRequest leave);
}
