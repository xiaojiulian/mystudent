package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "学生宿舍历史（住宿记录 + 调宿申请）")
public record DormStudentHistoryVO(
        Long studentId,
        String studentNo,
        String studentName,
        Integer gender,
        String genderLabel,
        String clazzName,
        Integer studentStatus,
        String studentStatusLabel,
        Boolean studentDeleted,
        List<DormAssignmentVO> assignments,
        List<DormTransferVO> transfers
) {
}
