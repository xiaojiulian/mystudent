# 学生管理系统 · 小程序端（uni-app）

面向**学生**的只读查询小程序，本期覆盖三块：**考勤 / 成绩 / 课表**。
构建目标 `mp-weixin`，交付形态为微信开发者工具「不校验合法域名」下的**预览版**（不做真机发布）。

## 1. 环境要求

| 项 | 版本 |
| --- | --- |
| Node.js | ≥ 18（实测 v22.23.5） |
| npm | ≥ 9（实测 10.9.9） |
| 后端 | `backend/` 在本机 `8080` 运行，`INIT_DATA_ENABLED=true`（含演示数据） |
| 微信开发者工具 | 用于导入构建产物预览 |

## 2. 运行方式

```bash
cd miniapp

# 1) 安装依赖（会生成 package-lock.json）
npm install

# 2) 类型检查
npm run typecheck

# 3) 构建小程序产物
npm run build:mp-weixin
```

产物位于 `miniapp/dist/build/mp-weixin/`。

### 导入微信开发者工具（预览）

1. 打开微信开发者工具 → 导入项目 → 目录选择 `miniapp/dist/build/mp-weixin`。
2. AppID 选择「**测试号 / 游客**」（工程使用 `touristappid`，无需真实 AppID 备案）。
3. 右上角「详情 → 本地设置」勾选
   **「不校验合法域名、web-view（业务域名）、TLS 版本以及 HTTPS 证书」**。
4. 后端需在本机 `8080` 运行；若开发者工具连不上 `localhost`，把 `miniapp/.env.production`
   的 `VITE_API_BASE` 改为局域网 IP（如 `http://192.168.1.10:8080/api`）后重新执行
   `npm run build:mp-weixin`。
   > `npm run build:mp-weixin` 以 **production** 模式运行，**只**读取 `.env.production`；
   > `.env.development` 仅对 `npm run dev:mp-weixin`（开发调试）生效。

### 演示账号（仅文档，不写入源码）

| 账号 | 密码 | 说明 |
| --- | --- | --- |
| `student01` | `Student@12345` | 学生（正常链路） |
| `admin` | `Admin@12345` | 管理员（用于负向验证：登录被拒） |
| `teacher01` | `Teacher@12345` | 教师（用于负向验证：登录被拒） |

## 3. 页面与接口

| 页面 | 路径 | 数据来源 |
| --- | --- | --- |
| 登录 | `pages/login/index` | `POST /api/auth/miniapp/login`（免图形验证码） |
| 考勤 | `pages/attendance/index`（TabBar 1） | `GET /api/attendance/stats/student` + `GET /api/attendance` |
| 成绩 | `pages/score/index`（TabBar 2） | `GET /api/scores/me` |
| 课表 | `pages/course/index`（TabBar 3） | `GET /api/miniapp/courses/mine` |
| 个人中心 | `pages/profile/index` | `GET /api/auth/me` / `POST /api/auth/logout` |

**数据范围**：一律由服务端按登录账号绑定的学生档案（`refId`）限定，前端**不传** `studentId`。
未绑定档案时服务端返回 `403 当前账号未绑定学生档案，请联系管理员`，页面渲染**无权态**并原样展示该文案。

## 4. 关键实现说明

- **请求层 `src/api/request.ts`**：服务端有两套错误通道，请求层**同时**判定
  `statusCode` 与 `body.code`。只判 `statusCode === 200` 会把「密码错误 401 / 账号锁定 429 /
  未绑定档案 403」静默当成成功。
- **403 不清会话**：登录态仍有效，页面渲染无权态；只有 401 才清会话并跳登录页（防循环跳转）。
- **空值口径**：统一显示「—」（`src/utils/format.ts` 的 `DASH`），不把「未录入 / 未点名」渲染为 0。
- **出勤率**：直接展示服务端返回值，`null` 时显示「—」，前端不重算。
- **提示文案**：登录失败等场景直接展示服务端 `message`，不做本地改写，也不做本地失败计数。

## 5. 目录结构

```
miniapp/
├── package.json  package-lock.json  vite.config.ts  tsconfig.json  index.html
├── .env.development  .env.production
└── src/
    ├── main.ts  App.vue  pages.json  manifest.json  uni.scss  types.ts
    ├── api/        request.ts  auth.ts  attendance.ts  score.ts  course.ts
    ├── store/      session.ts
    ├── utils/      format.ts  constants.ts  navigate.ts
    ├── components/ AppHeader.vue  StatCard.vue  StateBlock.vue  FilterBar.vue
    └── pages/      login/  attendance/  score/  course/  profile/
```

## 6. 本期范围外

通知公告、请假、账号管理、教师 / 管理员入口、选课 / 退课、成绩排名、考勤趋势图、
微信授权登录、真机发布与 HTTPS 域名接入 —— 均不在本期范围。
不变更 Web 端（`frontend/`）与后端（`backend/`）的任何行为。
