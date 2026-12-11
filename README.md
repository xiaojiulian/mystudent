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
| 缓存 | Redis 6 / 7（验证码 / JWT 黑名单 / 热点缓存） |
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
├── docker-compose.yml                # 一键部署：后端 + 前端（复用宿主机独立 MySQL 8 / Redis 6）
└── .env.example                      # 部署环境变量模板
```

## 快速开始

### 方式一：Docker 一键部署（推荐用于演示 / 内网部署）

前置条件：macOS 已安装 Docker Desktop（含 Compose v2），并且**已有独立运行的 MySQL 8 与 Redis 6**
（连的是宿主机上的实例，不由本项目的 compose 启动）：

| 依赖 | 连接地址 |
| --- | --- |
| MySQL 8 | `host.docker.internal:3307`，库 `mystudent`，`root / 123456`，TLS（`sslMode=REQUIRED`） |
| Redis 6 | `host.docker.internal:6379`，无密码 |

```bash
cp .env.example .env
# 按需修改 .env：数据库地址/密码、JWT_SECRET（openssl rand -base64 48 生成）
# MYSQL_PASSWORD 与 JWT_SECRET 必填（无内置默认值），缺失时后端启动失败
docker compose up -d --build
```

访问 <http://localhost>（`.env` 中 `WEB_PORT` 可改端口）。架构、运维、备份、排查详见 [docs/DEPLOY-MACOS.md](docs/DEPLOY-MACOS.md)。

### 方式二：本地开发（连宿主机已有的 MySQL / Redis）

前端与后端在本机进程里跑，`localhost:3307` / `localhost:6379` 分别指向已有的 MySQL 8 与 Redis 6，
库 `mystudent` 需事先存在（`CREATE DATABASE mystudent DEFAULT CHARACTER SET utf8mb4;`）。

### 2. 启动后端

```bash
cd backend
export MYSQL_PASSWORD=你的数据库口令            # 必填，无默认值
export JWT_SECRET=$(openssl rand -base64 48)   # 必填，≥ 32 字符
export MYSQL_URL='jdbc:mysql://localhost:3307/mystudent?sslMode=REQUIRED&serverTimezone=Asia/Shanghai'
export REDIS_HOST=localhost
mvn spring-boot:run
```

- 启动时自动执行 `src/main/resources/db/schema.sql`：新建库时建全量表结构，
  旧库则补齐新增字段 / 新增表 / 生效唯一索引（条件式 DDL，可重复执行）。
- 首次启动且表为空时写入演示数据：3 个角色账号、6 个教师、6 个班级、30 名学生、
  10 门课程（含容量 / 选课窗口 / 开放年级 / 上课时间）、成绩与部分选课记录。
- 接口文档：<http://localhost:8080/swagger-ui/index.html>，OpenAPI JSON：`/v3/api-docs`。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173>，开发服务器已将 `/api` 代理到 `http://localhost:8080`。

### 演示账号

首次启动（`INIT_DATA_ENABLED=true`）会写入三个角色的演示账号；口令取自环境变量，
**不写死在代码、不打印到日志**：

| 用户名 | 环境变量 | 默认口令 | 角色 |
| --- | --- | --- | --- |
| `admin` | `INIT_ADMIN_PASSWORD` | `Admin@12345` | 管理员（可删除数据、管理账号） |
| `teacher01` | `INIT_TEACHER_PASSWORD` | `Teacher@12345` | 教师（不可删除数据） |
| `student01` | `INIT_STUDENT_PASSWORD` | `Student@12345` | 学生（仅本人数据） |

登录需填写图形验证码，验证码文本存于 Redis，默认 300 秒过期。
正式环境请先改这三项环境变量，或用 `admin` 登录后在「账号管理」中重置。

## 可配置项

