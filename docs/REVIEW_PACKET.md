---
status: review-packet
generated-by: docs-node-1
---

# 文档审核包 — mystudent

> 生成时间：2026-12-17 04:59:00　|　审核人请在「待我确认」点开本文件逐条审核。
> 审核要点：反推内容是否补原文、needs-review 项是否决断、代码不一致是否另开 issue。
> 要改正文：打开本 run「工作区」Tab 的 VS Code 直接编辑对应原子文件，改完回弹窗点通过。

## 待审清单

| 状态 | 文件 |
| --- | --- |
| needs-review | decisions/ADR-0005-miniapp-login-appid.md |
| draft | decisions/ADR-0006-dorm-active-occupancy-unique-key.md |
| draft | decisions/ADR-0007-dorm-lock-order-and-read-committed.md |
| draft | flows/FLOW-dorm-assignment.md |
| draft | flows/FLOW-dorm-transfer.md |
| draft | learnings/lessons/LESSON-dorm-capacity-oversell.md |
| draft | learnings/lessons/LESSON-dorm-history-deleted-join.md |
| draft | learnings/lessons/LESSON-dorm-menu-children.md |
| needs-review | prd/PRD-002-dorm-management.md |
| draft | runbooks/RUNBOOK-dorm-schema-upgrade.md |
| draft | specs/SPEC-dorm-api.md |
| draft | specs/SPEC-dorm-data.md |
| draft | specs/SPEC-dorm-pages.md |

---

## 文档全文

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

### decisions/ADR-0006-dorm-active-occupancy-unique-key.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/resources/db/schema.sql · service/impl/Dorm*ServiceImpl.java · design.md §5.5/§5.6/§5.9
adr: ADR-0006
scope: 宿舍域「同一学生 / 同一床位仅一条在住」「同一学生仅一条待审批」的数据库级约束
---

# ADR-0006：宿舍活跃记录用生成列唯一索引兜底

## 状态

draft（待人工 review）。

## 背景

宿舍域有三条业务不变量：

1. 同一学生同时只能有一条「在住」住宿记录。
2. 同一床位同时只能有一条「在住」住宿记录。
3. 同一学生同时只能有一条「待审批」调宿申请。

服务层可以在事务内先查后写，但并发下「先查后写」存在竞态：
两个请求可能同时查到「无在住」，随后都插入成功。
MySQL 又不支持带 `WHERE` 条件的部分唯一索引（partial index）。

[ADR-0004](ADR-0004-logical-delete-unique-index.md) 已确立
「逻辑删除 + 生成列唯一索引」的通用做法；本 ADR 把它扩展到宿舍的**状态相关**唯一性。

## 决策

在 `dorm_assignment` 与 `dorm_transfer_request` 上增加 STORED 生成列，
把「活跃记录的业务键」物化，已失效时置 `NULL`，再对生成列建唯一索引：

| 表 | 生成列 | 唯一索引 | 语义 |
| --- | --- | --- | --- |
| `dorm_assignment` | `active_student_key = IF(deleted=0 AND status=1, student_id, NULL)` | `uk_dorm_assignment_student_active` | 同一学生仅一条在住 |
| `dorm_assignment` | `active_bed_key = IF(deleted=0 AND status=1, bed_id, NULL)` | `uk_dorm_assignment_bed_active` | 同一床位仅一条在住 |
| `dorm_transfer_request` | `active_pending_student_key = IF(deleted=0 AND status=0, student_id, NULL)` | `uk_dorm_transfer_pending_student` | 同一学生仅一条待审批 |

配套做法：

- 服务层仍先做友好校验并返回可读 409；
- 数据库唯一索引作为并发下的最终防线；
- `DuplicateKeyException` 由 `GlobalExceptionHandler` 统一转
  `409 数据已存在或与现有记录冲突`；
- 状态流转（退宿 `1→2`、调出 `1→3`、审批 `0→1/2/3`）会自动让生成列变 `NULL`，
  释放唯一键，无需手工清理；
- 逻辑删除同样让生成列变 `NULL`。

## 选择理由

- **竞态由数据库消除**：不依赖应用层分布式锁，也不引入新中间件。
- **与既有 ADR-0004 一致**：同一套生成列 + 唯一索引模式，团队认知成本低。
- **历史记录不受限**：唯一键只作用于活跃行；同一学生可以有多条历史住宿记录、
  多条已处理调宿申请。
- **幂等修复可行**：旧库升级可按 `information_schema` 条件式添加列与索引。

## 代价与注意

1. **依赖 MySQL 生成列（STORED）**。H2 测试库需在
   `src/test/resources/db/h2-schema.sql` 维护等价约束，两份脚本必须同步。
2. **更新顺序有要求**：调宿通过时必须先把原住宿记录置 `3`，再插入新在住记录；
   否则会撞「学生唯一在住」索引。退宿同理。
3. **状态码即约束条件**：`status=1` 写死在生成列里；若未来新增「在住」类状态，
   必须同步修改生成列与索引。
4. **不能靠删除历史来复用**：历史记录保留，活跃键靠状态释放，不靠物理删除。
5. 生成列对业务代码不可见（实体不映射），排查冲突时需直接查库。

## 被否决的方案

| 方案 | 否决原因 |
| --- | --- |
| 仅服务层「先查后插」 | 并发下可写入两条在住；测试已用真实 MySQL 复现竞态 |
| 应用层 Redis 分布式锁 | 引入新中间件与锁失效风险，超出本期约束 |
| 物理删除失效记录 | 破坏历史追溯，与 ADR-0004 冲突 |
| 触发器维护唯一标记表 | 复杂度高、迁移困难，无必要 |

## 相关

- [ADR-0004：逻辑删除 + 生成列唯一索引](ADR-0004-logical-delete-unique-index.md)
- [ADR-0007：固定锁顺序 + READ COMMITTED](ADR-0007-dorm-lock-order-and-read-committed.md)
- [SPEC-dorm-data.md](../specs/SPEC-dorm-data.md)
- `backend/src/main/resources/db/schema.sql`（宿舍建表与旧库升级）
```

### decisions/ADR-0007-dorm-lock-order-and-read-committed.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: service/impl/Dorm*ServiceImpl.java · mapper/Dorm*Mapper.java · test/.../DormTransactionIsolationTest.java · design.md §7.6
adr: ADR-0007
scope: 宿舍写路径的事务隔离级别、加锁顺序与并发不超卖
---

# ADR-0007：宿舍写路径固定锁顺序 + READ COMMITTED

## 状态

draft（待人工 review）。

## 背景

宿舍分配、退宿、调宿审批都是「读状态 → 判断 → 写多张表」的复合操作，并发下有两个风险：

1. **容量超卖**：房间 `capacity=2`，3 个并发分配各自读到「已住 1」，都判断未满，
   最终住进 3 人。
2. **死锁**：分配锁 `student → building → room → bed`，调宿审批锁
   `transfer → assignment → building → room → bed`；不统一的顺序会交叉等待。

仓库原先大量使用 MyBatis-Plus 默认事务（MySQL 默认 REPEATABLE READ）。
在 RR 下，事务的快照在第一次一致性读时建立；**即使随后拿到了行锁，
普通 `COUNT(*)` 仍可能读到旧快照**，容量校验因此失效。
评审阶段用真实 MySQL 8.4 复现：修复前 3 并发可把容量 2 的房间住到 3 人。

## 决策

1. 宿舍所有写方法统一
   `@Transactional(isolation = Isolation.READ_COMMITTED)`：
   分配、退宿、楼栋 / 房间 / 床位增改、启停用、删除、调宿发起 / 通过 / 驳回 / 撤销。
2. 固定全局锁顺序（同类资源按 id 升序）：

   ```
   student → dorm_transfer_request → dorm_assignment → building → room → bed
   ```

   各操作实际顺序：

   | 操作 | 加锁顺序 |
   | --- | --- |
   | 分配 | student(id) → building → room → bed |
   | 退宿 | transfer(该学生待审批行，id 升序) → assignment(id) → room → bed |
   | 发起调宿 | 目标 building → room → bed（学生读取不加锁） |
   | 审批通过 | transfer(id) → assignment(id) → 源 / 目标 building(id 升序) → room(id 升序) → bed(id 升序) |
   | 楼栋编辑 / 启停用 / 删除 | building |
   | 房间编辑 / 启停用 / 删除 | building → room |
   | 床位新增 / 改号 / 启停用 / 删除 | room → bed |
   | 删除学生 | student(id) → 在住计数（不加锁） |

3. **先锁后读**：拿到楼栋 / 房间行锁后，再做容量、在住数、状态判断。
4. **条件更新**：占用床位用 `UPDATE ... WHERE id=? AND status=0`；
   0 行 → 409 并回滚，不信任先前的读结果。
5. **唯一索引兜底**：跨房间的同学生 / 同床位并发由
   [ADR-0006](ADR-0006-dorm-active-occupancy-unique-key.md) 的生成列唯一索引拦截。
6. `DormTransactionIsolationTest` 静态断言：所有宿舍写方法必须标注 `READ_COMMITTED`，
   防止后续回退。

## 选择理由

- RR 下的「锁后仍读旧快照」是隐蔽缺陷，换隔离级别是最小、最直接的修复。
- 固定锁序把死锁概率降到可预期范围，且不引入分布式锁 / 新中间件。
- 条件更新与唯一索引形成双重防线；即使隔离级别被误改，也不会静默超卖。

## 代价与注意

1. `READ_COMMITTED` 会降低事务内的一致性读复用，但对短事务影响可接受。
2. 团队新增宿舍写接口时必须遵守同一隔离级别与锁序；代码评审需检查。
3. H2 单元测试不模拟并发，并发验收必须用真实 MySQL 脚本
   （环境外工装，未入库）；不变量 SQL 见 [SPEC-dorm-data.md](../specs/SPEC-dorm-data.md) §4。
4. 退宿释放床位使用**无条件**置 0（允许修复脏状态）；占用使用条件更新。
   这是有意的不对称，不是遗漏。
5. 锁顺序一旦调整，必须同步更新本 ADR、`FLOW-dorm-*` 与设计文档 §7.6。

## 被否决的方案

| 方案 | 否决原因 |
| --- | --- |
| 保持 RR，容量判断改加锁读 | 需把所有 `COUNT(*)` 改成 `FOR UPDATE`，漏改一处即失效，且锁范围更大 |
| 悲观锁整张房间表 / 全局锁 | 吞吐差，影响无关房间 |
| 乐观锁版本号重试 | 需改表结构与前端错误处理，收益低于隔离级别方案 |
| 仅依赖唯一索引 | 无法约束 `occupied <= capacity`（容量不是唯一键） |

## 相关

- [ADR-0006：活跃记录生成列唯一索引](ADR-0006-dorm-active-occupancy-unique-key.md)
- [LESSON-dorm-capacity-oversell](../learnings/lessons/LESSON-dorm-capacity-oversell.md)
- [FLOW-dorm-assignment](../flows/FLOW-dorm-assignment.md)、[FLOW-dorm-transfer](../flows/FLOW-dorm-transfer.md)
- `backend/src/test/java/com/example/student/service/impl/DormTransactionIsolationTest.java`
```

### flows/FLOW-dorm-assignment.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: service/impl/DormAssignmentServiceImpl.java · controller/DormAssignmentController.java · mapper/DormAssignmentMapper.java
scope: 宿舍分配 / 退宿 / 住宿历史（含并发锁与学生删除保护）
---

# FLOW：宿舍分配与退宿

