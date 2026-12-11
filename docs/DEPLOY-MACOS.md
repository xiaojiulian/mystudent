# macOS + Docker 部署方案

学生管理系统的生产级本地/内网部署指南，目标机器为 macOS（Apple Silicon M 系列与 Intel 均适用），运行时全部依赖 Docker，宿主机**不需要**安装 JDK、Maven、Node.js、MySQL 或 Redis。

---

## 1. 部署架构

```
                       macOS 宿主机（Docker Desktop）
┌────────────────────────────────────────────────────────────────────────┐
│  docker compose 项目（本仓库，只起两个容器）                              │
│                                                                        │
│  ┌──────────────────────┐        ┌──────────────────────────────┐      │
│  │  frontend (Nginx)    │        │  backend (Spring Boot 3.2)   │      │
│  │  nginx:1.27-alpine   │        │  eclipse-temurin:17-jre      │      │
│  │  静态资源 + /api 反代 │ ─────▶ │  :8080 /api/**               │      │
│  │  :80 → 宿主 :80      │        │  仅容器内网可达              │      │
│  └──────────────────────┘        └──────────────────────────────┘      │
│           ▲                            │                  │            │
│           │ 浏览器 :80                  │ JDBC(3307, TLS)  │ Lettuce     │
│           │                            ▼                  ▼            │
│      ┌────┴─────┐        ┌───────────────────────┐ ┌──────────────────┐│
│      │  浏览器   │        │ host.docker.internal  │ │host.docker.internal││
│      └──────────┘        │ :3307  MySQL 8        │ │ :6379  Redis 6    ││
│                          │ （宿主机上已独立运行）  │ │（宿主机上已独立运行）││
│                          └───────────────────────┘ └──────────────────┘│
│  网络 sms-net（bridge），仅 frontend 暴露宿主端口                        │
└────────────────────────────────────────────────────────────────────────┘
```

**数据库和缓存不在本项目的 compose 里**，而是 macOS 上已经独立运行的 Docker 实例：
MySQL 8 映射到宿主机 `3307`，Redis 6 映射到宿主机 `6379`。后端容器通过
`host.docker.internal` 访问它们（Docker Desktop for Mac 内置该域名）。

设计要点：

| 决策 | 原因 |
| --- | --- |
| 只有 `frontend` 映射宿主端口 | 后端不出网，减少攻击面 |
| MySQL / Redis 复用宿主机已有实例 | 避免重复部署、数据不分散；3307/6379 已有端口区分 |
| 容器内用 `host.docker.internal` 连接 | 容器内 `localhost` 指向容器自身，必须走宿主网关 |
| `extra_hosts: host.docker.internal:host-gateway` | Docker Desktop 自带；该配置让 Linux 宿主机同样可用 |
| 前端 Nginx 同源反代 `/api` | 浏览器与接口同源，**不产生跨域**，无需放宽 CORS |
| 后端多阶段构建（Maven 编译 → JRE 运行） | 运行镜像不含 Maven 与源码，体积小、攻击面小 |
| 后端 `useradd` 非 root 运行 | 容器逃逸风险收敛 |
| 前后端都带 `HEALTHCHECK` | compose 用 `condition: service_healthy` 编排启动顺序 |
| 数据库连接信息由 `.env` 注入 | 密码不写进代码仓库 |
| JDBC 使用 `sslMode=REQUIRED` | 强制 TLS 连接 MySQL 8（兼容 MySQL 8 默认认证插件） |

---

## 2. 前置条件

1. **Docker Desktop for Mac**（含 Docker Compose v2）
   - Apple Silicon 下载 *Apple Silicon* 版，Intel 下载 *Intel Chip* 版：<https://www.docker.com/products/docker-desktop/>
   - 启动后确认菜单栏鲸鱼图标为运行状态
2. **已有的独立 MySQL 8 与 Redis 6**（本项目不负责启动）
   - MySQL 8 容器映射到宿主机 **3307**，`root / 123456`，已开启 TLS（MySQL 8 默认自带自签证书）
   - Redis 6 容器映射到宿主机 **6379**，无密码
   - 自检命令见 4.1 节
3. **磁盘空间** ≥ 4 GB（前后端镜像合计约 1.2 GB）
4. **端口** `80` 未被占用（macOS 上通常被系统或 Apache 占用，见 4.2 节改为 8088 等）

验证环境：

```bash
docker --version          # Docker version 24+ 均可
docker compose version    # Docker Compose version v2.20+
docker info | grep -E 'Server Version|Operating System|Architecture'
```

