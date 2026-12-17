import { DASH } from './format'

export type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

export interface DictItem {
  value: number
  label: string
  tagType: TagType
}

/** 学籍状态：1 在读 / 2 休学 / 3 毕业（与后端 student.status 一致）。 */
export const STUDENT_STATUS: DictItem[] = [
  { value: 1, label: '在读', tagType: 'success' },
  { value: 2, label: '休学', tagType: 'warning' },
  { value: 3, label: '毕业', tagType: 'info' }
]

/** 性别：1 男 / 2 女。 */
export const GENDER: DictItem[] = [
  { value: 1, label: '男', tagType: 'info' },
  { value: 2, label: '女', tagType: 'info' }
]

/** 课程类型：1 必修 / 2 选修。 */
export const COURSE_TYPE: DictItem[] = [
  { value: 1, label: '必修', tagType: 'primary' },
  { value: 2, label: '选修', tagType: 'warning' }
]

/** 及格线（BR-3）。 */
export const PASS_SCORE = 60

export function dictItem(dict: DictItem[], value: number | null | undefined): DictItem | undefined {
  return dict.find((item) => item.value === value)
}

/** 字典取值的中文名；未命中回退「—」。 */
export function dictLabel(dict: DictItem[], value: number | null | undefined): string {
  return dictItem(dict, value)?.label ?? DASH
}

/** 成绩等级（文字 + 颜色双通道，BR-11 / FR-A11Y-09）。 */
export function scoreLevel(score: number | null | undefined): { label: string; tagType: TagType } {
  if (score === null || score === undefined || !Number.isFinite(Number(score))) {
    return { label: '未录入', tagType: 'info' }
  }
  return Number(score) >= PASS_SCORE
    ? { label: '及格', tagType: 'success' }
    : { label: '不及格', tagType: 'danger' }
}

// ---------------------------------------------------------------- 宿舍字典

/** 楼栋状态：1 启用 / 0 停用。 */
export const DORM_BUILDING_STATUS: DictItem[] = [
  { value: 1, label: '启用', tagType: 'success' },
  { value: 0, label: '停用', tagType: 'info' }
]

/** 房间状态：1 启用 / 0 停用 / 2 维修。 */
export const DORM_ROOM_STATUS: DictItem[] = [
  { value: 1, label: '启用', tagType: 'success' },
  { value: 0, label: '停用', tagType: 'info' },
  { value: 2, label: '维修', tagType: 'warning' }
]

/** 床位状态：0 空闲 / 1 已占用 / 2 维修停用。 */
export const DORM_BED_STATUS: DictItem[] = [
  { value: 0, label: '空闲', tagType: 'success' },
  { value: 1, label: '已占用', tagType: 'primary' },
  { value: 2, label: '维修停用', tagType: 'warning' }
]

/** 住宿状态：1 在住 / 2 已退宿 / 3 已调出。 */
export const DORM_ASSIGNMENT_STATUS: DictItem[] = [
  { value: 1, label: '在住', tagType: 'success' },
  { value: 2, label: '已退宿', tagType: 'info' },
  { value: 3, label: '已调出', tagType: 'info' }
]

/** 调宿状态：0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销（与后端 DormConstants 一致）。 */
export const DORM_TRANSFER_STATUS: DictItem[] = [
  { value: 0, label: '待审批', tagType: 'warning' },
  { value: 1, label: '已通过', tagType: 'success' },
  { value: 2, label: '已驳回', tagType: 'danger' },
  { value: 3, label: '已撤销', tagType: 'info' }
]

/** 可操作性判断只用常量，禁止散落魔法数字（LESSON-leave-status-code）。 */
export const DORM_TRANSFER_STATUS_VALUE = {
  PENDING: 0,
  APPROVED: 1,
  REJECTED: 2,
  CANCELLED: 3
} as const

export const DORM_BED_STATUS_VALUE = { FREE: 0, OCCUPIED: 1, MAINTENANCE: 2 } as const
export const DORM_ROOM_STATUS_VALUE = { ENABLED: 1, DISABLED: 0, MAINTENANCE: 2 } as const