## 1. 状态机

床位（`dorm_bed.status`）：

```
0 空闲 ──分配成功──► 1 已占用 ──退宿 / 调出──► 0 空闲
0 空闲 ──管理端设为维修──► 2 维修停用 ──管理端恢复──► 0 空闲
```

住宿记录（`dorm_assignment.status`）：

```
1 在住 ──退宿──► 2 已退宿
1 在住 ──调宿通过──► 3 已调出
```

约束：同一学生同时只能有一条 `status=1`；同一床位同时只能有一条 `status=1`
（生成列唯一索引兜底，见 [ADR-0006](../decisions/ADR-0006-dorm-active-occupancy-unique-key.md)）。

## 2. 分配 `POST /api/dorm/assignments`

入参：`{ studentId, bedId }`（`room_id` / `building_id` 由床位推导，客户端不传）。

### 2.1 事务与锁顺序

`@Transactional(isolation = READ_COMMITTED)`，锁顺序：

```
student(id) → building(id) → room(id) → bed(id)
```

`student` 行锁与「删除学生」互斥，保证不会出现「学生已删除但仍在住」。

### 2.2 校验顺序（全部在事务内、持锁后）

| # | 校验 | 失败 |
| --- | --- | --- |
| 1 | `student` 行存在（`FOR UPDATE`） | 404 学生不存在 |
| 2 | `student.status = 1` 在读 | 409 仅在读学生可分配宿舍 |
| 3 | 床位 / 房间 / 楼栋存在 | 404 |
| 4 | 床位 `status = 0` | 409 该床位已占用 / 该床位维修停用中 |
| 5 | 房间 `status = 1` 且楼栋 `status = 1` | 409 该房间已停用或维修中 / 该楼栋已停用 |
| 6 | `student.gender = room.gender` | 409 学生性别与房间性别不一致 |
| 7 | `countOccupied(room) < room.capacity` | 409 该房间床位已满 |
| 8 | 该学生无在住记录 | 409 该学生已有在住床位 |

### 2.3 成功副作用（同一事务）

1. 插入 `dorm_assignment`：`status=1`、`check_in_at=now`、
   `room_id/building_id` 由床位推导、`operator_id/operator_name` = 当前管理员。
2. 条件更新床位：`UPDATE dorm_bed SET status=1 WHERE id=? AND status=0`；
   0 行则 409「该床位已占用」并整体回滚。
3. 写 `log.info`：操作人 / 学生 / 床位。

### 2.4 并发说明

- 同一房间的并发分配因 `room` 行锁串行化，容量不超卖。
- 不同房间的并发分配仍可能同时通过步骤 8，由
  `uk_dorm_assignment_student_active` 兜底 → 409「数据已存在或与现有记录冲突」。
- 事务隔离级别必须为 `READ_COMMITTED`，否则锁后 `COUNT(*)` 可能读到旧快照。
  见 [ADR-0007](../decisions/ADR-0007-dorm-lock-order-and-read-committed.md)
  与 [LESSON-dorm-capacity-oversell](../learnings/lessons/LESSON-dorm-capacity-oversell.md)。

## 3. 退宿 `POST /api/dorm/assignments/{id}/checkout`

### 3.1 锁顺序与步骤

```
1. 无锁读住宿记录快照 → 取 studentId（不存在 404）
2. 锁该学生所有「待审批」调宿申请（按 id 升序，FOR UPDATE）
3. 锁住宿记录（FOR UPDATE）→ 状态必须为 1 在住，否则 409
4. 锁房间 → 锁床位
5. 住宿记录置 status=2、check_out_at=now
6. 床位无条件置 status=0（允许修复脏状态；在住记录是事实来源）
7. 同事务把步骤 2 锁到的待审批申请置 status=3 已撤销，
   写 approver_id/approver_name/approved_at（D-20 / R-17）
```

- 退宿不要求原因、不审批。
- 退宿后学生可再次分配；历史记录保留，活跃唯一键因 `status=2` 自动释放。
- 自动撤销在途申请，避免悬挂单长期占用「同一学生仅一条待审批」的唯一键，
  导致重新分配后无法再次发起调宿。

## 4. 学生删除保护 `DELETE /api/students/{id}`

`StudentServiceImpl#delete` 新增前置校验（唯一交叉改动）：

```
1. 锁 student 行（不存在 404）
2. countActiveByStudent(id) > 0 → 409「该学生仍在住，请先办理退宿」，不执行删除
3. 否则逻辑删除学生（removeById）
```

- 仅存在历史住宿记录（status=2/3）时允许删除学生；历史仍可查。
- 与分配共用 `student` 行锁，避免并发下产生「孤儿在住」。
- 学籍状态变化（休学 / 毕业 / 退学）**不会自动退宿**，需管理员人工办理（D-15a）。

## 5. 住宿历史

`GET /api/dorm/students/{studentId}/history`：

- 返回学生信息 + 全部住宿记录（含历史）+ 全部调宿申请。
- 存在性检查不过滤 `student.deleted`：仅物理不存在时 404；已逻辑删除学生仍返回历史，
  并标 `studentDeleted=true`。
- 历史读模型的维度表（student / clazz / building / room / bed）**不过滤 `deleted`**，
  否则逻辑删除后床位标签会变空，见
  [LESSON-dorm-history-deleted-join](../learnings/lessons/LESSON-dorm-history-deleted-join.md)。
- 历史记录不提供修改 / 删除接口；退宿与调出只改状态。

## 6. 分配页查询口径

| 接口 | 口径 |
| --- | --- |
| `GET /api/dorm/students/available` | 仅 `student.deleted=0 AND status=1`；keyword 匹配学号 / 姓名；`onlyUnassigned=true`（默认）时排除有在住记录的学生 |
| `GET /api/dorm/assignments?status=1` | 实时视图：学生 / 班级 / 楼栋 / 房间 / 床位均过滤 `deleted=0` |
| `GET /api/dorm/assignments?status=2/3` 或不传 | 历史视图：维度表不过滤 `deleted`，返回 `studentDeleted` 标记 |

## 7. 相关

- 接口参数与错误码：[SPEC-dorm-api.md](../specs/SPEC-dorm-api.md)
- 表结构与不变量：[SPEC-dorm-data.md](../specs/SPEC-dorm-data.md)
- 调宿流程：[FLOW-dorm-transfer.md](FLOW-dorm-transfer.md)
- 页面交互：[SPEC-dorm-pages.md](../specs/SPEC-dorm-pages.md)
- 涉及文件：`DormAssignmentServiceImpl`、`DormAssignmentController`、
  `DormAssignmentMapper`、`DormStudentMapper`、`StudentServiceImpl`、`DormAssignView.vue`
```

### flows/FLOW-dorm-transfer.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: service/impl/DormTransferServiceImpl.java · controller/DormTransferController.java · mapper/DormTransferRequestMapper.java
scope: 调宿申请的四态流转、审批副作用、锁顺序与历史追溯
---

# FLOW：调宿申请与审批

## 1. 状态机

```
0 待审批 ──approve──► 1 已通过  （原床位释放、新床位占用、新建在住记录）
   │
   ├──reject（意见必填）──► 2 已驳回  （不改床位）
   │
   └──cancel（仅待审批）──► 3 已撤销  （不改床位）
```

- 仅 `0 待审批` 可被处理；重复通过 / 驳回 / 撤销 → 409「该申请已处理」。
- 同一学生同时只能有一条 `0 待审批`（生成列唯一索引
  `uk_dorm_transfer_pending_student` 兜底，见
  [ADR-0006](../decisions/ADR-0006-dorm-active-occupancy-unique-key.md)）。
- 前端可操作性判断统一用 `DORM_TRANSFER_STATUS_VALUE.PENDING`，见
  [LESSON-leave-status-code](../learnings/lessons/LESSON-leave-status-code.md) 的历史教训。

## 2. 发起 `POST /api/dorm/transfers`

入参：`{ studentId, toBedId, reason }`；`from_bed_id` 由服务端按当前在住记录推导。

### 2.1 校验顺序

| # | 校验 | 失败 |
| --- | --- | --- |
| 1 | 学生存在 | 404 学生不存在 |
| 2 | `student.status = 1` 在读 | 409 学生当前非在读状态，无法调宿 |
| 3 | 该学生存在在住记录 | 409 该学生当前无在住床位 |
| 4 | 目标床位 ≠ 当前床位 | 409 目标床位与当前床位相同 |
| 5 | 目标床位 / 房间 / 楼栋存在 | 404 |
| 6 | 目标床位 `status=0`、房间 `status=1`、楼栋 `status=1` | 409 目标床位已被占用或不可用 / 该房间已停用或维修中 |
| 7 | 学生性别 = 目标房间性别 | 409 学生性别与房间性别不一致 |
| 8 | `countOccupied(目标房间) < capacity` | 409 该房间床位已满 |
| 9 | 该学生无待审批申请 | 409 该学生已有待审批的调宿申请 |

### 2.2 说明

- **目标床位不预占**：提交后仍可被别人分配，审批时二次校验。
- **满员房间内的同房间换床同样 409**：严格按 `occupied < capacity` 判断，
  不存在「净占用不变」例外（人工确认口径 B-2）。产品后果：满员房间换床需先退宿再分配。
- 发起时校验在读；**审批时不再复检学籍状态**，只要求学生仍持有 `from_bed_id` 的在住记录，
  避免休学学生的在途申请永久卡住（D-10）。
- 成功后写入 `status=0`、申请人快照、原因；返回申请 VO。

## 3. 审批通过 `POST /api/dorm/transfers/{id}/approve`

入参：`{ remark? }`（选填 ≤200）。`@Transactional(READ_COMMITTED)`。

### 3.1 锁顺序

```
transfer(id) → assignment(id) → building(id 升序) → room(id 升序) → bed(id 升序)
```

先锁申请单、再锁在住记录，与退宿保持同一全局顺序，避免死锁。

### 3.2 步骤

1. 锁申请单；不存在 404；状态非 `0` → 409 该申请已处理。
2. 学生存在（404）；不再校验学籍状态。
3. 锁该学生在住记录；必须存在且 `bedId = from_bed_id`，
   否则 409「学生当前住宿记录已变化，请重新发起申请」。
4. 锁源 / 目标楼栋、房间、床位（同类按 id 升序）。
5. 二次校验：目标 ≠ 源；目标床位空闲；目标房间 / 楼栋启用；性别匹配；房间未满。
   任一失败 → 409，且**无任何副作用**（事务回滚）。
6. 原住宿记录：`status=3 已调出`、`check_out_at=now`。
7. 原床位：释放为 `status=0`。
8. 目标床位：条件更新 `status=1 WHERE status=0`；0 行 → 409「目标床位已被占用或不可用」。
9. 新建在住记录：`status=1`、`check_in_at=now`、床位 / 房间 / 楼栋取目标、
   `operator` = 审批管理员。
10. 申请单：`status=1`、审批人快照、`approve_remark`、`approved_at=now`。

> 步骤 6 必须先于步骤 9：先把旧记录置为 `3` 释放「学生唯一在住」活跃键，再插入新记录，
> 否则会撞 `uk_dorm_assignment_student_active`。

## 4. 驳回 `POST /api/dorm/transfers/{id}/reject`

1. 锁申请单；不存在 404；非待审批 409。
2. `remark` 为空 → 400「请填写驳回意见」。
3. `status=2`、审批人快照、`approve_remark`、`approved_at` 写入。
4. **不改任何床位 / 住宿记录**。

## 5. 撤销 `POST /api/dorm/transfers/{id}/cancel`

1. 锁申请单；不存在 404；非待审批 409。
2. `status=3`、`approver_id/approver_name/approved_at` 记录「谁、何时撤销」。
3. `approve_remark` 保持为空；不改床位 / 住宿记录。

> 撤销复用审批人字段做审计，前端列标题统一为「操作人 / 操作时间」，
> 避免撤销行看起来「无审计」。

## 6. 历史追溯

- 申请单不物理删除；`approved_at` 等时间均由服务端生成。
- 调宿通过后，学生历史同时包含：
  - 原住宿记录（`status=3 已调出` + `check_out_at`）
  - 新住宿记录（`status=1 在住` + `check_in_at`）
  - 申请单（`status=1` + 审批意见）
- 列表 / 历史查询的维度表不过滤 `deleted`；主表 `deleted=0`。
- 退宿会自动把该学生在途待审批申请置为 `3 已撤销`（见
  [FLOW-dorm-assignment.md](FLOW-dorm-assignment.md) §3）。

## 7. 前端对应

`/dorm/transfers` 页面：新建申请（在住学生远程搜索 + 目标床位级联 + 原因计数）、
通过 / 驳回 / 撤销、详情弹窗；待审批行显示操作，其余状态只读。
详见 [SPEC-dorm-pages.md](../specs/SPEC-dorm-pages.md) §4。

## 8. 相关

- 接口与错误码：[SPEC-dorm-api.md](../specs/SPEC-dorm-api.md)
- 数据模型与不变量：[SPEC-dorm-data.md](../specs/SPEC-dorm-data.md)
- 并发决策：[ADR-0007](../decisions/ADR-0007-dorm-lock-order-and-read-committed.md)
- 涉及文件：`DormTransferServiceImpl`、`DormTransferController`、
  `DormTransferRequestMapper`、`DormTransferView.vue`、`api/dorm.ts`
```

