# 学生管理系统

前后端分离的学生管理系统：学生、教师、班级、课程、成绩一体化管理，含数据看板。

- 一键部署（macOS + Docker）：[docs/DEPLOY-MACOS.md](docs/DEPLOY-MACOS.md)
- 本地开发：见下文「快速开始」

## 技术栈

**后端**

| 项 | 版本 / 说明 |
| --- | --- |
| Java | 17 |
| 构建 | Maven 3.9（不使用 Gradle） |
| 框架 | Spring Boot 3.2.5 |
| ORM | MyBatis-Plus 3.5.5（统一 `BaseMapper` / `IService`，Controller 不裸写 SQL） |
| 数据库 | MySQL 8.0（utf8mb4） |
| 缓存 | Redis 7（验证码 / JWT 黑名单 / 热点缓存） |
| 鉴权 | JWT（jjwt 0.12.6）无状态登录，密码 BCrypt 加密 |
| 校验与文档 | Jakarta Validation + springdoc-openapi（Swagger UI） |
| 其他 | 不使用 Lombok：DTO/VO 用 `record`，实体手写 getter/setter |

**前端**

| 项 | 版本 / 说明 |
| --- | --- |
| 框架 | Vue 3.4 + TypeScript 5 + Vite 5 |
| UI | Element Plus 2.x（不使用第二套 UI 库、不使用 jQuery） |
| 状态与路由 | Pinia + Vue Router 4（不使用 Redux） |
| 请求 | Axios |
| 图表 | ECharts 5（数据看板） |

## 目录结构

```
.
├── backend/                          # Spring Boot 后端
│   ├── pom.xml
│   ├── Dockerfile                    # 多阶段构建：Maven → JRE
│   └── src/main/java/com/example/student/
│       ├── controller/              # 接口层
│       ├── service/  service/impl/  # 业务层（IService / ServiceImpl）
│       ├── mapper/                  # 数据层（BaseMapper）
│       ├── entity/                  # 数据库实体
│       ├── dto/                     # 入参（record + Jakarta Validation）
│       ├── vo/                      # 出参（record）
│       ├── config/                  # MyBatis-Plus / Web / OpenAPI / 初始化数据
│       ├── security/                # JWT、鉴权拦截器、登录用户上下文
│       └── exception/               # 业务异常与全局异常处理
├── frontend/                         # Vue 3 前端
│   ├── Dockerfile                    # node 构建 → nginx 托管
│   ├── nginx.conf                    # SPA 回退 + /api 反向代理
│   └── src/{api,views,router,store,components,types}
├── docs/DEPLOY-MACOS.md              # macOS + Docker 部署方案
├── docker-compose.yml                # 一键部署：MySQL + Redis + 后端 + 前端
├── docker-compose.dev.yml            # 本地开发只起 MySQL + Redis
└── .env.example                      # 部署环境变量模板
```

## 快速开始

### 方式一：Docker 一键部署（推荐用于演示 / 内网部署）

前置条件：macOS 或 Linux 安装 Docker Desktop / Docker Engine（含 Compose v2）。

```bash
cp .env.example .env
# 编辑 .env：修改 MYSQL_ROOT_PASSWORD、REDIS_PASSWORD，并用 openssl rand -base64 48 生成 JWT_SECRET
docker compose up -d --build
```

访问 <http://localhost>（`.env` 中 `WEB_PORT` 可改端口）。架构、运维、备份、排查详见 [docs/DEPLOY-MACOS.md](docs/DEPLOY-MACOS.md)。

### 方式二：本地开发

#### 1. 启动 MySQL 与 Redis

```bash
docker compose -f docker-compose.dev.yml up -d
```

或使用自有实例，通过环境变量覆盖连接信息（见下表）。

### 2. 启动后端

```bash
cd backend
mvn spring-boot:run
```

- 启动时自动执行 `src/main/resources/db/schema.sql` 建表（`CREATE TABLE IF NOT EXISTS`，可重复执行）。
- 首次启动且表为空时写入演示数据：6 个教师、6 个班级、30 名学生、10 门课程、120 条成绩。
- 接口文档：<http://localhost:8080/swagger-ui/index.html>，OpenAPI JSON：`/v3/api-docs`。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173>，开发服务器已将 `/api` 代理到 `http://localhost:8080`。

### 演示账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `123456` | 管理员（可删除数据） |
| `teacher01` | `123456` | 教师（不可删除数据） |

登录需填写图形验证码，验证码文本存于 Redis，默认 300 秒过期。

## 可配置项

后端全部配置支持环境变量覆盖：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_HOST` / `MYSQL_PORT` | `localhost` / `3306` | MySQL 地址 |
| `MYSQL_DATABASE` | `student_manager` | 库名（utf8mb4） |
| `MYSQL_USERNAME` / `MYSQL_PASSWORD` | `root` / `root` | 账号密码 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | `localhost` / `6379` / 空 | Redis 连接 |
| `JWT_SECRET` | 内置开发密钥 | **生产环境必须替换** |
| `JWT_EXPIRATION_MINUTES` | `120` | Token 有效期（分钟） |
| `CORS_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许的前端来源 |
| `INIT_DATA_ENABLED` | `true` | 是否写入演示数据 |

## 功能说明

| 模块 | 能力 |
| --- | --- |
| 认证 | 图形验证码、JWT 无状态登录、退出登录（Redis 黑名单）、当前用户信息 |
| 学生 | 分页检索（姓名/学号、班级、状态）、增改删、下拉选项 |
| 教师 | 分页检索、增改删；存在关联课程时禁止删除 |
| 班级 | 分页检索、增改删、班主任绑定、学生人数统计；班内有学生时禁止删除 |
| 课程 | 分页检索（学期/教师/类型）、增改删；已有成绩时禁止删除 |
| 成绩 | 分页检索、录入与修改（学生+课程+学期唯一校验）、删除、单人成绩单 |
| 看板 | 概览指标、成绩分段分布、班级人数、入学年份趋势、课程类型占比 |

## 设计与安全约定

- 统一响应结构 `{code, message, data}`，`code=0` 表示成功；异常由全局处理器兜底。
- 业务异常（`BusinessException`）携带业务码，401 触发前端跳转登录。
- 密码仅以 BCrypt 密文存储，任何接口都不返回密码字段。
- 登录状态无状态：Token 校验签名与有效期，退出登录写入 Redis 黑名单至 Token 自然过期。
- 删除类操作仅管理员可执行（`UserContext.requireAdmin()`）。
- 删除采用 MyBatis-Plus 逻辑删除（`deleted` 字段）。
- 分页使用 MyBatis-Plus 分页插件，单页上限 100 条。

## 测试

```bash
cd backend && mvn test          # 后端单元测试
cd frontend && npm run build    # 前端类型检查 + 生产构建
```
