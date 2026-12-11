<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createAnnouncement, pageAnnouncements } from '@/api/announcement'
import { useUserStore } from '@/store/user'
import { useListPage } from '@/composables/useListPage'
import { DASH, formatCount, formatDateTime } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import type { Announcement, AnnouncementForm, AnnouncementQuery } from '@/types'

/**
 * 通知公告列表（PG-21，design.md v2.0 §7.9）。
 * - 全校可见（D-4）；A/T 可发布公告（无范围选择）；
 * - 未读标识为「文字 + 视觉标记」双通道（FR-ANN-01 / BR-11）；
 * - 已读人数为发布者视角，学生端不展示该列。
 */
const router = useRouter()
const userStore = useUserStore()

/** 公告状态（后端 announcement.status）：1 已发布 / 0 已撤回。 */
const STATUS_PUBLISHED = 1
const STATUS_RETRACTED = 0

const canPublish = computed(() => userStore.isAdmin || userStore.isTeacher)

function statusText(row: Announcement): string {
  if (row.statusLabel) {
    return row.statusLabel
  }
  return row.status === STATUS_RETRACTED ? '已撤回' : '已发布'
}

function statusTagType(row: Announcement): 'success' | 'info' {
  return row.status === STATUS_RETRACTED ? 'info' : 'success'
}

const { query, list, total, loading, error, load, search, reset, changePage, changeSize } =
  useListPage<Announcement, AnnouncementQuery>({
    createQuery: () => ({ page: 1, size: 10, keyword: '', status: undefined }),
    fetcher: (q) =>
      pageAnnouncements({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        status: q.status
      })
  })

const hasFilter = computed(() => Boolean(query.keyword) || query.status !== undefined)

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

function openDetail(row: Announcement): void {
  router.push({ name: 'announcement-detail', params: { id: row.id } })
}

function openCreate(): void {
  Object.assign(form, { title: '', content: '' })
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value || saving.value) {
    return
  }
  // 同步加锁：双击 / 回车连发时第二次进入即被拦截，避免重复发布（FR-IX-05）。
  saving.value = true
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    saving.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  try {
    await createAnnouncement({ title: form.title.trim(), content: form.content })
    ElMessage.success('发布成功')
    dialogVisible.value = false
    await search()
  } catch {
    // 服务端原因已提示，保留弹窗与已填内容（FR-IX-05）。
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <PageHeader title="通知公告" description="全校公告，按发布时间倒序展示；发布者可查看已读人数。">
      <template #actions>
        <el-button v-if="canPublish" type="primary" :icon="'Plus'" @click="openCreate">发布公告</el-button>
        <el-button :icon="'Refresh'" :loading="loading" @click="load">刷新</el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-input
        v-model="query.keyword"
        class="toolbar-field"
        placeholder="按标题搜索"
        clearable
        aria-label="按公告标题搜索"
        :prefix-icon="'Search'"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select
        v-if="canPublish"
        v-model="query.status"
        class="toolbar-field-sm"
        placeholder="全部状态"
        clearable
        aria-label="按公告状态筛选"
      >
        <el-option label="已发布" :value="STATUS_PUBLISHED" />
        <el-option label="已撤回" :value="STATUS_RETRACTED" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="公告列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column label="标题" min-width="240" show-overflow-tooltip>
            <template #default="{ row }">
              <el-button link type="primary" :aria-label="`查看公告 ${row.title}`" @click="openDetail(row)">
                {{ row.title }}
              </el-button>
            </template>
          </el-table-column>
          <el-table-column label="发布人" width="130">
            <template #default="{ row }">{{ row.publisherName || DASH }}</template>
          </el-table-column>
          <el-table-column label="发布时间" width="170">
            <template #default="{ row }">
              <span class="mono">{{ formatDateTime(row.publishedAt) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row)" size="small" effect="plain">{{ statusText(row) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="阅读状态" width="110" align="center">
            <template #default="{ row }">
              <span v-if="!row.read" class="unread-flag">
                <span class="unread-dot" aria-hidden="true"></span>
                未读
              </span>
              <span v-else class="text-muted">已读</span>
            </template>
          </el-table-column>
          <el-table-column v-if="canPublish" label="已读人数" width="110" align="center">
            <template #default="{ row }">
              <span class="mono">{{ formatCount(row.readCount) }}</span>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无公告"
              filtered-text="没有符合条件的公告"
              :create-text="canPublish ? '发布公告' : undefined"
              @clear="reset"
              @create="openCreate"
            />
          </template>
        </el-table>
      </section>
    </AsyncBlock>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next, jumper"
        background
        aria-label="公告列表分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      title="发布公告"
      :design-width="640"
      :dirty="dirty"
      :saving="saving"
      confirm-text="发布"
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
        <p class="form-hint">公告面向全校可见，本期不支持按班级或课程定向（D-4）。</p>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.unread-flag {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  color: #b45309;
}

.unread-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #e8590c;
}

.form-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--sms-muted);
}
</style>
