package com.example.student.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "统一响应结构")
public record Result<T>(
        @Schema(description = "业务状态码，0 表示成功") int code,
        @Schema(description = "提示信息") String message,
        @Schema(description = "响应数据") T data
) {

    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "success", data);
    }

    public static Result<Void> ok() {
        return new Result<>(0, "success", null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }
}
