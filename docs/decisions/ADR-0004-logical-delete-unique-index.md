---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0004
verified-at: 2026-12-15
verified-by: human-review-gate
---

# ADR-0004：逻辑删除 + 生成列唯一索引，允许业务编号复用

## 状态

draft（待人工 review）—— 依据 `backend/src/main/resources/db/schema.sql`、`application.yml` 的 MyBatis-Plus 逻辑删除配置。

## 背景

学籍/成绩/考勤是强留痕场景：删除学生不能连带删除历史成绩、考勤、选课记录。
但库表仍需要对「班级号 / 学号 / 教师号 / 课程号」做唯一约束；若用普通唯一索引，
删除后再录入同一编号会被历史记录挡住。

## 决策

- MyBatis-Plus 逻辑删除：`logic-delete-field: deleted`，`1`=已删，`0`=未删。
- 业务键唯一性基于**生效记录**：用 MySQL 生成列把「未删除时的业务键」物化，已删时置 `NULL`，
  再对该生成列建唯一索引（`NULL` 不参与唯一约束）。

示例（`schema.sql`）：

| 表 | 生成列 | 唯一索引 |
| --- | --- | --- |
| `clazz` | `active_class_no = IF(deleted=0, class_no, NULL)` | `uk_clazz_class_no_active` |
| `teacher` | `active_teacher_no` | `uk_teacher_no_active` |
| `student` | `active_student_no` | `uk_student_no_active` |
| `course` | `active_course_no` | `uk_course_no_active` |
| `enrollment` | `active_enrollment_key = CONCAT(student_id,'#',course_id)` | `uk_enrollment_active` |
| `score` | `active_score_key = CONCAT(student_id,'#',course_id,'#',exam_term)` | `uk_score_active` |
| `attendance` | `active_attendance_key = CONCAT(student_id,'#',course_id,'#',attendance_date)` | `uk_attendance_active` |

## 后果

正面：
- 删除后可复用同一编号；历史数据完整保留。
- 唯一性由数据库兜底，并发下不会写重。

代价 / 注意：
- **依赖 MySQL 生成列（STORED）**，H2 测试库不适用：`src/test/resources/db/h2-schema.sql` 是等价脚本，改 `schema.sql` 时必须同步改它。
- 逻辑删除字段必须出现在所有查询条件里（MyBatis-Plus 自动追加，但手写 SQL 要自己带 `deleted = 0`）。

## 相关

- `backend/src/main/resources/db/schema.sql`
- `backend/src/test/resources/db/h2-schema.sql`
- `backend/src/main/java/com/example/student/config/MybatisPlusConfig.java`