### learnings/lessons/LESSON-dorm-capacity-oversell.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: 评审 D-03 / 测试报告 §7 · service/impl/Dorm*ServiceImpl.java · schema.sql
---

# LESSON：宿舍容量在 REPEATABLE READ 下被并发超卖

## 现象

房间容量 `capacity = 2`、当前已住 1 人时，3 个并发分配请求**全部成功**，
房间里住进 3 人；不变量 SQL「房间已住床位数 > 容量」查出 1 行。
单线程测试与 H2 测试全部通过，问题只在真实 MySQL 并发下出现。

## 根因

1. 写方法最初使用 MyBatis-Plus 默认事务，MySQL 默认隔离级别为 **REPEATABLE READ**。
2. 事务的一致性读快照在**第一次普通 SELECT** 时建立。
   即使之后对房间行加了 `FOR UPDATE`，随后的
   `SELECT COUNT(*) FROM dorm_bed WHERE room_id=? AND status=1`
   仍可能读到**旧快照**（已住 1），于是每个请求都判断「未满」。
3. 容量不是唯一键，数据库唯一索引无法兜底「已住数 ≤ capacity」。

## 修复

1. 宿舍所有写方法显式
   `@Transactional(isolation = Isolation.READ_COMMITTED)`，保证锁后的计数能读到最新已提交数据。
2. 在持锁后计数：分配 / 审批先锁 `building → room → bed`，再做容量与状态判断。
3. 占用床位使用条件更新：
   `UPDATE dorm_bed SET status=1 WHERE id=? AND status=0`；0 行即 409 回滚。
4. 增加静态守卫测试 `DormTransactionIsolationTest`，断言所有宿舍写方法都标注
   `READ_COMMITTED`，防止后续把隔离级别改回去。
5. 用真实 MySQL 复测：3 并发 → 2 成功 + 1 个 409，不变量查询 0 行。

决策记录见 [ADR-0007](../../decisions/ADR-0007-dorm-lock-order-and-read-committed.md)。

## 教训（可复用）

1. **「加了行锁」不等于「读到最新数据」**。RR 下锁后普通 SELECT 仍可能读快照；
   要么改 `READ_COMMITTED`，要么把计数改成加锁读。
2. **容量 / 配额类约束必须用「锁 + 最新计数 + 条件更新」三重保证**，
   唯一索引只能保证唯一性，保证不了上限。
3. **H2 单测与串行集成测试发现不了并发缺陷**。涉及容量的功能，验收必须用真实 MySQL
   并发脚本复跑，并配合不变量 SQL。
4. 评审标记为「中等级并发缺陷」时，不要只看代码是否「有锁」，要在真实数据库上复现。

## 相关

- [ADR-0007](../../decisions/ADR-0007-dorm-lock-order-and-read-committed.md)
- [FLOW-dorm-assignment](../../flows/FLOW-dorm-assignment.md)
- [SPEC-dorm-data](../../specs/SPEC-dorm-data.md) §4 不变量 SQL
- `backend/src/test/java/com/example/student/service/impl/DormTransactionIsolationTest.java`
```

### learnings/lessons/LESSON-dorm-history-deleted-join.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: mapper/DormAssignmentMapper.java · mapper/DormStudentMapper.java · mapper/DormTransferRequestMapper.java · DormViewAssembler.java
---

# LESSON：历史视图若过滤维度表 deleted，会显示空白床位 / 丢记录

## 现象

楼栋、房间、床位或学生被逻辑删除后，回查该学生的住宿历史：

- 床位标签 `bedLabel` 变成空白或只剩部分片段；
- 历史行看似「数据缺失」；
- 或整条历史记录直接消失。

实时列表却正常，因此问题容易被当成前端渲染 bug。

## 根因

宿舍历史查询需要 `JOIN` 多张维度表（`student`、`clazz`、`dorm_building`、
`dorm_room`、`dorm_bed`）。如果所有查询都统一写死 `deleted = 0`：

- 维度表逻辑删除后 → `INNER JOIN` 丢行，或 `LEFT JOIN` 取到 `NULL`；
- 而「历史」的语义本应是**当时的住宿事实**，不能因基础数据后来被删除而消失。

MyBatis-Plus 的 `@Select` 不会自动追加逻辑删除条件，手写 SQL 的过滤口径完全由人决定，
这正是两种视图容易混写的原因。

## 正确口径

| 视图 | 主表 | 维度表 |
| --- | --- | --- |
| 实时视图（在住列表、可选床位、房间网格） | `deleted=0` | `deleted=0` |
| 历史视图（住宿历史、调宿历史、已退宿 / 已调出列表） | `deleted=0` | **不过滤 `deleted`** |
| 学生历史存在性检查 | 不过滤 `deleted` | 不过滤 |

配套：

1. 历史 VO 带 `studentDeleted` 标记，前端在姓名旁标注「（已删除）」，避免用户以为数据坏了。
2. `/api/dorm/assignments?status=1` 走实时口径；`status=2/3` 或不传状态走历史口径。
3. 学生历史接口仅当学生**物理不存在**时返回 404；已逻辑删除学生仍返回历史。
4. `bedLabel` 由历史关联到的楼栋编号 / 房号 / 床号拼接，不依赖当前是否有效。

## 教训（可复用）

1. 只要功能包含「历史」「留痕」「审计」，就要显式区分实时视图与历史视图的删除过滤。
2. 手写 SQL 必须逐条检查 `deleted`：该带的带（实时），不该带的不带（历史）。
3. 历史记录不要存可变基础数据的展示字符串就完事，也不要仅靠实时拼接；
   两者要明确取舍并测试「基础数据删除后仍可读」。
4. 给历史 VO 增加「对象已删除」标记，比让字段静默为空更可诊断。

## 相关

- [SPEC-dorm-data](../../specs/SPEC-dorm-data.md) §5 读模型口径
- [FLOW-dorm-assignment](../../flows/FLOW-dorm-assignment.md) §5
- [ADR-0004](../../decisions/ADR-0004-logical-delete-unique-index.md)
- `DormAssignmentMapper#pageAssignments`、`#listByStudentHistory`、`DormStudentMapper`
```

### learnings/lessons/LESSON-dorm-menu-children.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: frontend/src/config/menu.ts · views/LayoutView.vue · router/index.ts · docs/specs/SPEC-pages.md
---

# LESSON：菜单从扁平改二级分组，三处会一起坏

## 现象

给侧边菜单增加「宿舍管理」分组（3 个子项）后，容易出现以下一种或多种问题：

- 分组渲染成空白，或子项串到别的菜单下；
- 子页面高亮不到对应菜单（`activeMenuPath` 返回父路径）；
- 非 ADMIN 仍能看到分组，或菜单项数量与文档对不上。

## 根因

原菜单是**一层** `MenuEntry[]`，`LayoutView` 只渲染 `el-menu-item`，相关函数也只按一层写：

1. `menusForRole` 只过滤父级 `roles`，不递归过滤 `children`；
2. `activeMenuPath` 只对顶层路径做最长前缀匹配，子项路径永远匹配不到；
3. `LayoutView` 没有 `el-sub-menu` 分支，也不展开分组；
4. 菜单项计数（管理员 12 / 教师 10 / 学生 7）写进了注释与 `SPEC-pages.md`，
   新增 3 个叶子后两处立刻漂移。

## 修复

1. `MenuEntry` 增加可选 `children?: MenuEntry[]`；既有扁平项不受影响。
2. `menusForRole`：
   - 先按父级 `roles` 过滤；
   - 再对 `children` 按角色过滤；
   - 过滤后 `children` 为空的父项整项移除；
   - 不原地修改常量数组（`map` 返回新对象）。
3. `activeMenuPath`：展开全部叶子（含 `children`）做最长前缀匹配，返回叶子路径。
4. `LayoutView`：有 `children` 渲染 `el-sub-menu` + 子 `el-menu-item`，否则保持原分支；
   `el-menu` 设 `:default-openeds="['/dorm']"`。
5. **图标不得重复**：新增 `House / OfficeBuilding / Position / Switch`；
   `@element-plus/icons-vue` 已全量注册。
6. 计数更新为 ADMIN 叶子 15、顶层 13；`SPEC-pages.md` 由后续文档节点合并（本轮未改 verified 文件）。

## 教训（可复用）

1. 菜单结构变更时，要同时检查**渲染、角色过滤、高亮匹配**三处，不能只改渲染。
2. 递归结构上的过滤函数，必须明确「父级无可见子项时是否保留父项」，
   否则会出现空分组。
3. 菜单 / 页面数量别在多个地方各写一份；至少让注释与文档指向同一来源。
4. 改动既有导航结构时，先把既有扁平项回归一遍（三角色登录），
   确认「可选字段 + 保持原分支」没有破坏旧页面。

## 相关

- [SPEC-dorm-pages](../../specs/SPEC-dorm-pages.md) §1
- [SPEC-pages](../../specs/SPEC-pages.md)（本轮之前的页面矩阵，计数待合并）
- `frontend/src/config/menu.ts`、`frontend/src/views/LayoutView.vue`
```

### prd/PRD-002-dorm-management.md

