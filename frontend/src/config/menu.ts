import { ROLE, type Role } from './roles'

/**
 * 侧边导航配置（FR-NAV-01：菜单由角色配置驱动，不在组件内写死）。
 *
 * 说明：菜单条目只映射到「当前已实现页面」。design.md §5.1 规划的选课、
 * 考勤、请假、公告、账号、个人中心等页面依赖后端尚不存在的接口
 * （design.md §12.4：无选课/考勤/请假/公告/账号/导入接口），
 * 为避免指向 404 的失效入口，本期不纳入菜单；待后端接口就绪后在此追加即可。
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
    title: '学生管理',
    icon: 'User',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/teachers',
    title: '教师管理',
    icon: 'Avatar',
    roles: [ROLE.ADMIN]
  },
  {
    path: '/classes',
    title: '班级管理',
    icon: 'School',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/courses',
    title: '课程管理',
    icon: 'Reading',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
  },
  {
    path: '/scores',
    title: '成绩管理',
    icon: 'Medal',
    roles: [ROLE.ADMIN, ROLE.TEACHER]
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
