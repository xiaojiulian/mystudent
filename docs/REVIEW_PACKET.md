---
status: review-packet
generated-by: docs-node-1
---

# 文档审核包 — mystudent

> 生成时间：2026-12-15 12:59:06　|　审核人请在「待我确认」点开本文件逐条审核。
> 审核要点：反推内容是否补原文、needs-review 项是否决断、代码不一致是否另开 issue。
> 要改正文：打开本 run「工作区」Tab 的 VS Code 直接编辑对应原子文件，改完回弹窗点通过。

## 待审清单

| 状态 | 文件 |
| --- | --- |
| draft | PROJECT_MAP.md |
| draft | STRUCTURE_REPORT.md |
| draft | decisions/ADR-0001-nginx-reverse-proxy.md |
| draft | decisions/ADR-0002-external-db-redis.md |
| draft | decisions/ADR-0003-stateless-jwt-redis-blacklist.md |
| draft | decisions/ADR-0004-logical-delete-unique-index.md |
| needs-review | decisions/ADR-0005-miniapp-login-appid.md |
| draft | flows/FLOW-attendance.md |
| draft | flows/FLOW-enrollment.md |
| draft | flows/FLOW-leave.md |
| draft | flows/FLOW-login.md |
| draft | learnings/lessons/LESSON-datetime-format.md |
| draft | learnings/lessons/LESSON-interceptor-exclude-path.md |
| draft | learnings/lessons/LESSON-leave-status-code.md |
| draft | learnings/lessons/LESSON-miniapp-nav-guard.md |
| draft | prd/PRD-001-student-management.md |
| draft | runbooks/RUNBOOK-local-dev.md |
| draft | runbooks/RUNBOOK-release.md |
| draft | specs/SPEC-api.md |
| draft | specs/SPEC-auth.md |
| draft | specs/SPEC-pages.md |

---

## 文档全文

### PROJECT_MAP.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source-commit: 6e87acf
scope: 仓库根，指向 docs/ 下各原子文件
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
```

### STRUCTURE_REPORT.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source-commit: 6e87acf
mode: 模式一（回填）
---

# STRUCTURE_REPORT：本次文档补齐清单

## 1. 扫描结论

| 项 | 结论 |
| --- | --- |
| 触发模式 | 模式一（回填）。原因：仓库无 `docs/PROJECT_MAP.md`，`docs/` 下仅有 `DEPLOY-MACOS.md` |
| 技术栈 | 后端 Java 17 / Spring Boot 3 / MyBatis-Plus / MySQL 8 / Redis 6；前端 Vue 3 + Vite + Element Plus；小程序 uni-app（mp-weixin） |
| 后端规模 | 13 个 Controller、142 个 Java 文件（含测试）、14 张表 |
| 前端规模 | 25 个路由页面（PG-01..PG-25）+ 8 个通用组件 |
| 小程序 | 5 个页面（登录 / 考勤 / 成绩 / 课表 / 个人中心） |
| docs 根 | 仓库根 `docs/` 唯一（符合铁律） |
| 既有文档 | `docs/DEPLOY-MACOS.md` 保持原样，未改动 |

## 2. 本次新增文件

| 文件 | 说明 |
| --- | --- |
| `docs/PROJECT_MAP.md` | 索引（103 行，≤200 行），A–J 段指针 |
| `docs/prd/PRD-001-student-management.md` | 需求摘要（按已实现行为反推） |
| `docs/specs/SPEC-api.md` | 接口清单：13 个控制器 + 小程序接口 + 角色门 |
| `docs/specs/SPEC-pages.md` | Web 25 个页面角色矩阵 + 小程序页面 |
| `docs/specs/SPEC-auth.md` | JWT 模型、校验链路、匿名白名单、数据范围、初始化账号 |
| `docs/flows/FLOW-login.md` | Web 验证码登录 / 小程序免验证码登录 / 登出改密 |
| `docs/flows/FLOW-enrollment.md` | 选课：窗口 / 容量 / 冲突 / 年级，行锁 + 唯一索引 |
| `docs/flows/FLOW-attendance.md` | 点名与统计口径、与请假联动 |
| `docs/flows/FLOW-leave.md` | 请假状态机 0/1/2/3 与审批链路 |
| `docs/decisions/ADR-0001-nginx-reverse-proxy.md` | 单端口反代 `/api/` |
| `docs/decisions/ADR-0002-external-db-redis.md` | 外部 MySQL / Redis |
| `docs/decisions/ADR-0003-stateless-jwt-redis-blacklist.md` | 无状态 JWT + 黑名单 |
| `docs/decisions/ADR-0004-logical-delete-unique-index.md` | 逻辑删除 + 生成列唯一索引 |
| `docs/decisions/ADR-0005-miniapp-login-appid.md` | 小程序登录通道与 touristappid |
| `docs/runbooks/RUNBOOK-local-dev.md` | 本地启动 / 测试 / 常见问题 |
| `docs/runbooks/RUNBOOK-release.md` | 发版、DDL 变更、回滚、故障速查 |
| `docs/learnings/lessons/LESSON-leave-status-code.md` | 请假状态码前后端不一致 |
| `docs/learnings/lessons/LESSON-datetime-format.md` | `LocalDateTime` 入参 400 |
| `docs/learnings/lessons/LESSON-interceptor-exclude-path.md` | 匿名接口漏排除 → 恒 401 |
| `docs/learnings/lessons/LESSON-miniapp-nav-guard.md` | 小程序冷启动守卫与筛选状态 |

## 3. 未改动 / 未覆盖

- `docs/DEPLOY-MACOS.md`：既有且完整，仅在 RUNBOOK 中引用，**未改写**。
- 业务规则的具体编号原文（FR/BR/AC 全量）：仓库内无源文件，只在代码注释中出现，未编造。
- 数据库 ER 图：未生成（需要人工确认是否需要图形化产物）。

## 4. 需人工 review 的 draft 清单

### 4.1 内容为反推、需补原文

| 文件 | 待确认点 |
| --- | --- |
| `docs/prd/PRD-001-student-management.md` | 需求原文（design.md v2.0）不在仓库；本文按已实现行为反推 |
| `docs/decisions/ADR-0005-miniapp-login-appid.md` | 状态标 `needs-review`：touristappid 是否长期方案、是否规划 code2session、风控阈值是否为最终值 |
| `docs/decisions/ADR-0001/0002/0003/0004` | 决策依据为代码与提交历史反推，需架构负责人确认表述 |

### 4.2 发现的代码不一致（建议单独提 issue）

| 位置 | 问题 | 建议 |
| --- | --- | --- |
| `frontend/src/config/roles.ts` 顶部注释 | 注释称「后端仅初始化 ADMIN/TEACHER，STUDENT 待开通」，但 `DataInitializer` 已创建 `student01`（STUDENT 角色） | 更新注释，避免误导 |
| `docs/DEPLOY-MACOS.md` 与 `README.md` | 部署端口描述不完全一致（README 说访问 `http://localhost`，compose 默认 `WEB_PORT=8088`） | 核对默认端口口径后统一 |
| `backend/src/test/resources/db/h2-schema.sql` 与 `db/schema.sql` | 两份必须手工同步，无自动化校验 | 考虑加一条测试或脚本对比表结构 |

