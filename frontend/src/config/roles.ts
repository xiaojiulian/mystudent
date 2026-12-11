/**
 * 角色常量与展示辅助（FR-NAV-01 / G-03）。
 *
 * 角色取值与后端 sys_user.role 一致：ADMIN / TEACHER / STUDENT。
 * 现状后端仅初始化 ADMIN/TEACHER（DataInitializer），STUDENT 为配置就绪、
 * 待后端开通账号与相应接口后生效，见 implementation.md「边界」。
 */
export const ROLE = {
  ADMIN: 'ADMIN',
  TEACHER: 'TEACHER',
  STUDENT: 'STUDENT'
} as const

export type Role = (typeof ROLE)[keyof typeof ROLE]

export const ALL_ROLES: Role[] = [ROLE.ADMIN, ROLE.TEACHER, ROLE.STUDENT]

const ROLE_LABELS: Record<Role, string> = {
  ADMIN: '管理员',
  TEACHER: '教师',
  STUDENT: '学生'
}

const ROLE_TAG_TYPES: Record<Role, 'danger' | 'warning' | 'success'> = {
  ADMIN: 'danger',
  TEACHER: 'warning',
  STUDENT: 'success'
}

export function isRole(value: unknown): value is Role {
  return typeof value === 'string' && (ALL_ROLES as string[]).includes(value)
}

/** 角色中文名；未知角色回退为「未知角色」而非空白。 */
export function roleLabel(role?: string | null): string {
  return isRole(role) ? ROLE_LABELS[role] : '未知角色'
}

/** 角色标签的 el-tag 类型（仅视觉辅助，文字仍为唯一必要通道）。 */
export function roleTagType(role?: string | null): 'danger' | 'warning' | 'success' | 'info' {
  return isRole(role) ? ROLE_TAG_TYPES[role] : 'info'
}
