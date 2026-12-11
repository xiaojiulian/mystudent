/**
 * 浏览器端文件下载（PG-03 导出 / PG-05、PG-14 模板下载与错误行下载）。
 * 使用 Blob + 临时 <a>，不新增依赖。
 */
export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

/** 以「名称_yyyyMMdd_HHmm」生成导出文件名（§13.4 约定）。 */
export function timestampedName(prefix: string, ext = 'xlsx'): string {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  const stamp = `${now.getFullYear()}${pad(now.getMonth() + 1)}${pad(now.getDate())}_${pad(now.getHours())}${pad(now.getMinutes())}`
  return `${prefix}_${stamp}.${ext}`
}

/** 把导入错误行导出为 CSV（前端生成，PG-05「下载错误行」）。 */
export function downloadImportErrors(
  errors: { row: number; field?: string; value?: string; reason: string }[],
  prefix = '导入错误行'
): void {
  const header = '行号,字段,原值,错误原因'
  const escape = (value: unknown) => `"${String(value ?? '').replace(/"/g, '""')}"`
  const lines = errors.map((item) =>
    [item.row, item.field ?? '', item.value ?? '', item.reason].map(escape).join(',')
  )
  const csv = `﻿${[header, ...lines].join('\r\n')}`
  saveBlob(new Blob([csv], { type: 'text/csv;charset=utf-8' }), timestampedName(prefix, 'csv'))
}
