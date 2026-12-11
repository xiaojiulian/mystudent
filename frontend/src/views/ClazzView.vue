<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createClass, deleteClass, pageClasses, updateClass } from '@/api/clazz'
import { teacherOptions } from '@/api/teacher'
import { useUserStore } from '@/store/user'
import { useListPage } from '@/composables/useListPage'
import { confirmAction } from '@/composables/useConfirm'
import { errorMessage } from '@/utils/format'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import type { Clazz, ClazzForm, ClazzQuery, OptionItem } from '@/types'

const userStore = useUserStore()

const teachers = ref<OptionItem[]>([])

const emptyForm = (): ClazzForm => ({
  classNo: '',
  className: '',
  major: '',
  grade: new Date().getFullYear(),
  headTeacherId: undefined
})

const { query, list, total, loading, error, load, search, reset, changePage, changeSize, afterRemove } =
  useListPage<Clazz, ClazzQuery>({
    createQuery: () => ({ page: 1, size: 10, keyword: '', grade: undefined }),
    fetcher: (q) =>
      pageClasses({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        grade: q.grade
      })
  })

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<ClazzForm>(emptyForm())
let snapshot = JSON.stringify(form)

const dirty = computed(() => JSON.stringify(form) !== snapshot)
const hasFilter = computed(() => Boolean(query.keyword) || query.grade !== undefined)

const rules: FormRules = {
  classNo: [{ required: true, message: '请输入班级编号', trigger: 'blur' }],
  className: [{ required: true, message: '请输入班级名称', trigger: 'blur' }],
  major: [{ required: true, message: '请输入专业', trigger: 'blur' }],
  grade: [{ required: true, message: '请选择入学年份', trigger: 'change' }]
}

const currentYear = new Date().getFullYear()
const gradeOptions = Array.from({ length: 6 }, (_, index) => currentYear - index)

async function loadTeachers(): Promise<void> {
  try {
    teachers.value = await teacherOptions()
  } catch {
    // 选项失败不阻断列表
  }
}

function openCreate(): void {
  editingId.value = null
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
  snapshot = JSON.stringify(form)
  dialogVisible.value = true
}

function openEdit(row: Clazz): void {
  editingId.value = row.id
  Object.assign(form, {
    classNo: row.classNo,
    className: row.className,
    major: row.major,
    grade: row.grade,
    headTeacherId: row.headTeacherId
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
      await updateClass(editingId.value, { ...form })
      ElMessage.success('修改成功')
    } else {
      await createClass({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } catch {
    // 服务端原因（如编号重复）已提示，保留弹窗
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: Clazz): Promise<void> {
  const ok = await confirmAction(
    `确认删除班级「${row.className}」？班内仍有学生时无法删除，需先调整学生班级。`,
    { title: '删除班级', confirmText: '删除' }
  )
  if (!ok) {
    return
  }
  try {
    await deleteClass(row.id)
    ElMessage.success('删除成功')
    await afterRemove()
  } catch (err) {
    // 如「该班级仍有 N 名学生」由服务端返回，就地提示。
    ElMessage.error(errorMessage(err, '删除失败'))
  }
}

onMounted(async () => {
  await Promise.all([load(), loadTeachers()])
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="班级管理" description="维护班级信息、班主任与学生人数。">
      <template #actions>
        <el-button v-if="userStore.isAdmin" type="primary" :icon="'Plus'" @click="openCreate">
          新增班级
        </el-button>
      </template>
    </PageHeader>

    <div class="page-toolbar" role="search">
      <el-input
        v-model="query.keyword"
        class="toolbar-field"
        placeholder="按名称 / 编号 / 专业搜索"
        clearable
        aria-label="按班级名称编号或专业搜索"
        :prefix-icon="'Search'"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select
        v-model="query.grade"
        class="toolbar-field-sm"
        placeholder="全部入学年份"
        clearable
        aria-label="按入学年份筛选"
      >
        <el-option v-for="year in gradeOptions" :key="year" :label="`${year} 级`" :value="year" />
      </el-select>
      <el-button type="primary" :icon="'Search'" @click="search">查询</el-button>
      <el-button :icon="'Refresh'" @click="reset">重置</el-button>
    </div>

    <AsyncBlock :error="error" @retry="load">
      <section class="table-scroll" role="region" aria-label="班级列表">
        <el-table v-loading="loading" :data="list" border stripe>
          <el-table-column prop="classNo" label="班级编号" width="130">
            <template #default="{ row }">
              <span class="mono">{{ row.classNo }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="className" label="班级名称" min-width="150" />
          <el-table-column prop="major" label="专业" min-width="170" show-overflow-tooltip />
          <el-table-column label="入学年份" width="110" align="center">
            <template #default="{ row }">{{ row.grade }} 级</template>
          </el-table-column>
          <el-table-column prop="headTeacherName" label="班主任" width="110" />
          <el-table-column label="学生人数" width="100" align="center">
            <template #default="{ row }">
              <el-tag type="info" size="small" effect="plain">{{ row.studentCount }} 人</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" fixed="right" align="center">
            <template #default="{ row }">
              <el-button v-if="userStore.isAdmin" link type="primary" :aria-label="`编辑 ${row.className}`" @click="openEdit(row)">
                编辑
              </el-button>
              <el-button
                v-if="userStore.isAdmin"
                link
                type="danger"
                :aria-label="`删除 ${row.className}`"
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
              empty-text="暂无班级数据"
              filtered-text="没有符合条件的班级"
              :create-text="userStore.isAdmin ? '新增班级' : undefined"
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
        aria-label="班级列表分页"
        @current-change="changePage"
        @size-change="changeSize"
      />
    </div>

    <FormDialog
      v-model="dialogVisible"
      :title="editingId ? '编辑班级' : '新增班级'"
      :design-width="560"
      :dirty="dirty"
      :saving="saving"
      @confirm="handleSubmit"
    >
      <el-form ref="formRef" v-form-a11y :model="form" :rules="rules" label-width="90px">
        <el-form-item label="班级编号" prop="classNo">
          <el-input v-model="form.classNo" placeholder="如 C2401" />
        </el-form-item>
        <el-form-item label="班级名称" prop="className">
          <el-input v-model="form.className" placeholder="如 计算机2401班" />
        </el-form-item>
        <el-form-item label="专业" prop="major">
          <el-input v-model="form.major" placeholder="如 计算机科学与技术" />
        </el-form-item>
        <el-form-item label="入学年份" prop="grade">
          <el-select v-model="form.grade" placeholder="选择入学年份" style="width: 100%">
            <el-option v-for="year in gradeOptions" :key="year" :label="`${year} 级`" :value="year" />
          </el-select>
        </el-form-item>
        <el-form-item label="班主任">
          <el-select v-model="form.headTeacherId" placeholder="请选择班主任" clearable filterable style="width: 100%">
            <el-option v-for="item in teachers" :key="item.id" :label="item.label" :value="item.id">
              <span>{{ item.label }}</span>
              <span class="text-muted" style="float: right; font-size: 12px">{{ item.extra }}</span>
            </el-option>
          </el-select>
        </el-form-item>
      </el-form>
    </FormDialog>
  </div>
</template>
