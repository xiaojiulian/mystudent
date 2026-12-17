---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: service/impl/DormAssignmentServiceImpl.java · controller/DormAssignmentController.java · mapper/DormAssignmentMapper.java
scope: 宿舍分配 / 退宿 / 住宿历史（含并发锁与学生删除保护）
verified-at: 2026-12-17
verified-by: human-review-gate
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