> Apple Silicon 上 `Architecture` 应为 `aarch64`。本项目的 `eclipse-temurin:17-jre`、`maven:3.9-eclipse-temurin-17`、`nginx:1.27-alpine`、`node:22-alpine` 均有 arm64 官方镜像，**无需开启 Rosetta 模拟**。

---

## 3. 项目产物清单（部署相关）

```
.
├── docker-compose.yml          # 一键部署：backend + frontend（MySQL/Redis 用宿主机已有实例）
├── .env.example                # 环境变量模板（复制为 .env）
├── backend/
│   ├── Dockerfile              # 多阶段构建：Maven 打包 → JRE 运行
│   ├── .dockerignore
│   └── src/main/resources/
│       ├── application.yml     # 全部连接信息走环境变量（口令无默认值，缺失即启动失败）
│       └── db/schema.sql       # 启动时自动建表 + 旧库幂等升级（IF NOT EXISTS + 条件式 DDL）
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

编辑 `.env`，重点是：

```dotenv
WEB_PORT=80                                  # 80 被占用就改成 8088

# 外部 MySQL 8（宿主机 3307，容器内经 host.docker.internal 访问）
MYSQL_URL=jdbc:mysql://host.docker.internal:3307/mystudent?sslMode=REQUIRED&serverTimezone=Asia/Shanghai&useUnicode=true&characterEncoding=utf8&rewriteBatchedStatements=true
MYSQL_USERNAME=root
MYSQL_PASSWORD=123456

# 外部 Redis 6（宿主机 6379，无密码则留空）
REDIS_HOST=host.docker.internal
REDIS_PORT=6379
REDIS_PASSWORD=

JWT_SECRET=粘贴上一步 openssl 生成的字符串     # 长度必须 ≥ 32
INIT_DATA_ENABLED=false                      # 正式环境关闭演示数据

# 演示账号初始口令（仅 INIT_DATA_ENABLED=true 时生效；代码与日志不打印明文）
INIT_ADMIN_PASSWORD=Admin@12345
INIT_TEACHER_PASSWORD=Teacher@12345
INIT_STUDENT_PASSWORD=Student@12345
```

> ⚠️ `MYSQL_PASSWORD` 等密码写在 `.env` 里，而 `.env` 已在 `.gitignore` 中，不会被提交。
> **不要**直接改 `docker-compose.yml` 里的默认值。
>
> `MYSQL_PASSWORD` 与 `JWT_SECRET` **没有内置默认值**：缺失时后端启动即失败（NFR-B3），
> 这是刻意设计，避免静默使用弱口令。

### 4.2.1 准备数据库

首次部署需要在外部 MySQL 8 里建库（表结构由后端启动时自动创建）：

```bash
# 在宿主机执行（需要 mysql 客户端，或用 docker exec 进入已有的 MySQL 容器）
mysql -h 127.0.0.1 -P 3307 -u root -p123456 --ssl \
  -e "CREATE DATABASE IF NOT EXISTS mystudent DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

若 MySQL 容器里已有同名库可跳过。连接必须带 `--ssl`，否则在 `require_secure_transport` 或
`sslMode=REQUIRED` 下会握手失败。

### 4.2.2 验证外部依赖

在宿主机（不是容器内）先确认两个实例可达：

```bash
mysql -h 127.0.0.1 -P 3307 -u root -p123456 --ssl -e "SELECT VERSION();"
redis-cli -h 127.0.0.1 -p 6379 ping        # 期望 PONG
```

再进容器确认 `host.docker.internal` 可解析：

```bash
docker run --rm --add-host host.docker.internal:host-gateway alpine sh -c "getent hosts host.docker.internal"
```

> `.env` 已加入 `.gitignore`，不会被提交。**不要**把真实密码写进 `docker-compose.yml`。

### 4.3 构建并启动

```bash
docker compose up -d --build
```

首次执行会依次做：拉取基础镜像 → Maven 拉依赖编译后端 → `npm ci` 构建前端 → 启动 backend（等其探活通过）→ 启动 frontend。
后端的 `HEALTHCHECK` 会请求 `/v3/api-docs`，因此它对 MySQL / Redis 的连接必须已正常。

首次构建耗时参考（Apple Silicon，千兆网络）：

| 阶段 | 耗时 |
| --- | --- |
| 拉基础镜像（约 800 MB） | 3–6 分钟 |
| 后端 Maven 编译（含下拉依赖） | 2–5 分钟 |
| 前端 npm 构建 | 1–3 分钟 |
| 后续增量重建 | 通常 < 60 秒（依赖层有缓存） |

### 4.4 验证部署

```bash
docker compose ps                                    # backend / frontend 均为 Up，backend 为 (healthy)
docker compose logs -f backend | grep -E 'Started StudentApplication|HikariPool-1 - Start completed'
curl -I http://localhost/                            # HTTP/1.1 200 OK
curl -s http://localhost/api/auth/captcha | head -c 120   # 返回验证码 JSON 说明反代+后端+Redis 全通
```

