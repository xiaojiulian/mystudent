package com.example.student.exception;

import com.example.student.vo.Result;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartException;

import java.util.Objects;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务规则拒绝（容量已满 / 时间冲突 / 重复选课 / 窗口关闭 / 编号重复等）。 */
    private static final int CONFLICT = 409;

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException ex) {
        return Result.fail(ex.getCode(), ex.getMessage());
    }

    /**
     * 唯一约束冲突（生效记录唯一索引）：转 409 + 可读原因，避免 500。
     * 服务层校验只作友好提示，并发下以 DB 约束为最终防线（BR-12 / FR-API-05）。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException ex) {
        log.warn("Duplicate key rejected: {}", ex.getMostSpecificCause().getMessage());
        return Result.fail(CONFLICT, "数据已存在或与现有记录冲突");
    }

    @ExceptionHandler(MultipartException.class)
    public Result<Void> handleMultipart(MultipartException ex) {
        return Result.fail(400, "上传文件过大或格式不正确（仅支持 .xlsx，单文件 ≤ 5MB）");
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> handleValidation(BindException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> Objects.requireNonNullElse(error.getDefaultMessage(), "参数校验失败"))
                .orElse("参数校验失败");
        return Result.fail(400, message);
    }

    /**
     * 请求体无法解析（JSON 结构错误、日期时间格式不合法等）：转 400 + 可读原因，
     * 避免落到兜底的 500（否则客户端传错格式也会被当成服务端故障）。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleUnreadableBody(HttpMessageNotReadableException ex) {
        log.warn("Unreadable request body rejected: {}", ex.getMostSpecificCause().getMessage());
        return Result.fail(400, "请求参数格式不正确：请检查 JSON 结构与日期时间格式（yyyy-MM-dd HH:mm:ss）");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraint(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .findFirst()
                .map(violation -> violation.getMessage())
                .orElse("参数校验失败");
        return Result.fail(400, message);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleUnknown(Exception ex) {
        log.error("Unhandled exception", ex);
        return Result.fail(500, "服务器内部错误，请稍后重试");
    }
}
