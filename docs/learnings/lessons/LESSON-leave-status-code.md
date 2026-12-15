---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: 提交 4501ee0 · frontend/src/views/LeaveView.vue · backend/.../LeaveServiceImpl.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# LESSON：请假状态码前后端不一致，导致审批按钮不可用

## 现象

教师 / 管理员打开「请假审批」，待审批记录的**操作列直接显示「已处理」**，无法点通过 / 驳回。
接口本身 200，数据也对，只是按钮状态不对。

## 根因

后端状态码定义为 `0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销`，
前端曾用另一套编码（如把「待审批」当成非 0 值）判断「是否可审批」，
`row.status === PENDING` 恒为 false → 操作列走「已处理」分支。

## 修复

- 前端 `LeaveView.vue` 抽出 `LEAVE_STATUS` 字典（0/1/2/3）与 `PENDING = 0`，
  可审批判断统一用 `row.status === PENDING`。
- 展示优先用服务端返回的 `statusLabel`，缺失时回退本地字典，双端口径不再各写一套。

## 教训（可复用）

1. **状态码是跨端契约，必须在文档里写死**（现已收敛到 `PROJECT_MAP.md` D 段与 `FLOW-leave.md`）。
2. 枚举不要在前后端各写一份字面量；后端返回 `statusLabel`，前端字典只作回退。
3. 任何「操作列全部不可点」的现象，先怀疑状态码对不上，而不是权限。

## 相关

- [FLOW-leave.md](../../flows/FLOW-leave.md)
- `frontend/src/views/LeaveView.vue`
- `backend/src/main/java/com/example/student/service/impl/LeaveServiceImpl.java`
