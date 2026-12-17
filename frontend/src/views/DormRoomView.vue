<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import {
  createDormBed,
  createDormBuilding,
  createDormRoom,
  deleteDormBed,
  deleteDormBuilding,
  deleteDormRoom,
  dormBuildingOptions,
  getDormRoomDetail,
  listDormBeds,
  pageDormBuildings,
  pageDormRooms,
  setDormBedStatus,
  setDormBuildingStatus,
  setDormRoomStatus,
  updateDormBed,
  updateDormBuilding,
  updateDormRoom
} from '@/api/dorm'
import { ApiError } from '@/api/request'
import { useListPage } from '@/composables/useListPage'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { confirmAction } from '@/composables/useConfirm'
import { DASH, errorMessage, formatDateTimeSecond } from '@/utils/format'
import {
  DORM_BED_STATUS,
  DORM_BED_STATUS_VALUE,
  DORM_BUILDING_STATUS,
  DORM_ROOM_STATUS,
  dictItem,
  type DictItem
} from '@/utils/constants'
import { focusFirstInvalidField } from '@/utils/a11y'
import PageHeader from '@/components/PageHeader.vue'
import FormDialog from '@/components/FormDialog.vue'
import AsyncBlock from '@/components/AsyncBlock.vue'
import TableEmpty from '@/components/TableEmpty.vue'
import ForbiddenBlock from '@/components/ForbiddenBlock.vue'
import type {
  DormBed,
  DormBuilding,
  DormBuildingForm,
  DormBuildingQuery,
  DormRoom,
  DormRoomDetail,
  DormRoomForm,
  DormRoomQuery,
  OptionItem
} from '@/types'

const activeTab = ref('buildings')

/** ≤1023px（既有断点）：抽屉占满可用宽度（AC-22）。 */
const isNarrow = useMediaQuery('(max-width: 1023px)')
const forbidden = ref(false)
const actionError = ref('')
const buildingSubmitError = ref('')
const roomSubmitError = ref('')
const bedSubmitError = ref('')

function isForbidden(err: unknown): boolean {
  return err instanceof ApiError && err.code === 403
}

/** 服务端错误在页内持久展示（AC-22）：toast 消失后仍可读。 */
function rememberError(target: { value: string }, err: unknown, fallback: string): void {
  target.value = errorMessage(err, fallback)
}

function tagType(dict: DictItem[], value: number): DictItem['tagType'] {
  return dictItem(dict, value)?.tagType ?? 'info'
}

function labelOf(row: { statusLabel?: string; status: number }, dict: DictItem[]): string {
  return row.statusLabel ?? dictItem(dict, row.status)?.label ?? DASH
}

// ---------------------------------------------------------------- 楼栋

const buildingPage = useListPage<DormBuilding, DormBuildingQuery>({
  createQuery: () => ({ page: 1, size: 10, keyword: '', gender: undefined, status: undefined }),
  fetcher: async (q) => {
    try {
      return await pageDormBuildings({
        page: q.page,
        size: q.size,
        keyword: q.keyword || undefined,
        gender: q.gender,
        status: q.status
      })
    } catch (err) {
      if (isForbidden(err)) {
        forbidden.value = true
      }
      throw err
    }
  }
})

const buildingOptionsList = ref<OptionItem[]>([])

const buildingDialogVisible = ref(false)
const buildingSaving = ref(false)
const buildingEditingId = ref<number | null>(null)
const buildingFormRef = ref<FormInstance>()
/** 编辑楼栋时，仅当该楼栋已有房间才锁定性别（design D-09：无房间时允许修正误建性别）。 */
const buildingGenderLocked = ref(false)
const emptyBuildingForm = (): DormBuildingForm => ({
  buildingNo: '',
  name: '',
  gender: 1,
  floors: 1,
  remark: ''
})
const buildingForm = reactive<DormBuildingForm>(emptyBuildingForm())
let buildingSnapshot = JSON.stringify(buildingForm)
const buildingDirty = computed(() => JSON.stringify(buildingForm) !== buildingSnapshot)

const buildingRules: FormRules = {
  buildingNo: [{ required: true, message: '请输入楼栋编号', trigger: 'blur' }],
  name: [{ required: true, message: '请输入楼栋名称', trigger: 'blur' }],
  gender: [{ required: true, message: '请选择性别', trigger: 'change' }],
  floors: [{ required: true, message: '请输入层数', trigger: 'blur' }]
}

