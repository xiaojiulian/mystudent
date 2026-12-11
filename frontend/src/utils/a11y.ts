import type { Directive } from 'vue'

/**
 * 表单可访问性增强（FR-A11Y-03 / FR-A11Y-04 / FR-IX-06 / AC-7）。
 *
 * 背景：element-plus 2.14.9 的 `el-form-item` / `el-input` **不**输出
 * `aria-required` / `aria-invalid` / `aria-describedby`（已 grep 发行源码确认），
 * 因此必填与错误状态对读屏用户不可见。本指令在**不侵入各视图模板**的前提下，
 * 依据 el-form-item 自带的 `is-required` / `is-error` 类与错误消息节点，补齐：
 * - 必填控件的 `aria-required="true"`；
 * - 校验失败控件的 `aria-invalid="true"` 与指向错误消息的 `aria-describedby`。
 *
 * 实现要点：MutationObserver 仅监听 `class` 属性与子树结构变化（`class` 变化即校验状态变化），
 * 不监听 aria-* 属性，避免自触发死循环。
 */

let errorIdSeq = 0

const CONTROL_SELECTOR = 'input:not([type="hidden"]), textarea, select, [role="combobox"]'

function syncItem(item: HTMLElement): void {
  const required = item.classList.contains('is-required')
  const invalid = item.classList.contains('is-error')
  const errorEl = item.querySelector<HTMLElement>('.el-form-item__error')
  const controls = item.querySelectorAll<HTMLElement>(CONTROL_SELECTOR)

  if (invalid && errorEl && !errorEl.id) {
    errorEl.id = `form-field-error-${++errorIdSeq}`
  }

  controls.forEach((control) => {
    if (required) {
      control.setAttribute('aria-required', 'true')
    } else {
      control.removeAttribute('aria-required')
    }
    if (invalid && errorEl?.id) {
      control.setAttribute('aria-invalid', 'true')
      control.setAttribute('aria-describedby', errorEl.id)
    } else {
      control.removeAttribute('aria-invalid')
      control.removeAttribute('aria-describedby')
    }
  })
}

function syncForm(el: HTMLElement): void {
  el.querySelectorAll<HTMLElement>('.el-form-item').forEach(syncItem)
}

export const vFormA11y: Directive<HTMLElement> = {
  mounted(el) {
    syncForm(el)
    const observer = new MutationObserver(() => syncForm(el))
    observer.observe(el, {
      subtree: true,
      childList: true,
      attributes: true,
      attributeFilter: ['class']
    })
    ;(el as unknown as { __a11yObserver?: MutationObserver }).__a11yObserver = observer
  },
  updated(el) {
    syncForm(el)
  },
  unmounted(el) {
    ;(el as unknown as { __a11yObserver?: MutationObserver }).__a11yObserver?.disconnect()
  }
}

/**
 * 校验失败后把焦点与视口移向首个错误字段（FR-IX-06 / FR-A11Y-04）。
 * 依赖 el-form-item 立即加上的 `is-error` 类（错误文案有 ~100ms 防抖，但焦点定位不需要等文案）。
 */
export function focusFirstInvalidField(scope: ParentNode | string | null = document): HTMLElement | null {
  const root: ParentNode | null = typeof scope === 'string' ? document.querySelector(scope) : scope
  const item = (root ?? document).querySelector<HTMLElement>('.el-form-item.is-error')
  if (!item) {
    return null
  }
  // 按优先级取「真正可聚焦」的控件：原生输入优先于包裹层 div（后者在文档序中先出现，
  // 直接 querySelector 会误取包裹层，导致焦点落在 div 上）。
  const CANDIDATES = [
    'input:not([type="hidden"]):not([type="radio"])',
    'textarea',
    'select',
    '[role="combobox"]',
    '.el-input__wrapper',
    '.el-select__wrapper'
  ]
  const target = CANDIDATES.map((sel) => item.querySelector<HTMLElement>(sel)).find(Boolean) ?? item
  target.scrollIntoView({ block: 'center', behavior: 'smooth' })
  try {
    target.focus({ preventScroll: true })
  } catch {
    // 焦点不可设置时忽略（例如控件被禁用）
  }
  return target
}
