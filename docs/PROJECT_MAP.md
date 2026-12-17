---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source-commit: 6e87acf
appendix: 2026-12-17 K 段（宿舍管理 draft 指针，待人工审核）
scope: 仓库根，指向 docs/ 下各原子文件
verified-at: 2026-12-15
verified-by: human-review-gate
---

# 项目地图 —— 学生管理系统（mystudent）

> 本文件是**索引**，只放指针与一句话结论，不放大段正文。细节一律点进对应原子文件。
> 全文 ≤200 行；新增内容优先落到被指向的原子文件里，本文件只加/改指针行。

## A. 技术栈与运行时

| 层 | 技术 / 版本 | 入口文件 |
| --- | --- | --- |
| 后端 | Java 17 · Spring Boot 3（web / validation / data-redis）· MyBatis-Plus · MySQL 8 · Redis 6 | `backend/pom.xml`、`backend/src/main/java/com/example/student/StudentApplication.java` |
| 认证 | jjwt（无状态 JWT）· spring-security-crypto（BCrypt）· Redis 令牌黑名单 | [specs/SPEC-auth.md](specs/SPEC-auth.md) |
| 其它后端库 | springdoc-openapi 2.3.0（Swagger UI）、Apache POI（Excel 导入导出） | `backend/pom.xml` |
| Web 前端 | Vue 3 · Vite 5 · TypeScript 5.4 · Element Plus 2.7 · Pinia · vue-router 4 · ECharts 5 | `frontend/package.json` |
| 小程序端 | uni-app 3.0（mp-weixin 目标）· Vue 3；页面：登录 / 考勤 / 成绩 / 课表 / 个人中心 | `miniapp/package.json`、`miniapp/src/pages.json` |
| 编排 | docker compose：backend + frontend 两容器；MySQL / Redis 为宿主机外部实例 | `docker-compose.yml` |
| 端口 | 后端 8080（容器内 expose）· 前端 8088（`WEB_PORT` 默认 8088）· 宿主机 MySQL 3307 / Redis 6379 | `docker-compose.yml` |
| 测试 | 后端 `mvn test`（H2 + 内存 Redis 替身）· 前端 `npm run build`（vue-tsc + vite build） | [runbooks/RUNBOOK-local-dev.md](runbooks/RUNBOOK-local-dev.md) |

## B. 后端模块（`backend/src/main/java/com/example/student`）

| 包 | 职责 | 代表文件 |
| --- | --- | --- |
| `config` | 启动装配、CORS、拦截器注册、初始化数据、OpenAPI、Jackson 时间格式 | `WebConfig.java`、`DataInitializer.java` |
| `security` | JWT、鉴权/授权拦截器、`@RequireRole`、数据范围 `DataScope`、`UserContext` | `AuthInterceptor.java`、`AuthorizationInterceptor.java` |
| `controller` | 13 个 REST 控制器，统一前缀 `/api/**` | 见 [specs/SPEC-api.md](specs/SPEC-api.md) |
| `service` | 业务规则与数据范围强制（授权不只在前端） | `ScoreService`、`AttendanceService`、`LeaveService` |
| `mapper` / `entity` / `dto` | MyBatis-Plus 持久层、表实体、出入参 | `backend/src/main/resources/db/schema.sql` |
| `util` | 字典、Excel、GPA、成绩计算 | `util/GpaCalc.java`、`util/ScoreCalc.java` |

## C. 前端页面与路由

- 路由表与角色门：`frontend/src/router/index.ts`（PG-01..PG-25 对齐，未匹配走 404，越权走 403）
- 侧边菜单由角色配置驱动：`frontend/src/config/menu.ts`
- 页面清单、每个页面的角色与数据口径 → [specs/SPEC-pages.md](specs/SPEC-pages.md)
- 小程序页面与 tabBar：`miniapp/src/pages.json`；接口封装 `miniapp/src/api/*`

## D. 关键口径（唯一来源以服务端为准）

