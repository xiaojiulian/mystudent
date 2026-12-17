import { onBeforeUnmount, ref, type Ref } from 'vue'

/**
 * 响应式媒体查询（AC-22）：沿用 `assets/main.css` 既有断点，不新增断点体系。
 *
 * 用途：房间详情/历史抽屉与弹窗在 ≤1023px 占满可用宽度、床位网格列数自适应。
 * 通过 `matchMedia` 监听系统/窗口变化，组件卸载时移除监听，避免内存泄漏。
 */
export function useMediaQuery(query: string): Ref<boolean> {
  const matches = ref(false)

  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return matches
  }

  const media = window.matchMedia(query)
  matches.value = media.matches

  const onChange = (event: MediaQueryListEvent): void => {
    matches.value = event.matches
  }

  if (typeof media.addEventListener === 'function') {
    media.addEventListener('change', onChange)
    onBeforeUnmount(() => media.removeEventListener('change', onChange))
  } else {
    // 旧版 Safari 兼容（addListener/removeListener）。
    media.addListener(onChange)
    onBeforeUnmount(() => media.removeListener(onChange))
  }

  return matches
}
