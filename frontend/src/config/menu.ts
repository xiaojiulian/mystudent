import { ROLE, type Role } from './roles'

/**
 * 侧边导航配置（FR-NAV-01：菜单由角色配置驱动，不在组件内写死）。
 *
 * 菜单项计数与 design.md §5.1 对齐：管理员 12 / 教师 10 / 学生 7（含个人中心）。
 * 二级页面（点名 `/attendance/take`、成绩统计 `/scores/stats`、选课名单
 * `/courses/:id/enrollments`、学生档案 `/students/:id`）以父级菜单高亮 + 页内入口进入，
 * 其中「成绩统计」按 design §5.1 单列菜单项；「我的档案」`/students/me` 为学生必达页面但不占菜单项。
 */
export interface MenuEntry {
  path: string
  title: string
  icon: string
  roles: Role[]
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

/** 按当前角色过滤出可见菜单；角色未知时仅返回所有角色都可见的条目。 */
export function menusForRole(role?: string | null): MenuEntry[] {
  return MENU_ENTRIES.filter((entry) => {
    if (!role) {
      return entry.roles.includes(ROLE.ADMIN) && entry.roles.includes(ROLE.TEACHER)
    }
    return (entry.roles as string[]).includes(role)
  })
}

/**
 * 当前路由应高亮的菜单项：取「最长前缀匹配」，使二级页面高亮其父级菜单
 * （如 `/students/12` → `/students`，`/scores/stats` → `/scores/stats`，FR-NAV-06）。
 */
export function activeMenuPath(path: string): string {
  const matched = MENU_ENTRIES.filter(
    (entry) => path === entry.path || path.startsWith(`${entry.path}/`)
  ).sort((a, b) => b.path.length - a.path.length)
  return matched[0]?.path ?? path
}
