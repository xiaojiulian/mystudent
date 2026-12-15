---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: docs/DEPLOY-MACOS.md §5 · docker-compose.yml
verified-at: 2026-12-15
verified-by: human-review-gate
---

# RUNBOOK：升级发版与回滚

> 部署前置、环境变量含义、验收清单见既有文档 [../DEPLOY-MACOS.md](../DEPLOY-MACOS.md)。本文件只讲「改完代码怎么上、上坏了怎么退」。

## 1. 常规发版

```bash
git pull
docker compose up -d --build backend frontend   # 只重建改动过的服务
docker image prune -f                            # 清理旧镜像层
```

只改前端 → 只重建 `frontend`；只改后端 → 只重建 `backend`。

## 2. 数据库结构变更

`db/schema.sql` 同时承担两个角色：

- 新建库：完整建表脚本（`CREATE TABLE IF NOT EXISTS`）
- 旧库升级：**幂等升级脚本**，末尾用 `information_schema` 判断后动态 `ALTER TABLE`

```bash
# 旧库升级：重启后端即可（spring.sql.init.mode=always 重跑 schema.sql，重复执行不报错）
docker compose up -d --build backend

# 核对升级结果
mysql -h 127.0.0.1 -P 3307 -u root -p --ssl mystudent -e "SHOW TABLES; SHOW COLUMNS FROM course;"
```

> ⚠️ 旧库若存在重复的学号 / 班级编号 / 工号 / 课程编号（历史脏数据），新增「生效唯一索引」会失败。
> 必须先人工去重再升级。

**改动清单必须三处同步**：
1. `backend/src/main/resources/db/schema.sql`（MySQL）
2. `backend/src/test/resources/db/h2-schema.sql`（H2 等价脚本，否则 `mvn test` 挂）
3. 对应的 `entity` / `dto` / `vo`

## 3. 发版前门禁

```bash
cd backend && mvn test          # 必须全绿
cd frontend && npm run build    # vue-tsc 无错 + 构建成功
cd miniapp && npm run typecheck
```

## 4. 发版后验证

按 [../DEPLOY-MACOS.md](../DEPLOY-MACOS.md) §4.4 与 §10 验收清单执行，最小集：

1. `docker compose ps` 两容器 healthy
2. 访问 `http://localhost:<WEB_PORT>` 能打开登录页
3. 三个演示账号各登录一次，进入看板
4. 学生端 `/api/leaves/me`、`/api/scores/me` 返回 200 且仅本人数据
5. 若动了接口文档开关，确认 `/swagger-ui.html` 按预期 404 或可访问

## 5. 回滚

```bash
git log --oneline -10
git checkout <上一个稳定提交>
docker compose up -d --build backend frontend
```

注意：
- **数据库不回滚**。`schema.sql` 只做增量（加表 / 加列 / 加索引），回滚代码不影响已加的列；
  若本次发版做了不兼容的 DDL（删列、改类型），必须用上一步的备份恢复（见 DEPLOY §5.3）。
- 前端是静态资源，回滚只需重建镜像。
- Token 不受影响；若回滚版本不识别新 claim，需提示用户重新登录。

## 6. 故障速查

| 现象 | 排查 |
| --- | --- |
| 后端重启失败，日志报连接池超时 | 外部 MySQL / Redis 不可达；`docker compose logs backend` |
| 页面 502 | nginx 反代到 `backend:8080` 失败，后端未 healthy |
| 页面 404（刷新子路由） | nginx `try_files` 被改坏 |
| 接口文档暴露 | 检查 nginx 的 `/v3/api-docs`、`/swagger-ui` 是否仍 `return 404` |
| 前端调接口 401 但 Token 有效 | Redis 黑名单误命中 / Redis 不可用 |
