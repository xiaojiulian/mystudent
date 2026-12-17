---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: service/impl/DormTransferServiceImpl.java · controller/DormTransferController.java · mapper/DormTransferRequestMapper.java
scope: 调宿申请的四态流转、审批副作用、锁顺序与历史追溯
verified-at: 2026-12-17
verified-by: human-review-gate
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
