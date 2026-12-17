---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source-commit: 6e87acf
appendix: 2026-12-17 §6（宿舍管理增量，draft，待人工审核）
mode: 模式一（回填）
verified-at: 2026-12-15
verified-by: human-review-gate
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

---

## 6. 增量（2026-12-17）：宿舍管理文档

> 本节由 `ai-project-doc-init` 于 2026-12-17 **追加**；第 1–5 节为 2026-12-15 人工 verified 基线，
> 内容未改写。触发来源：宿舍管理功能（`issue-1797427356440523722`，代码提交 `d877edd`）。

### 6.1 扫描结论

| 项 | 结论 |
| --- | --- |
| 触发模式 | 模式二（沉淀）：把已实现的宿舍域沉淀为文档 |
| 变更范围 | 新增 5 张表、30 个 `/api/dorm/**` 接口、3 个 Web 页面、2 个架构决策、3 条经验 |
| 权限 | 宿舍全部接口类级 `@RequireRole(ADMIN)`；前端菜单 / 路由 `roles: [ADMIN]` |
| 既有 verified 文档 | 未改写任何原子文件；仅在本索引 / 本报告**追加**指针与清单 |
| 业务代码 | 未修改（`src/`、`pom.xml`、`docker-compose.yml` 只读） |

### 6.2 本次新增文件（12 个）

| # | 文件 | status | 说明 |
| --- | --- | --- | --- |
| 1 | `docs/prd/PRD-002-dorm-management.md` | needs-review | 宿舍需求摘要；AC-1 编号复用口径待产品确认 |
| 2 | `docs/specs/SPEC-dorm-data.md` | draft | 5 张表字段、状态码、7 条不变量 SQL、历史读模型 |
| 3 | `docs/specs/SPEC-dorm-api.md` | draft | 30 个接口、DTO / VO、44 条错误文案、学生删除保护 |
| 4 | `docs/specs/SPEC-dorm-pages.md` | draft | 3 个页面、菜单分组、路由角色门、交互与可访问性 |
| 5 | `docs/flows/FLOW-dorm-assignment.md` | draft | 分配 / 退宿 / 历史；锁顺序、自动撤销在途申请 |
| 6 | `docs/flows/FLOW-dorm-transfer.md` | draft | 调宿四态流转、审批副作用、审计字段语义 |
| 7 | `docs/decisions/ADR-0006-dorm-active-occupancy-unique-key.md` | draft | 在住 / 待审批活跃记录生成列唯一索引 |
| 8 | `docs/decisions/ADR-0007-dorm-lock-order-and-read-committed.md` | draft | 固定锁顺序 + READ COMMITTED 防超卖 |
| 9 | `docs/learnings/lessons/LESSON-dorm-capacity-oversell.md` | draft | 真实 MySQL 并发超卖复现与修复 |
| 10 | `docs/learnings/lessons/LESSON-dorm-history-deleted-join.md` | draft | 历史视图过滤维度表 `deleted` 导致空白 |
| 11 | `docs/learnings/lessons/LESSON-dorm-menu-children.md` | draft | 扁平菜单改二级分组的三处联动 |
| 12 | `docs/runbooks/RUNBOOK-dorm-schema-upgrade.md` | draft | 旧库升级、幂等验证、回滚与常见问题 |

### 6.3 本次追加修改的既有文件

| 文件 | 修改方式 |
| --- | --- |
| `docs/PROJECT_MAP.md` | 仅追加 K 段（宿舍管理指针与计数变化，134 行，仍 ≤200）；A–J 段原文未改 |
| `docs/STRUCTURE_REPORT.md` | 仅追加本节；第 1–5 节原文未改 |

### 6.4 需人工 review 的 draft 清单

| 文件 / 项 | 待确认点 |
| --- | --- |
| `PRD-002`（needs-review） | **Q-01**：任务书 AC-1「停用后编号可复用」与实现 / ADR-0004 / 人工确认 C-01「仅逻辑删除后复用」冲突；需产品书面确认或修订 AC 措辞 |
| `SPEC-dorm-pages.md` | 「管理员菜单 12 → 15」与既有 verified `SPEC-pages.md` 的计数漂移（F-05）；本轮未改该文件，需审核时合并 |
| `ADR-0006` / `ADR-0007` | 决策依据来自代码、设计文档与测试报告反推；需架构负责人确认表述与长期有效性 |
| `RUNBOOK-dorm-schema-upgrade.md` | 回滚中的 `DROP TABLE` 仅适用于确认无数据 / 已备份场景；生产需按实际发布流程复核 |
| `LESSON-dorm-*` | 经验条目来自本轮评审 / 测试证据；需确认是否作为团队长期知识 |

### 6.5 本轮发现的遗留事项（不在本节点修复）

| 编号 | 级别 | 事项 | 建议 |
| --- | --- | --- | --- |
| Q-01 | 产品决策 | 停用编号是否复用口径冲突 | 产品书面确认；代码无需改动 |
| D-06 | 低 | 停用楼栋下的房间在「房间与床位」页不可达 | 评估是否允许下拉包含停用楼栋，或文档提示先启用 |
| F-05 | 低（文档） | `SPEC-pages.md` 菜单计数与 `menu.ts` 漂移 | 人工审核时合并 |
| AC-22 | 证据缺失 | 未做 NVDA / VoiceOver 人工读屏，未测 Firefox / Safari | 有环境时补人工可访问性与跨浏览器验收 |
| — | 观察 | 前端无 vitest / jest 与快照基线；Playwright 脚本未入库 | 评估纳入 CI |

### 6.6 合规性自检（本节增量）

| 铁律 | 执行情况 |
| --- | --- |
| 只追加不重写 | ✅ 新增原子文件；既有 verified 原子文档零改动；索引 / 报告仅追加章节 |
| AI 产出一律 draft | ✅ 12 个新文件：11 个 `status: draft` + 1 个 `status: needs-review` |
| docs 只有一个根 | ✅ 全部位于仓库根 `docs/` |
| 拿不准标 needs-review | ✅ PRD-002（Q-01）与遗留事项明确标注 |
| 不改业务代码 | ✅ 未修改 `src/`、`pom.xml`、`docker-compose.yml` |

待人工审核：12 个 draft（11 draft + 1 needs-review）。

