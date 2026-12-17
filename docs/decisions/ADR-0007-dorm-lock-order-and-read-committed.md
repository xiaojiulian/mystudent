---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: service/impl/Dorm*ServiceImpl.java · mapper/Dorm*Mapper.java · test/.../DormTransactionIsolationTest.java · design.md §7.6
adr: ADR-0007
scope: 宿舍写路径的事务隔离级别、加锁顺序与并发不超卖
verified-at: 2026-12-17
verified-by: human-review-gate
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