| 口径 | 定义 | 出处 |
| --- | --- | --- |
| 出勤率 | 应到 = 出勤+迟到+请假+缺勤；出勤率 =（出勤+迟到）/ 应到；无数据返回 `null`（前端显示「—」） | `AttendanceService` |
| 学生总数 / 班级人数 | 未删除 且 学籍状态 ∈ {在读, 休学} | `StudentService`、`DashboardService` |
| 及格线 | 60 分 | `frontend/src/utils/constants.ts`、`util/ScoreCalc` |
| 成绩统计 | 均分 2 位小数；及格率 1 位小数；分段 0-59/60-69/70-79/80-89/90-100；排名降序并列同名次 | `ScoreService` |
| GPA | 4.0 制、按学分加权、2 位小数 | `util/GpaCalc.java` |
| 学籍状态 | 1 在读 / 2 休学 / 3 毕业 | `entity/Student`、`schema.sql` |
| 考勤状态 | 1 出勤 / 2 迟到 / 3 请假 / 4 缺勤 | `schema.sql`、`miniapp/src/utils/constants.ts` |
| 请假状态 | 0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销 | `LeaveService`、`frontend/src/views/LeaveView.vue` |
| 角色 | ADMIN / TEACHER / STUDENT | `frontend/src/config/roles.ts`、`sys_user.role` |
| 响应结构 | `{code, message, data}`，`code=0` 成功；409 = 业务规则拒绝 | `GlobalExceptionHandler` |
| 分页 | 默认 10 条，单页上限 100 条 | `MybatisPlusConfig` |

## E. 端到端流程

| 流程 | 文件 |
| --- | --- |
| 登录（Web 验证码 / 小程序免验证码） | [flows/FLOW-login.md](flows/FLOW-login.md) |
| 选课 | [flows/FLOW-enrollment.md](flows/FLOW-enrollment.md) |
| 考勤点名 | [flows/FLOW-attendance.md](flows/FLOW-attendance.md) |
| 请假审批（含与考勤联动） | [flows/FLOW-leave.md](flows/FLOW-leave.md) |

## F. 架构决策（ADR）

| 编号 | 决策 | 文件 |
| --- | --- | --- |
| ADR-0001 | 前端 nginx 单端口反代 `/api/` 到后端容器 | [decisions/ADR-0001-nginx-reverse-proxy.md](decisions/ADR-0001-nginx-reverse-proxy.md) |
| ADR-0002 | MySQL / Redis 走宿主机外部实例，compose 不自带 | [decisions/ADR-0002-external-db-redis.md](decisions/ADR-0002-external-db-redis.md) |
| ADR-0003 | 无状态 JWT + Redis 黑名单实现登出/改密失效 | [decisions/ADR-0003-stateless-jwt-redis-blacklist.md](decisions/ADR-0003-stateless-jwt-redis-blacklist.md) |
| ADR-0004 | 逻辑删除 + 生成列唯一索引，允许编号复用 | [decisions/ADR-0004-logical-delete-unique-index.md](decisions/ADR-0004-logical-delete-unique-index.md) |
| ADR-0005 | 小程序端独立登录通道与 touristappid | [decisions/ADR-0005-miniapp-login-appid.md](decisions/ADR-0005-miniapp-login-appid.md) |

## G. 运维手册

| 场景 | 文件 |
| --- | --- |
| 本地开发启动 | [runbooks/RUNBOOK-local-dev.md](runbooks/RUNBOOK-local-dev.md) |
| Docker 部署与验收 | [DEPLOY-MACOS.md](DEPLOY-MACOS.md)（既有） |
| 升级发版与回滚 | [runbooks/RUNBOOK-release.md](runbooks/RUNBOOK-release.md) |

## H. 需求文档

| 文档 | 文件 |
| --- | --- |
| 产品需求（功能清单与验收口径摘要） | [prd/PRD-001-student-management.md](prd/PRD-001-student-management.md) |

## I. 经验与坑（一个坑一个文件）

