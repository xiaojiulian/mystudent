/**
 * 展示格式统一（FR-FMT-01/02/03）：日期、成绩、比率、计数、空值占位。
 *

 * 约定：空值统一显示「—」，绝不把「未录入 / 未点名」渲染为 0。
 */
export const DASH = '—'

function toNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') {
    return null
  }
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

/** 日期 yyyy-MM-dd；输入可能带时间，截断日期部分。 */
export function formatDate(value?: string | null): string {
  if (!value) {
    return DASH
  }
  const match = String(value).match(/^\d{4}-\d{2}-\d{2}/)
  return match ? match[0] : String(value)
}

/** 日期时间 yyyy-MM-dd HH:mm。 */
export function formatDateTime(value?: string | null): string {
  if (!value) {
    return DASH
  }
  const text = String(value).replace('T', ' ')
  const match = text.match(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}/)
  return match ? match[0] : text
}

/** 成绩：1 位小数；空值「—」；0 分显示 0.0。 */
export function formatScore(value?: number | string | null): string {
  const num = toNumber(value)
  return num === null ? DASH : num.toFixed(1)
}

/** 平均分：2 位小数；空值「—」。 */
export function formatAverage(value?: number | string | null): string {
  const num = toNumber(value)
  return num === null ? DASH : num.toFixed(2)
}

/** 比率：1 位小数 + %；空值「—」（避免「未统计 = 0%」误导）。 */
export function formatRate(value?: number | string | null): string {
  const num = toNumber(value)
  return num === null ? DASH : `${num.toFixed(1)}%`
}

/** 计数：≥1000 使用千分位；空值「—」。 */
export function formatCount(value?: number | null): string {
  const num = toNumber(value)
  return num === null ? DASH : num.toLocaleString('zh-CN')
}

/** 从任意异常中提取可读中文提示，避免把内部错误/英文原文直接暴露（FR-FMT-08）。 */
export function errorMessage(error: unknown, fallback = '操作失败，请稍后重试'): string {
  if (error && typeof error === 'object' && 'message' in error) {
    const message = (error as { message?: unknown }).message
    if (typeof message === 'string' && message.trim()) {
      return message
    }
  }
  return fallback
}

/** 日期时间到秒 yyyy-MM-dd HH:mm:ss；宿舍入住/退宿/审批时间使用。 */
export function formatDateTimeSecond(value?: string | null): string {
  if (!value) {
    return DASH
  }
  const text = String(value).replace('T', ' ')
  const match = text.match(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}/)
  return match ? match[0] : text
}