const buildingHasFilter = computed(
  () => Boolean(buildingPage.query.keyword) || buildingPage.query.gender !== undefined
    || buildingPage.query.status !== undefined
)

async function loadBuildingOptions(): Promise<void> {
  try {
    buildingOptionsList.value = await dormBuildingOptions()
  } catch {
    buildingOptionsList.value = []
  }
}

function openCreateBuilding(): void {
  buildingEditingId.value = null
  buildingGenderLocked.value = false
  Object.assign(buildingForm, emptyBuildingForm())
  buildingSubmitError.value = ''
  buildingSnapshot = JSON.stringify(buildingForm)
  buildingDialogVisible.value = true
}

function openEditBuilding(row: DormBuilding): void {
  buildingEditingId.value = row.id
  buildingGenderLocked.value = false
  buildingSubmitError.value = ''
  Object.assign(buildingForm, {
    buildingNo: row.buildingNo,
    name: row.name,
    gender: row.gender,
    floors: row.floors,
    remark: row.remark ?? ''
  })
  buildingSnapshot = JSON.stringify(buildingForm)
  buildingDialogVisible.value = true
  // 已有房间时性别由后端锁定（409）；无房间时允许在 UI 上修正。
  // 仅在仍然编辑同一楼栋时应用结果，避免快速切换编辑对象造成的迟到响应覆盖（竞态）。
  const editingId = row.id
  void pageDormRooms({ page: 1, size: 1, buildingId: row.id })
    .then((result) => {
      if (buildingEditingId.value === editingId) {
        buildingGenderLocked.value = (result.total ?? 0) > 0
      }
    })
    .catch(() => {
      if (buildingEditingId.value === editingId) {
        buildingGenderLocked.value = true
      }
    })
}

async function submitBuilding(): Promise<void> {
  if (buildingSaving.value) {
    return
  }
  const valid = await buildingFormRef.value?.validate().catch(() => false)
  if (!valid) {
    focusFirstInvalidField('.el-dialog')
    return
  }
  buildingSaving.value = true
  try {
    if (buildingEditingId.value) {
      await updateDormBuilding(buildingEditingId.value, { ...buildingForm })
      ElMessage.success('楼栋已更新')
    } else {
      await createDormBuilding({ ...buildingForm })
      ElMessage.success('楼栋已新增')
    }
    buildingDialogVisible.value = false
    actionError.value = ''
    await Promise.all([buildingPage.load(), loadBuildingOptions()])
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      buildingDialogVisible.value = false
    } else {
      buildingSubmitError.value = errorMessage(err, '保存失败，请重试')
    }
  } finally {
    buildingSaving.value = false
  }
}

async function toggleBuildingStatus(row: DormBuilding): Promise<void> {
  const next = row.status === 1 ? 0 : 1
  const action = next === 1 ? '启用' : '停用'
  const ok = await confirmAction(`确认${action}楼栋「${row.buildingNo} ${row.name}」？`, {
    title: `${action}楼栋`,
    confirmText: action
  })
  if (!ok) {
    return
  }
  try {
    await setDormBuildingStatus(row.id, next)
    ElMessage.success(`${action}成功`)
    actionError.value = ''
    await Promise.all([buildingPage.load(), loadBuildingOptions()])
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, `${action}失败，请重试`)
    }
  }
}

async function removeBuilding(row: DormBuilding): Promise<void> {
  const ok = await confirmAction(`确认删除楼栋「${row.buildingNo} ${row.name}」？删除后编号可复用。`, {
    title: '删除楼栋',
    confirmText: '删除',
    type: 'error'
  })
  if (!ok) {
    return
  }
  try {
    await deleteDormBuilding(row.id)
    ElMessage.success('删除成功')
    actionError.value = ''
    await Promise.all([buildingPage.afterRemove(), loadBuildingOptions()])
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, '删除失败，请重试')
    }
  }
}

// ---------------------------------------------------------------- 房间

const roomPage = useListPage<DormRoom, DormRoomQuery>({
  createQuery: () => ({ page: 1, size: 10, buildingId: undefined, floor: undefined, status: undefined, keyword: '' }),
  fetcher: async (q) => {
    try {
      return await pageDormRooms({
        page: q.page,
        size: q.size,
        buildingId: q.buildingId,
        floor: q.floor,
        status: q.status,
        keyword: q.keyword || undefined
      })
    } catch (err) {
      if (isForbidden(err)) {
        forbidden.value = true
      }
      throw err
    }
  }
})