### 4.3 待补充文档（本次未做）

1. 数据库表结构说明（ER / 字段口径），目前只在 `schema.sql` 与实体类。
2. 权限矩阵的完整版（接口 × 角色），`SPEC-api.md` 只标注了显式 `@RequireRole` 的接口，
   「登录即可访问」的接口其数据范围在 service 层，需逐一核对。
3. 前端组件库说明（8 个通用组件的 props / 事件）。

## 5. 合规性自检

| 铁律 | 执行情况 |
| --- | --- |
| 只追加不重写 | ✅ 未修改任何既有文件（含 `DEPLOY-MACOS.md`、`README.md`） |
| AI 产出一律 draft | ✅ 全部文件 front-matter `status: draft`（ADR-0005 为 `needs-review`） |
| docs 只有一个根 | ✅ 全部位于仓库根 `docs/` |
| 拿不准标 needs-review | ✅ PRD 与 ADR-0005 明确标注，不猜不编造 |
```

### decisions/ADR-0001-nginx-reverse-proxy.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0001
---

# ADR-0001：前端 nginx 单端口反代 `/api/` 到后端容器

## 状态

draft（待人工 review）—— 依据 `frontend/nginx.conf`、`docker-compose.yml`、提交 `d6a2e42`「修改访问端口」与 `7c8c6df`「Update Dockerfile front port」推定。

## 背景

前后端分离部署，若不反代，浏览器需要跨域访问后端，且对外暴露两个端口（8080 与前端端口），
CORS、Cookie、证书都要分别处理。

## 决策

前端镜像内置 nginx，监听 8088：

- `location /api/` → `proxy_pass http://backend:8080`（compose 服务名直连，不经宿主机）
- `location /` → `try_files $uri $uri/ /index.html`（SPA history 路由回退）
- `/assets/` 30 天 immutable 缓存；其余 `no-cache`
- 生产环境对 `/v3/api-docs`、`/swagger-ui` 返回 404，关闭接口文档公开访问

对外只发布一个端口：`${WEB_PORT:-8088}:8088`。

## 后果

正面：
- 同源部署，前端用相对路径 `/api`，无跨域；CORS 只用于本地开发（`CORS_ORIGINS` 默认 `localhost:5173`）。
- 后端 8080 只在 compose 网络内 `expose`，不映射到宿主机。

代价 / 注意：
- 前端静态资源更新后需要重建镜像；nginx 的 `proxy_read_timeout 60s` 对长请求是硬约束。
- 切换端口必须同时改 `nginx.conf` 的 `listen`、Dockerfile 暴露端口和 compose 映射，三处任一漏改就会 404/连不上（见提交 `d6a2e42`、`7c8c6df`）。

## 相关

