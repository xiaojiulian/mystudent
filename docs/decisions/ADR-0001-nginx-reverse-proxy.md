---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0001
verified-at: 2026-12-15
verified-by: human-review-gate
---

# ADR-0001：前端 nginx 单端口反代 `/api/` 到后端容器

## 状态

draft（待人工 review）—— 依据 `frontend/nginx.conf`、`docker-compose.yml`、提交 `d6a2e42`「修改访问端口」与 `7c8c6df`「Update Dockerfile front port」推定。

## 背景

前后端分离部署，若不反代，浏览器需要跨域访问后端，且对外暴露两个端口（8080 与前端端口），
CORS、Cookie、证书都要分别处理。

## 决策

前端镜像内置 nginx，监听 8088：

- `location /api/` → `proxy_pass http://backend:8080`（compose 服务名直连，不经宿主机）
- `location /` → `try_files $uri $uri/ /index.html`（SPA history 路由回退）
- `/assets/` 30 天 immutable 缓存；其余 `no-cache`
- 生产环境对 `/v3/api-docs`、`/swagger-ui` 返回 404，关闭接口文档公开访问

对外只发布一个端口：`${WEB_PORT:-8088}:8088`。

## 后果

正面：
- 同源部署，前端用相对路径 `/api`，无跨域；CORS 只用于本地开发（`CORS_ORIGINS` 默认 `localhost:5173`）。
- 后端 8080 只在 compose 网络内 `expose`，不映射到宿主机。

代价 / 注意：
- 前端静态资源更新后需要重建镜像；nginx 的 `proxy_read_timeout 60s` 对长请求是硬约束。
- 切换端口必须同时改 `nginx.conf` 的 `listen`、Dockerfile 暴露端口和 compose 映射，三处任一漏改就会 404/连不上（见提交 `d6a2e42`、`7c8c6df`）。

## 相关

- `frontend/nginx.conf`
- `docker-compose.yml`（frontend 服务）
- [ADR-0002](ADR-0002-external-db-redis.md)
