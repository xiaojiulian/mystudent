package com.example.student.service;

import com.example.student.dto.LeaveDTO;
import com.example.student.vo.LeaveVO;
import com.example.student.vo.PageResult;

import java.util.List;

public interface LeaveService {

    /** 学生提交请假（仅 STUDENT）。 */
    LeaveVO submit(LeaveDTO dto);

    /** 学生本人的请假记录。 */
    List<LeaveVO> mine();

    /** 请假列表（A/T，教师限所辖班级 / 所授课程）。 */
    PageResult<LeaveVO> pageQuery(long page, long size, Integer status, Long studentId, Long clazzId);

    /** 审批通过（A/T）：状态置为已通过，并联动考勤（BR-5）。 */
    void approve(Long id, String remark);

    /** 审批驳回（A/T）：状态置为已驳回，并联动考勤。 */
    void reject(Long id, String remark);

    /** 学生撤销本人申请（仅待审批可撤销）。 */
    void cancel(Long id);
}