```markdown
---
status: needs-review
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: 本轮任务书「新增宿舍管理功能2」· requirement.md（工作区文件，不在仓库内）· design.md round-6
scope: 学生管理系统后台 Web「宿舍管理」：宿舍分配 / 床位管理 / 调宿申请
note: 需求原文不在仓库；AC-1「停用后编号可复用」与实现及 C-01 冲突，需产品书面确认（见 §9）
---

# PRD-002：宿舍管理（宿舍分配 / 床位管理 / 调宿申请）

> 本文依据本轮需求输入与已落地实现整理。需求原文（`requirement.md`）在工作区根目录、不在
> `mystudent` 仓库内；若原文修订，以原文为准并同步本文件。实现口径以代码为准，
> 详见 [SPEC-dorm-api.md](../specs/SPEC-dorm-api.md)、[SPEC-dorm-data.md](../specs/SPEC-dorm-data.md)、
> [SPEC-dorm-pages.md](../specs/SPEC-dorm-pages.md)。

## 1. 背景与目标

原有系统覆盖学籍、课程、成绩、考勤、请假等教务域，数据库 13 张表中没有任何宿舍表。
本期新增独立宿舍域，让管理员在后台完成：

1. **宿舍分配**：把在读学生分配到具体床位，办理退宿。
2. **床位管理**：维护楼栋 → 房间 → 床位三级基础数据与启停用/维修状态。
3. **调宿申请**：对在住学生发起调宿，走「待审批 → 通过 / 驳回 / 撤销」流程。

## 2. 范围与边界

### 2.1 本期范围

| 能力 | 说明 |
| --- | --- |
| 楼栋管理 | 新增 / 编辑 / 启停用 / 删除；楼栋编号未删除内唯一；楼栋性别 1 男 / 2 女 |
| 房间管理 | 新增 / 编辑 / 启停用 / 维修 / 删除；房间号同楼栋内唯一；容量 ≥ 1；性别继承楼栋并锁定 |
| 床位管理 | 新增 / 改床号 / 空闲 ↔ 维修 / 删除；床号同房间内唯一；已占用不可改号 |
| 宿舍分配 | 在读且未分配学生检索、楼栋 → 房间 → 空闲床位级联分配、退宿 |
| 住宿历史 | 学生住宿记录 + 调宿申请全量可追溯，学生被逻辑删除后历史仍可查 |
| 调宿申请 | 管理员发起、通过、驳回、撤销；通过后旧床位释放、新床位占用 |

### 2.2 本期明确不做

报修、卫生检查评分、门禁 / 闸机、水电费、宿管排班、床位批量导入、
学生端小程序「我的宿舍」页面、新增楼栋管理员角色、宿舍统计看板。

### 2.3 角色

沿用 `ADMIN / TEACHER / STUDENT` 三角色，**不新增角色**。
宿舍模块全部接口与页面仅 `ADMIN` 可用；教师、学生访问返回 403。

## 3. 可复用的既有数据口径

| 字段 | 口径 | 用途 |
| --- | --- | --- |
| `student.gender` | 1 男 / 2 女 | 与楼栋 / 房间性别匹配 |
| `student.status` | 1 在读 / 2 休学 / 3 毕业 / 4 退学 | 仅 1 在读可分配、可发起调宿 |
| `student.clazz_id` | 班级 | 学生检索按班级过滤 |
| `clazz.major` / `clazz.grade` | 专业 / 年级 | 展示与检索辅助 |

> `PROJECT_MAP.md` D 段旧文只写到学籍状态 1/2/3，但库表、`DictUtil` 与导入导出均含 4 退学；
> 宿舍口径以库表 + `DictUtil` 为准，只允许 `status=1`。

## 4. 数据模型（摘要）

新增 5 张表，全部含 `deleted` 逻辑删除与生成列唯一索引（沿用
[ADR-0004](../decisions/ADR-0004-logical-delete-unique-index.md)、
[ADR-0006](../decisions/ADR-0006-dorm-active-occupancy-unique-key.md)）：

| 表 | 作用 | 关键唯一约束 |
| --- | --- | --- |
| `dorm_building` | 楼栋 | 未删除内 `building_no` 唯一 |
| `dorm_room` | 房间 | 未删除内 `(building_id, room_no)` 唯一 |
| `dorm_bed` | 床位 | 未删除内 `(room_id, bed_no)` 唯一 |
| `dorm_assignment` | 住宿记录 | 同一学生仅一条在住；同一床位仅一条在住 |
| `dorm_transfer_request` | 调宿申请 | 同一学生仅一条待审批 |

字段、状态码与不变量 SQL 见 [SPEC-dorm-data.md](../specs/SPEC-dorm-data.md)。

## 5. 功能需求

### 5.1 宿舍分配

1. 管理员按「楼栋 → 房间 → 床位」逐级选择，把学生分配到空闲床位。
2. 学生列表支持按学号 / 姓名 / 班级检索；默认只显示「在读且未分配」，
   可切换为显示全部在读学生（已分配行只读展示床位）。
3. 分配成功：写入在住记录（`check_in_at` = 服务端当前时间），床位状态置「已占用」。
4. 退宿：对在住记录执行退宿，写 `check_out_at`、状态置「已退宿」、床位释放为「空闲」。
5. 床位列表与房间详情展示当前住客姓名、学号、班级。
6. 学生历史抽屉展示全部住宿记录与调宿申请；被逻辑删除的学生标注「（已删除）」。

### 5.2 床位管理

1. 楼栋 / 房间 / 床位三级维护：新增、编辑、启停用、删除。
2. 房间容量不得小于当前已占用床位数。
3. 停用或删除房间 / 床位前必须无在住学生，否则 409。
4. 楼栋停用前不得有在住学生；楼栋删除前不得有房间；房间删除前不得有床位。
5. 逻辑删除后编号可复用于新建；**停用记录仍占用编号**（见 §9 Q-01）。
6. 已占用床位不可修改床号；床位「已占用」状态只能由分配 / 调宿流程写入。

### 5.3 调宿申请

1. 仅管理员可发起，学生端不提供入口。
2. 流程：选择在住学生 → 目标空闲床位 → 填写原因（必填，≤200 字）→ 提交，状态 `0 待审批`。
3. 审批仅管理员：
   - 通过（1）：校验目标床位仍空闲、房间 / 楼栋启用、性别匹配、房间未满；
     原床位释放、新床位占用、原在住记录置 `3 已调出` 并写 `check_out_at`、
     为目标床位新建在住记录。
   - 驳回（2）：仅写审批意见，不改床位；意见必填。
   - 撤销（3）：仅待审批可撤销，不改床位。
4. 非 `0 待审批` 状态不得重复审批或撤销，返回 409。
5. 审批通过后保留完整调宿历史（申请单 + 住宿记录）。

> 满员房间内不能直接同房间换床（房间已满一律 409）。变通路径：先退宿再分配。
> 该产品后果已由人工确认 B-2 接受。

## 6. 业务规则与校验

失败统一返回 body `code=409`（HTTP 状态 200，沿用现有 `{code,message,data}` 约定），
文案可读、直接展示给用户。

| # | 规则 | 失败文案（节选） |
| --- | --- | --- |
| BR-D1 | 仅 `student.status=1` 可分配 | 仅在读学生可分配宿舍 |
| BR-D2 | 同一学生同时只能有一个在住床位 | 该学生已有在住床位 |
| BR-D3 | 学生性别必须与房间 / 楼栋性别一致 | 学生性别与房间性别不一致 |
| BR-D4 | 房间已占用床位数不得达到 `capacity` | 该房间床位已满 |
| BR-D5 | 目标床位必须空闲且房间、楼栋均启用 | 该床位已占用 / 该床位维修停用中 / 该房间已停用或维修中 / 该楼栋已停用 |
| BR-D6 | 容量不得小于已占用数；有在住不可停用或删除 | 容量不能小于当前已住人数 / 该房间仍有在住学生，无法停用或删除 |
| BR-D7 | 调宿目标床位不得与当前床位相同 | 目标床位与当前床位相同 |
| BR-D8 | 非待审批不得重复处理 | 该申请已处理 |
| BR-D9 | 有在住记录的学生不可删除 | 该学生仍在住，请先办理退宿 |
| BR-D10 | 编号唯一仅作用于未删除记录 | 楼栋编号已存在 / 该楼栋下房号已存在 / 该房间内床位号已存在 |

完整错误码表见 [SPEC-dorm-api.md](../specs/SPEC-dorm-api.md) §5。

## 7. 权限

| 角色 | 宿舍接口 | 菜单 / 路由 |
| --- | --- | --- |
| ADMIN | 全部允许 | 显示「宿舍管理」分组与 3 个子页 |
| TEACHER | 全部 403 | 不显示菜单；直达路由渲染 403 |
| STUDENT | 全部 403 | 同上；小程序本期无宿舍页面 |

越权由后端类级 `@RequireRole(ADMIN)` 统一拦截，不依赖前端隐藏。

## 8. 前端页面

| 路由 | 页面 | 核心内容 |
| --- | --- | --- |
| `/dorm/rooms` | 宿舍房间与床位 | 「楼栋管理」「房间与床位」两个页签 + 房间详情抽屉（床位网格） |
| `/dorm/assign` | 宿舍分配 | 「学生分配」「在住记录」两个页签 + 分配弹窗 + 历史抽屉 |
| `/dorm/transfers` | 调宿申请 | 列表 + 新建 + 通过 / 驳回 / 撤销 + 详情 |

菜单：`frontend/src/config/menu.ts` 新增 `宿舍管理` 分组（`children`，roles 仅 `[ADMIN]`）；
路由：`frontend/src/router/index.ts` 三条 `meta.roles: [ADMIN]`。
管理员菜单叶子由 12 增至 15（顶层条目 13）。细节见 [SPEC-dorm-pages.md](../specs/SPEC-dorm-pages.md)。

## 9. 待产品确认 / 已知口径冲突

| 编号 | 问题 | 当前实现 | 影响 |
| --- | --- | --- | --- |
| Q-01 | 「停用后编号可复用」 | 仅**逻辑删除后**可复用；停用仍 `deleted=0`，仍占编号 | AC-1 字面验收会判不通过；需产品确认或修订 AC 措辞 |
| Q-17 | 满员房间内能否直接换床 | 不能，一律 409；需先退宿再分配 | 产品须知情 |
| Q-18 | 在住学生能否被删除 | 不能，409「该学生仍在住，请先办理退宿」 | 已按人工确认口径 A 实现 |
| Q-21 | 退宿时在途待审批调宿单 | 同事务自动置为 `3 已撤销` 并记录操作人 / 时间 | 避免唯一键长期占用 |
| Q-20 | 已占用床位能否改床号 | 不能；历史床位标签由当前基础数据拼接，改号会漂移 | 已实现 |
| X-04 | 前端学籍状态字典缺 `4 退学` | 本期不改；宿舍只查在读，状态文案由后端 `studentStatusLabel` 给出 | 后续单独立项 |

## 10. 验收标准（本轮任务书）

| # | 验收点 | 证据来源 |
| --- | --- | --- |
| AC-1 | 楼栋 / 房间 / 床位可增删改查与启停；同级编号唯一；**编号复用口径见 Q-01** | 集成测试、真实 API |
| AC-2 | 分配校验全部生效（在读、唯一在住、性别、容量、床位状态），失败 409 且可读 | `DormAssignmentServiceImplTest`、`DormApiIntegrationTest` |
| AC-3 | 分配后床位占用、退宿后空闲；床位列表可查住客姓名 / 学号 / 班级 | 集成测试、页面 |
| AC-4 | 调宿四态流转正确；通过后原释放 / 新占用、历史可追溯；重复审批 409 | `DormTransferServiceImplTest`、集成测试 |
| AC-5 | TEACHER / STUDENT 调宿舍接口 403；前端非 ADMIN 无菜单、直达 403 | `dormEndpointsRejectTeacherAndStudent`、路由守卫 |
| AC-6 | 容量小于已住、停用有在住房间等非法操作被拒绝 | Service 单测、集成测试 |
| AC-7 | 后端 `mvn test` 通过；前端 `npm run build` 通过 | 测试报告 / 评审门禁 |

## 11. 相关文档

- 数据模型：[SPEC-dorm-data.md](../specs/SPEC-dorm-data.md)
- 接口清单：[SPEC-dorm-api.md](../specs/SPEC-dorm-api.md)
- 页面清单：[SPEC-dorm-pages.md](../specs/SPEC-dorm-pages.md)
- 分配 / 退宿流程：[FLOW-dorm-assignment.md](../flows/FLOW-dorm-assignment.md)
- 调宿流程：[FLOW-dorm-transfer.md](../flows/FLOW-dorm-transfer.md)
- 并发与唯一性决策：[ADR-0006](../decisions/ADR-0006-dorm-active-occupancy-unique-key.md)、[ADR-0007](../decisions/ADR-0007-dorm-lock-order-and-read-committed.md)
- 升级手册：[RUNBOOK-dorm-schema-upgrade.md](../runbooks/RUNBOOK-dorm-schema-upgrade.md)
```

