---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: frontend/src/config/menu.ts · views/LayoutView.vue · router/index.ts · docs/specs/SPEC-pages.md
verified-at: 2026-12-17
verified-by: human-review-gate
---

# LESSON：菜单从扁平改二级分组，三处会一起坏

## 现象

给侧边菜单增加「宿舍管理」分组（3 个子项）后，容易出现以下一种或多种问题：

- 分组渲染成空白，或子项串到别的菜单下；
- 子页面高亮不到对应菜单（`activeMenuPath` 返回父路径）；
- 非 ADMIN 仍能看到分组，或菜单项数量与文档对不上。

## 根因

原菜单是**一层** `MenuEntry[]`，`LayoutView` 只渲染 `el-menu-item`，相关函数也只按一层写：

1. `menusForRole` 只过滤父级 `roles`，不递归过滤 `children`；
2. `activeMenuPath` 只对顶层路径做最长前缀匹配，子项路径永远匹配不到；
3. `LayoutView` 没有 `el-sub-menu` 分支，也不展开分组；
4. 菜单项计数（管理员 12 / 教师 10 / 学生 7）写进了注释与 `SPEC-pages.md`，
   新增 3 个叶子后两处立刻漂移。

## 修复

1. `MenuEntry` 增加可选 `children?: MenuEntry[]`；既有扁平项不受影响。
2. `menusForRole`：
   - 先按父级 `roles` 过滤；
   - 再对 `children` 按角色过滤；
   - 过滤后 `children` 为空的父项整项移除；
   - 不原地修改常量数组（`map` 返回新对象）。
3. `activeMenuPath`：展开全部叶子（含 `children`）做最长前缀匹配，返回叶子路径。
4. `LayoutView`：有 `children` 渲染 `el-sub-menu` + 子 `el-menu-item`，否则保持原分支；
   `el-menu` 设 `:default-openeds="['/dorm']"`。
5. **图标不得重复**：新增 `House / OfficeBuilding / Position / Switch`；
   `@element-plus/icons-vue` 已全量注册。
6. 计数更新为 ADMIN 叶子 15、顶层 13；`SPEC-pages.md` 由后续文档节点合并（本轮未改 verified 文件）。

## 教训（可复用）

1. 菜单结构变更时，要同时检查**渲染、角色过滤、高亮匹配**三处，不能只改渲染。
2. 递归结构上的过滤函数，必须明确「父级无可见子项时是否保留父项」，
   否则会出现空分组。
3. 菜单 / 页面数量别在多个地方各写一份；至少让注释与文档指向同一来源。
4. 改动既有导航结构时，先把既有扁平项回归一遍（三角色登录），
   确认「可选字段 + 保持原分支」没有破坏旧页面。

## 相关

- [SPEC-dorm-pages](../../specs/SPEC-dorm-pages.md) §1
- [SPEC-pages](../../specs/SPEC-pages.md)（本轮之前的页面矩阵，计数待合并）
- `frontend/src/config/menu.ts`、`frontend/src/views/LayoutView.vue`
