---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: service/impl/EnrollmentServiceImpl.java · controller/EnrollmentController.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# FLOW：选课

## 参与方与入口

| 角色 | 入口 |
| --- | --- |
| STUDENT | Web `/enrollment`（选课中心）、小程序无 |
| ADMIN / TEACHER | Web `/courses/{id}/enrollments`（选课名单） |

## 学生选课

```
学生 → 选课中心
  ① GET /api/enrollments/available
     返回可选课程 + 每门课的「不可选原因」（未开放 / 已满 / 冲突 / 名额…）
  ② POST /api/enrollments {courseId}
     服务端校验（顺序）：
       - 课程存在、未删除
       - 选课窗口：未开始 409 / 已结束 409
       - 重复选课 409「已选过该课程」
       - 容量：（行锁串行化）已选数 ≥ 容量 → 409「该课程选课人数已满」
       - 时间冲突：与已选课程上课时间重叠 → 409「与已选课程上课时间冲突」
       - 年级：未分班学生选限定年级课程 → 409；课程未对本年级开放 → 409
  ③ 成功：写 enrollment（生效记录唯一）
```

并发控制：**行锁（同一课程串行） + 生效唯一索引**兜底，保证已选数 ≤ 容量。

## 退课

`DELETE /api/enrollments/{id}`
- 仅能退选本人已选课程（否则 403）。
- 逻辑删除，同一课程可再次选（唯一索引基于「生效记录」）。

## 名单查看（A/T）

`GET /api/enrollments/...` / `GET /api/courses/{id}/enrollments`
- 教师仅能查看本人所授课程名单，否则 403。
- 管理员不受课程范围限制。

## 错误码对照

| 场景 | code |
| --- | --- |
| 课程不存在 / 选课记录不存在 | 404 |
| 退选他人课程 / 查看非本人课程名单 | 403 |
| 窗口未开始、已结束、重复、已满、时间冲突、年级不符 | 409 |

## 涉及文件

- 后端：`controller/EnrollmentController.java`、`service/impl/EnrollmentServiceImpl.java`
- 前端：`views/EnrollmentView.vue`、`views/CourseEnrollmentsView.vue`、`api/enrollment.ts`
- 表：`course`、`course_schedule`、`enrollment`（见 `db/schema.sql`）