- `frontend/nginx.conf`
- `docker-compose.yml`（frontend 服务）
- [ADR-0002](ADR-0002-external-db-redis.md)
```

### decisions/ADR-0002-external-db-redis.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0002
---

# ADR-0002：MySQL / Redis 使用宿主机外部实例，compose 不自带

## 状态

draft（待人工 review）—— 依据提交 `df508da`「refactor: 改为连接宿主机独立运行的 MySQL 8 与 Redis 6」、
`docker-compose.yml` 注释、`application.yml` 数据源配置。

## 背景

早期 compose 自带 MySQL / Redis 容器；macOS + Docker Desktop 场景下，用户机器上通常已有长期运行的
MySQL 8（3307）与 Redis 6（6379），再起一份容器会带来数据双份、端口冲突、备份对象不清的问题。

## 决策

compose 只编排 `backend` 与 `frontend` 两个服务：

- MySQL：`jdbc:mysql://host.docker.internal:3307/mystudent?...`，库需预先存在
- Redis：`host.docker.internal:6379`，无密码则 `REDIS_PASSWORD` 留空
- Linux 需显式 `extra_hosts: host.docker.internal:host-gateway`；Docker Desktop（macOS）自带
- 密码与 `JWT_SECRET` **无内置默认值**，缺失时启动失败（避免静默弱口令）
- Hikari `initialization-fail-timeout: 60000`：给容器启动时连接外部库的宽限

## 后果

正面：
- 数据只有一份，备份/恢复对象明确（见 `docs/DEPLOY-MACOS.md` §5.3）。
- compose 重建不丢数据。

代价 / 注意：
- 部署前置条件变多：库必须先建、外部实例必须可达（`DEPLOY-MACOS.md` §4.2.1/§4.2.2 有验证步骤）。
- 表结构由后端 `spring.sql.init.mode=always` 跑 `db/schema.sql` 维护，**不建库**（`CREATE DATABASE` 需手工执行）。
- 升级时重启后端即会重跑 `schema.sql`，该脚本必须保持幂等（`IF NOT EXISTS` / 条件式 DDL）。

## 相关

- `docker-compose.yml`、`backend/src/main/resources/application.yml`
- `docs/DEPLOY-MACOS.md`
- [ADR-0001](ADR-0001-nginx-reverse-proxy.md)
```

### decisions/ADR-0003-stateless-jwt-redis-blacklist.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0003
---

# ADR-0003：无状态 JWT + Redis 黑名单实现登出与改密失效

## 状态

draft（待人工 review）—— 依据 `security/JwtUtil.java`、`security/AuthInterceptor.java`、`service/impl/AuthServiceImpl.java`。

## 背景

需要无状态、可水平扩展的登录态；同时必须支持「退出登录」与「修改密码后旧 Token 立即失效」——
纯 JWT 无法主动吊销。

## 决策

- 签发：HS256，claims 含 `uid / role / realName / refId`，有效期 `JWT_EXPIRATION_MINUTES`（默认 120 分钟）。
- 校验：`AuthInterceptor` 验签 + 验有效期 + 查 Redis 黑名单 `auth:blacklist:<token>`。
- 吊销：退出登录、修改密码时把当前 Token 写入黑名单，TTL 设为 Token 剩余有效期（至自然过期）。
- 用户信息随 Token 携带，请求内通过 `UserContext` 读取，避免每请求查库。

## 后果

正面：
- 服务端无会话状态，除 Redis 黑名单外可任意扩容。
- 登出/改密能立即生效，不需要等 Token 过期。

代价 / 注意：
- Redis 不可用时鉴权整体不可用（强依赖），生产必须高可用。
- Token 内 `role` 是签发时的快照：角色被管理员变更后，旧 Token 仍按旧角色放行，直到过期或重新登录。
- 黑名单是「逐 Token」写入，登出量大时 Redis 键会增多，依赖 TTL 自动清理。

## 相关

- `backend/src/main/java/com/example/student/security/JwtUtil.java`
- `backend/src/main/java/com/example/student/security/AuthInterceptor.java`
- [SPEC-auth.md](../specs/SPEC-auth.md)
```

### decisions/ADR-0004-logical-delete-unique-index.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0004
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
```

### decisions/ADR-0005-miniapp-login-appid.md

```markdown
---
status: needs-review
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0005
---

# ADR-0005：小程序端独立登录通道与 `touristappid`

## 状态

needs-review —— 代码事实可确认；「为何选 touristappid」属推断，需人工确认后改 verified。

## 背景

小程序端（uni-app / mp-weixin）面向学生，只做只读查询（考勤 / 成绩 / 课表）。
Web 登录带图形验证码，小程序无法复用验证码交互；且本期交付形态是
微信开发者工具「不校验合法域名」下的预览版，不做真机发布。

## 决策（代码事实）

- 新增免验证码登录接口 `POST /api/auth/miniapp/login`（`MiniAuthService`），匿名可达：
  `WebConfig` 的拦截器排除列表已显式加入该路径。
- 风控不建表，状态全存 Redis：`auth:miniapp:fail:*`，阈值 `app.miniapp.login.max-failures=5`、
  `lock-minutes=10`、`fail-window-minutes=10`。
- 该通道仅作用于小程序登录，不改动 Web 登录行为。
- `miniapp/src/manifest.json` 中 `mp-weixin.appid = "touristappid"`，顶层 `appid` 为空。
- 课程数据走独立接口 `GET /api/miniapp/courses/mine`（仅 STUDENT）。

