---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0003
verified-at: 2026-12-15
verified-by: human-review-gate
---

# ADR-0003：无状态 JWT + Redis 黑名单实现登出与改密失效

## 状态

draft（待人工 review）—— 依据 `security/JwtUtil.java`、`security/AuthInterceptor.java`、`service/impl/AuthServiceImpl.java`。

## 背景

需要无状态、可水平扩展的登录态；同时必须支持「退出登录」与「修改密码后旧 Token 立即失效」——
纯 JWT 无法主动吊销。

## 决策

- 签发：HS256，claims 含 `uid / role / realName / refId`，有效期 `JWT_EXPIRATION_MINUTES`（默认 120 分钟）。
- 校验：`AuthInterceptor` 验签 + 验有效期 + 查 Redis 黑名单 `auth:blacklist:<token>`。
- 吊销：退出登录、修改密码时把当前 Token 写入黑名单，TTL 设为 Token 剩余有效期（至自然过期）。
- 用户信息随 Token 携带，请求内通过 `UserContext` 读取，避免每请求查库。

## 后果

正面：
- 服务端无会话状态，除 Redis 黑名单外可任意扩容。
- 登出/改密能立即生效，不需要等 Token 过期。

代价 / 注意：
- Redis 不可用时鉴权整体不可用（强依赖），生产必须高可用。
- Token 内 `role` 是签发时的快照：角色被管理员变更后，旧 Token 仍按旧角色放行，直到过期或重新登录。
- 黑名单是「逐 Token」写入，登出量大时 Redis 键会增多，依赖 TTL 自动清理。

## 相关

- `backend/src/main/java/com/example/student/security/JwtUtil.java`
- `backend/src/main/java/com/example/student/security/AuthInterceptor.java`
- [SPEC-auth.md](../specs/SPEC-auth.md)
