/**
 * 字典与常量（与后端 `DictUtil` 对齐）。
 * 展示时优先使用服务端返回的 `statusLabel` / `courseTypeLabel`，缺失时回退本地字典。
 */

/** 考勤状态：1 出勤 / 2 迟到 / 3 请假 / 4 缺勤。 */
export const ATTENDANCE_STATUS_LABELS: Record<number, string> = {
  1: '出勤',
  2: '迟到',
  3: '请假',
  4: '缺勤'
}

/** 课程类型：1 必修 / 2 选修。 */
export const COURSE_TYPE_LABELS: Record<number, string> = {
  1: '必修',
  2: '选修'
}

/** 成绩及格线。 */
export const PASS_SCORE = 60

/** 分页每页条数（需求 NFR-4：单页 ≤ 20）。 */
export const PAGE_SIZE = 10

/** 星期 1–7 → 中文；越界返回 `周{weekday}`（不抛错）。 */
export function weekdayLabel(weekday?: number | null): string {
  const labels: Record<number, string> = {
    1: '周一',
    2: '周二',
    3: '周三',
    4: '周四',
    5: '周五',
    6: '周六',
    7: '周日'
  }
  if (weekday !== null && weekday !== undefined && labels[weekday]) {
    return labels[weekday]
  }
  return `周${weekday ?? ''}`
}

/** 考勤状态标签：优先服务端 `statusLabel`，否则回退本地字典。 */
export function attendanceStatusLabel(status?: number | null, statusLabel?: string | null): string {
  if (statusLabel && statusLabel.trim()) {
    return statusLabel
  }
  if (status !== null && status !== undefined && ATTENDANCE_STATUS_LABELS[status]) {
    return ATTENDANCE_STATUS_LABELS[status]
  }
  return '未知'
}

/** 课程类型标签：优先服务端 `courseTypeLabel`，否则回退本地字典。 */
export function courseTypeLabel(courseType?: number | null, serverLabel?: string | null): string {
  if (serverLabel && serverLabel.trim()) {
    return serverLabel
  }
  if (courseType !== null && courseType !== undefined && COURSE_TYPE_LABELS[courseType]) {
    return COURSE_TYPE_LABELS[courseType]
  }
  return ''
}

export interface StatusTheme {
  color: string
  background: string
}

/**
 * 考勤状态配色（A11Y-1：颜色仅作**辅助**通道，文字标签始终同时渲染）。
 * 颜色均配深色文字，对比度满足 A11Y-2。
 */
export const ATTENDANCE_STATUS_THEME: Record<number, StatusTheme> = {
  1: { color: '#0f7b52', background: '#e6f6ee' },
  2: { color: '#8a5a00', background: '#fdf3e0' },
  3: { color: '#0b6b80', background: '#e4f3f8' },
  4: { color: '#b3261e', background: '#fdeceb' }
}

const UNKNOWN_THEME: StatusTheme = { color: '#5c6370', background: '#f0f1f3' }

export function attendanceStatusTheme(status?: number | null): StatusTheme {
  if (status !== null && status !== undefined && ATTENDANCE_STATUS_THEME[status]) {
    return ATTENDANCE_STATUS_THEME[status]
  }
  return UNKNOWN_THEME
}

/** 及格判定（阈值 60，与需求 §13.1 一致）；原始分数必须同时展示（FR-4.4）。 */
export function passLabel(score?: number | null): string | null {
  if (score === null || score === undefined) {
    return null
  }
  const num = Number(score)
  return Number.isFinite(num) && num >= PASS_SCORE ? '及格' : '不及格'
}
