# macOS + Docker 部署方案

学生管理系统的生产级本地/内网部署指南，目标机器为 macOS（Apple Silicon M 系列与 Intel 均适用），运行时全部依赖 Docker，宿主机**不需要**安装 JDK、Maven、Node.js、MySQL 或 Redis。

---

## 1. 部署架构

```
                       macOS 宿主机（Docker Desktop）
┌────────────────────────────────────────────────────────────────────┐
│  docker compose 项目 student-management                             │
│                                                                    │
│  ┌──────────────────────┐        ┌──────────────────────────────┐  │
│  │  frontend (Nginx)    │        │  backend (Spring Boot 3.2)   │  │
│  │  nginx:1.27-alpine   │        │  eclipse-temurin:17-jre      │  │
│  │  静态资源 + /api 反代 │ ─────▶ │  :8080 /api/**               │  │
│  │  :80 → 宿主 :80      │        │  仅容器内网可达              │  │
│  └──────────────────────┘        └──────────────────────────────┘  │
│           ▲                                 │            │         │
│           │ 浏览器 :80                       │ JDBC       │ Lettuce  │
│           │                                 ▼            ▼         │
│      ┌────┴─────┐                  ┌──────────────┐  ┌───────────┐ │
│      │  浏览器   │                  │ mysql:8.0    │  │redis:7    │ │
│      └──────────┘                  │ :3306 内网   │  │:6379 内网 │ │
│                                    │ 数据卷持久化 │  │数据卷     │ │
│                                    └──────────────┘  └───────────┘ │
│  网络 sms-net（bridge），仅 frontend 暴露宿主端口                    │
└────────────────────────────────────────────────────────────────────┘
```

设计要点：

| 决策 | 原因 |
| --- | --- |
| 只有 `frontend` 映射宿主端口 | MySQL / Redis / 后端不出网，减少攻击面 |
| 前端 Nginx 同源反代 `/api` | 浏览器与接口同源，**不产生跨域**，无需放宽 CORS |
| 后端多阶段构建（Maven 编译 → JRE 运行） | 运行镜像不含 Maven 与源码，体积小、攻击面小 |
| 后端 `useradd` 非 root 运行 | 容器逃逸风险收敛 |
| 前后端都带 `HEALTHCHECK` | compose 用 `condition: service_healthy` 编排启动顺序，避免后端抢跑连不上库 |
| MySQL / Redis 使用具名数据卷 | `docker compose down` 不丢数据，只有 `down -v` 才清空 |
| 依赖全部由 `.env` 注入 | 密码与 JWT 密钥不写进代码仓库 |

---

## 2. 前置条件

1. **Docker Desktop for Mac**（含 Docker Compose v2）
   - Apple Silicon 下载 *Apple Silicon* 版，Intel 下载 *Intel Chip* 版：<https://www.docker.com/products/docker-desktop/>
   - 启动后确认菜单栏鲸鱼图标为运行状态
2. **磁盘空间** ≥ 6 GB（镜像约 1.5 GB，MySQL 数据卷另计）
3. **端口** `80` 未被占用（macOS 上通常被系统或 Apache 占用，见 4.2 节改为 8088 等）

验证环境：

```bash
docker --version          # Docker version 24+ 均可
docker compose version    # Docker Compose version v2.20+
docker info | grep -E 'Server Version|Operating System|Architecture'
```

> Apple Silicon 上 `Architecture` 应为 `aarch64`。本项目的 `mysql:8.0`、`redis:7-alpine`、`nginx:1.27-alpine`、`eclipse-temurin:17-jre`、`maven:3.9-eclipse-temurin-17`、`node:22-alpine` 均提供 arm64 官方镜像，**无需开启 Rosetta 模拟**。

---

## 3. 项目产物清单（部署相关）

```
.
├── docker-compose.yml          # 一键部署：mysql + redis + backend + frontend
├── docker-compose.dev.yml      # 仅本地依赖（MySQL/Redis），前后端在本机跑
├── .env.example                # 环境变量模板（复制为 .env）
├── backend/
│   ├── Dockerfile              # 多阶段构建：Maven 打包 → JRE 运行
│   ├── .dockerignore
│   └── src/main/resources/
│       ├── application.yml     # 全部连接信息走环境变量
│       └── db/schema.sql       # 启动时自动建表（IF NOT EXISTS，可重复执行）
└── frontend/
    ├── Dockerfile              # node 构建 → nginx 托管
    ├── nginx.conf              # SPA history 回退 + /api 反代
    └── .dockerignore
```

---

## 4. 部署步骤

### 4.1 拉取代码

```bash
git clone https://github.com/xiaojiulian/mystudent.git
cd mystudent
git checkout main        # 或部署分支 feat/student-management-system
```

### 4.2 配置环境变量

```bash
cp .env.example .env
openssl rand -base64 48                     # 生成 JWT 密钥，复制到下面 JWT_SECRET
```