## 待确认（needs-review）

1. `touristappid` 是开发者工具「游客模式」专用值——正式发布是否需替换为真实 AppID 与后台配置合法域名？
2. 小程序当前只做账号密码登录，**未接入**微信 `code2session`（无 openid 换取逻辑）；是否为后续规划？
3. 风控阈值 5 次 / 10 分钟锁定 10 分钟是否为运营最终确认值？

## 后果

正面：
- 小程序无需验证码 UI，交互链路短；风控独立，不影响 Web。
- 免发布形态下可直接演示。

代价 / 注意：
- 与 Web 相比少一层图形验证码，安全性依赖「失败计数 + 锁定」兜底。
- 若换真实 AppID 发布，需同步配置微信后台合法域名、修改 `manifest.json`。

## 相关

- `backend/src/main/java/com/example/student/service/MiniAuthService.java`
- `backend/src/main/java/com/example/student/controller/AuthController.java`、`MiniAppCourseController.java`
- `backend/src/main/java/com/example/student/config/WebConfig.java`
- `miniapp/README.md`、`miniapp/src/manifest.json`
```

### flows/FLOW-attendance.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: service/impl/AttendanceServiceImpl.java · controller/AttendanceController.java · docs/README（统计口径）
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
```

### flows/FLOW-enrollment.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: service/impl/EnrollmentServiceImpl.java · controller/EnrollmentController.java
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
```

### flows/FLOW-leave.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: service/impl/LeaveServiceImpl.java · controller/LeaveController.java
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
```

### flows/FLOW-login.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: security/AuthInterceptor.java · service/impl/AuthServiceImpl.java · service/impl/MiniAuthServiceImpl.java
---

# FLOW：登录（Web / 小程序）

## Web 登录

```
浏览器                     后端
  │  GET /api/auth/captcha   │  生成验证码图，答案存 Redis（300s）
  │ ───────────────────────► │
  │ ◄─────────────────────── │  {data: {key, image}}
  │  POST /api/auth/login    │
  │  {username,password,     │  ① 校验验证码（一次性，用后即删）
  │   captchaKey, captcha}   │  ② 账号存在且 enabled
  │ ───────────────────────► │  ③ BCrypt 校验密码
  │                          │  ④ 签发 HS256 JWT（uid/role/refId/…）
  │ ◄─────────────────────── │  {token, user}
  │  存 localStorage.sms_token + sms_user
  │  路由守卫按 meta.roles 校验角色；不符 → /403
```

失败口径：
- 验证码错误 / 过期 → 业务错误码提示，需重新取图。
- 账号停用 → 拒绝登录。
- 连续 401（Token 过期或被加入黑名单）→ 清会话 + 带 `redirect` 回 `/login`。

## 小程序登录（免验证码）

```
小程序                              后端
  │ GET /api/auth/miniapp/login      │  匿名可达（WebConfig 已排除拦截）
  │ (账号密码)                        │  风控计数：10 分钟窗口内失败 5 次 → 锁定 10 分钟
  │ ───────────────────────────────► │
  │ ◄─────────────────────────────── │  {token, user}
  │ 存 uni storage（store/session.ts）│
```

冷启动：有 token 先走会话校验，失败则回登录页；页面数据空值统一走 `StateBlock`。

## 登出与改密

- `POST /api/auth/logout` → Token 写 Redis `auth:blacklist:<token>`，TTL 至自然过期。
- `PUT /api/auth/password` → 改密成功后同样把当前 Token 加入黑名单，强制重新登录。

## 涉及文件

| 环节 | 文件 |
| --- | --- |
| 拦截器 | `backend/.../security/AuthInterceptor.java`、`AuthorizationInterceptor.java` |
| Token | `backend/.../security/JwtUtil.java` |
| Web 登录页 | `frontend/src/views/LoginView.vue`、`frontend/src/store/user.ts`、`frontend/src/api/request.ts` |
| 小程序登录页 | `miniapp/src/pages/login/index.vue`、`miniapp/src/api/auth.ts` |
```

### learnings/lessons/LESSON-datetime-format.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: 提交 7e1e23e · backend/.../config/JacksonConfig.java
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
```

### learnings/lessons/LESSON-interceptor-exclude-path.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: backend/.../config/WebConfig.java 注释 · controller/AuthController.java
---

# LESSON：新增匿名接口必须同步加拦截器排除，否则恒 401

## 现象

小程序登录接口上线后，`POST /api/auth/miniapp/login` 一直返回 **401「未登录或登录已过期」**，
但账号密码是对的，接口里也没有任何鉴权代码。

## 根因

`AuthInterceptor` 注册在 `/api/**` 上，只排除了 `/api/auth/login`、`/api/auth/captcha`、`/error`。
新增的 `/api/auth/miniapp/login` 没进排除列表 → 请求进入拦截器时没有 Token，
在进入 Controller **之前**就被拦掉。

代码注释里专门写了这句警示：

> 小程序登录通道：匿名可达（漏加此路径将导致该接口恒 401）

