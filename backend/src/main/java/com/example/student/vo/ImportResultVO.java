package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "导入结果（正确行入库、错误行反馈）")
public record ImportResultVO(
        int total,
        int success,
        int failed,
        List<ErrorItem> errors
) {

    @Schema(description = "错误行")
    public record ErrorItem(
            int row,
            String field,
            String value,
            String reason
    ) {
    }
}