### runbooks/RUNBOOK-dorm-schema-upgrade.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/resources/application.yml · db/schema.sql · test/resources/db/h2-schema.sql
scope: 宿舍 5 张表的旧库升级、验证与回滚
---

# RUNBOOK：宿舍表结构升级（旧库 → 含宿舍域）

## 1. 适用范围

- 从「13 张表」的旧库升级到含 5 张宿舍表的新版本。
- 只新增表与索引，**不改既有 13 张表的字段与约束**。
- 目标数据库：MySQL 8（必须支持 STORED 生成列）。

## 2. 变更内容

| 对象 | 变更 |
| --- | --- |
| `dorm_building` | 新建表 + 生成列 `active_building_no` + 唯一索引 |
| `dorm_room` | 新建表 + 生成列 `active_room_key` + 唯一索引 |
| `dorm_bed` | 新建表 + 生成列 `active_bed_key` + 唯一索引 |
| `dorm_assignment` | 新建表 + `active_student_key` / `active_bed_key` + 两个唯一索引 |
| `dorm_transfer_request` | 新建表 + `active_pending_student_key` + 唯一索引 |

`db/schema.sql` 中除 `CREATE TABLE IF NOT EXISTS` 外，还包含「表已存在但缺生成列 / 唯一索引」
的条件式补齐语句（先查 `information_schema.COLUMNS`，再查 `information_schema.STATISTICS`），
可重复执行。

## 3. 升级前检查

1. **数据库为 MySQL 8**：`SELECT VERSION();`（生成列需要 5.7+，本项目按 8 验证）。
2. **备份**：对 `mystudent` 库做逻辑或物理备份；至少导出 13 张既有表。
3. **确认没有手工建过同名宿舍表**；若有，先比对结构，避免「表存在但缺列」。
4. **应用停机窗口**：升级期间停止写入（停后端容器），避免 DDL 与写事务交错。

## 4. 升级步骤

### 方式 A：随应用启动自动执行（仓库默认）

`application.yml` 配置：

```yaml
spring:
  sql:
    init:
      mode: always
      schema-locations: classpath:db/schema.sql
```

重启后端容器 / 进程即可执行。适合测试与小规模环境。

### 方式 B：手工执行（生产推荐）

```bash
# 仅示例，口令通过环境变量或交互输入，不写入命令历史
mysql -h <host> -P <port> -u <user> -p <database> < backend/src/main/resources/db/schema.sql
```

**重复执行一次**以验证幂等（所有语句应成功，不报「已存在」以外的错误）。

## 5. 升级后验证

### 5.1 表与索引

```sql
SELECT table_name FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name LIKE 'dorm\_%';
-- 预期 5 行

SELECT table_name, column_name FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND column_name IN ('active_building_no','active_room_key','active_bed_key',
                      'active_student_key','active_pending_student_key')
ORDER BY table_name;
-- 预期 6 行（dorm_assignment 有 2 个）

SELECT table_name, index_name FROM information_schema.statistics
WHERE table_schema = DATABASE() AND index_name LIKE 'uk_dorm_%'
GROUP BY table_name, index_name;
-- 预期 5 个唯一索引
```

### 5.2 数据不变量（新库应为 0 行）

执行 [SPEC-dorm-data.md](../specs/SPEC-dorm-data.md) §4 的 7 条 SQL。
旧库升级后全为空表，预期全部 0 行。

### 5.3 应用冒烟

1. ADMIN 登录 → 菜单出现「宿舍管理」分组（3 个子页）。
2. 新建楼栋 → 房间 → 2 个床位；分配一名在读学生；床位变「已占用」。
3. 发起调宿 → 通过；原床位空闲、新床位占用；学生历史两条记录。
4. TEACHER / STUDENT 调用 `GET /api/dorm/buildings` → body `code=403`。
5. 删除在住学生 → 409「该学生仍在住，请先办理退宿」。

## 6. 回滚

| 场景 | 操作 |
| --- | --- |
| 应用回滚、数据保留 | 回退应用版本即可；旧版本不访问宿舍表，表可保留 |
| 彻底回滚 | 仅在确认无宿舍数据或已备份后：`DROP TABLE dorm_transfer_request, dorm_assignment, dorm_bed, dorm_room, dorm_building;` |
| 升级中断（部分表已建） | 重新执行 `schema.sql`；条件式语句会补齐缺失的生成列 / 索引 |

> 不建议在已有住宿数据时 DROP；宿舍历史是留痕数据。

## 7. 常见问题

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 启动报「Unknown column 'active_*'」 | 表已存在但缺生成列，且只执行了加索引语句 | 重新执行完整 `schema.sql`（含条件式加列） |
| 唯一索引建不上 | 已有重复活跃数据（脏数据） | 先查 `SPEC-dorm-data.md` §4 的 3/4 条，清理后再加索引 |
| H2 测试通过、MySQL 启动失败 | `h2-schema.sql` 与 `schema.sql` 不同步 | 以 MySQL 脚本为准，同步 H2 等价结构 |
| 生成列语法报错 | MySQL < 5.7 或 MariaDB 兼容差异 | 本项目要求 MySQL 8；MariaDB 需单独验证 |
| 重复启动报 DDL 错误 | 手工改过 schema、绕过条件式语句 | 检查脚本是否被裁剪；保持条件式写法 |

## 8. 相关