后端全部配置支持环境变量覆盖：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `MYSQL_URL` | `jdbc:mysql://host.docker.internal:3307/mystudent?sslMode=REQUIRED&serverTimezone=Asia/Shanghai` | 完整 JDBC 连接串（容器内用 `host.docker.internal`，本机开发用 `localhost`） |
| `MYSQL_USERNAME` / `MYSQL_PASSWORD` | `root` / **必填** | 账号密码；`MYSQL_PASSWORD` 无默认值，缺失则启动失败 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | `host.docker.internal` / `6379` / 空 | Redis 连接（本机开发改成 `localhost`） |
| `JWT_SECRET` | **必填** | Token 签名密钥，≥ 32 字符；无默认值，缺失则启动失败 |
| `JWT_EXPIRATION_MINUTES` | `120` | Token 有效期（分钟） |
| `CORS_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 允许的前端来源 |
| `INIT_DATA_ENABLED` | `true` | 是否写入演示数据 |
| `INIT_ADMIN_PASSWORD` / `INIT_TEACHER_PASSWORD` / `INIT_STUDENT_PASSWORD` | `Admin@12345` / `Teacher@12345` / `Student@12345` | 演示账号初始口令（仅初始化时生效） |

## 功能说明

| 模块 | 能力 |
| --- | --- |
| 认证 | 图形验证码、JWT 无状态登录、退出登录（Redis 黑名单）、当前用户信息、修改本人密码 |
| 账号 | 账号 CRUD、启用/停用、角色分配与档案绑定、重置密码（仅管理员） |
| 学生 | 分页检索（姓名/学号、班级、状态）、增改删、下拉选项、本人档案 `/me`、Excel 导入（模板+校验+错误行）与导出 |
| 教师 | 分页检索、增改删；存在关联课程时禁止删除 |
| 班级 | 分页检索、增改删、班主任绑定、学生人数统计、分班/调班、班级名单 |
| 课程 | 分页检索（学期/教师/类型）、增改删、容量与选课窗口、开放年级、上课时间（多段） |
| 选课 | 可选课程（含不可选原因）、选课/退课、容量与窗口与冲突与年级校验、选课名单 |
| 成绩 | 分页检索、录入与修改（含**变更留痕**）、删除、单人成绩单、统计（均分/及格率/分段/排名）、本人成绩与 GPA、批量导入 |
| 考勤 | 按课程/日期点名、记录查询、个人与班级统计（出勤率口径见下） |
| 请假 | 学生提交/撤销、教师审批、审批通过后与考勤联动 |
| 公告 | 发布/编辑/撤回、列表与详情、已读标记与已读统计 |
| 看板 | 概览指标（按角色限定范围）、成绩分段分布、班级人数、入学年份趋势、课程类型占比 |

### 统计口径（服务端唯一来源）

- **出勤率**：应到 = 出勤 + 迟到 + 请假 + 缺勤；出勤率 =（出勤 + 迟到）/ 应到；请假计入应到不计缺勤；无数据返回 `null`（前端显示「—」）。
- **学生总数 / 班级人数**：未删除且学籍状态 ∈ {在读, 休学}，两者同口径。
- **成绩统计**：均分（2 位小数）、及格率（≥60，1 位小数）、分数段 0-59/60-69/70-79/80-89/90-100、排名按分数降序且并列同名次。
- **GPA**：4.0 制、按学分加权、2 位小数（换算表以校方口径为准，可在 `util/GpaCalc` 调整）。

## 设计与安全约定

- 统一响应结构 `{code, message, data}`，`code=0` 表示成功；异常由全局处理器兜底。
- 业务异常（`BusinessException`）携带业务码：`400` 参数/校验、`401` 未登录、`403` 越权、`404` 不存在、**`409` 业务规则拒绝**（编号重复、容量已满、时间冲突、窗口关闭等）。
- 密码仅以 BCrypt 密文存储，任何接口都不返回密码字段；初始化日志不打印明文口令。
- 登录状态无状态：Token 校验签名与有效期，退出登录 / 修改密码写入 Redis 黑名单至 Token 自然过期。
- 角色与数据范围在**服务层**强制：管理员全校、教师限所授课程与所辖班级、学生仅本人（前端隐藏不作为授权依据）。
- 删除类操作仅管理员可执行（`UserContext.requireAdmin()`）。
- 删除采用 MyBatis-Plus 逻辑删除（`deleted` 字段）；删除学生**不再连带删除其成绩/考勤/选课历史**。
- 唯一性基于「生效记录」：库表用生成列 `IF(deleted=0, 业务键, NULL)` + 唯一索引，删除后同一编号可复用。
- 分页使用 MyBatis-Plus 分页插件，默认 10 条，单页上限 100 条。

## 测试

```bash
cd backend && mvn test          # 单元测试 + 集成测试（H2 内存库，无需外部 MySQL/Redis）
cd frontend && npm run build    # 前端类型检查 + 生产构建
```

集成测试用 `src/test/resources/db/h2-schema.sql`（与 `db/schema.sql` 等价、去掉 MySQL 专属的
条件式 DDL）在 H2 MySQL 兼容模式下跑真实 HTTP 链路，并用内存 Redis 替身覆盖验证码与令牌黑名单。