const roomDialogVisible = ref(false)
const roomSaving = ref(false)
const roomEditingId = ref<number | null>(null)
const roomFormRef = ref<FormInstance>()
const emptyRoomForm = (): DormRoomForm => ({
  buildingId: 0,
  roomNo: '',
  floor: 1,
  capacity: 4,
  remark: ''
})
const roomForm = reactive<DormRoomForm>(emptyRoomForm())
let roomSnapshot = JSON.stringify(roomForm)
const roomDirty = computed(() => JSON.stringify(roomForm) !== roomSnapshot)

const roomRules: FormRules = {
  buildingId: [{ required: true, message: '请选择楼栋', trigger: 'change' }],
  roomNo: [{ required: true, message: '请输入房号', trigger: 'blur' }],
  floor: [{ required: true, message: '请输入楼层', trigger: 'blur' }],
  capacity: [{ required: true, message: '请输入容量', trigger: 'blur' }]
}

/** 楼栋默认取第一栋（非用户筛选）；仅用户主动切换楼栋或设置楼层/状态/房号才算「有筛选」。 */
const roomBuildingTouched = ref(false)
const roomHasFilter = computed(
  () => roomBuildingTouched.value || typeof roomPage.query.floor === 'number'
    || roomPage.query.status !== undefined || Boolean(roomPage.query.keyword)
)

async function ensureDefaultBuilding(): Promise<void> {
  if (roomPage.query.buildingId === undefined && buildingOptionsList.value.length > 0) {
    roomPage.query.buildingId = buildingOptionsList.value[0].id
    await roomPage.load()
  }
}

/** 重置后仍回到默认楼栋视图，避免「未选楼栋 → 空列表」被误读为无数据。 */
async function resetRoomFilters(): Promise<void> {
  roomBuildingTouched.value = false
  await roomPage.reset()
  await ensureDefaultBuilding()
}

function onRoomBuildingChange(): void {
  roomBuildingTouched.value = true
  void roomPage.search()
}

function openCreateRoom(): void {
  if (!roomPage.query.buildingId) {
    ElMessage.warning('请先选择楼栋')
    return
  }
  roomEditingId.value = null
  roomSubmitError.value = ''
  Object.assign(roomForm, emptyRoomForm(), { buildingId: roomPage.query.buildingId })
  roomSnapshot = JSON.stringify(roomForm)
  roomDialogVisible.value = true
}

function openEditRoom(row: DormRoom): void {
  roomEditingId.value = row.id
  roomSubmitError.value = ''
  Object.assign(roomForm, {
    buildingId: row.buildingId,
    roomNo: row.roomNo,
    floor: row.floor,
    capacity: row.capacity,
    remark: row.remark ?? ''
  })
  roomSnapshot = JSON.stringify(roomForm)
  roomDialogVisible.value = true
}

async function submitRoom(): Promise<void> {
  if (roomSaving.value) {
    return
  }
  const valid = await roomFormRef.value?.validate().catch(() => false)
  if (!valid) {
    focusFirstInvalidField('.el-dialog')
    return
  }
  roomSaving.value = true
  try {
    if (roomEditingId.value) {
      await updateDormRoom(roomEditingId.value, { ...roomForm })
      ElMessage.success('房间已更新')
    } else {
      await createDormRoom({ ...roomForm })
      ElMessage.success('房间已新增')
    }
    roomDialogVisible.value = false
    actionError.value = ''
    await roomPage.load()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      roomDialogVisible.value = false
    } else {
      roomSubmitError.value = errorMessage(err, '保存失败，请重试')
    }
  } finally {
    roomSaving.value = false
  }
}

async function changeRoomStatus(row: DormRoom, status: number): Promise<void> {
  const action = status === 1 ? '启用' : status === 2 ? '设为维修' : '停用'
  const ok = await confirmAction(`确认${action}房间「${row.roomNo}」？`, {
    title: `${action}房间`,
    confirmText: action
  })
  if (!ok) {
    return
  }
  try {
    await setDormRoomStatus(row.id, status)
    ElMessage.success(`${action}成功`)
    actionError.value = ''
    await roomPage.load()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, `${action}失败，请重试`)
    }
  }
}

async function removeRoom(row: DormRoom): Promise<void> {
  const ok = await confirmAction(`确认删除房间「${row.roomNo}」？`, {
    title: '删除房间',
    confirmText: '删除',
    type: 'error'
  })
  if (!ok) {
    return
  }
  try {
    await deleteDormRoom(row.id)
    ElMessage.success('删除成功')
    actionError.value = ''
    await roomPage.afterRemove()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, '删除失败，请重试')
    }
  }
}