- [learnings/lessons/LESSON-leave-status-code.md](learnings/lessons/LESSON-leave-status-code.md) —— 请假状态码前后端不一致导致审批按钮不可用
- [learnings/lessons/LESSON-datetime-format.md](learnings/lessons/LESSON-datetime-format.md) —— `LocalDateTime` 入参格式导致 400
- [learnings/lessons/LESSON-interceptor-exclude-path.md](learnings/lessons/LESSON-interceptor-exclude-path.md) —— 新增匿名接口必须同步加拦截器排除，否则恒 401
- [learnings/lessons/LESSON-miniapp-nav-guard.md](learnings/lessons/LESSON-miniapp-nav-guard.md) —— 小程序冷启动与空值口径

## J. 待人工确认（needs-review）

见 [STRUCTURE_REPORT.md](STRUCTURE_REPORT.md) 的 draft / needs-review 清单。

## K. 2026-12-17 增量：宿舍管理（draft，待人工审核）

> 本节为 AI 文档节点**追加**的指针；A–J 段为 2026-12-15 人工 verified 基线，未改写。
> 指向的文件均为 `status: draft`（PRD-002 为 `needs-review`），需人工审核后才可合并为 verified。
> 现状计数以本段为准：数据表 13 → 18（+5）；后端 Controller 13 → 18（+5）；
> Web 命名路由 22 → 25（+3）；ADMIN 菜单叶子 12 → 15（+3，顶层条目 13）。

| 类型 | 指针 |
| --- | --- |
| 需求 | [prd/PRD-002-dorm-management.md](prd/PRD-002-dorm-management.md)（needs-review，Q-01 待产品确认） |
| 数据模型 | [specs/SPEC-dorm-data.md](specs/SPEC-dorm-data.md) —— 5 张表、状态码、不变量 SQL |
| 接口 | [specs/SPEC-dorm-api.md](specs/SPEC-dorm-api.md) —— 30 个 `/api/dorm/**` 接口与错误码 |
| 页面 | [specs/SPEC-dorm-pages.md](specs/SPEC-dorm-pages.md) —— 3 个页面、菜单分组、路由角色门 |
| 流程 | [flows/FLOW-dorm-assignment.md](flows/FLOW-dorm-assignment.md)、[flows/FLOW-dorm-transfer.md](flows/FLOW-dorm-transfer.md) |
| 决策 | [decisions/ADR-0006-dorm-active-occupancy-unique-key.md](decisions/ADR-0006-dorm-active-occupancy-unique-key.md)（活跃记录唯一键）、[decisions/ADR-0007-dorm-lock-order-and-read-committed.md](decisions/ADR-0007-dorm-lock-order-and-read-committed.md)（锁顺序 + READ COMMITTED） |
| 运维 | [runbooks/RUNBOOK-dorm-schema-upgrade.md](runbooks/RUNBOOK-dorm-schema-upgrade.md) —— 旧库升级、验证与回滚 |
| 复盘 | [learnings/lessons/LESSON-dorm-capacity-oversell.md](learnings/lessons/LESSON-dorm-capacity-oversell.md)、[LESSON-dorm-history-deleted-join.md](learnings/lessons/LESSON-dorm-history-deleted-join.md)、[LESSON-dorm-menu-children.md](learnings/lessons/LESSON-dorm-menu-children.md) |
| 报告 | [STRUCTURE_REPORT.md](STRUCTURE_REPORT.md) §6（2026-12-17 增量） |

宿舍关键口径补充：

| 口径 | 定义 | 出处 |
| --- | --- | --- |
| 宿舍权限 | `/api/dorm/**` 类级 `@RequireRole(ADMIN)`；TEACHER / STUDENT body `code=403` | 5 个 `Dorm*Controller` |
| 楼栋 / 房间 / 床位状态 | 1/0；1/0/2；0/1/2 | `DormConstants`、`utils/constants.ts` |
| 住宿 / 调宿状态 | 1/2/3；0/1/2/3 | `DormConstants`、`SPEC-dorm-data.md` §3 |
| 床位标签 | `bedLabel = 楼栋编号-房号-床号`（如 `B01-101-1`） | `DormViewAssembler` |
| 编号唯一 | 仅未删除记录参与；停用仍占编号（Q-01） | `schema.sql` 生成列索引、ADR-0006 |