> backend 的日志里应出现 `HikariPool-1 - Start completed`，说明已连上外部 MySQL 8；
> `auth:captcha:*` 写入外部 Redis 说明缓存可用。

浏览器访问 `http://localhost`（或 `http://localhost:8088`）：

1. 登录页出现图形验证码 → 说明 Nginx 反代与后端、Redis 三者链路正常
2. 用演示账号登录 → 看板指标与四张图表有数据
3. 打开「学生管理」「成绩管理」分页浏览正常

演示账号（`INIT_DATA_ENABLED=true` 时写入；口令取自 `.env`，代码与日志均不打印明文）：

| 用户名 | 口令环境变量 | 默认口令 | 角色 |
| --- | --- | --- | --- |
| `admin` | `INIT_ADMIN_PASSWORD` | `Admin@12345` | 管理员，可删除数据、管理账号 |
| `teacher01` | `INIT_TEACHER_PASSWORD` | `Teacher@12345` | 教师，不可删除数据 |
| `student01` | `INIT_STUDENT_PASSWORD` | `Student@12345` | 学生，仅本人数据 |

> 正式部署请把 `INIT_DATA_ENABLED` 设为 `false`，并在首次初始化前就把三个口令环境变量改成强口令。
> 若已用默认口令初始化过，请用 `admin` 登录后在「账号管理」中重置，或直接改库后再上线。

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

数据库结构变更：`db/schema.sql` 既是新建库的完整脚本（`CREATE TABLE IF NOT EXISTS`），
也是旧库的**幂等升级脚本**——脚本末尾用 `information_schema` 判断后动态执行 `ALTER TABLE`，
补齐新增字段（`course.capacity/enroll_start/enroll_end/open_grades`、`sys_user.teacher_id/student_id`、
`score.updated_by/updated_by_name`）、新增表与「生效记录唯一」索引（生成列 + 唯一索引）。

```bash
# 旧库升级：重启后端即可（spring.sql.init.mode=always 会重跑 schema.sql，重复执行不报错）
docker compose up -d --build backend

# 手工核对升级结果（在宿主机执行）
mysql -h 127.0.0.1 -P 3307 -u root -p --ssl mystudent -e "SHOW TABLES; SHOW COLUMNS FROM course;"
```

> 若旧库中存在**重复的学号 / 班级编号 / 工号 / 课程编号**（历史脏数据），
> 新增生效唯一索引时会失败；请先去重再升级。脚本对已存在的列 / 索引不再重复创建，可反复执行。

### 5.3 数据备份与恢复

数据库在宿主机已有的 MySQL 容器里，备份用宿主机客户端或进该容器执行：

```bash
# 备份（宿主机当前目录）
MYSQL_PWD=123456 mysqldump -h 127.0.0.1 -P 3307 -u root --ssl \
  --single-transaction --routines --default-character-set=utf8mb4 mystudent \
  > backup-$(date +%Y%m%d-%H%M).sql

# 恢复
MYSQL_PWD=123456 mysql -h 127.0.0.1 -P 3307 -u root --ssl mystudent < backup-20261210-2100.sql
```

> Redis 只存验证码与 JWT 黑名单，均可重建，**不需要备份**。若后续用它做热点缓存，可对 `redis-cli` 执行 `BGSAVE` 并复制 AOF/RDB 文件。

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
| 文件挂载后代码不生效 | Docker Desktop 的 gRPC-FUSE 缓存 | 本项目容器**不挂载源码**，无此问题 |
| 休眠后容器集体退出 | Docker Desktop 睡眠策略 | Settings → General 勾选 *Start Docker Desktop when you sign in* |

---

## 7. 安全建议（正式环境必做）

