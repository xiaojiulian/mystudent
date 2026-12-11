<script setup lang="ts">
import { computed } from 'vue'

/**
 * 表格/列表空态（FR-IX-11 / FR-FBK-09）：
 * 区分「暂无数据」与「无匹配结果」，并给出可执行的主行动。
 */
const props = defineProps<{
  /** 是否有生效的筛选条件：决定文案与主行动。 */
  filtered?: boolean
  loading?: boolean
  emptyText?: string
  filteredText?: string
  /** 无筛选时「新增」按钮文案；不传则不显示。 */
  createText?: string
}>()

const emit = defineEmits<{
  (e: 'clear'): void
  (e: 'create'): void
}>()

const isFiltered = computed(() => Boolean(props.filtered))
const description = computed(() =>
  isFiltered.value
    ? props.filteredText ?? '没有符合当前条件的记录'
    : props.emptyText ?? '暂无数据'
)
</script>

<template>
  <div v-if="!loading" class="table-empty" role="status">
    <el-empty :description="description">
      <template #default>
        <div class="table-empty-actions">
          <el-button v-if="isFiltered" type="primary" plain @click="emit('clear')">清除筛选</el-button>
          <el-button v-else-if="createText" type="primary" @click="emit('create')">{{ createText }}</el-button>
        </div>
      </template>
    </el-empty>
  </div>
</template>

<style scoped>
.table-empty {
  padding: 12px 0;
}

.table-empty-actions {
  display: flex;
  gap: 8px;
  justify-content: center;
}
</style>
