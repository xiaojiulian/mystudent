---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: service/impl/LeaveServiceImpl.java · controller/LeaveController.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# FLOW：请假审批（含考勤联动）

## 状态机

```
0 待审批 ──approve──► 1 已通过 ──► 考勤置「请假」
   │
   ├──reject──► 2 已驳回 ──► 考勤回滚（如已联动）
   │
   └──cancel（本人，仅待审批）──► 3 已撤销
```

状态码与前端常量必须一致（`0/1/2/3`）。历史上曾因前后端状态码不一致导致审批按钮显示「已处理」，见 [LESSON-leave-status-code.md](../learnings/lessons/LESSON-leave-status-code.md)。

## 学生提交 / 撤销

```
学生 → /my/leaves
  ① POST /api/leaves {courseId, startTime, endTime, reason, ...}
     校验：结束时间不得早于开始时间（400）；课程必须存在
  ② GET /api/leaves/me       查看本人申请
  ③ POST /api/leaves/{id}/cancel
     仅本人可撤销（403）；仅待审批可撤销（409）
```

## 教师 / 管理员审批

```
教师 → /leaves
  ① GET /api/leaves?status=&studentId=&clazzId=&page=&size=
     数据范围：教师仅能看本人所辖班级或所授课程的请假（403 拒绝越权列表）
  ② POST /api/leaves/{id}/approve?remark=
     - 已处理 → 409「该申请已处理，不能重复审批」
     - 越权 → 403「仅能审批本人所辖班级或所授课程的请假」
     - 成功 → status=1 → attendanceService.applyLeave(leave)
  ③ POST /api/leaves/{id}/reject?remark=
     - 成功 → status=2 → attendanceService.revertLeave(leave)
```

## 时间格式

入参时间统一 `yyyy-MM-dd HH:mm:ss`（Jackson 全局配置）。
前端若传 ISO `T` 分隔格式会被判为 400，见 [LESSON-datetime-format.md](../learnings/lessons/LESSON-datetime-format.md)。

## 涉及文件

- 后端：`controller/LeaveController.java`、`service/impl/LeaveServiceImpl.java`、`service/impl/AttendanceServiceImpl.java`
- 前端：`views/LeaveView.vue`、`views/MyLeaveView.vue`、`api/leave.ts`
- 表：`leave_request`、`attendance`
