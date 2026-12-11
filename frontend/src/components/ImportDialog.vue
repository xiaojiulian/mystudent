<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { confirmAction } from '@/composables/useConfirm'
import { downloadImportErrors, saveBlob, timestampedName } from '@/utils/download'
import { errorMessage } from '@/utils/format'
import type { ImportResult } from '@/types'

/**
 * 批量导入弹窗（PG-05 学生导入 / PG-14 成绩导入；FR-STU-05..07、FR-SCO-04）。
 *
 * 约定（design.md §13）：仅接受 `.xlsx`；≤5MB；先做前端前置校验（不依赖后端拒绝）；
 * 上传中禁止关闭与重复上传；结果为「逐行」结构，正确行入库、错误行不入库并原样反馈。
 */
const props = defineProps<{
  modelValue: boolean
  title: string
  /** 模板下载：返回 Blob 与建议文件名。 */
  loadTemplate: () => Promise<Blob>
  templateFilename: string
  /** 上传并解析：返回逐行导入结果。 */
  upload: (file: File) => Promise<ImportResult>
  /** 行数上限（学生 1000 / 成绩 2000），仅用于提示。 */
  maxRows?: number
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'imported', result: ImportResult): void
}>()

const MAX_SIZE = 5 * 1024 * 1024

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const fileInput = ref<HTMLInputElement>()
const uploading = ref(false)
const downloading = ref(false)
const selected = ref<File | null>(null)
const result = ref<ImportResult | null>(null)

/** 上传中禁止关闭（FR-STU-07）。 */
async function handleBeforeClose(done: () => void): Promise<void> {
  if (uploading.value) {
    return
  }
  if (result.value && result.value.failed > 0 && !(await confirmAction(
    '本次导入存在未入库的错误行，关闭后错误明细将不再显示（可先下载错误行）。确定关闭？',
    { title: '关闭导入', confirmText: '关闭' }
  ))) {
    return
  }
  done()
}

watch(
  () => props.modelValue,
  (value) => {
    if (!value) {
      selected.value = null
      result.value = null
      if (fileInput.value) {
        fileInput.value.value = ''
      }
    }
  }
)

function pickFile(): void {
  fileInput.value?.click()
}

function onFileChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] ?? null
  result.value = null
  if (!file) {
    selected.value = null
    return
  }
  if (!/\.xlsx$/i.test(file.name)) {
    ElMessage.error('请使用 .xlsx 模板文件（不支持 .xls / .csv）')
    selected.value = null
    input.value = ''
    return
  }
  if (file.size > MAX_SIZE) {
    ElMessage.error('文件超过 5MB，请拆分后分批导入')
    selected.value = null
    input.value = ''
    return
  }
  selected.value = file
}

async function handleDownloadTemplate(): Promise<void> {
  if (downloading.value) {
    return
  }
  downloading.value = true
  try {
    const blob = await props.loadTemplate()
    saveBlob(blob, timestampedName(props.templateFilename))
  } catch (err) {
    ElMessage.error(errorMessage(err, '模板下载失败，请重试'))
  } finally {
    downloading.value = false
  }
}

async function handleUpload(): Promise<void> {
  if (!selected.value || uploading.value) {
    return
  }
  uploading.value = true
  try {
    const res = await props.upload(selected.value)
    result.value = res
    if (res.failed === 0) {
      ElMessage.success(`导入完成：成功 ${res.success} 行`)
    } else {
      ElMessage.warning(`导入完成：成功 ${res.success} 行，失败 ${res.failed} 行（错误行未入库）`)
    }
    emit('imported', res)
  } catch (err) {
    // 文件不可解析等接口级错误，服务端原因由请求层提示（§12.3）
    ElMessage.error(errorMessage(err, '导入失败，请检查文件后重试'))
  } finally {
    uploading.value = false
  }
}

function downloadErrors(): void {
  if (result.value?.errors.length) {
    downloadImportErrors(result.value.errors)
  }
}

const summaryText = computed(() => {
  if (!result.value) {
    return ''
  }
  return `共 ${result.value.total} 行：成功 ${result.value.success} 行，失败 ${result.value.failed} 行`
})
</script>

<template>
  <el-dialog
    v-model="visible"
    :width="'min(90vw, 760px)'"
    :close-on-click-modal="!uploading"
    :close-on-press-escape="!uploading"
    :show-close="!uploading"
    :before-close="handleBeforeClose"
    class="import-dialog"
    align-center
    destroy-on-close
    append-to-body
  >
    <template #header="{ titleId }">
      <h2 :id="titleId" class="import-dialog-title">{{ title }}</h2>
    </template>

    <div class="import-dialog-body">
      <ol class="import-steps">
        <li>
          <span>下载模板（Sheet1 仅表头，无示例数据行）</span>
          <el-button
            link
            type="primary"
            :loading="downloading"
            :aria-label="`下载${title}模板`"
            @click="handleDownloadTemplate"
          >
            下载模板
          </el-button>
        </li>
        <li>
          <span>选择 .xlsx 文件（≤5MB{{ maxRows ? `，行数 ≤${maxRows}` : '' }}）</span>
          <span class="import-file">
            <input
              ref="fileInput"
              type="file"
              accept=".xlsx"
              class="visually-hidden"
              aria-label="选择要导入的 .xlsx 文件"
              :disabled="uploading"
              @change="onFileChange"
            >
            <el-button :disabled="uploading" @click="pickFile">选择文件</el-button>
            <span class="import-filename">{{ selected?.name ?? '未选择文件' }}</span>
          </span>
        </li>
        <li>
          <span>上传并校验（正确行入库，错误行不入库）</span>
          <el-button
            type="primary"
            :disabled="!selected || uploading"
            :loading="uploading"
            @click="handleUpload"
          >
            开始导入
          </el-button>
        </li>
      </ol>

      <section v-if="result" class="import-result" aria-label="导入结果">
        <h3 class="import-result-title">导入结果</h3>
        <p role="status" class="import-summary">{{ summaryText }}</p>

        <div v-if="result.errors.length" class="import-errors">
          <div class="import-errors-bar">
            <span>错误明细（{{ result.errors.length }} 条）</span>
            <el-button link type="primary" @click="downloadErrors">下载错误行</el-button>
          </div>
          <div class="table-scroll import-errors-scroll" tabindex="0" role="region" aria-label="导入错误行明细">
            <el-table :data="result.errors" border size="small" max-height="260">
              <el-table-column prop="row" label="行号" width="80" />
              <el-table-column prop="field" label="字段" width="120" />
              <el-table-column prop="value" label="原值" min-width="140" show-overflow-tooltip />
              <el-table-column prop="reason" label="错误原因" min-width="220" show-overflow-tooltip />
            </el-table>
          </div>
        </div>
        <p v-else class="import-all-ok">全部行已成功导入。</p>
      </section>
    </div>

    <template #footer>
      <el-button :disabled="uploading" @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.import-dialog-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
}

.import-steps {
  margin: 0 0 16px;
  padding-left: 20px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.import-steps li {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  justify-content: space-between;
}

.import-file {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.import-filename {
  color: var(--sms-muted);
  font-size: 13px;
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.import-result-title {
  margin: 0 0 6px;
  font-size: 15px;
}

.import-summary {
  margin: 0 0 10px;
  color: var(--sms-text);
}

.import-errors-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.import-errors-scroll {
  overflow-x: auto;
}

.import-all-ok {
  margin: 0;
  color: var(--sms-primary-strong);
}

.visually-hidden {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}
</style>