// ---------------------------------------------------------------- 房间详情 / 床位

const drawerVisible = ref(false)
const detailLoading = ref(false)
const detailError = ref('')
const roomDetail = ref<DormRoomDetail | null>(null)
const currentRoomId = ref<number | null>(null)
const drawerTitleRef = ref<HTMLElement | null>(null)
let drawerTrigger: HTMLElement | null = null

/** 打开时记录触发元素，关闭后把焦点还回去（AC-22，不得停留在 body）。 */
async function openDrawer(row: DormRoom): Promise<void> {
  drawerTrigger = document.activeElement instanceof HTMLElement ? document.activeElement : null
  currentRoomId.value = row.id
  drawerVisible.value = true
  await loadDetail(row.id)
}

function onDrawerOpened(): void {
  drawerTitleRef.value?.focus()
}

function onDrawerClosed(): void {
  drawerTrigger?.focus()
  drawerTrigger = null
}

async function loadDetail(roomId: number): Promise<void> {
  detailLoading.value = true
  detailError.value = ''
  try {
    roomDetail.value = await getDormRoomDetail(roomId)
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      drawerVisible.value = false
    } else {
      detailError.value = errorMessage(err, '房间详情加载失败，请重试')
    }
    roomDetail.value = null
  } finally {
    detailLoading.value = false
  }
}

function retryDetail(): void {
  if (currentRoomId.value) {
    void loadDetail(currentRoomId.value)
  }
}

async function refreshBeds(): Promise<void> {
  if (!currentRoomId.value) {
    return
  }
  try {
    roomDetail.value = await getDormRoomDetail(currentRoomId.value)
  } catch {
    // 已提示
  }
}

const bedDialogVisible = ref(false)
const bedSaving = ref(false)
const bedEditingId = ref<number | null>(null)
const bedForm = reactive<{ bedNo: string }>({ bedNo: '' })
const bedFormRef = ref<FormInstance>()
const bedRules: FormRules = {
  bedNo: [{ required: true, message: '请输入床位号', trigger: 'blur' }]
}
const bedDirty = computed(() => bedEditingId.value !== null || bedForm.bedNo !== '')

function openCreateBed(): void {
  bedEditingId.value = null
  bedForm.bedNo = ''
  bedSubmitError.value = ''
  bedDialogVisible.value = true
}

function openEditBed(row: DormBed): void {
  bedEditingId.value = row.id
  bedForm.bedNo = row.bedNo
  bedSubmitError.value = ''
  bedDialogVisible.value = true
}

async function submitBed(): Promise<void> {
  if (bedSaving.value) {
    return
  }
  const valid = await bedFormRef.value?.validate().catch(() => false)
  if (!valid) {
    focusFirstInvalidField('.el-dialog')
    return
  }
  if (!currentRoomId.value) {
    return
  }
  bedSaving.value = true
  try {
    if (bedEditingId.value) {
      await updateDormBed(bedEditingId.value, bedForm.bedNo)
      ElMessage.success('床位号已更新')
    } else {
      await createDormBed({ roomId: currentRoomId.value, bedNo: bedForm.bedNo })
      ElMessage.success('床位已新增')
    }
    bedDialogVisible.value = false
    actionError.value = ''
    await refreshBeds()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
      bedDialogVisible.value = false
    } else {
      bedSubmitError.value = errorMessage(err, '保存失败，请重试')
    }
  } finally {
    bedSaving.value = false
  }
}

async function changeBedStatus(row: DormBed, status: number): Promise<void> {
  const action = status === 2 ? '设为维修' : '设为空闲'
  const ok = await confirmAction(`确认将床位「${row.bedNo}」${action}？`, {
    title: '床位状态',
    confirmText: action
  })
  if (!ok) {
    return
  }
  try {
    await setDormBedStatus(row.id, status)
    ElMessage.success('床位状态已更新')
    actionError.value = ''
    await refreshBeds()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, '床位状态更新失败，请重试')
    }
  }
}

async function removeBed(row: DormBed): Promise<void> {
  const ok = await confirmAction(`确认删除床位「${row.bedNo}」？`, {
    title: '删除床位',
    confirmText: '删除',
    type: 'error'
  })
  if (!ok) {
    return
  }
  try {
    await deleteDormBed(row.id)
    ElMessage.success('删除成功')
    actionError.value = ''
    await refreshBeds()
  } catch (err) {
    if (isForbidden(err)) {
      forbidden.value = true
    } else {
      actionError.value = errorMessage(err, '删除失败，请重试')
    }
  }
}

