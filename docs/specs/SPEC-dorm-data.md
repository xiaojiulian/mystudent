---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/resources/db/schema.sql · backend/src/main/java/com/example/student/entity/Dorm*.java · constant/DormConstants.java
scope: 宿舍域 5 张表的结构、状态码、唯一约束与数据不变量
verified-at: 2026-12-17
verified-by: human-review-gate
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
