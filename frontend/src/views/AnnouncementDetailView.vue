<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  getAnnouncement,
  getAnnouncementReads,
  markAnnouncementRead,
  retractAnnouncement,
  updateAnnouncement
} from '@/api/announcement'
import { useUserStore } from '@/store/user'
import { confirmAction } from '@/composables/useConfirm'
import { DASH, errorMessage, formatCount, formatDateTime } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { Announcement, AnnouncementForm } from '@/types'

/**
 * 公告详情 / 编辑（PG-22，design.md v2.0 §7.9）。
 * - 正文按纯文本渲染（`{{ }}` + `white-space: pre-wrap`），不使用 v-html，避免 XSS（FR-ANN-05）；
 * - 进入详情自动标记已读（幂等，失败不阻断展示，FR-ANN-02）；
 * - 发布者本人或管理员可编辑/撤回，已撤回不可再编辑；发布者可查看已读人数。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const STATUS_PUBLISHED = 1
const STATUS_RETRACTED = 0

const announcementId = computed<number | null>(() => {
  const raw = route.params.id
  const id = Number(Array.isArray(raw) ? raw[0] : raw)
  return Number.isFinite(id) && id > 0 ? id : null
})

const announcement = ref<Announcement | null>(null)
const loading = ref(false)
const error = ref('')
const readCount = ref<number | null>(null)

/** 发布者本人或管理员：可编辑/撤回/查看已读统计（design §7.9）。 */
const canManage = computed(() => {
  const current = announcement.value
  if (!current) {
    return false
  }
  if (userStore.isAdmin) {
    return true
  }
  return Boolean(current.publisherId) && current.publisherId === userStore.user?.id
})

/** 已撤回公告不可再编辑。 */
const editable = computed(() => canManage.value && announcement.value?.status === STATUS_PUBLISHED)

const retracted = computed(() => announcement.value?.status === STATUS_RETRACTED)

function statusText(): string {
  const current = announcement.value
  if (!current) {
    return DASH
  }
  return current.statusLabel ?? (current.status === STATUS_RETRACTED ? '已撤回' : '已发布')
}

async function loadReads(): Promise<void> {
  const id = announcementId.value
  if (id === null) {
    return
  }
  try {
    const stats = await getAnnouncementReads(id)
    readCount.value = stats.readCount
  } catch {
    // 已读统计失败不阻断详情展示，回退到详情自带的已读人数。
    readCount.value = announcement.value?.readCount ?? null
  }
}

async function load(): Promise<void> {
  const id = announcementId.value
  if (id === null) {
    error.value = '公告标识无效，请从公告列表重新进入'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const data = await getAnnouncement(id)
    announcement.value = data
    readCount.value = data.readCount
    // 进入详情自动标记已读（幂等）；失败不阻断展示（FR-ANN-02）。
    void markAnnouncementRead(id).catch(() => undefined)
    if (canManage.value) {
      await loadReads()
    }
  } catch (err) {
    error.value = errorMessage(err, '公告加载失败，请重试')
    announcement.value = null
  } finally {
    loading.value = false
  }
}

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<AnnouncementForm>({ title: '', content: '' })
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)

const rules: FormRules = {
  title: [
    { required: true, message: '请输入公告标题', trigger: 'blur' },
    { min: 2, max: 100, message: '标题长度为 2–100 字', trigger: 'blur' }
  ],
  content: [{ required: true, message: '请输入公告正文', trigger: 'blur' }]
}

function openEdit(): void {
  const current = announcement.value
  if (!current || !editable.value) {
    return
  }
  Object.assign(form, { title: current.title, content: current.content })
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  const id = announcementId.value
  if (!formRef.value || saving.value || id === null) {
    return
  }
  saving.value = true
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    saving.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  try {
    await updateAnnouncement(id, { title: form.title.trim(), content: form.content })
    ElMessage.success('修改成功')
    dialogVisible.value = false
    await load()
  } catch {
    // 服务端原因已提示，保留弹窗与已填内容。
  } finally {
    saving.value = false
  }
}

