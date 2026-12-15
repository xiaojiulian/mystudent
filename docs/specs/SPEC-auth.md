---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: security/*.java · service/AuthService.java · config/WebConfig.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# SPEC：认证与授权

## 1. 令牌模型

- 算法：HS256（jjwt 0.12.x），密钥来自 `app.jwt.secret`（环境变量 `JWT_SECRET`，≥32 字符，缺失即启动失败）。
- 有效期：`app.jwt.expiration-minutes`（默认 120 分钟）。
- Claims：`sub`=用户名、`uid`、`role`、`realName`、`refId`（教师为 teacherId、学生为 studentId、管理员为空）。
- 传递方式：`Authorization` 头；`OPTIONS` 预检直接放行。

## 2. 校验链路

```
请求 → AuthInterceptor(/api/**)
        ├─ 无 Token / 解析失败 / 命中 Redis 黑名单 → 401
        └─ 成功 → UserContext.set(UserInfoVO)
     → AuthorizationInterceptor（读 @RequireRole）
        └─ 角色不符 → 403
     → Controller → Service（DataScope 再次收窄数据范围）
```

- Redis 键：`auth:blacklist:<token>`，退出登录 / 修改密码时写入，TTL 到 Token 自然过期。
- `UserContext` 在 `afterCompletion` 清理，避免线程复用串号。

## 3. 匿名接口白名单

`/api/auth/login`、`/api/auth/captcha`、`/api/auth/miniapp/login`、`/error`。
**新增匿名接口必须同步在 `WebConfig` 排除**，否则恒 401（见 lessons）。

## 4. 角色与数据范围

| 角色 | 数据范围 |
| --- | --- |
| ADMIN | 全校数据；删除类操作仅管理员可执行（`UserContext.requireAdmin()`） |
| TEACHER | 所授课程、所辖班级范围内的数据 |
| STUDENT | 仅本人（`/me` 系列接口与 selfOnly 页面） |

前端菜单/路由隐藏只影响可见性，**授权以服务层为准**。

## 5. 登录方式

### 5.1 Web 登录（账号密码 + 图形验证码）

1. `GET /api/auth/captcha` 取验证码（Redis 存 300 秒）。
2. `POST /api/auth/login` 提交账号、密码、验证码；密码 BCrypt 校验。
3. 返回 JWT；前端存 `localStorage.sms_token`。

### 5.2 小程序登录（免验证码）

- `POST /api/auth/miniapp/login`，匿名可达。
- 风控：`app.miniapp.login.max-failures=5`，`lock-minutes=10`，`fail-window-minutes=10`。
- 风控仅作用于该接口，不改动 Web 登录行为。

## 6. 失败响应

| 场景 | code | 前端处理 |
| --- | --- | --- |
| 未登录 / Token 过期 / 黑名单 | 401 | 清会话 → 带 `redirect` 回登录（不整页刷新、不死循环） |
| 角色不符 | 403 | 渲染 403 页；「返回看板」不造成 403 回环 |
| 参数校验失败 | 400 | 表单内提示 |
| 业务规则拒绝 | 409 | 页面按 code 分支提示 |
| 不存在 | 404 | 区块错误态 |

## 7. 账号初始化（`DataInitializer`，`INIT_DATA_ENABLED=true` 时）

| 账号 | 角色 | 初始口令环境变量 |
| --- | --- | --- |
| `admin` | ADMIN | `INIT_ADMIN_PASSWORD`（默认 Admin@12345） |
| `teacher01` | TEACHER | `INIT_TEACHER_PASSWORD`（默认 Teacher@12345） |
| `student01` | STUDENT | `INIT_STUDENT_PASSWORD`（默认 Student@12345） |

口令仅以 BCrypt 密文入库，代码与日志不打印明文；生产必须用环境变量覆盖。
