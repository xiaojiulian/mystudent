---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: backend/src/main/java/com/example/student/controller/*.java · config/WebConfig.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# SPEC：HTTP 接口清单

统一前缀 `/api`，统一响应 `{ code, message, data }`（`code=0` 成功）。
鉴权：`AuthInterceptor` 拦 `/api/**`；授权：`@RequireRole` 由 `AuthorizationInterceptor` 执行。
匿名白名单：`/api/auth/login`、`/api/auth/captcha`、`/api/auth/miniapp/login`、`/error`。

> 角色列中「登录」表示只要持有有效 Token 即可访问，具体数据范围由 service 层 `DataScope` 收窄。
> 数据范围：管理员全校；教师限所授课程 / 所辖班级；学生仅本人。

## Auth `/api/auth`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/captcha` | 匿名 | 图形验证码（Redis 存 300 秒） |
| POST | `/login` | 匿名 | 账号密码 + 验证码登录，返回 JWT |
| POST | `/miniapp/login` | 匿名 | 小程序免验证码登录（带失败次数风控） |
| POST | `/logout` | 登录 | 退出登录，Token 写入 Redis 黑名单 |
| GET | `/me` | 登录 | 当前用户信息 |
| PUT | `/password` | 登录 | 修改本人密码（改密后旧 Token 失效） |

## 学生 `/api/students`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/` | 登录 | 分页检索（姓名/学号、班级、状态） |
| GET | `/options` | 登录 | 下拉选项 |
| GET | `/me` | STUDENT | 学生本人档案 |
| GET | `/{id}` | 登录 | 学生档案 |
| POST | `/` | 登录 | 新增（管理员 / 教师） |
| PUT | `/{id}` | 登录 | 修改 |
| DELETE | `/{id}` | ADMIN | 逻辑删除（不连带删成绩/考勤/选课历史） |
| GET | `/import/template` | 登录 | Excel 导入模板 |
| POST | `/import` | 登录 | Excel 导入（≤5MB，含逐行校验与错误行回传） |
| GET | `/export` | 登录 | Excel 导出 |

## 教师 `/api/teachers` · 班级 `/api/classes`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET/POST | `/api/teachers` | 登录 | 分页检索 / 新增 |
| GET/PUT | `/api/teachers/{id}` | 登录 | 详情 / 修改 |
| DELETE | `/api/teachers/{id}` | ADMIN | 删除（存在关联课程时拒绝） |
| GET | `/api/teachers/options` | 登录 | 下拉选项 |
| GET/POST | `/api/classes` | 登录 | 班级分页 / 新增 |
| GET/PUT | `/api/classes/{id}` | 登录 | 详情 / 修改 |
| DELETE | `/api/classes/{id}` | ADMIN | 删除 |
| POST | `/api/classes/{id}/assign` | ADMIN | 班主任绑定 |
| GET | `/api/classes/{id}/students` | 登录 | 班级名单 |
| GET | `/api/classes/options` | 登录 | 下拉选项 |

## 课程 `/api/courses` · 选课 `/api/enrollments`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/courses` | 登录 | 分页检索（学期/教师/类型） |
| GET | `/api/courses/options` | 登录 | 下拉选项 |
| GET | `/api/courses/{id}` | 登录 | 详情（含上课时间多段） |
| POST | `/api/courses` | 登录 | 新增 |
| PUT | `/api/courses/{id}` | 登录 | 修改 |
| DELETE | `/api/courses/{id}` | ADMIN | 删除 |
| GET | `/api/courses/{id}/enrollments` | 登录 | 选课名单 |
| GET | `/api/enrollments/available` | STUDENT | 可选课程（含不可选原因） |
| POST | `/api/enrollments` | STUDENT | 选课（容量 / 窗口 / 时间冲突 / 开放年级校验） |
| DELETE | `/api/enrollments/{id}` | STUDENT | 退课 |

## 成绩 `/api/scores`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/` | 登录 | 分页检索 |
| GET | `/terms` | 登录 | 学期列表 |
| GET | `/student/{studentId}` | 登录 | 单人成绩单 |
| GET | `/me` | STUDENT | 本人成绩与 GPA |
| GET | `/stats` | 登录 | 统计（均分 / 及格率 / 分段 / 排名） |
| GET | `/{id}/logs` | 登录 | 成绩变更留痕 |
| POST | `/` | 登录 | 录入 |
| PUT | `/{id}` | 登录 | 修改（写 `score_log`） |
| DELETE | `/{id}` | ADMIN | 删除 |
| GET | `/import/template` | 登录 | 导入模板 |
| POST | `/import` | 登录 | 批量导入 |

## 考勤 `/api/attendance`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| POST | `/take` | ADMIN, TEACHER | 按课程 / 日期点名，返回提交条数 |
| GET | `/` | 登录 | 记录查询（课程 / 学生 / 班级 / 状态 / 日期区间） |
| GET | `/stats` | 登录 | 统计 |
| GET | `/stats/student` | 登录 | 学生维度统计 |
| GET | `/stats/class` | 登录 | 班级维度统计 |

## 请假 `/api/leaves`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| POST | `/` | STUDENT | 提交请假 |
| GET | `/me` | STUDENT | 我的请假 |
| POST | `/{id}/cancel` | STUDENT | 撤销（仅待审批） |
| GET | `/` | ADMIN, TEACHER | 审批列表（状态 / 学生 / 班级筛选） |
| POST | `/{id}/approve` | ADMIN, TEACHER | 审批通过（可带 remark），与考勤联动 |
| POST | `/{id}/reject` | ADMIN, TEACHER | 审批驳回 |

## 公告 `/api/announcements`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/` | 登录 | 列表 |
| GET | `/{id}` | 登录 | 详情 |
| POST | `/` | ADMIN, TEACHER | 发布 |
| PUT | `/{id}` | ADMIN, TEACHER | 编辑 |
| POST | `/{id}/retract` | ADMIN, TEACHER | 撤回 |
| POST | `/{id}/read` | 登录 | 标记已读 |
| GET | `/{id}/reads` | ADMIN, TEACHER | 已读统计 |

## 看板 `/api/dashboard`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/overview` | 登录 | 概览指标（按角色限定范围） |
| GET | `/score-distribution` | 登录 | 成绩分段分布 |
| GET | `/class-distribution` | 登录 | 班级人数 |
| GET | `/enrollment-trend` | 登录 | 入学年份趋势 |
| GET | `/course-type-distribution` | 登录 | 课程类型占比 |

## 账号 `/api/accounts`（仅 ADMIN）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/` | 账号列表 |
| POST | `/` | 新建账号 + 角色分配 + 档案绑定 |
| PUT | `/{id}` | 修改 |
| PUT | `/{id}/status` | 启用 / 停用 |
| POST | `/{id}/reset-password` | 重置密码 |

## 小程序 `/api/miniapp`

| 方法 | 路径 | 角色 | 说明 |
| --- | --- | --- | --- |
| GET | `/courses/mine` | STUDENT | 本人课表 |

## 开放文档

- Swagger UI：`/swagger-ui.html`（前端 nginx 生产配置已对 `/v3/api-docs`、`/swagger-ui` 返回 404）