## 修复

在 `WebConfig.addInterceptors` 的 `excludePathPatterns` 中显式加入该路径。
对应的集成测试 `MiniAppIntegrationTest` 覆盖了匿名登录链路。

## 教训（可复用）

1. **鉴权拦截器是「默认拒绝」**：任何新增的匿名接口（回调、健康检查、登录通道）都必须改 `WebConfig`。
2. 401 出现在 Controller 断点之前 → 先查拦截器排除列表，不要查业务代码。
3. 新增匿名接口必须同时补一条「不带 Token 也能通」的集成测试，否则回归时没人会发现。

## 相关

- `backend/src/main/java/com/example/student/config/WebConfig.java`
- `backend/src/main/java/com/example/student/security/AuthInterceptor.java`
- `backend/src/test/java/com/example/student/integration/MiniAppIntegrationTest.java`
- [SPEC-auth.md](../../specs/SPEC-auth.md)
```

### learnings/lessons/LESSON-leave-status-code.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: 提交 4501ee0 · frontend/src/views/LeaveView.vue · backend/.../LeaveServiceImpl.java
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
```

### learnings/lessons/LESSON-miniapp-nav-guard.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: 提交 49da167 / 04bd697 · miniapp/src/App.vue · miniapp/src/utils/navigate.ts · miniapp/src/pages/attendance/index.vue
---

# LESSON：小程序冷启动守卫与前端筛选状态不一致

## 背景

小程序没有 vue-router，没有 `router.beforeEach`，也没有 URL 承载查询条件。
这两点各带来一类问题。

## 坑一：冷启动 / 后台切回时的登录守卫

**现象**：从后台切回小程序，或 401 后连续跳登录页，甚至跳不过去。

**根因与对策**（`utils/navigate.ts` + `App.vue`）：

小程序里做登录守卫需要**三处冗余**，缺一不可：

| 位置 | 作用 |
| --- | --- |
| `App.vue` 的 `onLaunch` | 从本地存储恢复会话（必须先于首个页面 `onShow`） |
| `uni.addInterceptor('navigateTo'…)` 全局导航拦截 | 拦截所有跳转 |
| 业务页 `onShow` 的 `ensureLoggedIn()` | 页面级兜底 |

另外用**一次性 `redirecting` 标志**防止 401 → 跳登录 → 再次 401 的死循环，
并在 `onShow` / 登录页 `onShow` 复位该标志，避免标志卡死后再也跳不动。

**教训**：「只在首页判断是否登录」在小程序里不成立；冷启动、切后台回来、页面栈恢复走的是不同路径。

## 坑二：日期范围校验与筛选状态不一致

**现象**（提交 `04bd697`）：修改日期范围后，汇总卡片与明细列表口径不一致，
有时还会带着错误的区间发请求。

**根因**：校验只做在「点击查询」的入口，而分页加载 / 下拉刷新走了另一条路径，
分别用 `rangeParams()` 取值；筛选状态（`start` / `end`）与「已生效的查询条件」是同一份 ref，
校验失败时请求仍可能带着半截条件发出。

**修复**：抽 `rangeParams()` 作为**唯一取参入口**；校验不通过时设置行内错误 `rangeError`
并**直接阻止请求**（不静默忽略）；分页加载与查询共用同一组参数。

**教训**：
1. 列表页的「筛选条件」与「已生效查询条件」要区分开，分页不能读当前输入值。
2. 校验必须拦在发请求之前，而不是发完之后提示。

## 相关

