<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createTeacher, deleteTeacher, pageTeachers, updateTeacher } from '@/api/teacher'
import { useUserStore } from '@/store/user'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { GENDER, dictItem } from '@/utils/constants'
import { errorMessage } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { Teacher, TeacherForm, TeacherQuery } from '@/types'

const userStore = useUserStore()

const emptyForm = (): TeacherForm => ({
  teacherNo: '',
  name: '',
  gender: 1,
  title: '',
  department: '',
  phone: '',
  email: ''
})

const { query, list, total, loading, error, load, search, reset, changePage, changeSize, afterRemove } =
  useListPage<Teacher, TeacherQuery>({
    createQuery: () => ({ page: 1, size: 10, keyword: '', department: '' }),
    fetcher: (q) =>
      pageTeachers({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        department: q.department || undefined
      })
  })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<TeacherForm>(emptyForm())
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)
const hasFilter = computed(() => Boolean(query.keyword) || Boolean(query.department))

const rules: FormRules = {
  teacherNo: [{ required: true, message: '请输入工号', trigger: 'blur' }],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  phone: [{ pattern: /^$|^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

const titleOptions = ['教授', '副教授', '讲师', '助教']

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

function openEdit(row: Teacher): void {
  editingId.value = row.id
  Object.assign(form, {
    teacherNo: row.teacherNo,
    name: row.name,
    gender: row.gender,
    title: row.title ?? '',
    department: row.department ?? '',
    phone: row.phone ?? '',
    email: row.email ?? ''
  })
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

async function handleSubmit(): Promise<void> {
  if (!formRef.value || saving.value) {
    return
  }
  // 同步加锁：双击 / 回车连发时第二次进入即被拦截，避免重复提交（FR-IX-05 / AC-3）。
  saving.value = true
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    saving.value = false
    focusFirstInvalidField('.el-overlay-dialog')
    return
  }
  try {
    if (editingId.value) {
      await updateTeacher(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createTeacher({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 服务端原因已提示，保留弹窗
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: Teacher): Promise<void> {
  const ok = await confirmAction(
    `确认删除教师「${row.name}」？该教师仍有关联课程时无法删除，需先调整课程。`,
    { title: '删除教师', confirmText: '删除' }
  )
  if (!ok) {
    return
  }
  try {
    await deleteTeacher(row.id)
    ElMessage.success('删除成功')
    await afterRemove()
  } catch (err) {
    ElMessage.error(errorMessage(err, '删除失败'))
  }
}

onMounted(load)
</script>

<template>
  <div class="page-card">
    <PageHeader title="教师管理" description="维护教师档案、职称与所属院系。">
      <template #actions>
        <el-button v-if="userStore.isAdmin" type="primary" :icon="'Plus'" @click="openCreate">
          新增教师
        </el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-input
        v-model="query.keyword"
        class="toolbar-field"
        placeholder="按姓名 / 工号搜索"
        clearable
        aria-label="按姓名或工号搜索"
        :prefix-icon="'Search'"
        @keyup.enter="search"
        @clear="search"
      />
      <el-input
        v-model="query.department"
        class="toolbar-field-sm"
        placeholder="按院系筛选"
        clearable
        aria-label="按院系筛选"
        @keyup.enter="search"
        @clear="search"
      />
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="教师列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="teacherNo" label="工号" width="130">
            <template #default="{ row }">
              <span class="mono">{{ row.teacherNo }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="姓名" width="110" />
          <el-table-column label="性别" width="80" align="center">
            <template #default="{ row }">{{ dictItem(GENDER, row.gender)?.label ?? '—' }}</template>
          </el-table-column>
          <el-table-column prop="title" label="职称" width="100" />
          <el-table-column prop="department" label="院系" min-width="140" show-overflow-tooltip />
          <el-table-column prop="phone" label="手机号" width="130" />
          <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
          <el-table-column label="操作" width="160" fixed="right" align="center">
            <template #default="{ row }">
              <el-button v-if="userStore.isAdmin" link type="primary" :aria-label="`编辑 ${row.name}`" @click="openEdit(row)">编辑</el-button>
              <el-button
                v-if="userStore.isAdmin"
                link
                type="danger"
                :aria-label="`删除 ${row.name}`"
                @click="handleDelete(row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
          <template #empty>
            <TableEmpty
              :loading="loading"
              :filtered="hasFilter"
              empty-text="暂无教师数据"
              filtered-text="没有符合条件的教师"
              :create-text="userStore.isAdmin ? '新增教师' : undefined"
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
        aria-label="教师列表分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      :title="editingId ? '编辑教师' : '新增教师'"
      :design-width="600"
      :dirty="dirty"
      :saving="saving"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="80px">
        <el-row :gutter="16">
          <el-col :xs="24" :sm="12">
            <el-form-item label="工号" prop="teacherNo">
              <el-input v-model="form.teacherNo" placeholder="如 T2024001" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="姓名" prop="name">
              <el-input v-model="form.name" placeholder="请输入姓名" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="性别">
              <el-radio-group v-model="form.gender">
                <el-radio :value="1">男</el-radio>
                <el-radio :value="2">女</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="职称">
              <el-select v-model="form.title" placeholder="请选择职称" clearable allow-create style="width: 100%">
                <el-option v-for="item in titleOptions" :key="item" :label="item" :value="item" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="院系">
              <el-input v-model="form.department" placeholder="如 计算机学院" />
            </el-form-item>
          </el-col>
          <el-col :xs="24" :sm="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="11 位手机号" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="name@school.edu.cn" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </FormDialog>
  </div>
</template>
