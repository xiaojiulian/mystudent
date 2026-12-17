---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: 评审 D-03 / 测试报告 §7 · service/impl/Dorm*ServiceImpl.java · schema.sql
verified-at: 2026-12-17
verified-by: human-review-gate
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
