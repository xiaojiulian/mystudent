package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "调宿在住学生下拉")
public record DormInResidenceOptionVO(
        Long studentId,
        String studentNo,
        String studentName,
        String clazzName,
        Integer gender,
        Long bedId,
        String bedLabel
) {
}
