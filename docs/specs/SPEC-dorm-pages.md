---
status: verified
generated-by: ai-project-doc-init
generated-at: 2026-12-17
source-commit: d877edd
source: frontend/src/router/index.ts · config/menu.ts · views/Dorm*View.vue · api/dorm.ts · utils/constants.ts
scope: 宿舍管理 3 个 Web 页面、菜单 / 路由角色门、交互与可访问性口径
verified-at: 2026-12-17
verified-by: human-review-gate
---

# SPEC：宿舍管理前端页面

## 1. 菜单与路由

### 1.1 菜单

`frontend/src/config/menu.ts` 在「教师管理」之后新增分组：

```ts
{
  path: '/dorm',
  title: '宿舍管理',
  icon: 'House',
  roles: [ROLE.ADMIN],
  children: [
    { path: '/dorm/rooms', title: '房间与床位', icon: 'OfficeBuilding', roles: [ROLE.ADMIN] },
    { path: '/dorm/assign', title: '宿舍分配', icon: 'Position', roles: [ROLE.ADMIN] },
    { path: '/dorm/transfers', title: '调宿申请', icon: 'Switch', roles: [ROLE.ADMIN] }
  ]
}
```

- `MenuEntry` 新增可选 `children?: MenuEntry[]`；`menusForRole` 先过滤父级、再过滤子级。
- `activeMenuPath` 展开全部叶子（含 `children`）做最长前缀匹配，保证子菜单高亮。
- `LayoutView.vue`：有 `children` 渲染 `el-sub-menu`，否则保持原 `el-menu-item`；
  `el-menu` 增加 `:default-openeds="['/dorm']"`。
- 菜单叶子计数：ADMIN 15（原 12 + 3）；TEACHER 10；STUDENT 7。顶层条目 ADMIN 13。

> 既有 [SPEC-pages.md](SPEC-pages.md) 记录的「管理员 12」为本轮之前的基线；
> 本轮未修改该 verified 文件，口径以本文件与 `menu.ts` 为准（后续人工审核时合并）。

### 1.2 路由

`frontend/src/router/index.ts`（布局 children 内、catch-all 之前）：

| 路由 | name | 组件 | meta.title | meta.roles |
| --- | --- | --- | --- | --- |
| `/dorm/rooms` | `dorm-rooms` | `DormRoomView.vue` | 宿舍房间与床位 | `[ADMIN]` |
| `/dorm/assign` | `dorm-assign` | `DormAssignView.vue` | 宿舍分配 | `[ADMIN]` |
| `/dorm/transfers` | `dorm-transfers` | `DormTransferView.vue` | 调宿申请 | `[ADMIN]` |

- 非 ADMIN 直达路由由既有 `beforeEach` 渲染 `/403`，不跳看板。
- 页面内接口返回 body `code=403` 时渲染 `ForbiddenBlock`（与整页 403 同文案）。
- 页面标题进入 `document.title`；路由切换后焦点移到 `data-page-heading`。

## 2. `/dorm/rooms` 宿舍房间与床位

**文件**：`frontend/src/views/DormRoomView.vue`（约 1010 行）

### 2.1 结构

```
PageHeader「宿舍房间与床位」
el-tabs
├── 楼栋管理：筛选（编号/名称、性别、状态）+ 新增楼栋 + 表格 + 分页
└── 房间与床位：筛选（楼栋、房号、楼层、状态）+ 新增房间 + 表格 + 分页
房间详情 el-drawer
├── 房间信息（楼栋-房号、楼层、容量、已住、性别、状态、备注）
├── 新增床位
└── 床位网格（空闲 / 已占用 / 维修）＋ 编辑床号 / 维修 / 空闲 / 删除
```

### 2.2 交互与规则

| 场景 | 行为 |
| --- | --- |
| 新增 / 编辑楼栋 | 弹窗表单；编号 / 名称 / 性别 / 层数必填；编号重复展示后端 409 |
| 编辑楼栋性别 | 仅当该楼栋无未删除房间时可改，否则后端 409 |
| 停用楼栋 | 二次确认；有在住学生 409「该楼栋仍有在住学生」 |
| 删除楼栋 | 二次确认；有房间 409 |
| 新增 / 编辑房间 | 楼栋必选；房号 / 楼层 / 容量必填；编辑时楼栋禁用；容量 < 已住 → 409 |
| 停用 / 维修房间 | 二次确认；有在住学生 409 |
| 删除房间 | 二次确认；有床位 409 |
| 新增床位 | 房间容量已满 → 409「床位数量已达房间容量」 |
| 编辑床位 | 仅空闲 / 维修可改号；已占用禁用并提示先退宿 |
| 停用 / 启用床位 | 只允许空闲 ↔ 维修；已占用不可手动切换 |
| 删除床位 | 二次确认；有在住学生 409 |
| 房间详情 | 点击房号 / 详情打开抽屉；床位网格实时刷新 |
| 空态 | 「暂无楼栋，先新增楼栋」「暂无房间」「暂无床位」；筛选无结果用「没有符合条件…」 |

### 2.3 床位网格可访问性

- 容器 `role="list"`，每床 `role="listitem"`，用原生 `button` 获得键盘与焦点。
- `aria-label` 拼接「房间 + 床号 + 状态 + 住客姓名 / 学号 / 班级」；空值不拼接。
- 状态用「文字 + 颜色」双通道，不只靠颜色。

## 3. `/dorm/assign` 宿舍分配

**文件**：`frontend/src/views/DormAssignView.vue`（约 607 行）

### 3.1 结构

