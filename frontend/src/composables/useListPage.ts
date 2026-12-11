import { reactive, ref } from 'vue'
import type { PageResult } from '@/types'
import { errorMessage } from '@/utils/format'

export interface ListQuery {
  page: number
  size: number
}

export interface UseListPageOptions<TRow, TQuery extends ListQuery> {
  /** 每次需要一份全新的初始查询条件（用于重置）。 */
  createQuery: () => TQuery
  fetcher: (query: TQuery) => Promise<PageResult<TRow>>
}

/**
 * 列表页通用逻辑（FR-IX-01/02/03/04、D-11）：
 * - 组合检索（由页面自行维护具体条件字段）；
 * - 「查询」回到第 1 页；「重置」清空条件并回到第 1 页；
 * - 每页 10/20/50，默认 10；
 * - 删除/停用末条后，若当前页已空且页码 > 1，自动回退一页；
 * - 提供 loading 与 error 三态（error 供 AsyncBlock/空态使用）。
 */
export function useListPage<TRow, TQuery extends ListQuery>(options: UseListPageOptions<TRow, TQuery>) {
  const query = reactive(options.createQuery()) as TQuery
  const list = ref<TRow[]>([]) as { value: TRow[] }
  const total = ref(0)
  const loading = ref(false)
  const error = ref('')
  // 防止并发查询相互覆盖（FR-FBK-10 的轻量实现：只认最后一次请求）。
  let requestSeq = 0

  async function load(): Promise<void> {
    const seq = ++requestSeq
    loading.value = true
    error.value = ''
    try {
      const result = await options.fetcher(query)
      if (seq !== requestSeq) {
        return
      }
      list.value = result.records ?? []
      total.value = result.total ?? 0
    } catch (err) {
      if (seq === requestSeq) {
        error.value = errorMessage(err, '列表加载失败，请重试')
        list.value = []
      }
    } finally {
      if (seq === requestSeq) {
        loading.value = false
      }
    }
  }

  function search(): Promise<void> {
    query.page = 1
    return load()
  }

  function reset(): Promise<void> {
    Object.assign(query, options.createQuery())
    return load()
  }

  function changePage(page: number): Promise<void> {
    query.page = page
    return load()
  }

  function changeSize(size: number): Promise<void> {
    query.size = size
    query.page = 1
    return load()
  }

  /** 删除/停用一条记录后调用：末条且非首页时回退一页，再刷新。 */
  async function afterRemove(): Promise<void> {
    if (list.value.length === 1 && query.page > 1) {
      query.page -= 1
    }
    await load()
  }

  return {
    query,
    list,
    total,
    loading,
    error,
    load,
    search,
    reset,
    changePage,
    changeSize,
    afterRemove
  }
}
