package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "分配页学生视图（含是否已分配）")
public record DormStudentAssignVO(
        Long studentId,
        String studentNo,
        String studentName,
        Integer gender,
        String genderLabel,
        Long clazzId,
        String clazzName,
        Integer studentStatus,
        String studentStatusLabel,
        Boolean assigned,
        Long assignmentId,
        Long bedId,
        String buildingNo,
        String roomNo,
        String bedNo,
        String bedLabel
) {
}
