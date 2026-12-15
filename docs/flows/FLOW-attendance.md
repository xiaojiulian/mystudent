---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: service/impl/AttendanceServiceImpl.java · controller/AttendanceController.java · docs/README（统计口径）
verified-at: 2026-12-15
verified-by: human-review-gate
---

# FLOW：考勤点名与统计

## 入口

| 角色 | 入口 |
| --- | --- |
| ADMIN / TEACHER | Web `/attendance`（记录与统计）、`/attendance/take`（点名） |
| STUDENT | Web `/my/attendance`、小程序「考勤」tab |

## 点名

```
教师 → /attendance/take
  ① 选课程 + 日期，拉取该课程学生名单（选课关系）
  ② POST /api/attendance/take
     { courseId, date, items: [{ studentId, status }] }
     校验：
       - 课程存在（404）
       - 教师仅能对本人所授课程点名（403）
       - 管理员不受限；其它角色 403
  ③ 返回写入条数；同一课程+日期+学生重复提交按更新处理
```

考勤状态：`1 出勤 / 2 迟到 / 3 请假 / 4 缺勤`。

## 查询与统计

| 接口 | 维度 | 说明 |
| --- | --- | --- |
| `GET /api/attendance` | 记录 | 课程 / 学生 / 班级 / 状态 / 日期区间 |
| `GET /api/attendance/stats` | 汇总 | 与下面两个接口共用口径 |
| `GET /api/attendance/stats/student` | 学生 | 学生仅看本人；教师限本人课程 |
| `GET /api/attendance/stats/class` | 班级 | A/T |

统计口径（唯一来源在服务端 `AttendanceServiceImpl`）：

- 应到 = 出勤 + 迟到 + 请假 + 缺勤
- 出勤率 =（出勤 + 迟到）/ 应到
- 请假计入应到、不计缺勤
- 无数据返回 `null`，前端显示「—」

## 与请假的联动

请假审批通过 → `attendanceService.applyLeave(leave)` 把相应日期/课程的考勤置为「请假」；
驳回或撤销 → `revertLeave(leave)` 回滚。详见 [FLOW-leave.md](FLOW-leave.md)。

## 涉及文件

- 后端：`controller/AttendanceController.java`、`service/impl/AttendanceServiceImpl.java`、`security/DataScope.java`
- 前端：`views/AttendanceView.vue`、`views/AttendanceTakeView.vue`、`views/MyAttendanceView.vue`
- 小程序：`miniapp/src/pages/attendance/index.vue`、`api/attendance.ts`
- 表：`attendance`
