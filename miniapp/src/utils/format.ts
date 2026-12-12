/**
 * 展示格式统一（与 Web 端 frontend/src/utils/format.ts 口径一致）。
 * 约定：空值统一显示「—」，绝不把「未录入 / 未点名」渲染为 0（FR-6.3）。
 */
export const DASH = '—'

export const PASS_LINE = 60

function toNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') {
    return null
  }
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

/** 日期 yyyy-MM-dd；输入可能带时间，截断日期部分；空值「—」。 */
export function formatDate(value?: string | null): string {
  if (!value) {
    return DASH
  }
  const match = String(value).match(/^\d{4}-\d{2}-\d{2}/)
  return match ? match[0] : String(value)
}

/** 成绩：1 位小数；空值「—」；0 分显示 0.0。 */
export function formatScore(value?: number | string | null): string {
  const num = toNumber(value)
  return num === null ? DASH : num.toFixed(1)
}

/** 平均分 / GPA：2 位小数；空值「—」（GPA 无有效数据时服务端返回 null）。 */
export function formatAverage(value?: number | string | null): string {
  const num = toNumber(value)
  return num === null ? DASH : num.toFixed(2)
}

/** 节次展示：起止相同显示「第 X 节」，否则「第 X-Y 节」；无节次显示「—」。 */
export function formatSections(start?: number | null, end?: number | null): string {
  if (start === null || start === undefined) {
    return DASH
  }
  if (end === null || end === undefined || end === start) {
    return `第 ${start} 节`
  }
  return `第 ${start}-${end} 节`
}

/** 比率：1 位小数 + %；空值「—」（避免「未统计 = 0%」误导）。 */
export function formatRate(value?: number | string | null): string {
  const num = toNumber(value)
  return num === null ? DASH : `${num.toFixed(1)}%`
}

/** 学分：去掉多余 0（21.50 → 21.5）；空值「—」。 */
export function formatCredit(value?: number | string | null): string {
  const num = toNumber(value)
  if (num === null) {
    return DASH
  }
  return String(Number(num.toFixed(2)))
}

/** 计数：空值「—」；0 显示 0。 */
export function formatCount(value?: number | null): string {
  const num = toNumber(value)
  return num === null ? DASH : String(num)
}

/** 文本兜底：空字符串 / null / undefined → 「—」。 */
export function textOrDash(value?: string | null): string {
  return value && String(value).trim() ? String(value) : DASH
}

/** `textOrDash` 的别名（部分页面按 format* 命名引用）。 */
export const formatText = textOrDash

/** 从任意异常中提取可读中文提示（不暴露英文异常或堆栈，FR-6.4）。 */
export function errorMessage(error: unknown, fallback = '操作失败，请稍后重试'): string {
  if (error && typeof error === 'object' && 'message' in error) {
    const message = (error as { message?: unknown }).message
    if (typeof message === 'string' && message.trim()) {
      return message
    }
  }
  return fallback
}
