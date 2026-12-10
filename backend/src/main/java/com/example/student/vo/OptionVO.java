package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "下拉选项")
public record OptionVO(
        Long id,
        String label,
        String extra
) {
    public static OptionVO of(Long id, String label, String extra) {
        return new OptionVO(id, label, extra);
    }
}