- `miniapp/src/App.vue`、`miniapp/src/utils/navigate.ts`、`miniapp/src/store/session.ts`
- `miniapp/src/pages/attendance/index.vue`
- [FLOW-login.md](../../flows/FLOW-login.md)
```

### prd/PRD-001-student-management.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: README.md（功能说明 / 统计口径 / 安全约定）· 代码内引用的 FR/BR/AC 编号
note: 仓库内无独立 PRD 源文件；本文按「已实现行为」反推，需求原文需人工补充
---

# PRD-001：学生管理系统（现状反推摘要）

> ⚠️ 本文是**按已实现行为反推**的需求摘要，不是原始需求文档。
> 代码注释中引用了 `FR-*` / `BR-*` / `AC-*` / `D-*` 等编号，但对应的需求原文（含 design.md v2.0）
> 不在本仓库内，需人工补齐后把本文改为 verified。

## 1. 目标

面向学校教务场景的学生管理系统，覆盖学籍、班级、课程、选课、成绩、考勤、请假、公告与看板，
三个角色：**管理员**（全校）、**教师**（所授课程 / 所辖班级）、**学生**（本人）。
提供 Web 端与微信小程序端（学生只读查询）。

## 2. 角色与核心诉求

| 角色 | 核心诉求 | 不可做 |
| --- | --- | --- |
| 管理员 | 管全部数据、管账号、删数据 | — |
| 教师 | 管所授课程的成绩与考勤、审批所辖班级请假 | 删除数据、跨范围查看 |
| 学生 | 查本人成绩 / 考勤 / 课表、选课、提交请假 | 查看他人数据、进入管理页 |

## 3. 功能清单（已实现）

| 域 | 能力 | 对应页面 |
| --- | --- | --- |
| 认证 | 验证码 + JWT 登录、退出、改密；小程序免验证码登录 | PG-01 |
| 账号 | 账号 CRUD、启停、角色分配与档案绑定、重置密码 | PG-23 |
| 学籍 | 分页检索、增删改、本人档案、Excel 导入（模板 + 逐行校验）/ 导出 | PG-03/04 |
| 教师 | 分页检索、增删改；存在关联课程时禁止删除 | — |
| 班级 | 分页检索、增删改、班主任绑定、分班 / 调班、班级名单 | PG-06/07 |
| 课程 | 分页检索（学期 / 教师 / 类型）、增删改、容量与选课窗口、开放年级、上课时间多段 | PG-08 |
| 选课 | 可选课程（含不可选原因）、选课 / 退课、容量 / 窗口 / 冲突 / 年级校验、选课名单 | PG-10/11 |
| 成绩 | 录入与修改（变更留痕）、删除、个人成绩单、统计、本人成绩与 GPA、批量导入 | PG-12/15/16 |
| 考勤 | 按课程 / 日期点名、记录查询、个人与班级统计 | PG-17/18 |
| 请假 | 学生提交 / 撤销、教师审批、通过后与考勤联动 | PG-19/20 |
| 公告 | 发布 / 编辑 / 撤回、列表与详情、已读标记与已读统计 | PG-21/22 |
| 看板 | 概览指标（按角色限定范围）、成绩分段、班级人数、入学年份趋势、课程类型占比 | PG-02 |
| 小程序 | 考勤 / 成绩 / 课表只读 + 个人中心 | miniapp 5 页 |

## 4. 关键业务规则（BR / AC，代码可验证）

| 编号 | 规则 |
| --- | --- |
| BR-3 | 及格线 60 分 |
| BR-8 | 选课受容量、选课窗口、时间冲突、开放年级约束，违反返回 409 |
| BR-11 | 成绩等级用「文字 + 颜色」双通道表达（可访问性） |
| AC-B5 | 选课并发以行锁 + 生效唯一索引兜底，已选数不超容量 |
| D-3 | 学生只能访问本人档案（`/students/me`，selfOnly） |
| D-12 | 有 Token 但无用户信息时清会话回登录，避免 403 回环 |

统计口径与数据字典见 [../PROJECT_MAP.md](../PROJECT_MAP.md) 的 D 段。

## 5. 非功能要求（已落地部分）

| 类别 | 现状 |
| --- | --- |
| 安全 | BCrypt 存密码、接口不返回密码、日志不打印明文；授权在服务层强制；删除仅管理员 |
| 会话 | 无状态 JWT + Redis 黑名单，登出 / 改密立即失效（[ADR-0003](../decisions/ADR-0003-stateless-jwt-redis-blacklist.md)） |
| 数据 | 逻辑删除，删除学生不连带删历史；生效唯一索引允许编号复用（[ADR-0004](../decisions/ADR-0004-logical-delete-unique-index.md)） |
| 可用性 / 可访问性 | 路由切换焦点移到 h1；越权渲染 403、未匹配 404；表单错误行内提示 |
| 性能 | 分页默认 10、上限 100；导入文件 ≤5MB |
| 部署 | 单端口反代（[ADR-0001](../decisions/ADR-0001-nginx-reverse-proxy.md)）、外部 MySQL/Redis（[ADR-0002](../decisions/ADR-0002-external-db-redis.md)） |

## 6. 待人工补充（needs-review）

1. 需求原文（design.md v2.0、FR/BR 全量列表）不在仓库，需确认来源后归档到 `docs/prd/`。
2. 学籍状态「毕业」是否参与学生总数统计？当前口径只含「在读 / 休学」。
3. GPA 换算表以校方口径为准，当前实现是否已与教务确认？
4. 小程序仅做只读查询，是否规划写入能力（如在线请假）？
5. 成绩导入的重复策略（覆盖 / 拒绝）是否有明确业务约定？

## 7. 验收视角（最小回归集）

见 [../runbooks/RUNBOOK-release.md](../runbooks/RUNBOOK-release.md) §3 与 §4。
```

### runbooks/RUNBOOK-local-dev.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: README.md 快速开始 · backend/src/main/resources/application.yml · miniapp/README.md
---

# RUNBOOK：本地开发

## 前置条件

| 依赖 | 版本 / 地址 |
| --- | --- |
| JDK | 17 |
| Maven | 3.9+ |
| Node.js | ≥ 18（小程序实测 v22.23.5） |
| MySQL 8 | `localhost:3307`，库 `mystudent` 需先创建 |
| Redis 6 | `localhost:6379` |

```bash
CREATE DATABASE mystudent DEFAULT CHARACTER SET utf8mb4;
```

## 启动后端

```bash
cd backend
export MYSQL_PASSWORD=你的数据库口令            # 必填，无默认值，缺失即启动失败
export JWT_SECRET=$(openssl rand -base64 48)   # 必填，≥ 32 字符
export MYSQL_URL='jdbc:mysql://localhost:3307/mystudent?sslMode=REQUIRED&serverTimezone=Asia/Shanghai'
export REDIS_HOST=localhost
mvn spring-boot:run
```

