---
status: needs-review
generated-by: ai-project-doc-init
generated-at: 2026-12-15
adr: ADR-0005
---

# ADR-0005：小程序端独立登录通道与 `touristappid`

## 状态

needs-review —— 代码事实可确认；「为何选 touristappid」属推断，需人工确认后改 verified。

## 背景

小程序端（uni-app / mp-weixin）面向学生，只做只读查询（考勤 / 成绩 / 课表）。
Web 登录带图形验证码，小程序无法复用验证码交互；且本期交付形态是
微信开发者工具「不校验合法域名」下的预览版，不做真机发布。

## 决策（代码事实）

- 新增免验证码登录接口 `POST /api/auth/miniapp/login`（`MiniAuthService`），匿名可达：
  `WebConfig` 的拦截器排除列表已显式加入该路径。
- 风控不建表，状态全存 Redis：`auth:miniapp:fail:*`，阈值 `app.miniapp.login.max-failures=5`、
  `lock-minutes=10`、`fail-window-minutes=10`。
- 该通道仅作用于小程序登录，不改动 Web 登录行为。
- `miniapp/src/manifest.json` 中 `mp-weixin.appid = "touristappid"`，顶层 `appid` 为空。
- 课程数据走独立接口 `GET /api/miniapp/courses/mine`（仅 STUDENT）。

## 待确认（needs-review）

1. `touristappid` 是开发者工具「游客模式」专用值——正式发布是否需替换为真实 AppID 与后台配置合法域名？
2. 小程序当前只做账号密码登录，**未接入**微信 `code2session`（无 openid 换取逻辑）；是否为后续规划？
3. 风控阈值 5 次 / 10 分钟锁定 10 分钟是否为运营最终确认值？

## 后果

正面：
- 小程序无需验证码 UI，交互链路短；风控独立，不影响 Web。
- 免发布形态下可直接演示。

代价 / 注意：
- 与 Web 相比少一层图形验证码，安全性依赖「失败计数 + 锁定」兜底。
- 若换真实 AppID 发布，需同步配置微信后台合法域名、修改 `manifest.json`。

## 相关

- `backend/src/main/java/com/example/student/service/MiniAuthService.java`
- `backend/src/main/java/com/example/student/controller/AuthController.java`、`MiniAppCourseController.java`
- `backend/src/main/java/com/example/student/config/WebConfig.java`
- `miniapp/README.md`、`miniapp/src/manifest.json`
