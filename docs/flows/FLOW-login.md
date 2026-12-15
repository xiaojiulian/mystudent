---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: security/AuthInterceptor.java · service/impl/AuthServiceImpl.java · service/impl/MiniAuthServiceImpl.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# FLOW：登录（Web / 小程序）

## Web 登录

```
浏览器                     后端
  │  GET /api/auth/captcha   │  生成验证码图，答案存 Redis（300s）
  │ ───────────────────────► │
  │ ◄─────────────────────── │  {data: {key, image}}
  │  POST /api/auth/login    │
  │  {username,password,     │  ① 校验验证码（一次性，用后即删）
  │   captchaKey, captcha}   │  ② 账号存在且 enabled
  │ ───────────────────────► │  ③ BCrypt 校验密码
  │                          │  ④ 签发 HS256 JWT（uid/role/refId/…）
  │ ◄─────────────────────── │  {token, user}
  │  存 localStorage.sms_token + sms_user
  │  路由守卫按 meta.roles 校验角色；不符 → /403
```

失败口径：
- 验证码错误 / 过期 → 业务错误码提示，需重新取图。
- 账号停用 → 拒绝登录。
- 连续 401（Token 过期或被加入黑名单）→ 清会话 + 带 `redirect` 回 `/login`。

## 小程序登录（免验证码）

```
小程序                              后端
  │ GET /api/auth/miniapp/login      │  匿名可达（WebConfig 已排除拦截）
  │ (账号密码)                        │  风控计数：10 分钟窗口内失败 5 次 → 锁定 10 分钟
  │ ───────────────────────────────► │
  │ ◄─────────────────────────────── │  {token, user}
  │ 存 uni storage（store/session.ts）│
```

冷启动：有 token 先走会话校验，失败则回登录页；页面数据空值统一走 `StateBlock`。

## 登出与改密

- `POST /api/auth/logout` → Token 写 Redis `auth:blacklist:<token>`，TTL 至自然过期。
- `PUT /api/auth/password` → 改密成功后同样把当前 Token 加入黑名单，强制重新登录。

## 涉及文件

| 环节 | 文件 |
| --- | --- |
| 拦截器 | `backend/.../security/AuthInterceptor.java`、`AuthorizationInterceptor.java` |
| Token | `backend/.../security/JwtUtil.java` |
| Web 登录页 | `frontend/src/views/LoginView.vue`、`frontend/src/store/user.ts`、`frontend/src/api/request.ts` |
| 小程序登录页 | `miniapp/src/pages/login/index.vue`、`miniapp/src/api/auth.ts` |