/** 床位坐标与住客信息的完整可读名称（AC-22）；空值不拼接。 */
function bedAriaLabel(row: DormBed): string {
  const roomNo = roomDetail.value?.room.roomNo ?? ''
  const prefix = roomNo ? `${roomNo}房间${row.bedNo}号床` : `${row.bedNo}号床`
  if (row.status === DORM_BED_STATUS_VALUE.OCCUPIED && row.studentName) {
    const parts = [prefix, '已占用', row.studentName]
    if (row.studentNo) {
      parts.push(`学号${row.studentNo}`)
    }
    if (row.clazzName) {
      parts.push(row.clazzName)
    }
    return parts.join('，')
  }
  if (row.status === DORM_BED_STATUS_VALUE.MAINTENANCE) {
    return `${prefix}，维修停用`
  }
  return `${prefix}，空闲`
}

/**
 * Enter/Space：把焦点送入该床位的操作区，键盘可继续操作（AC-22）。
 * 已占用床位的操作按钮全部禁用时，焦点移到住客信息区，让读屏用户获得「谁在住」的反馈，
 * 而不是按键后毫无变化（D-04）。
 */
function focusBedActions(event: Event): void {
  const trigger = event.currentTarget as HTMLElement | null
  const card = trigger?.closest('.bed-card')
  if (!card) {
    return
  }
  const action = card.querySelector<HTMLButtonElement>('.bed-actions button:not(:disabled)')
  if (action) {
    action.focus()
    return
  }
  const occupant = card.querySelector<HTMLElement>('.bed-occupant')
  if (occupant) {
    occupant.setAttribute('tabindex', '-1')
    occupant.focus()
  }
}

onMounted(async () => {
  await Promise.all([buildingPage.load(), loadBuildingOptions()])
  await ensureDefaultBuilding()
})
</script>