预期：
- 启动时执行 `src/main/resources/db/schema.sql`（幂等，可重复执行）。
- 表为空且 `INIT_DATA_ENABLED=true` 时写入演示数据：3 个角色账号、6 教师、6 班级、30 学生、10 门课程及部分成绩/选课。
- 接口文档 <http://localhost:8080/swagger-ui/index.html>，OpenAPI JSON `/v3/api-docs`。

## 启动前端

```bash
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173>；Vite 已把 `/api` 代理到 `http://localhost:8080`。

## 启动小程序

```bash
cd miniapp
npm install
npm run typecheck
npm run build:mp-weixin
```

产物在 `miniapp/dist/build/mp-weixin/`，用微信开发者工具导入，勾选「不校验合法域名」。
后端需在本机 8080 运行且已初始化演示数据。

## 演示账号（仅初始化时写入）

| 用户名 | 角色 | 默认口令 | 覆盖变量 |
| --- | --- | --- | --- |
| `admin` | 管理员 | `Admin@12345` | `INIT_ADMIN_PASSWORD` |
| `teacher01` | 教师 | `Teacher@12345` | `INIT_TEACHER_PASSWORD` |
| `student01` | 学生 | `Student@12345` | `INIT_STUDENT_PASSWORD` |

Web 登录需图形验证码（Redis 存 300 秒）。

## 测试

```bash
cd backend && mvn test          # 单元 + 集成（H2 内存库 + 内存 Redis 替身，无需外部依赖）
cd frontend && npm run build    # vue-tsc 类型检查 + vite 生产构建
cd miniapp && npm run typecheck
```

集成测试用 `backend/src/test/resources/db/h2-schema.sql`，与 `db/schema.sql` 等价（去掉 MySQL 专属 DDL）。
**改 `schema.sql` 必须同步改 `h2-schema.sql`。**

## 常见问题

| 现象 | 原因 / 处理 |
| --- | --- |
| 后端启动即失败，提示缺少 `MYSQL_PASSWORD` / `JWT_SECRET` | 这两个变量无默认值，必须显式导出 |
| 启动 60 秒后连接池超时 | 外部 MySQL 不可达或未就绪（Hikari `initialization-fail-timeout=60000`） |
| 前端 401 后不断跳登录 | 检查 `store/user.ts` 与 `api/request.ts` 的 401 处理是否被绕过 |
| 小程序请求全部 401 | 检查后端 `WebConfig` 是否排除了 `/api/auth/miniapp/login` |
```

### runbooks/RUNBOOK-release.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: docs/DEPLOY-MACOS.md §5 · docker-compose.yml
---

# RUNBOOK：升级发版与回滚

> 部署前置、环境变量含义、验收清单见既有文档 [../DEPLOY-MACOS.md](../DEPLOY-MACOS.md)。本文件只讲「改完代码怎么上、上坏了怎么退」。

## 1. 常规发版

```bash
git pull
docker compose up -d --build backend frontend   # 只重建改动过的服务
docker image prune -f                            # 清理旧镜像层
```

只改前端 → 只重建 `frontend`；只改后端 → 只重建 `backend`。

## 2. 数据库结构变更

`db/schema.sql` 同时承担两个角色：

- 新建库：完整建表脚本（`CREATE TABLE IF NOT EXISTS`）
- 旧库升级：**幂等升级脚本**，末尾用 `information_schema` 判断后动态 `ALTER TABLE`

```bash
# 旧库升级：重启后端即可（spring.sql.init.mode=always 重跑 schema.sql，重复执行不报错）
docker compose up -d --build backend

# 核对升级结果
mysql -h 127.0.0.1 -P 3307 -u root -p --ssl mystudent -e "SHOW TABLES; SHOW COLUMNS FROM course;"
```

> ⚠️ 旧库若存在重复的学号 / 班级编号 / 工号 / 课程编号（历史脏数据），新增「生效唯一索引」会失败。
> 必须先人工去重再升级。

**改动清单必须三处同步**：
1. `backend/src/main/resources/db/schema.sql`（MySQL）
2. `backend/src/test/resources/db/h2-schema.sql`（H2 等价脚本，否则 `mvn test` 挂）
3. 对应的 `entity` / `dto` / `vo`

## 3. 发版前门禁

```bash
cd backend && mvn test          # 必须全绿
cd frontend && npm run build    # vue-tsc 无错 + 构建成功
cd miniapp && npm run typecheck
```

## 4. 发版后验证

按 [../DEPLOY-MACOS.md](../DEPLOY-MACOS.md) §4.4 与 §10 验收清单执行，最小集：

1. `docker compose ps` 两容器 healthy
2. 访问 `http://localhost:<WEB_PORT>` 能打开登录页
3. 三个演示账号各登录一次，进入看板
4. 学生端 `/api/leaves/me`、`/api/scores/me` 返回 200 且仅本人数据
5. 若动了接口文档开关，确认 `/swagger-ui.html` 按预期 404 或可访问

## 5. 回滚

