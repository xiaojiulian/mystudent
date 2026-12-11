import { ElMessageBox } from 'element-plus'

export interface ConfirmOptions {
  title?: string
  /** 确认按钮文案：必须是具体动作（「停用」「退课」），而不是「确定」（FR-FBK-08）。 */
  confirmText?: string
  cancelText?: string
  type?: 'warning' | 'info' | 'error' | 'success'
}

/**
 * 危险操作二次确认（FR-IX-08 / FE-14）。
 *
 * 关键点：ElMessageBox.confirm 在用户「取消」时会 reject。若调用方直接 `await`，
 * 取消会变成未处理的 Promise rejection（G-13）。这里统一吞掉取消，返回 boolean，
 * 使调用方写出「取消 = 无副作用、不报错」的代码。
 *
 * @returns true 表示用户确认；false 表示取消/关闭。
 */
export async function confirmAction(message: string, options: ConfirmOptions = {}): Promise<boolean> {
  try {
    await ElMessageBox.confirm(message, options.title ?? '操作确认', {
      type: options.type ?? 'warning',
      confirmButtonText: options.confirmText ?? '确认',
      cancelButtonText: options.cancelText ?? '取消',
      closeOnClickModal: false,
      distinguishCancelAndClose: true
    })
    return true
  } catch {
    return false
  }
}

export function useConfirm(): typeof confirmAction {
  return confirmAction
}
