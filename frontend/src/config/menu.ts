import { ROLE, type Role } from './roles'

/**
 * 侧边导航配置（FR-NAV-01：菜单由角色配置驱动，不在组件内写死）。
 *
 * 菜单项计数（叶子项）：管理员 15（原 12 + 宿舍管理 3 个子项）/ 教师 10 / 学生 7（含个人中心）。
 * 顶层条目：管理员 13（12 个一级项 + 「宿舍管理」分组，分组自身不占叶子计数）。
 * 「宿舍管理」为 ADMIN 专属分组（3 个子项），扩展为带 children 的二级菜单。
 *
 * 二级页面（点名 `/attendance/take`、成绩统计 `/scores/stats`、选课名单
 * `/courses/:id/enrollments`、学生档案 `/students/:id`）以父级菜单高亮 + 页内入口进入，
 * 其中「成绩统计」按 design §5.1 单列菜单项；「我的档案」`/students/me` 为学生必达页面但不占菜单项。
 */
export interface MenuEntry {
  path: string
  title: string
  icon: string
  roles: Role[]
  /** 可选子菜单：存在时渲染 el-sub-menu（宿舍管理分组）。 */
  children?: MenuEntry[]
}

export const MENU_ENTRIES: MenuEntry[] = [
  {
    path: '/dashboard',
    title: '数据看板',
    icon: 'DataLine',
    roles: [ROLE.ADMIN, ROLE.TEACHER, ROLE.STUDENT]
  },
  {
    path: '/students',
    title: '学籍管理',
    icon: 'User',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/classes',
    title: '班级管理',
    icon: 'School',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/teachers',
    title: '教师管理',
    icon: 'Avatar',
    roles: [ROLE.ADMIN]
  },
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
  },
  {
    path: '/courses',
    title: '课程管理',
    icon: 'Reading',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/enrollment',
    title: '选课中心',
    icon: 'Tickets',
    roles: [ROLE.STUDENT]
  },
  {
    path: '/scores',
    title: '成绩管理',
    icon: 'Medal',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/scores/stats',
    title: '成绩统计',
    icon: 'DataAnalysis',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/my/scores',
    title: '我的成绩',
    icon: 'TrendCharts',
    roles: [ROLE.STUDENT]
  },
  {
    path: '/attendance',
    title: '考勤管理',
    icon: 'Calendar',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/my/attendance',
    title: '我的考勤',
    icon: 'Clock',
    roles: [ROLE.STUDENT]
  },
  {
    path: '/leaves',
    title: '请假审批',
    icon: 'DocumentChecked',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/my/leaves',
    title: '我的请假',
    icon: 'EditPen',
    roles: [ROLE.STUDENT]
  },
  {
    path: '/announcements',
    title: '通知公告',
    icon: 'Bell',
    roles: [ROLE.ADMIN, ROLE.TEACHER, ROLE.STUDENT]
  },
  {
    path: '/accounts',
    title: '账号管理',
    icon: 'Setting',
    roles: [ROLE.ADMIN]
  },
  {
    path: '/profile',
    title: '个人中心',
    icon: 'UserFilled',
    roles: [ROLE.ADMIN, ROLE.TEACHER, ROLE.STUDENT]
  }
]

/** 按当前角色过滤出可见菜单；角色未知时仅返回所有角色都可见的条目。父子两级同时过滤，不修改常量数组。 */
export function menusForRole(role?: string | null): MenuEntry[] {
  return MENU_ENTRIES.filter((entry) => {
    if (!role) {
      return entry.roles.includes(ROLE.ADMIN) && entry.roles.includes(ROLE.TEACHER)
    }
    return (entry.roles as string[]).includes(role)
  }).map((entry) => {
    if (!entry.children?.length) {
      return entry
    }
    return {
      ...entry,
      children: entry.children.filter((child) =>
        role ? (child.roles as string[]).includes(role) : false
      )
    }
  }).filter((entry) => !entry.children || entry.children.length > 0)
}

/**
 * 当前路由应高亮的菜单项：展开所有叶子（含 children）取「最长前缀匹配」，
 * 使二级页面高亮其父级菜单、子菜单项自身也能高亮（FR-NAV-06）。
 */
export function activeMenuPath(path: string): string {
  const leaves = MENU_ENTRIES.flatMap((entry) => (entry.children?.length ? entry.children : [entry]))
  const matched = leaves.filter(
    (entry) => path === entry.path || path.startsWith(`${entry.path}/`)
  ).sort((a, b) => b.path.length - a.path.length)
  return matched[0]?.path ?? path
}