```bash
git log --oneline -10
git checkout <上一个稳定提交>
docker compose up -d --build backend frontend
```

注意：
- **数据库不回滚**。`schema.sql` 只做增量（加表 / 加列 / 加索引），回滚代码不影响已加的列；
  若本次发版做了不兼容的 DDL（删列、改类型），必须用上一步的备份恢复（见 DEPLOY §5.3）。
- 前端是静态资源，回滚只需重建镜像。
- Token 不受影响；若回滚版本不识别新 claim，需提示用户重新登录。

## 6. 故障速查

| 现象 | 排查 |
| --- | --- |
| 后端重启失败，日志报连接池超时 | 外部 MySQL / Redis 不可达；`docker compose logs backend` |
| 页面 502 | nginx 反代到 `backend:8080` 失败，后端未 healthy |
| 页面 404（刷新子路由） | nginx `try_files` 被改坏 |
| 接口文档暴露 | 检查 nginx 的 `/v3/api-docs`、`/swagger-ui` 是否仍 `return 404` |
| 前端调接口 401 但 Token 有效 | Redis 黑名单误命中 / Redis 不可用 |
```

### specs/SPEC-api.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: backend/src/main/java/com/example/student/controller/*.java · config/WebConfig.java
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
```

### specs/SPEC-auth.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: security/*.java · service/AuthService.java · config/WebConfig.java
---

# SPEC：认证与授权

## 1. 令牌模型

- 算法：HS256（jjwt 0.12.x），密钥来自 `app.jwt.secret`（环境变量 `JWT_SECRET`，≥32 字符，缺失即启动失败）。
- 有效期：`app.jwt.expiration-minutes`（默认 120 分钟）。
- Claims：`sub`=用户名、`uid`、`role`、`realName`、`refId`（教师为 teacherId、学生为 studentId、管理员为空）。
- 传递方式：`Authorization` 头；`OPTIONS` 预检直接放行。

## 2. 校验链路

```
请求 → AuthInterceptor(/api/**)
        ├─ 无 Token / 解析失败 / 命中 Redis 黑名单 → 401
        └─ 成功 → UserContext.set(UserInfoVO)
     → AuthorizationInterceptor（读 @RequireRole）
        └─ 角色不符 → 403
     → Controller → Service（DataScope 再次收窄数据范围）
```

- Redis 键：`auth:blacklist:<token>`，退出登录 / 修改密码时写入，TTL 到 Token 自然过期。
- `UserContext` 在 `afterCompletion` 清理，避免线程复用串号。

## 3. 匿名接口白名单

`/api/auth/login`、`/api/auth/captcha`、`/api/auth/miniapp/login`、`/error`。
**新增匿名接口必须同步在 `WebConfig` 排除**，否则恒 401（见 lessons）。

## 4. 角色与数据范围

| 角色 | 数据范围 |
| --- | --- |
| ADMIN | 全校数据；删除类操作仅管理员可执行（`UserContext.requireAdmin()`） |
| TEACHER | 所授课程、所辖班级范围内的数据 |
| STUDENT | 仅本人（`/me` 系列接口与 selfOnly 页面） |

前端菜单/路由隐藏只影响可见性，**授权以服务层为准**。

## 5. 登录方式

### 5.1 Web 登录（账号密码 + 图形验证码）

1. `GET /api/auth/captcha` 取验证码（Redis 存 300 秒）。
2. `POST /api/auth/login` 提交账号、密码、验证码；密码 BCrypt 校验。
3. 返回 JWT；前端存 `localStorage.sms_token`。

### 5.2 小程序登录（免验证码）

- `POST /api/auth/miniapp/login`，匿名可达。
- 风控：`app.miniapp.login.max-failures=5`，`lock-minutes=10`，`fail-window-minutes=10`。
- 风控仅作用于该接口，不改动 Web 登录行为。

## 6. 失败响应

| 场景 | code | 前端处理 |
| --- | --- | --- |
| 未登录 / Token 过期 / 黑名单 | 401 | 清会话 → 带 `redirect` 回登录（不整页刷新、不死循环） |
| 角色不符 | 403 | 渲染 403 页；「返回看板」不造成 403 回环 |
| 参数校验失败 | 400 | 表单内提示 |
| 业务规则拒绝 | 409 | 页面按 code 分支提示 |
| 不存在 | 404 | 区块错误态 |

## 7. 账号初始化（`DataInitializer`，`INIT_DATA_ENABLED=true` 时）

| 账号 | 角色 | 初始口令环境变量 |
| --- | --- | --- |
| `admin` | ADMIN | `INIT_ADMIN_PASSWORD`（默认 Admin@12345） |
| `teacher01` | TEACHER | `INIT_TEACHER_PASSWORD`（默认 Teacher@12345） |
| `student01` | STUDENT | `INIT_STUDENT_PASSWORD`（默认 Student@12345） |

口令仅以 BCrypt 密文入库，代码与日志不打印明文；生产必须用环境变量覆盖。
```

### specs/SPEC-pages.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: frontend/src/router/index.ts · frontend/src/config/menu.ts · miniapp/src/pages.json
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
```

