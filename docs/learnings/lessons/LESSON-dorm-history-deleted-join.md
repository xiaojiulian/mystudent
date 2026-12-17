---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: mapper/DormAssignmentMapper.java · mapper/DormStudentMapper.java · mapper/DormTransferRequestMapper.java · DormViewAssembler.java
verified-at: 2026-12-17
verified-by: human-review-gate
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
