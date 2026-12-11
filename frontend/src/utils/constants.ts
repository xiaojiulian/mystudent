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