async function handleRetract(): Promise<void> {
  const id = announcementId.value
  const current = announcement.value
  if (id === null || !current) {
    return
  }
  const ok = await confirmAction(`确认撤回公告《${current.title}》？撤回后学生端不再展示，已读记录保留。`, {
    title: '撤回公告',
    confirmText: '撤回'
  })
  if (!ok) {
    return
  }
  try {
    await retractAnnouncement(id)
    ElMessage.success('公告已撤回')
    await load()
  } catch {
    // 失败原因由请求层提示。
  }
}

function goBackToList(): void {
  router.push({ name: 'announcements' })
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <PageHeader title="公告详情" description="查看公告正文；发布者本人或管理员可编辑、撤回并查看已读人数。">
      <template #actions>
        <el-button :icon="'Back'" @click="goBackToList">返回列表</el-button>
        <el-button v-if="editable" :icon="'Edit'" @click="openEdit">编辑</el-button>
        <el-button v-if="editable" type="danger" :icon="'Delete'" @click="handleRetract">撤回</el-button>
      </template>
    </PageHeader>

    <AsyncBlock :error="error" :loading="loading" min-height="240px" @retry="load">
      <article v-if="announcement">
        <el-alert
          v-if="retracted"
          type="info"
          :closable="false"
          show-icon
          title="该公告已撤回"
          description="撤回后学生端不再展示，仅发布者与管理员可见，且不可再编辑。"
          class="retract-alert"
        />

        <h2 class="announcement-title">{{ announcement.title }}</h2>

        <dl class="announcement-meta">
          <div class="meta-item">
            <dt>发布人</dt>
            <dd>{{ announcement.publisherName || DASH }}</dd>
          </div>
          <div class="meta-item">
            <dt>发布时间</dt>
            <dd class="mono">{{ formatDateTime(announcement.publishedAt) }}</dd>
          </div>
          <div class="meta-item">
            <dt>状态</dt>
            <dd>{{ statusText() }}</dd>
          </div>
          <div v-if="canManage" class="meta-item">
            <dt>已读人数</dt>
            <dd class="mono">{{ readCount === null ? DASH : formatCount(readCount) }}</dd>
          </div>
        </dl>

        <p v-if="canManage" class="read-note">
          口径说明：应读总数为全体启用学生账号数，当前「已读统计」接口仅返回已读人数，未提供应读总数。
        </p>

        <section class="announcement-body" aria-label="公告正文">
          <h3 class="body-title">正文</h3>
          <p class="announcement-content">{{ announcement.content }}</p>
        </section>
      </article>
    </AsyncBlock>

    <FormDialog
      v-model="dialogVisible"
      title="编辑公告"
      :design-width="640"
      :dirty="dirty"
      :saving="saving"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="80px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="请输入公告标题" />
        </el-form-item>
        <el-form-item label="正文" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="8"
            maxlength="5000"
            show-word-limit
            placeholder="请输入公告正文（纯文本）"
          />
        </el-form-item>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.retract-alert {
  margin-bottom: 14px;
}

.announcement-title {
  margin: 0 0 12px;
  font-size: 20px;
  font-weight: 600;
  line-height: 1.4;
}

.announcement-meta {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 10px 20px;
  margin: 0 0 8px;
  padding: 12px 14px;
  background: var(--sms-bg);
  border-radius: var(--sms-radius);
}

.meta-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.meta-item dt {
  color: var(--sms-muted);
  font-size: 12px;
}

.meta-item dd {
  margin: 0;
  font-weight: 600;
}

.read-note {
  margin: 0 0 12px;
  font-size: 12px;
  color: var(--sms-muted);
}

.announcement-body {
  margin-top: 8px;
}

.body-title {
  margin: 0 0 8px;
  font-size: 15px;
  font-weight: 600;
}

/* 保留正文换行；纯文本渲染，不解析 HTML（FR-ANN-05 / FR-FMT-05）。 */
.announcement-content {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.75;
}
</style>