编辑 `.env`，**必须修改**这三项：

```dotenv
WEB_PORT=80                                  # 80 被占用就改成 8088
MYSQL_ROOT_PASSWORD=换成强密码
REDIS_PASSWORD=换成强密码
JWT_SECRET=粘贴上一步 openssl 生成的字符串     # 长度必须 ≥ 32
INIT_DATA_ENABLED=false                      # 正式环境关闭演示数据
```

> `.env` 已加入 `.gitignore`，不会被提交。**不要**把真实密码写进 `docker-compose.yml`。

### 4.3 构建并启动

```bash
docker compose up -d --build
```

首次执行会依次做：拉取基础镜像 → Maven 拉依赖编译后端 → `npm ci` 构建前端 → 启动 mysql/redis（等健康检查通过）→ 启动 backend → 最后启动 frontend。

首次构建耗时参考（Apple Silicon，千兆网络）：

| 阶段 | 耗时 |
| --- | --- |
| 拉基础镜像（约 1.2 GB） | 3–8 分钟 |
| 后端 Maven 编译（含下拉依赖） | 2–5 分钟 |
| 前端 npm 构建 | 1–3 分钟 |
| 后续增量重建 | 通常 < 60 秒（依赖层有缓存） |

### 4.4 验证部署

```bash
docker compose ps            # 四个服务均为 Up，mysql/redis 显示 (healthy)
docker compose logs -f backend | grep 'Started StudentApplication'
curl -I http://localhost/    # HTTP/1.1 200 OK
```

浏览器访问 `http://localhost`（或 `http://localhost:8088`）：

1. 登录页出现图形验证码 → 说明 Nginx 反代与后端、Redis 三者链路正常
2. 用演示账号登录 → 看板指标与四张图表有数据
3. 打开「学生管理」「成绩管理」分页浏览正常

演示账号（`INIT_DATA_ENABLED=true` 时写入）：

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `123456` | 管理员，可删除数据 |
| `teacher01` | `123456` | 教师，不可删除数据 |

> 正式部署请把 `INIT_DATA_ENABLED` 设为 `false`，并自行创建管理员账号：先临时保持 `true` 完成首次启动，用 `admin / 123456` 登录后立即改密，再把该变量改为 `false` 并 `docker compose up -d` 重启后端。

---

## 5. 日常运维

### 5.1 常用命令

```bash
docker compose ps                          # 状态
docker compose logs -f --tail=200 backend  # 后端日志
docker compose logs -f frontend            # Nginx 访问日志
docker compose restart backend             # 重启单个服务
docker compose stop                        # 停止（保留容器与数据）
docker compose down                        # 删除容器，保留数据卷
docker compose down -v                     # 删除容器 + 数据卷（清库，慎用）
```

### 5.2 升级发版

```bash
git pull
docker compose up -d --build backend frontend   # 只重建改动过的服务
docker image prune -f                            # 清理旧镜像层
```

数据库结构变更：`db/schema.sql` 只包含 `CREATE TABLE IF NOT EXISTS`，加字段请自行写 `ALTER TABLE` 脚本在升级前执行（或在后续版本引入 Flyway）。

### 5.3 数据备份与恢复

```bash
# 备份（备份到宿主机当前目录）
docker compose exec -T mysql \
  sh -c 'exec mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --routines student_manager' \
  > backup-$(date +%Y%m%d-%H%M).sql

# 恢复
docker compose exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" student_manager' < backup-20261210-2100.sql
```

建议用 macOS `launchd` 或 `cron` 每日执行备份，并把 `.sql` 同步到 iCloud/外部存储。

### 5.4 查看资源占用

Docker Desktop → **Resources**，或：

```bash
docker stats --no-stream
```

---

## 6. macOS 专项注意事项

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| `bind: address already in use` (80) | macOS 自带的 Apache/其他服务占用 80 | `.env` 里 `WEB_PORT=8088` 后 `docker compose up -d` |
| 构建卡在 `npm ci` / `mvn dependency` | Docker Desktop 默认磁盘/CPU 配额偏小或网络慢 | Settings → Resources 调到 CPU ≥ 4、Memory ≥ 6 GB、Disk ≥ 20 GB；国内网络可给 Docker 配镜像加速 |
| Apple Silicon 上出现 `exec format error` | 误拉 amd64 镜像 | 确认未设置 `platform: linux/amd64`，本方案默认不指定即用原生 arm64 |
| 内存告警、容器被 OOM kill | Docker Desktop 内存上限过低（默认 2 GB 常见） | Resources → Memory 提到 6 GB 以上；后端已用 `-XX:MaxRAMPercentage=75` 自适应 |
| `docker compose` 报 command not found | 装的是旧版 docker-compose v1 | 升级 Docker Desktop，或改用 `docker compose`（v2 子命令） |
| 文件挂载后代码不生效 | Docker Desktop 的 gRPC-FUSE 缓存 | 本项目生产容器**不挂载源码**，无此问题；开发用 `docker-compose.dev.yml` 只挂数据卷 |
| 休眠后容器集体退出 | Docker Desktop 睡眠策略 | Settings → General 勾选 *Start Docker Desktop when you sign in* |