```
PageHeader「宿舍分配」
el-tabs
├── 学生分配：筛选（学号/姓名、班级、仅看未分配开关，默认开）+ 表格 + 分页
└── 在住记录：筛选（学生关键词、楼栋、状态，默认 1 在住）+ 表格 + 分页
分配弹窗：学生摘要 + 楼栋 → 房间 → 空闲床位级联 + 确认
历史抽屉：学生信息 + 住宿记录 + 调宿申请
```

### 3.2 交互与规则

| 场景 | 行为 |
| --- | --- |
| 默认学生范围 | `onlyUnassigned=true`，仅在读且未分配；空态「暂无可分配学生（仅在读且未分配）」 |
| 关闭「仅看未分配」 | 显示全部在读学生；已分配行展示床位，分配按钮禁用 |
| 选择学生后 | 楼栋下拉按学生性别过滤（`dormBuildingOptions(student.gender)`） |
| 级联 | 楼栋 → 房间（`onlyAvailable=true`）→ 床位（`onlyFree=true`）；上级变化清空下级 |
| 分配确认 | 展示学生 + `楼栋-房间-床位`；409 保留弹窗并刷新床位选项 |
| 分配成功 | 关闭弹窗，刷新学生列表与在住列表 |
| 退宿 | 二次确认「确认办理退宿？床位将释放」；成功后刷新；409 展示「该记录不在住」 |
| 历史 | 学生行 / 住宿记录行均可打开历史抽屉；已删除学生标注「（已删除）」 |
| 空态 | 「暂无住宿记录」「暂无调宿申请」；无匹配用「没有符合条件的…」 |

> 已分配学生不提供「换床」入口，换床统一走调宿申请。

## 4. `/dorm/transfers` 调宿申请

**文件**：`frontend/src/views/DormTransferView.vue`（约 534 行）

### 4.1 结构

```
PageHeader「调宿申请」
筛选：状态 / 学生关键词；查询 / 重置；新建申请
表格：学生 / 班级 / 原床位 / 目标床位 / 原因 / 状态 / 申请人 / 申请时间 / 操作人 / 操作时间 / 操作
新建弹窗：在住学生（远程搜索）→ 当前床位 → 目标楼栋 → 房间 → 空闲床位 → 原因（≤200，计数）
审批弹窗：通过（意见选填）/ 驳回（意见必填）
详情弹窗：只读完整字段
```

### 4.2 状态与操作

| 状态 | 操作列 |
| --- | --- |
| 0 待审批 | 通过 / 驳回 / 撤销 |
| 1 已通过 | 只读文本「已通过」 |
| 2 已驳回 | 只读文本「已驳回」 |
| 3 已撤销 | 只读文本「已撤销」 |

- 可操作性判断统一 `row.status === DORM_TRANSFER_STATUS_VALUE.PENDING`。
- 状态展示优先 `row.statusLabel`，本地字典回退。
- 通过：展示原 / 目标床位与申请人，意见选填；确认后刷新。
- 驳回：意见必填（前端校验 + 后端 400 兜底）。
- 撤销：二次确认；仅待审批。
- 409「该申请已处理」：关闭弹窗并刷新列表，避免停留在过期状态。
- 在住学生搜索：输入学号 / 姓名后请求（keyword 必填），最多 20 条；提示输入更精确关键词。
- 目标床位级联：同分配页；目标床位等于当前床位时禁用；满房房间不出现在房间下拉；
  提交时若被并发填满，后端 409「该房间床位已满」，保留弹窗并刷新级联。

## 5. 通用交互与质量口径

| 项 | 约定 |
| --- | --- |
| 响应 / 分页 | 沿用 `{code,message,data}`；默认 10 条，可选 10/20/50/100 |
| 时间 | 宿舍页面统一 `formatDateTimeSecond`（秒级 `yyyy-MM-dd HH:mm:ss`） |
| 表单错误 | 弹窗内 `el-alert role="alert" aria-live="assertive"` 持久展示，不只依赖 toast |
| 列表错误 | 页内 `actionError` 持久展示 |
| 403 | 页内渲染 `ForbiddenBlock`（「宿舍管理仅管理员可访问」） |
| 空态 | 区分「暂无数据」与「没有符合条件的…」，提供主行动入口 |
| 可访问性 | `v-form-a11y` 表单、原生 button、抽屉 / 弹窗焦点进入标题、关闭后焦点回到触发按钮 |
| 响应式 | 复用既有断点（≤1023px 抽屉 / 弹窗全宽、床位网格自适应）；表格包 `.table-scroll` |
| 类型 | 宿舍类型定义在 `frontend/src/types/index.ts`；接口封装在 `frontend/src/api/dorm.ts` |

## 6. 页面与接口对应

| 页面 | 主要接口 |
| --- | --- |
| `/dorm/rooms` | `/api/dorm/buildings/**`、`/api/dorm/rooms/**`、`/api/dorm/beds/**` |
| `/dorm/assign` | `/api/dorm/students/available`、`/api/dorm/assignments`、`/api/dorm/assignments/{id}/checkout`、`/api/dorm/students/{id}/history`、`/api/classes/options` |
| `/dorm/transfers` | `/api/dorm/transfers/**`、`/api/dorm/students/in-residence`、`/api/dorm/buildings/options`、`/api/dorm/rooms/options`、`/api/dorm/rooms/{id}/beds` |

接口字段详见 [SPEC-dorm-api.md](SPEC-dorm-api.md)。

## 7. 已知事项

- 停用楼栋不出现在「房间与床位」页的楼栋下拉中，停用楼栋下的房间需先启用楼栋才能维护
  （测试报告 D-06，低等级，未修）。
- 既有 [SPEC-pages.md](SPEC-pages.md) 的菜单计数与页面矩阵尚未合并本轮 3 个页面（F-05）。
- 前端仓库无 vitest / jest 与快照基线；页面行为由环境外 Playwright 脚本覆盖，脚本未入库。
