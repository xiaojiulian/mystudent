---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: README.md 快速开始 · backend/src/main/resources/application.yml · miniapp/README.md
verified-at: 2026-12-15
verified-by: human-review-gate
---

# RUNBOOK：本地开发

## 前置条件

| 依赖 | 版本 / 地址 |
| --- | --- |
| JDK | 17 |
| Maven | 3.9+ |
| Node.js | ≥ 18（小程序实测 v22.23.5） |
| MySQL 8 | `localhost:3307`，库 `mystudent` 需先创建 |
| Redis 6 | `localhost:6379` |

```bash
CREATE DATABASE mystudent DEFAULT CHARACTER SET utf8mb4;
```

## 启动后端

```bash
cd backend
export MYSQL_PASSWORD=你的数据库口令            # 必填，无默认值，缺失即启动失败
export JWT_SECRET=$(openssl rand -base64 48)   # 必填，≥ 32 字符
export MYSQL_URL='jdbc:mysql://localhost:3307/mystudent?sslMode=REQUIRED&serverTimezone=Asia/Shanghai'
export REDIS_HOST=localhost
mvn spring-boot:run
```

预期：
- 启动时执行 `src/main/resources/db/schema.sql`（幂等，可重复执行）。
- 表为空且 `INIT_DATA_ENABLED=true` 时写入演示数据：3 个角色账号、6 教师、6 班级、30 学生、10 门课程及部分成绩/选课。
- 接口文档 <http://localhost:8080/swagger-ui/index.html>，OpenAPI JSON `/v3/api-docs`。

## 启动前端

```bash
cd frontend
npm install
npm run dev
```

访问 <http://localhost:5173>；Vite 已把 `/api` 代理到 `http://localhost:8080`。

## 启动小程序

```bash
cd miniapp
npm install
npm run typecheck
npm run build:mp-weixin
```

产物在 `miniapp/dist/build/mp-weixin/`，用微信开发者工具导入，勾选「不校验合法域名」。
后端需在本机 8080 运行且已初始化演示数据。

## 演示账号（仅初始化时写入）

| 用户名 | 角色 | 默认口令 | 覆盖变量 |
| --- | --- | --- | --- |
| `admin` | 管理员 | `Admin@12345` | `INIT_ADMIN_PASSWORD` |
| `teacher01` | 教师 | `Teacher@12345` | `INIT_TEACHER_PASSWORD` |
| `student01` | 学生 | `Student@12345` | `INIT_STUDENT_PASSWORD` |

Web 登录需图形验证码（Redis 存 300 秒）。

## 测试

```bash
cd backend && mvn test          # 单元 + 集成（H2 内存库 + 内存 Redis 替身，无需外部依赖）
cd frontend && npm run build    # vue-tsc 类型检查 + vite 生产构建
cd miniapp && npm run typecheck
```

集成测试用 `backend/src/test/resources/db/h2-schema.sql`，与 `db/schema.sql` 等价（去掉 MySQL 专属 DDL）。
**改 `schema.sql` 必须同步改 `h2-schema.sql`。**

## 常见问题

| 现象 | 原因 / 处理 |
| --- | --- |
| 后端启动即失败，提示缺少 `MYSQL_PASSWORD` / `JWT_SECRET` | 这两个变量无默认值，必须显式导出 |
| 启动 60 秒后连接池超时 | 外部 MySQL 不可达或未就绪（Hikari `initialization-fail-timeout=60000`） |
| 前端 401 后不断跳登录 | 检查 `store/user.ts` 与 `api/request.ts` 的 401 处理是否被绕过 |
| 小程序请求全部 401 | 检查后端 `WebConfig` 是否排除了 `/api/auth/miniapp/login` |