- [SPEC-dorm-data.md](../specs/SPEC-dorm-data.md)
- [ADR-0006](../decisions/ADR-0006-dorm-active-occupancy-unique-key.md)
- [ADR-0004](../decisions/ADR-0004-logical-delete-unique-index.md)
- [RUNBOOK-release.md](RUNBOOK-release.md)（通用发版流程）
- `backend/src/main/resources/db/schema.sql`
```

### specs/SPEC-dorm-api.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/java/com/example/student/controller/Dorm*.java · dto/Dorm*.java · vo/Dorm*.java
scope: /api/dorm/** 共 30 个接口的参数、返回、权限与错误码
---

# SPEC：宿舍接口清单 `/api/dorm/**`

本轮新增 **30 个接口**：楼栋 7 + 房间 8（含床位列表）+ 床位 4 + 分配 / 学生 / 历史 6 + 调宿 5。

## 1. 通用约定

| 项 | 约定 |
| --- | --- |
| 前缀 | `/api/dorm/**` |
| 权限 | 5 个 Controller 均为**类级** `@RequireRole(ADMIN)`；TEACHER / STUDENT 返回 body `code=403` |
| 响应 | `{code, message, data}`；`code=0` 成功 |
| 业务错误 | 400 参数 / 格式；403 越权；404 不存在；409 业务规则拒绝 |
| HTTP 状态 | 业务错误默认 HTTP 200，**以 body `code` 为准**（沿用 `GlobalExceptionHandler`） |
| 分页 | `page` 默认 1；`size` 默认 10，上限 100（超限由 MyBatis-Plus 压到 100） |
| 时间 | 请求 / 响应 `yyyy-MM-dd HH:mm:ss`；入住 / 退宿 / 审批时间由服务端生成 |
| 排序 | 住宿记录按入住时间倒序；调宿待审批优先；楼栋按编号升序；床位按自然序 |
| Swagger | 每个 Controller `@Tag(name="宿舍管理-…", description="仅 ADMIN 可访问")`，方法 `@Operation` |

## 2. 楼栋 `/api/dorm/buildings`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/buildings` | `page,size,keyword,gender,status` | `PageResult<DormBuildingVO>` | keyword 匹配编号 / 名称；编号升序 |
| GET | `/api/dorm/buildings/options` | `gender`（可选 1/2） | `List<OptionVO>` | 仅启用楼栋；可按性别过滤 |
| GET | `/api/dorm/buildings/{id}` | — | `DormBuildingVO` | 不存在 404 |
| POST | `/api/dorm/buildings` | `DormBuildingDTO` | `DormBuildingVO` | 编号重复 409；新楼栋默认启用 |
| PUT | `/api/dorm/buildings/{id}` | `DormBuildingDTO` | `DormBuildingVO` | 有房间时性别不可改；层数不得小于已有房间楼层 |
| PUT | `/api/dorm/buildings/{id}/status` | `status`（query，0/1） | `Void` | 停用前该楼栋无在住学生，否则 409 |
| DELETE | `/api/dorm/buildings/{id}` | — | `Void` | 存在未删除房间 → 409；逻辑删除 |

`DormBuildingDTO`：`buildingNo`（必填 ≤30）、`name`（必填 ≤50）、
`gender`（必填 1/2）、`floors`（必填 ≥1）、`remark`（≤200）。

## 3. 房间与床位

### 3.1 房间 `/api/dorm/rooms`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/rooms` | `page,size,buildingId,floor,status,keyword` | `PageResult<DormRoomVO>` | keyword 匹配房号；含床位数 / 已住数 |
| GET | `/api/dorm/rooms/options` | `buildingId`（必填）、`onlyAvailable=false` | `List<OptionVO>` | 仅启用房间；`onlyAvailable=true` 时只保留存在空闲床位的房间 |
| GET | `/api/dorm/rooms/{id}` | — | `DormRoomDetailVO` | 房间信息 + 床位网格（含住客） |
| GET | `/api/dorm/rooms/{roomId}/beds` | `onlyFree=false` | `List<DormBedVO>` | 床位列表；`onlyFree=true` 只返回空闲 |
| POST | `/api/dorm/rooms` | `DormRoomDTO` | `DormRoomVO` | 房号同楼栋唯一；楼层 ≤ 楼栋层数；性别取楼栋 |
| PUT | `/api/dorm/rooms/{id}` | `DormRoomDTO` | `DormRoomVO` | 楼栋不可变；容量 ≥ 已住数；房号唯一 |
| PUT | `/api/dorm/rooms/{id}/status` | `status`（query，0/1/2） | `Void` | 非启用前无在住学生，否则 409 |
| DELETE | `/api/dorm/rooms/{id}` | — | `Void` | 存在未删除床位 → 409；逻辑删除 |

`DormRoomDTO`：`buildingId`（必填）、`roomNo`（必填 ≤20）、`floor`（必填 ≥1）、
`capacity`（必填 ≥1）、`remark`（≤200）。DTO 不含 `gender`，由楼栋继承。

### 3.2 床位 `/api/dorm/beds`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/dorm/beds` | `DormBedCreateDTO` | `DormBedVO` | 床号同房间唯一；未删除床位数 < 容量，否则 409 |
| PUT | `/api/dorm/beds/{id}` | `DormBedUpdateDTO` | `DormBedVO` | 仅改床号；已占用床位 → 409 |
| PUT | `/api/dorm/beds/{id}/status` | `status`（query，0/2） | `Void` | 传 1 → 400；有在住学生 → 409 |
| DELETE | `/api/dorm/beds/{id}` | — | `Void` | 有在住学生 → 409；逻辑删除 |

`DormBedCreateDTO`：`roomId`（必填）、`bedNo`（必填 ≤10）。
`DormBedUpdateDTO`：`bedNo`（必填 ≤10）。

## 4. 学生检索、分配与历史

> 以下 6 个接口同属 `DormAssignmentController`（类级 `/api/dorm`）。
> 班级下拉复用既有 `GET /api/classes/options`（ADMIN 可访问）。

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/students/available` | `page,size,keyword,clazzId,onlyUnassigned=true` | `PageResult<DormStudentAssignVO>` | 仅 `student.status=1`；keyword 匹配学号 / 姓名 |
| GET | `/api/dorm/students/in-residence` | `keyword` | `List<DormInResidenceOptionVO>` | keyword 为空返回 `[]`；匹配学号 / 姓名 / 班级；最多 20 条 |
| GET | `/api/dorm/students/{studentId}/history` | — | `DormStudentHistoryVO` | 住宿记录 + 调宿申请；已逻辑删除学生仍返回 |
| GET | `/api/dorm/assignments` | `page,size,studentKeyword,buildingId,roomId,status` | `PageResult<DormAssignmentVO>` | `status=1` 实时口径；2/3 或不传为历史口径 |
| POST | `/api/dorm/assignments` | `DormAssignmentDTO` | `DormAssignmentVO` | 分配；校验、锁与事务见 FLOW |
| POST | `/api/dorm/assignments/{id}/checkout` | — | `Void` | 仅 `status=1` 可退宿；释放床位、自动撤销待审批调宿 |

`DormAssignmentDTO`：`studentId`（必填）、`bedId`（必填）。
`room_id` / `building_id` 由床位推导，客户端不传。

## 5. 调宿 `/api/dorm/transfers`

| 方法 | 路径 | 参数 | 返回 | 说明 |
| --- | --- | --- | --- | --- |
| GET | `/api/dorm/transfers` | `page,size,status,studentKeyword,studentId` | `PageResult<DormTransferVO>` | 待审批优先，再按申请时间倒序 |
| POST | `/api/dorm/transfers` | `DormTransferCreateDTO` | `DormTransferVO` | 发起；`from_bed_id` 服务端推导；目标床位不预占 |
| POST | `/api/dorm/transfers/{id}/approve` | `DormTransferDecisionDTO`（remark 选填） | `Void` | 通过；全部副作用同一事务 |
| POST | `/api/dorm/transfers/{id}/reject` | `DormTransferDecisionDTO`（remark 必填） | `Void` | 驳回；不改床位 |
| POST | `/api/dorm/transfers/{id}/cancel` | — | `Void` | 仅待审批可撤销 |

`DormTransferCreateDTO`：`studentId`（必填）、`toBedId`（必填）、
`reason`（必填 ≤200）。`DormTransferDecisionDTO`：`remark`（≤200）。

## 6. 主要 VO 字段

| VO | 字段 |
| --- | --- |
| `DormBuildingVO` | `id, buildingNo, name, gender, genderLabel, floors, status, statusLabel, remark, createdAt` |
| `DormRoomVO` | `id, buildingId, buildingNo, buildingName, roomNo, floor, capacity, bedCount, occupiedCount, gender, genderLabel, status, statusLabel, remark, createdAt` |
| `DormRoomDetailVO` | `room: DormRoomVO, beds: List<DormBedVO>` |
| `DormBedVO` | `id, roomId, bedNo, status, statusLabel, assignmentId, studentId, studentNo, studentName, clazzName, checkInAt` |
| `DormAssignmentVO` | `id, studentId, studentNo, studentName, gender, genderLabel, clazzId, clazzName, buildingId, buildingNo, buildingName, roomId, roomNo, bedId, bedNo, bedLabel, checkInAt, checkOutAt, status, statusLabel, operatorName, studentDeleted, createdAt` |
| `DormStudentAssignVO` | `studentId, studentNo, studentName, gender, genderLabel, clazzId, clazzName, studentStatus, studentStatusLabel, assigned, assignmentId, bedId, buildingNo, roomNo, bedNo, bedLabel` |
| `DormInResidenceOptionVO` | `studentId, studentNo, studentName, clazzName, gender, bedId, bedLabel` |
| `DormTransferVO` | `id, studentId, studentNo, studentName, clazzName, fromBedId, fromBedLabel, toBedId, toBedLabel, reason, status, statusLabel, applicantId, applicantName, createdAt, approverId, approverName, approveRemark, approvedAt` |
| `DormStudentHistoryVO` | `studentId, studentNo, studentName, gender, genderLabel, clazzName, studentStatus, studentStatusLabel, studentDeleted, assignments, transfers` |

约定：

- `bedLabel` = `楼栋编号-房号-床号`，如 `B01-101-1`。
- 空闲 / 维修床位的住客字段（`assignmentId/studentId/...`）为 `null`。
- `studentDeleted` 为 `true` 时前端标注「（已删除）」。

## 7. 错误码与文案（实现可逐条核对）

| code | 场景 | message |
| --- | --- | --- |
| 400 | 参数 / 长度 / 枚举非法 | Bean Validation 文案，如「楼栋编号不能为空」「调宿原因不能超过 200 字」 |
| 400 | 床位状态传 1 | 床位占用状态由分配流程维护 |
| 400 | 驳回未填意见 | 请填写驳回意见 |
| 400 | 楼栋 / 房间状态取值非法 | 楼栋状态取值不合法 / 房间状态取值不合法 |
| 403 | 非 ADMIN | 无权执行该操作 |
| 404 | 楼栋不存在 | 楼栋不存在 |
| 404 | 房间不存在 | 房间不存在 |
| 404 | 床位不存在 | 床位不存在 |
| 404 | 学生不存在 | 学生不存在 |
| 404 | 住宿记录不存在 | 住宿记录不存在 |
| 404 | 调宿申请不存在 | 调宿申请不存在 |
| 409 | 楼栋编号重复 | 楼栋编号已存在 |
| 409 | 房号同楼栋重复 | 该楼栋下房号已存在 |
| 409 | 床号同房间重复 | 该房间内床位号已存在 |
| 409 | 容量小于已住 | 容量不能小于当前已住人数 |
| 409 | 床位数达容量 | 床位数量已达房间容量 |
| 409 | 有房间时改楼栋性别 | 该楼栋下已有房间，不能修改楼栋性别 |
| 409 | 层数小于房间楼层 | 楼栋层数不能小于已有房间的楼层 |
| 409 | 楼层超出楼栋 | 楼层超出楼栋层数 |
| 409 | 房间改楼栋 | 房间所属楼栋不可变更 |
| 409 | 删除有房间的楼栋 | 该楼栋下仍有房间，无法删除 |
| 409 | 删除有床位的房间 | 该房间下仍有床位，无法删除 |
| 409 | 停用有在住的楼栋 | 该楼栋仍有在住学生，无法停用 |
| 409 | 停用 / 维修 / 删除有在住的房间 | 该房间仍有在住学生，无法停用或删除 |
| 409 | 停用 / 删除有在住的床位 | 该床位仍有在住学生，无法停用或删除 |
| 409 | 已占用床位改号 | 床位已占用，不可修改床号 |
| 409 | 学生非在读（分配） | 仅在读学生可分配宿舍 |
| 409 | 学生已有在住 | 该学生已有在住床位 |
| 409 | 性别不匹配 | 学生性别与房间性别不一致 |
| 409 | 房间已满 | 该房间床位已满 |
| 409 | 床位已占用 | 该床位已占用 |
| 409 | 床位维修 | 该床位维修停用中 |
| 409 | 房间停用 / 维修 | 该房间已停用或维修中 |
| 409 | 楼栋停用 | 该楼栋已停用 |
| 409 | 退宿非在住 | 该住宿记录不在住，无法退宿 |
| 409 | 调宿无在住 | 该学生当前无在住床位 |
| 409 | 调宿目标同当前 | 目标床位与当前床位相同 |
| 409 | 已有待审批 | 该学生已有待审批的调宿申请 |
| 409 | 重复处理 | 该申请已处理 |
| 409 | 审批时目标不可用 | 目标床位已被占用或不可用，请重新选择 |
| 409 | 调宿发起时学生非在读 | 学生当前非在读状态，无法调宿 |
| 409 | 住宿记录已变化 | 学生当前住宿记录已变化，请重新发起申请 |
| 409 | 删除在住学生 | 该学生仍在住，请先办理退宿 |
| 409 | 唯一索引兜底 | 数据已存在或与现有记录冲突 |

## 8. 与既有接口的唯一交叉改动

`DELETE /api/students/{id}` 新增前置校验：先锁定 `student` 行，若存在
`deleted=0 AND status=1` 的住宿记录，返回 409「该学生仍在住，请先办理退宿」且不执行删除。
请求 / 响应结构、路径与删除语义（逻辑删除）不变。只允许存在历史住宿记录的学生被删除。
实现：`StudentServiceImpl#delete`。

## 9. 相关

- 数据模型：[SPEC-dorm-data.md](SPEC-dorm-data.md)
- 页面：[SPEC-dorm-pages.md](SPEC-dorm-pages.md)
- 流程：[FLOW-dorm-assignment.md](../flows/FLOW-dorm-assignment.md)、[FLOW-dorm-transfer.md](../flows/FLOW-dorm-transfer.md)
- 鉴权总览：[SPEC-auth.md](SPEC-auth.md)
```

### specs/SPEC-dorm-data.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/resources/db/schema.sql · backend/src/main/java/com/example/student/entity/Dorm*.java · constant/DormConstants.java
scope: 宿舍域 5 张表的结构、状态码、唯一约束与数据不变量
---

# SPEC：宿舍数据模型

宿舍是独立业务域，共 5 张表。全部沿用
[ADR-0004](../decisions/ADR-0004-logical-delete-unique-index.md) 的
「`deleted` 逻辑删除 + 生成列唯一索引」，并叠加
[ADR-0006](../decisions/ADR-0006-dorm-active-occupancy-unique-key.md) 的
「在住 / 待审批」活跃键唯一约束。

建表语句位置：`backend/src/main/resources/db/schema.sql`（现有 13 张表之后）；
测试库等价脚本：`backend/src/test/resources/db/h2-schema.sql`（必须手工同步）。

## 1. 表一览

| 表 | 中文名 | 主键 | 说明 |
| --- | --- | --- | --- |
| `dorm_building` | 楼栋 | `id` | 宿舍楼基础信息 |
| `dorm_room` | 房间 | `id` | 楼栋下的房间 |
| `dorm_bed` | 床位 | `id` | 房间下的床位 |
| `dorm_assignment` | 住宿记录 | `id` | 一次入住事实；在住 / 已退宿 / 已调出 |
| `dorm_transfer_request` | 调宿申请 | `id` | 调宿审批单据 |

公共字段：`created_at`、`updated_at`、`deleted`（0 未删 / 1 已删）。
所有表使用 InnoDB / utf8mb4。

## 2. 字段定义

### 2.1 `dorm_building` 楼栋

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| `id` | BIGINT | PK, AUTO_INCREMENT | |
| `building_no` | VARCHAR(30) | NOT NULL | 楼栋编号 |
| `name` | VARCHAR(50) | NOT NULL | 名称 |
| `gender` | TINYINT | NOT NULL | 1 男 / 2 女（楼栋性别） |
| `floors` | INT | NOT NULL | 层数，≥ 1 |
| `status` | TINYINT | NOT NULL DEFAULT 1 | 1 启用 / 0 停用 |
| `remark` | VARCHAR(200) | NULL | 备注 |

生成列 / 索引：

- `active_building_no = IF(deleted = 0, building_no, NULL)` STORED
- `UNIQUE KEY uk_dorm_building_no_active (active_building_no)`
- `KEY idx_dorm_building_status (status)`

### 2.2 `dorm_room` 房间

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| `id` | BIGINT | PK | |
| `building_id` | BIGINT | NOT NULL | 所属楼栋 |
| `room_no` | VARCHAR(20) | NOT NULL | 房号 |
| `floor` | INT | NOT NULL | 楼层，≥ 1 且 ≤ 楼栋 `floors` |
| `capacity` | INT | NOT NULL | 床位容量上限，≥ 1 |
| `gender` | TINYINT | NOT NULL | 1 男 / 2 女；创建时继承楼栋并锁定 |
| `status` | TINYINT | NOT NULL DEFAULT 1 | 1 启用 / 0 停用 / 2 维修 |
| `remark` | VARCHAR(200) | NULL | 备注 |

生成列 / 索引：

- `active_room_key = IF(deleted = 0, CONCAT(building_id, '#', room_no), NULL)` STORED
- `UNIQUE KEY uk_dorm_room_active (active_room_key)`
- `KEY idx_dorm_room_building (building_id, floor)`、`KEY idx_dorm_room_status (status)`

### 2.3 `dorm_bed` 床位

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| `id` | BIGINT | PK | |
| `room_id` | BIGINT | NOT NULL | 所属房间 |
| `bed_no` | VARCHAR(10) | NOT NULL | 床位号（如 1/2/3/4），同房间内唯一 |
| `status` | TINYINT | NOT NULL DEFAULT 0 | 0 空闲 / 1 已占用 / 2 维修停用 |

生成列 / 索引：

- `active_bed_key = IF(deleted = 0, CONCAT(room_id, '#', bed_no), NULL)` STORED
- `UNIQUE KEY uk_dorm_bed_active (active_bed_key)`
- `KEY idx_dorm_bed_room (room_id, bed_no)`、`KEY idx_dorm_bed_status (status)`

> `status=1 已占用` 只能由分配 / 调宿流程写入；管理端状态接口只接受 0 / 2。

### 2.4 `dorm_assignment` 住宿记录

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| `id` | BIGINT | PK | |
| `student_id` | BIGINT | NOT NULL | 学生 |
| `bed_id` | BIGINT | NOT NULL | 床位 |
| `room_id` | BIGINT | NOT NULL | 房间（服务端按床推导） |
| `building_id` | BIGINT | NOT NULL | 楼栋（服务端按床推导） |
| `check_in_at` | DATETIME | NOT NULL | 入住时间（服务端当前时间） |
| `check_out_at` | DATETIME | NULL | 退宿 / 调出时间 |
| `status` | TINYINT | NOT NULL DEFAULT 1 | 1 在住 / 2 已退宿 / 3 已调出 |
| `operator_id` | BIGINT | NOT NULL | 操作管理员 id |
| `operator_name` | VARCHAR(50) | NOT NULL | 操作管理员姓名快照 |

生成列 / 索引：

- `active_student_key = IF(deleted = 0 AND status = 1, student_id, NULL)` STORED
- `active_bed_key = IF(deleted = 0 AND status = 1, bed_id, NULL)` STORED
- `UNIQUE KEY uk_dorm_assignment_student_active (active_student_key)` —— 同一学生仅一条在住
- `UNIQUE KEY uk_dorm_assignment_bed_active (active_bed_key)` —— 同一床位仅一条在住
- 查询索引：`(student_id, check_in_at)`、`status`、`bed_id`、`room_id`、`building_id`

### 2.5 `dorm_transfer_request` 调宿申请

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| `id` | BIGINT | PK | |
| `student_id` | BIGINT | NOT NULL | 学生 |
| `from_bed_id` | BIGINT | NOT NULL | 提交时的当前床位快照 |
| `to_bed_id` | BIGINT | NOT NULL | 目标床位 |
| `reason` | VARCHAR(200) | NOT NULL | 调宿原因，必填 ≤ 200 字 |
| `status` | TINYINT | NOT NULL DEFAULT 0 | 0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销 |
| `applicant_id` / `applicant_name` | BIGINT / VARCHAR(50) | NOT NULL | 申请人（管理员）快照 |
| `approver_id` / `approver_name` | BIGINT / VARCHAR(50) | NULL | 审批 / 驳回 / 撤销操作人快照 |
| `approve_remark` | VARCHAR(200) | NULL | 审批 / 驳回意见；撤销不写 |
| `approved_at` | DATETIME | NULL | 审批 / 驳回 / 撤销时间（服务端） |

生成列 / 索引：

- `active_pending_student_key = IF(deleted = 0 AND status = 0, student_id, NULL)` STORED
- `UNIQUE KEY uk_dorm_transfer_pending_student (active_pending_student_key)` —— 同一学生仅一条待审批
- `KEY idx_dorm_transfer_status (status)`、`KEY idx_dorm_transfer_student (student_id)`

## 3. 状态码契约（跨端唯一来源）

后端常量：`backend/src/main/java/com/example/student/constant/DormConstants.java`；
前端字典：`frontend/src/utils/constants.ts`。

| 枚举 | 取值 | 常量 | 前端字典 |
| --- | --- | --- | --- |
| 楼栋状态 | 1 启用 / 0 停用 | `BUILDING_ENABLED/DISABLED` | `DORM_BUILDING_STATUS` |
| 房间状态 | 1 启用 / 0 停用 / 2 维修 | `ROOM_ENABLED/ROOM_DISABLED/ROOM_MAINTENANCE` | `DORM_ROOM_STATUS` |
| 床位状态 | 0 空闲 / 1 已占用 / 2 维修停用 | `BED_FREE/BED_OCCUPIED/BED_MAINTENANCE` | `DORM_BED_STATUS` |
| 住宿状态 | 1 在住 / 2 已退宿 / 3 已调出 | `ASSIGNMENT_ACTIVE/CHECKED_OUT/TRANSFERRED_OUT` | `DORM_ASSIGNMENT_STATUS` |
| 调宿状态 | 0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销 | `TRANSFER_PENDING/APPROVED/REJECTED/CANCELLED` | `DORM_TRANSFER_STATUS` |
| 学生可分配 | 1 在读 | `STUDENT_ENROLLED` | 不新增，展示后端文案 |

强制规则：

1. 后端 VO 必须返回 `statusLabel`；前端优先展示服务端标签，本地字典仅回退。
2. 前端可操作性判断只用常量（如 `DORM_TRANSFER_STATUS_VALUE.PENDING`），禁止裸数字。
3. 后端 Service 禁止散落魔法数字，统一引用 `DormConstants`。
4. 状态调整必须同时改：`DormConstants`、`DictUtil`、前端字典、本表。

## 4. 数据不变量（执行后应返回 0 行）

系统在 `DormApiIntegrationTest#dbInvariantsHoldAfterAssignTransferAndCheckout`
中校验以下 7 条；运维巡检测试库时可复用：

```sql
-- 1) 床位标记已占用，但无在住记录
SELECT b.id FROM dorm_bed b
WHERE b.deleted = 0 AND b.status = 1
  AND NOT EXISTS (SELECT 1 FROM dorm_assignment a
                  WHERE a.deleted = 0 AND a.status = 1 AND a.bed_id = b.id);

-- 2) 在住记录对应床位不是「已占用」或已删除
SELECT a.id FROM dorm_assignment a
JOIN dorm_bed b ON b.id = a.bed_id
WHERE a.deleted = 0 AND a.status = 1
  AND (b.deleted = 1 OR b.status <> 1);

-- 3) 同一学生多条在住
SELECT student_id FROM dorm_assignment
WHERE deleted = 0 AND status = 1
GROUP BY student_id HAVING COUNT(*) > 1;

-- 4) 同一床位多条在住
SELECT bed_id FROM dorm_assignment
WHERE deleted = 0 AND status = 1
GROUP BY bed_id HAVING COUNT(*) > 1;

-- 5) 在住记录的 room_id / building_id 与床位归属不一致
SELECT a.id FROM dorm_assignment a
JOIN dorm_bed b ON b.id = a.bed_id
JOIN dorm_room r ON r.id = b.room_id
WHERE a.deleted = 0 AND a.status = 1
  AND (a.room_id <> b.room_id OR a.building_id <> r.building_id);

-- 6) 房间已住床位数超过容量
SELECT r.id FROM dorm_room r
WHERE r.deleted = 0
  AND (SELECT COUNT(*) FROM dorm_bed b
       WHERE b.room_id = r.id AND b.deleted = 0 AND b.status = 1) > r.capacity;

-- 7) 孤儿在住：学生已逻辑删除但住宿记录仍在住
SELECT a.id FROM dorm_assignment a
JOIN student s ON s.id = a.student_id
WHERE a.deleted = 0 AND a.status = 1 AND s.deleted = 1;
```

## 5. 读模型口径：实时视图 vs 历史视图

| 视图 | 数据来源 | `deleted` 过滤 |
| --- | --- | --- |
| 房间列表 / 床位网格 / 在住列表 / 可选床位 | 实时数据 | 主表与维度表均 `deleted = 0` |
| `/assignments?status=1` | 实时视图 | 主表与维度表均 `deleted = 0` |
| `/assignments?status=2/3` 或不传状态 | 历史视图 | 主表 `deleted = 0`；维度表**不过滤** |
| 学生住宿历史 | 历史视图 | 主表 `deleted = 0`；维度表**不过滤** |
| 调宿列表 / 历史 | 历史视图 | 主表 `deleted = 0`；维度表**不过滤** |
| `/students/{id}/history` 存在性检查 | 自定义 SQL | **不过滤 `student.deleted`**，仅物理不存在时 404 |

历史视图返回 `studentDeleted=true` 时，前端标注「（已删除）」。
实现位置：`DormAssignmentMapper`、`DormStudentMapper`、`DormTransferRequestMapper`。
背景见 [LESSON-dorm-history-deleted-join.md](../learnings/lessons/LESSON-dorm-history-deleted-join.md)。

## 6. 编号唯一与复用

- 唯一性只由生成列唯一索引约束**未删除**记录；`NULL` 不参与唯一比较。
- 逻辑删除后可复用同一编号；**停用 ≠ 删除**，停用记录仍占编号。
- 这是本轮验收口径冲突点 Q-01，详见 [PRD-002](../prd/PRD-002-dorm-management.md) §9。

## 7. schema 变更与 H2 同步

1. `db/schema.sql`：5 张表用 `CREATE TABLE IF NOT EXISTS`；旧库升级另附
   「按 `information_schema.COLUMNS` 条件加生成列 → 按 `information_schema.STATISTICS`
   条件加唯一索引」的可重复执行语句。
2. `src/test/resources/db/h2-schema.sql`：H2 不支持 MySQL 生成列语法，需写等价表结构
   （唯一约束仍保留），并在 `AbstractApiTest#clearDatabase()` 中清理宿舍表。
3. 任何字段 / 索引变更必须两份脚本同时改，否则会出现「测试通过、生产缺列」或反之。

操作步骤见 [RUNBOOK-dorm-schema-upgrade.md](../runbooks/RUNBOOK-dorm-schema-upgrade.md)。
```

### specs/SPEC-dorm-pages.md

```markdown
---
status: draft
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: frontend/src/router/index.ts · config/menu.ts · views/Dorm*View.vue · api/dorm.ts · utils/constants.ts
scope: 宿舍管理 3 个 Web 页面、菜单 / 路由角色门、交互与可访问性口径
---

# SPEC：宿舍管理前端页面

## 1. 菜单与路由

### 1.1 菜单

`frontend/src/config/menu.ts` 在「教师管理」之后新增分组：

```ts
{
  path: '/dorm',
  title: '宿舍管理',
  icon: 'House',
  roles: [ROLE.ADMIN],
  children: [
    { path: '/dorm/rooms', title: '房间与床位', icon: 'OfficeBuilding', roles: [ROLE.ADMIN] },
    { path: '/dorm/assign', title: '宿舍分配', icon: 'Position', roles: [ROLE.ADMIN] },
    { path: '/dorm/transfers', title: '调宿申请', icon: 'Switch', roles: [ROLE.ADMIN] }
  ]
}
```

- `MenuEntry` 新增可选 `children?: MenuEntry[]`；`menusForRole` 先过滤父级、再过滤子级。
- `activeMenuPath` 展开全部叶子（含 `children`）做最长前缀匹配，保证子菜单高亮。
- `LayoutView.vue`：有 `children` 渲染 `el-sub-menu`，否则保持原 `el-menu-item`；
  `el-menu` 增加 `:default-openeds="['/dorm']"`。
- 菜单叶子计数：ADMIN 15（原 12 + 3）；TEACHER 10；STUDENT 7。顶层条目 ADMIN 13。

> 既有 [SPEC-pages.md](SPEC-pages.md) 记录的「管理员 12」为本轮之前的基线；
> 本轮未修改该 verified 文件，口径以本文件与 `menu.ts` 为准（后续人工审核时合并）。

### 1.2 路由

`frontend/src/router/index.ts`（布局 children 内、catch-all 之前）：

| 路由 | name | 组件 | meta.title | meta.roles |
| --- | --- | --- | --- | --- |
| `/dorm/rooms` | `dorm-rooms` | `DormRoomView.vue` | 宿舍房间与床位 | `[ADMIN]` |
| `/dorm/assign` | `dorm-assign` | `DormAssignView.vue` | 宿舍分配 | `[ADMIN]` |
| `/dorm/transfers` | `dorm-transfers` | `DormTransferView.vue` | 调宿申请 | `[ADMIN]` |

- 非 ADMIN 直达路由由既有 `beforeEach` 渲染 `/403`，不跳看板。
- 页面内接口返回 body `code=403` 时渲染 `ForbiddenBlock`（与整页 403 同文案）。
- 页面标题进入 `document.title`；路由切换后焦点移到 `data-page-heading`。

## 2. `/dorm/rooms` 宿舍房间与床位

**文件**：`frontend/src/views/DormRoomView.vue`（约 1010 行）

### 2.1 结构

```
PageHeader「宿舍房间与床位」
el-tabs
├── 楼栋管理：筛选（编号/名称、性别、状态）+ 新增楼栋 + 表格 + 分页
└── 房间与床位：筛选（楼栋、房号、楼层、状态）+ 新增房间 + 表格 + 分页
房间详情 el-drawer
├── 房间信息（楼栋-房号、楼层、容量、已住、性别、状态、备注）
├── 新增床位
└── 床位网格（空闲 / 已占用 / 维修）＋ 编辑床号 / 维修 / 空闲 / 删除
```

### 2.2 交互与规则

| 场景 | 行为 |
| --- | --- |
| 新增 / 编辑楼栋 | 弹窗表单；编号 / 名称 / 性别 / 层数必填；编号重复展示后端 409 |
| 编辑楼栋性别 | 仅当该楼栋无未删除房间时可改，否则后端 409 |
| 停用楼栋 | 二次确认；有在住学生 409「该楼栋仍有在住学生」 |
| 删除楼栋 | 二次确认；有房间 409 |
| 新增 / 编辑房间 | 楼栋必选；房号 / 楼层 / 容量必填；编辑时楼栋禁用；容量 < 已住 → 409 |
| 停用 / 维修房间 | 二次确认；有在住学生 409 |
| 删除房间 | 二次确认；有床位 409 |
| 新增床位 | 房间容量已满 → 409「床位数量已达房间容量」 |
| 编辑床位 | 仅空闲 / 维修可改号；已占用禁用并提示先退宿 |
| 停用 / 启用床位 | 只允许空闲 ↔ 维修；已占用不可手动切换 |
| 删除床位 | 二次确认；有在住学生 409 |
| 房间详情 | 点击房号 / 详情打开抽屉；床位网格实时刷新 |
| 空态 | 「暂无楼栋，先新增楼栋」「暂无房间」「暂无床位」；筛选无结果用「没有符合条件…」 |

### 2.3 床位网格可访问性

- 容器 `role="list"`，每床 `role="listitem"`，用原生 `button` 获得键盘与焦点。
- `aria-label` 拼接「房间 + 床号 + 状态 + 住客姓名 / 学号 / 班级」；空值不拼接。
- 状态用「文字 + 颜色」双通道，不只靠颜色。

## 3. `/dorm/assign` 宿舍分配

**文件**：`frontend/src/views/DormAssignView.vue`（约 607 行）

### 3.1 结构

```
PageHeader「宿舍分配」
el-tabs
├── 学生分配：筛选（学号/姓名、班级、仅看未分配开关，默认开）+ 表格 + 分页
└── 在住记录：筛选（学生关键词、楼栋、状态，默认 1 在住）+ 表格 + 分页
分配弹窗：学生摘要 + 楼栋 → 房间 → 空闲床位级联 + 确认
历史抽屉：学生信息 + 住宿记录 + 调宿申请
```

### 3.2 交互与规则

| 场景 | 行为 |
| --- | --- |
| 默认学生范围 | `onlyUnassigned=true`，仅在读且未分配；空态「暂无可分配学生（仅在读且未分配）」 |
| 关闭「仅看未分配」 | 显示全部在读学生；已分配行展示床位，分配按钮禁用 |
| 选择学生后 | 楼栋下拉按学生性别过滤（`dormBuildingOptions(student.gender)`） |
| 级联 | 楼栋 → 房间（`onlyAvailable=true`）→ 床位（`onlyFree=true`）；上级变化清空下级 |
| 分配确认 | 展示学生 + `楼栋-房间-床位`；409 保留弹窗并刷新床位选项 |
| 分配成功 | 关闭弹窗，刷新学生列表与在住列表 |
| 退宿 | 二次确认「确认办理退宿？床位将释放」；成功后刷新；409 展示「该记录不在住」 |
| 历史 | 学生行 / 住宿记录行均可打开历史抽屉；已删除学生标注「（已删除）」 |
| 空态 | 「暂无住宿记录」「暂无调宿申请」；无匹配用「没有符合条件的…」 |

> 已分配学生不提供「换床」入口，换床统一走调宿申请。

## 4. `/dorm/transfers` 调宿申请

**文件**：`frontend/src/views/DormTransferView.vue`（约 534 行）

### 4.1 结构

```
PageHeader「调宿申请」
筛选：状态 / 学生关键词；查询 / 重置；新建申请
表格：学生 / 班级 / 原床位 / 目标床位 / 原因 / 状态 / 申请人 / 申请时间 / 操作人 / 操作时间 / 操作
新建弹窗：在住学生（远程搜索）→ 当前床位 → 目标楼栋 → 房间 → 空闲床位 → 原因（≤200，计数）
审批弹窗：通过（意见选填）/ 驳回（意见必填）
详情弹窗：只读完整字段
```

### 4.2 状态与操作

| 状态 | 操作列 |
| --- | --- |
| 0 待审批 | 通过 / 驳回 / 撤销 |
| 1 已通过 | 只读文本「已通过」 |
| 2 已驳回 | 只读文本「已驳回」 |
| 3 已撤销 | 只读文本「已撤销」 |

- 可操作性判断统一 `row.status === DORM_TRANSFER_STATUS_VALUE.PENDING`。
- 状态展示优先 `row.statusLabel`，本地字典回退。
- 通过：展示原 / 目标床位与申请人，意见选填；确认后刷新。
- 驳回：意见必填（前端校验 + 后端 400 兜底）。
- 撤销：二次确认；仅待审批。
- 409「该申请已处理」：关闭弹窗并刷新列表，避免停留在过期状态。
- 在住学生搜索：输入学号 / 姓名后请求（keyword 必填），最多 20 条；提示输入更精确关键词。
- 目标床位级联：同分配页；目标床位等于当前床位时禁用；满房房间不出现在房间下拉；
  提交时若被并发填满，后端 409「该房间床位已满」，保留弹窗并刷新级联。

## 5. 通用交互与质量口径

| 项 | 约定 |
| --- | --- |
| 响应 / 分页 | 沿用 `{code,message,data}`；默认 10 条，可选 10/20/50/100 |
| 时间 | 宿舍页面统一 `formatDateTimeSecond`（秒级 `yyyy-MM-dd HH:mm:ss`） |
| 表单错误 | 弹窗内 `el-alert role="alert" aria-live="assertive"` 持久展示，不只依赖 toast |
| 列表错误 | 页内 `actionError` 持久展示 |
| 403 | 页内渲染 `ForbiddenBlock`（「宿舍管理仅管理员可访问」） |
| 空态 | 区分「暂无数据」与「没有符合条件的…」，提供主行动入口 |
| 可访问性 | `v-form-a11y` 表单、原生 button、抽屉 / 弹窗焦点进入标题、关闭后焦点回到触发按钮 |
| 响应式 | 复用既有断点（≤1023px 抽屉 / 弹窗全宽、床位网格自适应）；表格包 `.table-scroll` |
| 类型 | 宿舍类型定义在 `frontend/src/types/index.ts`；接口封装在 `frontend/src/api/dorm.ts` |

## 6. 页面与接口对应

| 页面 | 主要接口 |
| --- | --- |
| `/dorm/rooms` | `/api/dorm/buildings/**`、`/api/dorm/rooms/**`、`/api/dorm/beds/**` |
| `/dorm/assign` | `/api/dorm/students/available`、`/api/dorm/assignments`、`/api/dorm/assignments/{id}/checkout`、`/api/dorm/students/{id}/history`、`/api/classes/options` |
| `/dorm/transfers` | `/api/dorm/transfers/**`、`/api/dorm/students/in-residence`、`/api/dorm/buildings/options`、`/api/dorm/rooms/options`、`/api/dorm/rooms/{id}/beds` |

接口字段详见 [SPEC-dorm-api.md](SPEC-dorm-api.md)。

## 7. 已知事项

- 停用楼栋不出现在「房间与床位」页的楼栋下拉中，停用楼栋下的房间需先启用楼栋才能维护
  （测试报告 D-06，低等级，未修）。
- 既有 [SPEC-pages.md](SPEC-pages.md) 的菜单计数与页面矩阵尚未合并本轮 3 个页面（F-05）。
- 前端仓库无 vitest / jest 与快照基线；页面行为由环境外 Playwright 脚本覆盖，脚本未入库。
```