<template>
  <div class="page-card">
    <PageHeader title="宿舍房间与床位" description="维护楼栋、房间与床位；房间性别继承楼栋，有在住学生时不可停用或删除。">
      <template #actions>
        <el-button :icon="'Refresh'" :loading="buildingPage.loading.value || roomPage.loading.value"
          @click="activeTab === 'buildings' ? buildingPage.load() : roomPage.load()">刷新</el-button>
      </template>
    </PageHeader>

    <ForbiddenBlock v-if="forbidden" />
    <el-alert
      v-if="actionError && !forbidden"
      type="error"
      :closable="false"
      show-icon
      role="alert"
      aria-live="assertive"
      class="page-alert"
      :title="actionError"
    />

    <el-tabs v-if="!forbidden" v-model="activeTab">
      <el-tab-pane label="楼栋管理" name="buildings">
        <div class="page-toolbar" role="search">
          <el-input v-model="buildingPage.query.keyword" class="toolbar-field" placeholder="楼栋编号 / 名称"
            clearable aria-label="按楼栋编号或名称搜索" @keyup.enter="buildingPage.search()" />
          <el-select v-model="buildingPage.query.gender" class="toolbar-field-sm" placeholder="全部性别" clearable
            aria-label="按楼栋性别筛选" @change="buildingPage.search()">
            <el-option label="男" :value="1" />
            <el-option label="女" :value="2" />
          </el-select>
          <el-select v-model="buildingPage.query.status" class="toolbar-field-sm" placeholder="全部状态" clearable
            aria-label="按楼栋状态筛选" @change="buildingPage.search()">
            <el-option v-for="item in DORM_BUILDING_STATUS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-button type="primary" @click="buildingPage.search()">查询</el-button>
          <el-button @click="buildingPage.reset()">重置</el-button>
          <el-button type="primary" plain @click="openCreateBuilding">新增楼栋</el-button>
        </div>

        <AsyncBlock :loading="buildingPage.loading.value" :error="buildingPage.error.value" @retry="buildingPage.load()">
          <TableEmpty v-if="buildingPage.list.value.length === 0" :filtered="buildingHasFilter"
            empty-text="暂无楼栋，先新增楼栋" filtered-text="没有符合条件的楼栋" create-text="新增楼栋"
            @clear="buildingPage.reset()" @create="openCreateBuilding" />
          <template v-else>
            <section class="table-scroll" role="region" tabindex="0" aria-label="楼栋列表，可横向滚动">
              <el-table :data="buildingPage.list.value" row-key="id" stripe>
              <el-table-column prop="buildingNo" label="编号" width="110" />
              <el-table-column prop="name" label="名称" min-width="140" />
              <el-table-column label="性别" width="80">
                <template #default="{ row }">{{ row.genderLabel ?? (row.gender === 1 ? '男' : '女') }}</template>
              </el-table-column>
              <el-table-column prop="floors" label="层数" width="80" />
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="tagType(DORM_BUILDING_STATUS, row.status)" effect="plain">
                    {{ labelOf(row, DORM_BUILDING_STATUS) }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
              <el-table-column label="操作" width="240" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" :aria-label="`编辑楼栋 ${row.buildingNo}`" @click="openEditBuilding(row)">编辑</el-button>
                  <el-button link type="warning" @click="toggleBuildingStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
                  <el-button link type="danger" @click="removeBuilding(row)">删除</el-button>
                </template>
              </el-table-column>
              </el-table>
            </section>
            <div class="pagination-bar">
              <el-pagination v-model:current-page="buildingPage.query.page" v-model:page-size="buildingPage.query.size"
                :total="buildingPage.total.value" :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next, jumper" background aria-label="楼栋列表分页"
                @current-change="buildingPage.changePage" @size-change="buildingPage.changeSize" />
            </div>
          </template>
        </AsyncBlock>
      </el-tab-pane>

      <el-tab-pane label="房间与床位" name="rooms">
        <div class="page-toolbar" role="search">
          <el-select v-model="roomPage.query.buildingId" class="toolbar-field" placeholder="选择楼栋" filterable
            aria-label="按楼栋筛选" @change="onRoomBuildingChange">
            <el-option v-for="item in buildingOptionsList" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
          <el-input v-model="roomPage.query.keyword" class="toolbar-field-sm" placeholder="房号" clearable
            aria-label="按房号搜索" @keyup.enter="roomPage.search()" />
          <el-input-number v-model="roomPage.query.floor" :min="1" :controls="false" class="toolbar-field-sm"
            aria-label="按楼层筛选" placeholder="楼层" />
          <el-select v-model="roomPage.query.status" class="toolbar-field-sm" placeholder="全部状态" clearable
            aria-label="按房间状态筛选" @change="roomPage.search()">
            <el-option v-for="item in DORM_ROOM_STATUS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-button type="primary" @click="roomPage.search()">查询</el-button>
          <el-button @click="resetRoomFilters">重置</el-button>
          <el-button type="primary" plain @click="openCreateRoom">新增房间</el-button>
        </div>

        <AsyncBlock :loading="roomPage.loading.value" :error="roomPage.error.value" @retry="roomPage.load()">
          <TableEmpty v-if="roomPage.list.value.length === 0" :filtered="roomHasFilter"
            empty-text="暂无房间" filtered-text="没有符合条件的房间" create-text="新增房间"
            @clear="resetRoomFilters" @create="openCreateRoom" />
          <template v-else>
            <section class="table-scroll" role="region" tabindex="0" aria-label="房间列表，可横向滚动">
              <el-table :data="roomPage.list.value" row-key="id" stripe>
              <el-table-column label="楼栋" min-width="130">
                <template #default="{ row }">{{ row.buildingNo }} {{ row.buildingName }}</template>
              </el-table-column>
              <el-table-column prop="roomNo" label="房号" width="90" />
              <el-table-column prop="floor" label="楼层" width="70" />
              <el-table-column prop="capacity" label="容量" width="70" />
              <el-table-column prop="occupiedCount" label="已住" width="70" />
              <el-table-column prop="bedCount" label="床位数" width="80" />
              <el-table-column label="性别" width="70">
                <template #default="{ row }">{{ row.genderLabel ?? (row.gender === 1 ? '男' : '女') }}</template>
              </el-table-column>
              <el-table-column label="状态" width="85">
                <template #default="{ row }">
                  <el-tag :type="tagType(DORM_ROOM_STATUS, row.status)" effect="plain">{{ labelOf(row, DORM_ROOM_STATUS) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="300" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openDrawer(row)">详情/床位</el-button>
                  <el-button link type="primary" @click="openEditRoom(row)">编辑</el-button>
                  <el-button v-if="row.status === 1" link type="warning"
                    :aria-label="`将房间 ${row.roomNo} 设为维修`" @click="changeRoomStatus(row, 2)">维修</el-button>
                  <el-button link type="warning" @click="changeRoomStatus(row, row.status === 1 ? 0 : 1)">
                    {{ row.status === 1 ? '停用' : '启用' }}
                  </el-button>
                  <el-button link type="danger" @click="removeRoom(row)">删除</el-button>
                </template>
              </el-table-column>
              </el-table>
            </section>
            <div class="pagination-bar">
              <el-pagination v-model:current-page="roomPage.query.page" v-model:page-size="roomPage.query.size"
                :total="roomPage.total.value" :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next, jumper" background aria-label="房间列表分页"
                @current-change="roomPage.changePage" @size-change="roomPage.changeSize" />
            </div>
          </template>
        </AsyncBlock>
      </el-tab-pane>
    </el-tabs>

    <FormDialog v-model="buildingDialogVisible" :title="buildingEditingId ? '编辑楼栋' : '新增楼栋'"
      :design-width="560" :dirty="buildingDirty" :saving="buildingSaving" @confirm="submitBuilding"
      @closed="buildingSubmitError = ''">
      <el-alert v-if="buildingSubmitError" type="error" :closable="false" show-icon role="alert"
        aria-live="assertive" class="form-alert" :title="buildingSubmitError" />
      <el-form ref="buildingFormRef" v-form-a11y :model="buildingForm" :rules="buildingRules" label-width="90px">
        <el-form-item label="楼栋编号" prop="buildingNo">
          <el-input v-model="buildingForm.buildingNo" maxlength="30" />
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="buildingForm.name" maxlength="50" />
        </el-form-item>
        <el-form-item label="性别" prop="gender">
          <el-select v-model="buildingForm.gender" :disabled="buildingGenderLocked" style="width: 100%">
            <el-option label="男" :value="1" />
            <el-option label="女" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="层数" prop="floors">
          <el-input-number v-model="buildingForm.floors" :min="1" :max="99" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="buildingForm.remark" type="textarea" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
    </FormDialog>

    <FormDialog v-model="roomDialogVisible" :title="roomEditingId ? '编辑房间' : '新增房间'"
      :design-width="560" :dirty="roomDirty" :saving="roomSaving" @confirm="submitRoom"
      @closed="roomSubmitError = ''">
      <el-alert v-if="roomSubmitError" type="error" :closable="false" show-icon role="alert"
        aria-live="assertive" class="form-alert" :title="roomSubmitError" />
      <el-form ref="roomFormRef" v-form-a11y :model="roomForm" :rules="roomRules" label-width="90px">
        <el-form-item label="楼栋" prop="buildingId">
          <el-select v-model="roomForm.buildingId" :disabled="Boolean(roomEditingId)" filterable style="width: 100%">
            <el-option v-for="item in buildingOptionsList" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="房号" prop="roomNo">
          <el-input v-model="roomForm.roomNo" maxlength="20" />
        </el-form-item>
        <el-form-item label="楼层" prop="floor">
          <el-input-number v-model="roomForm.floor" :min="1" :max="99" />
        </el-form-item>
        <el-form-item label="容量" prop="capacity">
          <el-input-number v-model="roomForm.capacity" :min="1" :max="20" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="roomForm.remark" type="textarea" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
    </FormDialog>

    <el-drawer v-model="drawerVisible" :size="isNarrow ? '100%' : '720px'"
      @opened="onDrawerOpened" @closed="onDrawerClosed">
      <template #header="{ titleId }">
        <h2 :id="titleId" ref="drawerTitleRef" tabindex="-1" class="drawer-title">
          {{ roomDetail ? `房间 ${roomDetail.room.roomNo}` : '房间详情' }}
        </h2>
      </template>
      <AsyncBlock :loading="detailLoading" :error="detailError" @retry="retryDetail">
        <template v-if="roomDetail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="楼栋">{{ roomDetail.room.buildingNo }} {{ roomDetail.room.buildingName }}</el-descriptions-item>
            <el-descriptions-item label="房号">{{ roomDetail.room.roomNo }}</el-descriptions-item>
            <el-descriptions-item label="楼层">{{ roomDetail.room.floor }}</el-descriptions-item>
            <el-descriptions-item label="容量">{{ roomDetail.room.capacity }}</el-descriptions-item>
            <el-descriptions-item label="已住">{{ roomDetail.room.occupiedCount }}</el-descriptions-item>
            <el-descriptions-item label="性别">{{ roomDetail.room.genderLabel ?? '—' }}</el-descriptions-item>
            <el-descriptions-item label="状态">{{ labelOf(roomDetail.room, DORM_ROOM_STATUS) }}</el-descriptions-item>
            <el-descriptions-item label="备注">{{ roomDetail.room.remark ?? '—' }}</el-descriptions-item>
          </el-descriptions>

          <div class="drawer-actions">
            <el-button type="primary" plain @click="openCreateBed">新增床位</el-button>
            <el-button @click="refreshBeds">刷新床位</el-button>
          </div>

          <TableEmpty v-if="roomDetail.beds.length === 0" empty-text="暂无床位" create-text="新增床位"
            @create="openCreateBed" />
          <div v-else role="list" :aria-label="`${roomDetail.room.roomNo} 房间床位列表`" class="bed-grid">
            <div v-for="bed in roomDetail.beds" :key="bed.id" class="bed-card" role="listitem">
              <button type="button" class="bed-head" :aria-label="bedAriaLabel(bed)"
                @click="focusBedActions">
                <strong>{{ bed.bedNo }} 号床</strong>
                <el-tag :type="tagType(DORM_BED_STATUS, bed.status)" effect="plain">
                  {{ labelOf(bed, DORM_BED_STATUS) }}
                </el-tag>
              </button>
              <p v-if="bed.studentName" class="bed-occupant">
                {{ bed.studentName }}（{{ bed.studentNo }}）{{ bed.clazzName ?? '' }}
              </p>
              <p v-else class="bed-occupant muted">空床</p>
              <p v-if="bed.checkInAt" class="bed-time">入住：{{ formatDateTimeSecond(bed.checkInAt) }}</p>
              <div class="bed-actions">
                <el-button link type="primary" :disabled="bed.status === DORM_BED_STATUS_VALUE.OCCUPIED"
                  @click="openEditBed(bed)">改号</el-button>
                <el-button link type="warning" :disabled="bed.status === DORM_BED_STATUS_VALUE.OCCUPIED"
                  @click="changeBedStatus(bed, bed.status === DORM_BED_STATUS_VALUE.MAINTENANCE
                    ? DORM_BED_STATUS_VALUE.FREE : DORM_BED_STATUS_VALUE.MAINTENANCE)">
                  {{ bed.status === DORM_BED_STATUS_VALUE.MAINTENANCE ? '设为空闲' : '设维修' }}
                </el-button>
                <el-button link type="danger" :disabled="bed.status === DORM_BED_STATUS_VALUE.OCCUPIED"
                  @click="removeBed(bed)">删除</el-button>
              </div>
            </div>
          </div>
        </template>
      </AsyncBlock>
    </el-drawer>

    <FormDialog v-model="bedDialogVisible" :title="bedEditingId ? '修改床位号' : '新增床位'"
      :design-width="420" :dirty="bedDirty" :saving="bedSaving" @confirm="submitBed"
      @closed="bedSubmitError = ''">
      <el-alert v-if="bedSubmitError" type="error" :closable="false" show-icon role="alert"
        aria-live="assertive" class="form-alert" :title="bedSubmitError" />
      <el-form ref="bedFormRef" v-form-a11y :model="bedForm" :rules="bedRules" label-width="80px">
        <el-form-item label="床位号" prop="bedNo">
          <el-input v-model="bedForm.bedNo" maxlength="10" placeholder="如 1 / 2 / 3 / 4" />
        </el-form-item>
      </el-form>
    </FormDialog>
  </div>
</template>

<style scoped>
.page-alert,
.form-alert {
  margin-bottom: 12px;
}

.drawer-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
}

.drawer-title:focus {
  outline: none;
}

.drawer-title:focus-visible {
  outline: 2px solid var(--sms-focus);
  outline-offset: 2px;
}

.drawer-actions {
  display: flex;
  gap: 8px;
  margin: 16px 0;
}

.bed-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
  gap: 12px;
}

.bed-card {
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 10px 12px;
  background: #fff;
}

/* 床位摘要使用原生 button：天然支持 Enter/Space 与可见焦点（AC-22）。 */
.bed-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  margin: 0 0 6px;
  padding: 0;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.bed-head:focus-visible {
  outline: 2px solid var(--sms-focus);
  outline-offset: 2px;
}

.bed-occupant {
  margin: 4px 0;
  font-size: 13px;
}

.bed-occupant:focus-visible {
  outline: 2px solid var(--sms-focus);
  outline-offset: 2px;
}

.bed-occupant.muted {
  color: #909399;
}

.bed-time {
  margin: 2px 0;
  font-size: 12px;
  color: #909399;
}

.bed-actions {
  margin-top: 6px;
}
</style>