---

## 7. 安全建议（正式环境必做）

1. **改掉所有默认密码**：MySQL root、Redis 密码、JWT 密钥；`INIT_DATA_ENABLED=false`。
2. **不要直接暴露 MySQL / Redis**：当前 compose 未映射 3306/6379 到宿主机，保持这一状态。
3. **接口文档默认关闭**：`frontend/nginx.conf` 中 `/v3/api-docs`、`/swagger-ui` 已返回 404；需要联调时临时注释。
4. **启用 HTTPS**：公网部署请加反向代理（Caddy / Traefik / Nginx + Let's Encrypt）。在 `nginx.conf` 的 server 块中增加 443 监听与证书挂载，并在 compose 里映射 443。
5. **限制 Redis 内存**：如后续把 Redis 用作热点缓存，在 compose 中追加 `--maxmemory 256mb --maxmemory-policy allkeys-lru` 参数。
6. **定期更新基础镜像**：`docker compose pull mysql redis` 后重建，获取安全补丁。
7. **日志轮转**：长期运行建议在 compose 的服务上追加

```yaml
    logging:
      driver: json-file
      options:
        max-size: "20m"
        max-file: "5"
```

---

## 8. 故障排查速查表

| 症状 | 排查命令 | 常见原因 |
| --- | --- | --- |
| 浏览器打不开页面 | `docker compose ps`、`docker compose logs frontend` | frontend 未启动 / 端口未映射 / WEB_PORT 冲突 |
| 登录页无验证码图片 | `docker compose logs backend \| tail -50` | 后端未起、Redis 连接失败（密码不一致） |
| 登录提示“用户名或密码错误” | `docker compose logs backend` | 库未初始化（`INIT_DATA_ENABLED=false` 且未建账号） |
| 后端启动报 `Communications link failure` | `docker compose logs mysql` | MySQL 仍在初始化，compose 健康检查会重试；若持续失败检查密码 |
| 后端启动报 `NOAUTH Authentication required` | 比对 `.env` 与 compose 中 `REDIS_PASSWORD` | Redis 密码未同步 |
| 接口 502 Bad Gateway | `docker compose logs backend`、`docker compose ps` | 后端容器重启中或崩溃 |
| 接口 401 但已登录 | 浏览器 DevTools → Network → 请求头无 `Authorization` | 本地 localStorage token 过期，重新登录 |
| 中文乱码 | `docker compose exec mysql mysql -uroot -p -e "SHOW VARIABLES LIKE 'character_set%'"` | 应为 `utf8mb4`；本项目已固定字符集 |
| 构建报 Maven 下载失败 | 重试 `docker compose build backend` | 网络抖动，Maven 层缓存会自动续上 |

常用深挖命令：

```bash
docker compose exec backend sh          # 进后端容器
docker compose exec mysql sh            # 进 MySQL 容器
docker compose exec redis redis-cli -a "$REDIS_PASSWORD"   # 进 Redis
docker inspect --format '{{.State.Health.Status}}' sms-backend
```

---

## 9. 与本地开发部署的差异

| 场景 | 命令 | 说明 |
| --- | --- | --- |
| 生产/演示一键部署 | `docker compose up -d --build` | 全部四个服务容器化 |
| 本地开发 | `docker compose -f docker-compose.dev.yml up -d` 起 MySQL+Redis，再 `cd backend && mvn spring-boot:run`、`cd frontend && npm run dev` | 前后端热更新，前端 5173 经 Vite 代理到本机 8080 |
| 只重建后端 | `docker compose up -d --build backend` | 前端产物不变 |
| 完全清理后重来 | `docker compose down -v && docker compose up -d --build` | 会清空数据库数据 |

---

## 10. 部署验收清单

- [ ] `docker compose ps` 四个服务 Up，mysql/redis 为 `healthy`
- [ ] `curl -I http://localhost/` 返回 200
- [ ] 登录页验证码图片正常显示
- [ ] 用 `admin / 123456` 能登录并跳转看板
- [ ] 看板 7 个指标卡有数值，四张 ECharts 图正常渲染
- [ ] 学生 / 教师 / 班级 / 课程 / 成绩五个页面分页、搜索、弹窗表单可用
- [ ] 成绩页点击学生姓名可打开成绩单抽屉，平均分与已获学分正确
- [ ] 用 `teacher01` 登录看不到删除按钮（权限校验生效）
- [ ] `docker exec sms-backend` 内非 root 用户（`id` 显示 uid=10001）
- [ ] 执行一次备份命令，`.sql` 文件非空