1. **改掉所有默认密码**：外部 MySQL root、Redis 密码（如启用）、JWT 密钥；`INIT_DATA_ENABLED=false`。
2. **限制外部 MySQL / Redis 的暴露面**：这两个实例由你单独维护，端口映射应只绑 `127.0.0.1`（如 `127.0.0.1:3307:3306`），不要用 `0.0.0.0` 映射到公网。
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
| 登录页无验证码图片 | `docker compose logs backend \| tail -50` | 后端未起、Redis 连不上（`REDIS_HOST` 写成了 `localhost`） |
| 登录提示“用户名或密码错误” | `docker compose logs backend` | 库未初始化（`INIT_DATA_ENABLED=false` 且未建账号） |
| 后端启动报 `Communications link failure` | `docker compose logs backend \| grep -i sql` | 外部 MySQL 未起 / 端口不是 3307 / `MYSQL_URL` 里写了 `localhost` |
| 后端启动报 `Unknown database 'mystudent'` | `mysql -h 127.0.0.1 -P 3307 -uroot -p --ssl -e "SHOW DATABASES"` | 未执行 4.2.1 建库语句 |
| 后端启动报 `Access denied for user 'root'` | 比对 `.env` 的 `MYSQL_USERNAME` / `MYSQL_PASSWORD` | 外部 MySQL 密码与 `.env` 不一致 |
| 后端启动报 `SSL Connection required` / 握手失败 | 用 `mysql --ssl` 手动连一次 | 外部 MySQL `require_secure_transport=ON`，连接串必须保留 `sslMode=REQUIRED` |
| 后端启动报 `NOAUTH Authentication required` | 比对 `.env` 与外部 Redis 的 `requirepass` | Redis 密码未同步 |
| 后端启动报 `UnknownHostException: host.docker.internal` | `docker run --rm --add-host host.docker.internal:host-gateway alpine getent hosts host.docker.internal` | 非 Docker Desktop 环境；本 compose 已配 `extra_hosts`，删掉它重来 |
| 接口 502 Bad Gateway | `docker compose logs backend`、`docker compose ps` | 后端容器重启中或崩溃 |
| 接口 401 但已登录 | 浏览器 DevTools → Network → 请求头无 `Authorization` | 本地 localStorage token 过期，重新登录 |
| 中文乱码 | `docker compose exec mysql mysql -uroot -p -e "SHOW VARIABLES LIKE 'character_set%'"` | 应为 `utf8mb4`；本项目已固定字符集 |
| 构建报 Maven 下载失败 | 重试 `docker compose build backend` | 网络抖动，Maven 层缓存会自动续上 |

常用深挖命令：

```bash
docker compose exec backend sh          # 进后端容器
docker ps --format '{{.Names}}\t{{.Ports}}'   # 找到已有的 MySQL/Redis 容器名与端口
docker exec -it <mysql容器名> mysql -uroot -p     # 进已有 MySQL
redis-cli -h 127.0.0.1 -p 6379                 # 直连已有 Redis
docker inspect --format '{{.State.Health.Status}}' sms-backend
```

---

## 9. 与本地开发部署的差异

| 场景 | 命令 | 说明 |
| --- | --- | --- |
| 生产/演示一键部署 | `docker compose up -d --build` | 只容器化后端与前端，数据库/缓存用宿主机已有实例 |
| 本地开发 | `cd backend && mvn spring-boot:run`、`cd frontend && npm run dev` | 前后端热更新；本机进程用 `localhost:3307` / `localhost:6379` 连同一套数据库，前端 5173 经 Vite 代理到本机 8080 |
| 只重建后端 | `docker compose up -d --build backend` | 前端产物不变 |
| 完全清理后重来 | `docker compose down && docker compose up -d --build` | 不删数据库（数据在外部 MySQL 里），无 `-v` 可删 |

---

## 10. 部署验收清单

- [ ] 外部 MySQL 8（3307）与 Redis 6（6379）在宿主机可达
- [ ] `docker compose ps` 中 backend / frontend 为 Up，backend 为 `healthy`
- [ ] `curl -I http://localhost/` 返回 200
- [ ] 登录页验证码图片正常显示
- [ ] 用演示管理员账号能登录并跳转看板（口令取自 `.env` 的 `INIT_ADMIN_PASSWORD`，默认 `Admin@12345`）
- [ ] 用演示学生账号（`student01`，口令取自 `INIT_STUDENT_PASSWORD`）能登录，且看不到学生/账号管理菜单
- [ ] 看板 7 个指标卡有数值，四张 ECharts 图正常渲染
- [ ] 学生 / 教师 / 班级 / 课程 / 成绩五个页面分页、搜索、弹窗表单可用
- [ ] 成绩页点击学生姓名可打开成绩单抽屉，平均分与已获学分正确
- [ ] 用 `teacher01` 登录看不到删除按钮（权限校验生效）
- [ ] 直接调 `GET /api/students`（学生令牌）返回 `code=403`，`GET /api/enrollments/available`（学生令牌）返回可选课程
- [ ] `docker exec sms-backend` 内非 root 用户（`id` 显示 uid=10001）
- [ ] 执行一次备份命令，`.sql` 文件非空
- [ ] 后端容器日志中**不含任何明文口令**

> 说明：选课 / 考勤 / 请假 / 公告 / 账号 / 导入导出等**服务端接口已就绪**，
> 但对应前端页面尚未交付（属前端域），这些能力的验收请以 HTTP 接口为准（见 README「接口一览」）。
