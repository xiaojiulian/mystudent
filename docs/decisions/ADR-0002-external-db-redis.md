---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0002
verified-at: 2026-12-15
verified-by: human-review-gate
---

# ADR-0002：MySQL / Redis 使用宿主机外部实例，compose 不自带

## 状态

draft（待人工 review）—— 依据提交 `df508da`「refactor: 改为连接宿主机独立运行的 MySQL 8 与 Redis 6」、
`docker-compose.yml` 注释、`application.yml` 数据源配置。

## 背景

早期 compose 自带 MySQL / Redis 容器；macOS + Docker Desktop 场景下，用户机器上通常已有长期运行的
MySQL 8（3307）与 Redis 6（6379），再起一份容器会带来数据双份、端口冲突、备份对象不清的问题。

## 决策

compose 只编排 `backend` 与 `frontend` 两个服务：

- MySQL：`jdbc:mysql://host.docker.internal:3307/mystudent?...`，库需预先存在
- Redis：`host.docker.internal:6379`，无密码则 `REDIS_PASSWORD` 留空
- Linux 需显式 `extra_hosts: host.docker.internal:host-gateway`；Docker Desktop（macOS）自带
- 密码与 `JWT_SECRET` **无内置默认值**，缺失时启动失败（避免静默弱口令）
- Hikari `initialization-fail-timeout: 60000`：给容器启动时连接外部库的宽限

## 后果

正面：
- 数据只有一份，备份/恢复对象明确（见 `docs/DEPLOY-MACOS.md` §5.3）。
- compose 重建不丢数据。

代价 / 注意：
- 部署前置条件变多：库必须先建、外部实例必须可达（`DEPLOY-MACOS.md` §4.2.1/§4.2.2 有验证步骤）。
- 表结构由后端 `spring.sql.init.mode=always` 跑 `db/schema.sql` 维护，**不建库**（`CREATE DATABASE` 需手工执行）。
- 升级时重启后端即会重跑 `schema.sql`，该脚本必须保持幂等（`IF NOT EXISTS` / 条件式 DDL）。

## 相关

- `docker-compose.yml`、`backend/src/main/resources/application.yml`
- `docs/DEPLOY-MACOS.md`
- [ADR-0001](ADR-0001-nginx-reverse-proxy.md)
