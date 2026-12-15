---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: frontend/src/router/index.ts · frontend/src/config/menu.ts · miniapp/src/pages.json
verified-at: 2026-12-15
verified-by: human-review-gate
---

# SPEC：页面清单（Web / 小程序）

## Web 端（Vue 3 + Element Plus）

侧边菜单由 `frontend/src/config/menu.ts` 按角色驱动；路由角色门在 `frontend/src/router/index.ts`，
越权渲染 403 页（不静默跳看板），未匹配路径渲染 404 页。
页面主标题带 `data-page-heading`，路由切换后焦点移到 h1（可访问性）。

| 编号 | 路径 | 页面文件 | ADMIN | TEACHER | STUDENT |
| --- | --- | --- | :-: | :-: | :-: |
| PG-01 | `/login` | `LoginView.vue` | 匿名 | 匿名 | 匿名 |
| PG-02 | `/dashboard` | `DashboardView.vue` | ✓ | ✓ | ✓ |
| PG-03 | `/students` | `StudentView.vue` | ✓ | ✓ | — |
| PG-04 | `/students/{id}` | `StudentDetailView.vue` | ✓ | ✓ | — |
| PG-04 | `/students/me` | `StudentDetailView.vue`（selfOnly） | — | — | ✓ |
| PG-06 | `/classes` | `ClazzView.vue` | ✓ | ✓ | — |
| PG-07 | `/classes/{id}` | `ClazzDetailView.vue` | ✓ | ✓ | — |
| — | `/teachers` | `TeacherView.vue` | ✓ | — | — |
| PG-08 | `/courses` | `CourseView.vue` | ✓ | ✓ | — |
| PG-11 | `/courses/{id}/enrollments` | `CourseEnrollmentsView.vue` | ✓ | ✓ | — |
| PG-10 | `/enrollment` | `EnrollmentView.vue` | — | — | ✓ |
| PG-12 | `/scores` | `ScoreView.vue` | ✓ | ✓ | — |
| PG-16 | `/scores/stats` | `ScoreStatsView.vue` | ✓ | ✓ | — |
| PG-15 | `/my/scores` | `MyScoresView.vue` | — | — | ✓ |
| PG-18 | `/attendance` | `AttendanceView.vue` | ✓ | ✓ | — |
| PG-17 | `/attendance/take` | `AttendanceTakeView.vue` | ✓ | ✓ | — |
| — | `/my/attendance` | `MyAttendanceView.vue` | — | — | ✓ |
| PG-19 | `/leaves` | `LeaveView.vue` | ✓ | ✓ | — |
| PG-20 | `/my/leaves` | `MyLeaveView.vue` | — | — | ✓ |
| PG-21 | `/announcements` | `AnnouncementView.vue` | ✓ | ✓ | ✓ |
| PG-22 | `/announcements/{id}` | `AnnouncementDetailView.vue` | ✓ | ✓ | ✓ |
| PG-23 | `/accounts` | `AccountView.vue` | ✓ | — | — |
| PG-24 | `/profile` | `ProfileView.vue` | ✓ | ✓ | ✓ |
| — | `/403` | `ForbiddenView.vue` | 匿名 | 匿名 | 匿名 |
| PG-25 | 未匹配 | `NotFoundView.vue` | 匿名 | 匿名 | 匿名 |

菜单项数（`menu.ts` 注释口径）：管理员 12 / 教师 10 / 学生 7（含个人中心）。
二级页面（点名、成绩统计、选课名单、学生档案）以父级菜单高亮 + 页内入口进入。

### 前端工程约定

| 主题 | 位置 |
| --- | --- |
| 接口封装与 401 处理 | `src/api/request.ts`（`sms_token` / `sms_user`，401 清会话后带 redirect 回登录） |
| 列表页复用 | `src/composables/useListPage.ts` |
| 通用组件 | `AsyncBlock` / `TableEmpty` / `StatCard` / `BaseChart` / `ChartCard` / `FormDialog` / `ImportDialog` / `PageHeader` |
| 字典与展示常量 | `src/utils/constants.ts`、`src/utils/format.ts` |
| 可访问性辅助 | `src/utils/a11y.ts` |

## 小程序端（uni-app / mp-weixin）

| 页面 | 路径 | 说明 |
| --- | --- | --- |
| 登录 | `pages/login/index` | 免验证码登录（`/api/auth/miniapp/login`） |
| 考勤 | `pages/attendance/index` | tabBar，下拉刷新 |
| 成绩 | `pages/score/index` | tabBar，下拉刷新 |
| 课表 | `pages/course/index` | tabBar，下拉刷新 |
| 个人中心 | `pages/profile/index` | 退出登录 |

- tabBar：考勤 / 成绩 / 课表；全局标题「学生助手」。
- 会话存储：`miniapp/src/store/session.ts`；请求封装：`miniapp/src/api/request.ts`。
- 分页每页 10 条（需求 NFR-4：单页 ≤ 20）。
