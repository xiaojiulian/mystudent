---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: 提交 7e1e23e · backend/.../config/JacksonConfig.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# LESSON：`LocalDateTime` 入参格式不一致导致 400

## 现象

前端提交请假申请（含 `startTime` / `endTime`），`POST /api/leaves` 返回 **400**，
后端日志只看到类型转换失败，业务代码根本没执行。

## 根因

`application.yml` 里 Jackson 只配了 `spring.jackson.date-format`，它作用于 `Date`，
**不覆盖** `LocalDateTime`。前端传 ISO-8601（`2026-12-15T09:00:00`）时，
后端反序列化不接受，直接 400。

## 修复

`JacksonConfig` 统一注册 `LocalDateTime` 的序列化 / 反序列化器，格式固定为
`yyyy-MM-dd HH:mm:ss`（与 `application.yml` 的 `date-format`、`time-zone: Asia/Shanghai` 对齐）。

同时注意：查询参数里的 `LocalDate` 用 `@DateTimeFormat(iso = ISO.DATE)` 单独标注
（见 `AttendanceController` 的 `start` / `end`），body 与 query 走的是两套转换器。

## 教训（可复用）

1. **`date-format` 不管 `LocalDateTime`**，凡是用了 `LocalDateTime` 就要显式配转换器。
2. 时间格式要在「全局配置 + 前端提交」两侧对齐，并且有集成测试覆盖（`ApiIntegrationTest`）。
3. 400 不一定是校验注解，先看是不是反序列化阶段就挂了——日志里没有业务堆栈就该怀疑这里。

## 相关

- `backend/src/main/java/com/example/student/config/JacksonConfig.java`
- `backend/src/main/resources/application.yml`（`spring.jackson.*`）
- [FLOW-leave.md](../../flows/FLOW-leave.md)
