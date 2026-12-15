---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-15
source: 提交 49da167 / 04bd697 · miniapp/src/App.vue · miniapp/src/utils/navigate.ts · miniapp/src/pages/attendance/index.vue
verified-at: 2026-12-15
verified-by: human-review-gate
---

# LESSON：小程序冷启动守卫与前端筛选状态不一致

## 背景

小程序没有 vue-router，没有 `router.beforeEach`，也没有 URL 承载查询条件。
这两点各带来一类问题。

## 坑一：冷启动 / 后台切回时的登录守卫

**现象**：从后台切回小程序，或 401 后连续跳登录页，甚至跳不过去。

**根因与对策**（`utils/navigate.ts` + `App.vue`）：

小程序里做登录守卫需要**三处冗余**，缺一不可：

| 位置 | 作用 |
| --- | --- |
| `App.vue` 的 `onLaunch` | 从本地存储恢复会话（必须先于首个页面 `onShow`） |
| `uni.addInterceptor('navigateTo'…)` 全局导航拦截 | 拦截所有跳转 |
| 业务页 `onShow` 的 `ensureLoggedIn()` | 页面级兜底 |

另外用**一次性 `redirecting` 标志**防止 401 → 跳登录 → 再次 401 的死循环，
并在 `onShow` / 登录页 `onShow` 复位该标志，避免标志卡死后再也跳不动。

**教训**：「只在首页判断是否登录」在小程序里不成立；冷启动、切后台回来、页面栈恢复走的是不同路径。

## 坑二：日期范围校验与筛选状态不一致

**现象**（提交 `04bd697`）：修改日期范围后，汇总卡片与明细列表口径不一致，
有时还会带着错误的区间发请求。

**根因**：校验只做在「点击查询」的入口，而分页加载 / 下拉刷新走了另一条路径，
分别用 `rangeParams()` 取值；筛选状态（`start` / `end`）与「已生效的查询条件」是同一份 ref，
校验失败时请求仍可能带着半截条件发出。

**修复**：抽 `rangeParams()` 作为**唯一取参入口**；校验不通过时设置行内错误 `rangeError`
并**直接阻止请求**（不静默忽略）；分页加载与查询共用同一组参数。

**教训**：
1. 列表页的「筛选条件」与「已生效查询条件」要区分开，分页不能读当前输入值。
2. 校验必须拦在发请求之前，而不是发完之后提示。

## 相关

- `miniapp/src/App.vue`、`miniapp/src/utils/navigate.ts`、`miniapp/src/store/session.ts`
- `miniapp/src/pages/attendance/index.vue`
- [FLOW-login.md](../../flows/FLOW-login.md)
