package com.example.student.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "调宿审批/驳回意见")
public record DormTransferDecisionDTO(
        @Schema(description = "审批/驳回意见")
        @Size(max = 200, message = "审批意见不能超过 200 字")
        String remark
) {
}
