---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: backend/.../config/WebConfig.java 注释 · controller/AuthController.java
verified-at: 2026-12-15
verified-by: human-review-gate
---

# LESSON：新增匿名接口必须同步加拦截器排除，否则恒 401

## 现象

小程序登录接口上线后，`POST /api/auth/miniapp/login` 一直返回 **401「未登录或登录已过期」**，
但账号密码是对的，接口里也没有任何鉴权代码。

## 根因

`AuthInterceptor` 注册在 `/api/**` 上，只排除了 `/api/auth/login`、`/api/auth/captcha`、`/error`。
新增的 `/api/auth/miniapp/login` 没进排除列表 → 请求进入拦截器时没有 Token，
在进入 Controller **之前**就被拦掉。

代码注释里专门写了这句警示：

> 小程序登录通道：匿名可达（漏加此路径将导致该接口恒 401）

## 修复

在 `WebConfig.addInterceptors` 的 `excludePathPatterns` 中显式加入该路径。
对应的集成测试 `MiniAppIntegrationTest` 覆盖了匿名登录链路。

## 教训（可复用）

1. **鉴权拦截器是「默认拒绝」**：任何新增的匿名接口（回调、健康检查、登录通道）都必须改 `WebConfig`。
2. 401 出现在 Controller 断点之前 → 先查拦截器排除列表，不要查业务代码。
3. 新增匿名接口必须同时补一条「不带 Token 也能通」的集成测试，否则回归时没人会发现。

## 相关

- `backend/src/main/java/com/example/student/config/WebConfig.java`
- `backend/src/main/java/com/example/student/security/AuthInterceptor.java`
- `backend/src/test/java/com/example/student/integration/MiniAppIntegrationTest.java`
- [SPEC-auth.md](../../specs/SPEC-auth.md)
