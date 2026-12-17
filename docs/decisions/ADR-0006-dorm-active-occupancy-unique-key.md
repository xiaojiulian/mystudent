---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/resources/db/schema.sql · service/impl/Dorm*ServiceImpl.java · design.md §5.5/§5.6/§5.9
adr: ADR-0006
scope: 宿舍域「同一学生 / 同一床位仅一条在住」「同一学生仅一条待审批」的数据库级约束
verified-at: 2026-12-17
verified-by: human-review-gate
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
