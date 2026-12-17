---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: backend/src/main/resources/application.yml · db/schema.sql · test/resources/db/h2-schema.sql
scope: 宿舍 5 张表的旧库升级、验证与回滚
verified-at: 2026-12-17
verified-by: human-review-gate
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
