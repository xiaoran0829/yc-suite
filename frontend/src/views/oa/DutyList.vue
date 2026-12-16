<template>
  <div class="page">
    <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="日期">
        <el-date-picker
          v-model="range"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始"
          end-placeholder="结束"
          style="width: 240px"
        />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
          <el-option label="待值班" :value="0" />
          <el-option label="已完成" :value="2" />
          <el-option label="已换班" :value="3" />
        </el-select>
      </el-form-item>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:duty:add"><el-button type="primary" @click="openEdit()">排班</el-button></PermissionGate>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="error"
      :empty-text="emptyText"
      row-key="id"
      @retry="load"
    >
      <el-table-column prop="dutyDate" label="日期" :width="TABLE_WIDTH.date" />
      <el-table-column label="班次" :width="90">
        <template #default="{ row }">
          <el-tag :type="shiftType(row.shift)" size="small">{{ shiftText(row.shift) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="值班人" :width="120">
        <template #default="{ row }">{{ userName(row.userId) }}</template>
      </el-table-column>
      <el-table-column label="带班领导" :width="120">
        <template #default="{ row }">{{ row.leaderId ? userName(row.leaderId) : '-' }}</template>
      </el-table-column>
      <el-table-column prop="phone" label="值班电话" :width="130" />
      <el-table-column label="状态" :width="TABLE_WIDTH.status">
        <template #default="{ row }">
          <el-tag :type="stType(row.status)" size="small">{{ stText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="handover" label="交接说明" min-width="160" show-overflow-tooltip />
      <el-table-column label="操作" :width="TABLE_WIDTH.actions" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openLog(row)">日志</el-button>
          <PermissionGate code="oa:duty:swap"><el-button v-if="row.status !== 2 && row.status !== 3" link type="warning" @click="openSwap(row)">换班</el-button></PermissionGate>
          <PermissionGate code="oa:duty:handover"><el-button v-if="row.status !== 2 && row.status !== 3" link type="success" @click="openHandover(row)">交接</el-button></PermissionGate>
        </template>
      </el-table-column>

      <template #actions="{ row }">
        <el-button size="small" @click="openLog(row)">日志</el-button>
        <PermissionGate code="oa:duty:swap"><el-button v-if="row.status !== 2 && row.status !== 3" size="small" type="warning" plain @click="openSwap(row)">换班</el-button></PermissionGate>
        <PermissionGate code="oa:duty:handover"><el-button v-if="row.status !== 2 && row.status !== 3" size="small" type="success" plain @click="openHandover(row)">交接</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination
      class="pager"
      background
      layout="total, prev, pager, next"
      :total="total"
      :current-page="pageNum"
      :page-size="pageSize"
      @current-change="onPageChange"
    />

    <!-- 排班 -->
    <AppDialog v-model="editVisible" title="排班" size="sm" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="90px">
        <el-form-item label="日期">
          <el-date-picker v-model="form.dutyDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="班次">
          <el-radio-group v-model="form.shift">
            <el-radio-button value="DAY">白班</el-radio-button>
            <el-radio-button value="NIGHT">夜班</el-radio-button>
            <el-radio-button value="FULL">全天</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="值班人">
          <el-select v-model="form.userId" filterable style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="带班领导">
          <el-select v-model="form.leaderId" filterable clearable style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="值班电话">
          <el-input v-model="form.phone" placeholder="如 023-88888888 转 8001" />
        </el-form-item>
      </el-form>
    </AppDialog>

    <!-- 换班 -->
    <AppDialog v-model="swapVisible" title="换班" size="sm">
      <p class="hint">当前值班人：{{ userName(current?.userId) }}　{{ current?.dutyDate }} {{ shiftText(current?.shift) }}</p>
      <el-select v-model="swapUserId" filterable placeholder="选择换班人员" style="width: 100%">
        <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
      </el-select>
      <template #footer>
        <el-button @click="swapVisible = false">取消</el-button>
        <el-button type="primary" @click="onSwap">确认换班</el-button>
      </template>
    </AppDialog>

    <!-- 交接 -->
    <AppDialog v-model="handoverVisible" title="交接班" size="sm" :dirty="handoverDirty">
      <p class="hint">{{ current?.dutyDate }} {{ shiftText(current?.shift) }} · {{ userName(current?.userId) }}</p>
      <el-input
        v-model="handoverText"
        type="textarea"
        :rows="6"
        placeholder="本班次发生了什么、遗留问题、下一位需要关注的事"
      />
      <template #footer>
        <el-button @click="handoverVisible = false">取消</el-button>
        <el-button type="primary" @click="onHandover">完成交接</el-button>
      </template>
    </AppDialog>

    <!-- 日志 -->
    <AppDialog v-model="logVisible" title="值班日志" size="md">
      <div class="log-form">
        <el-select v-model="logForm.logType" style="width: 120px">
          <el-option label="常规" value="NORMAL" />
          <el-option label="事件" value="EVENT" />
          <el-option label="巡查" value="PATROL" />
          <el-option label="交接" value="HANDOVER" />
        </el-select>
        <el-input v-model="logForm.content" placeholder="记录内容" style="flex: 1" @keyup.enter="onAddLog" />
        <el-button type="primary" @click="onAddLog">添加</el-button>
      </div>
      <el-table :data="logs" size="small" border style="margin-top: 12px">
        <el-table-column prop="logTime" label="时间" :width="TABLE_WIDTH.date">
          <template #default="{ row }">{{ (row.logTime || '').replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="类型" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="row.logType === 'EVENT' ? 'danger' : row.logType === 'PATROL' ? 'warning' : 'info'">
              {{ logTypeText(row.logType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
      </el-table>
      <template #footer>
        <el-button type="primary" @click="logVisible = false">关闭</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { TABLE_WIDTH, type ProColumn } from '@/components/pro/table-width'
import { useListPage } from '@/composables/useListPage'
import { useFeedback } from '@/composables/useFeedback'
import { computed, onMounted, ref } from 'vue'
import PermissionGate from '@/components/PermissionGate.vue'
import {
  pageDuties,
  saveDuty,
  swapDuty,
  handoverDuty,
  listDutyLogs,
  addDutyLog,
  type Duty,
  type DutyLog
} from '@/api/duty'
import { pageUsers } from '@/api/system'

const fb = useFeedback()

const users = ref<any[]>([])
const range = ref<[string, string]>()

const {
  query,
  rows,
  total,
  pageNum,
  pageSize,
  loading,
  error,
  load,
  search,
  reset,
  onPageChange
} = useListPage<{ status?: number }, Duty>({
  initialQuery: () => ({ status: undefined }),
  fetcher: (params) =>
    pageDuties({
      from: range.value?.[0],
      to: range.value?.[1],
      status: params.status,
      pageNum: params.pageNum,
      pageSize: params.pageSize
    }) as Promise<any>,
  defaultPageSize: 20
})

const activeCount = computed(() => (query.status != null ? 1 : 0) + (range.value?.length ? 1 : 0))
const emptyText = computed(() =>
  activeCount.value > 0 ? '该条件下没有排班记录' : '还没有排班，点「排班」新建一条'
)

const columns: ProColumn<Duty>[] = [
  { key: 'dutyDate', label: '值班日期', kind: 'date', card: 'title' },
  { key: 'shift', label: '班次', formatter: (r) => shiftText(r.shift), card: 'summary' },
  { key: 'userId', label: '值班人', formatter: (r) => userName(r.userId), card: 'summary' },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => stText(r.status) },
  { key: 'phone', label: '值班电话' }
]

/* ---------- 弹窗与业务动作 ---------- */
const editVisible = ref(false)
const swapVisible = ref(false)
const handoverVisible = ref(false)
const logVisible = ref(false)
const saving = ref(false)
const form = ref<any>({ dutyDate: '', shift: 'DAY', userId: undefined, leaderId: undefined, phone: '' })
const swapUserId = ref<number>()
const handoverText = ref('')
const current = ref<Duty>()
const logs = ref<DutyLog[]>([])
const logForm = ref<any>({ logType: 'NORMAL', content: '' })

const editDirty = computed(
  () => editVisible.value && !!(form.value.userId || form.value.leaderId || form.value.phone)
)
const handoverDirty = computed(
  () => handoverVisible.value && !!handoverText.value && handoverText.value !== (current.value?.handover || '')
)

const SHIFT: Record<string, { t: string; type: any }> = {
  DAY: { t: '白班', type: 'primary' },
  NIGHT: { t: '夜班', type: 'info' },
  FULL: { t: '全天', type: 'warning' }
}
const ST: Record<number, { t: string; type: any }> = {
  0: { t: '待值班', type: 'info' },
  1: { t: '值班中', type: 'warning' },
  2: { t: '已完成', type: 'success' },
  3: { t: '已换班', type: 'danger' }
}
const shiftText = (s?: string) => SHIFT[s || 'DAY']?.t || '白班'
const shiftType = (s?: string) => SHIFT[s || 'DAY']?.type || 'primary'
const stText = (s?: number) => ST[s ?? 0]?.t || '-'
const stType = (s?: number) => ST[s ?? 0]?.type || 'info'
const logTypeText = (t?: string) =>
  ({ NORMAL: '常规', EVENT: '事件', PATROL: '巡查', HANDOVER: '交接' } as any)[t || 'NORMAL'] || '常规'
const userName = (id?: number) => users.value.find((u) => u.id === id)?.nickname || (id ? '用户' + id : '-')

function openEdit() {
  form.value = {
    dutyDate: new Date().toISOString().slice(0, 10),
    shift: 'DAY',
    userId: undefined,
    leaderId: undefined,
    phone: ''
  }
  editVisible.value = true
}

async function onSave() {
  if (!form.value.userId) {
    fb.warn('请选择值班人')
    return
  }
  saving.value = true
  try {
    await saveDuty(form.value)
    fb.ok('已排班')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '排班失败')
  } finally {
    saving.value = false
  }
}

function openSwap(row: Duty) {
  current.value = row
  swapUserId.value = undefined
  swapVisible.value = true
}

async function onSwap() {
  if (!swapUserId.value || !current.value?.id) return
  try {
    await swapDuty(current.value.id, swapUserId.value)
    fb.ok('已换班')
    swapVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '换班失败')
  }
}

function openHandover(row: Duty) {
  current.value = row
  handoverText.value = row.handover || ''
  handoverVisible.value = true
}

async function onHandover() {
  if (!current.value?.id) return
  try {
    await handoverDuty(current.value.id, handoverText.value)
    fb.ok('已完成交接')
    handoverVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '交接失败')
  }
}

async function openLog(row: Duty) {
  current.value = row
  logForm.value = { logType: 'NORMAL', content: '' }
  await loadLogs()
  logVisible.value = true
}

async function loadLogs() {
  if (!current.value?.id) return
  try {
    logs.value = (await listDutyLogs({ dutyId: current.value.id })) as any
  } catch {
    logs.value = []
  }
}

async function onAddLog() {
  if (!logForm.value.content.trim()) return
  try {
    await addDutyLog({ dutyId: current.value?.id, ...logForm.value })
    logForm.value.content = ''
    await loadLogs()
  } catch (e: any) {
    fb.fail(e?.message || '添加失败')
  }
}

onMounted(async () => {
  load()
  try {
    const res: any = await pageUsers({ pageNum: 1, pageSize: 300 })
    users.value = res?.rows || []
  } catch {
    users.value = []
  }
})
</script>

<style scoped>
.page {
  padding: 4px 0;
}
.toolbar {
  margin-bottom: 12px;
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.hint {
  font-size: 13px;
  color: var(--muted, #5b6b82);
  margin: 0 0 12px;
}
.log-form {
  display: flex;
  gap: 10px;
}
@media (max-width: 767px) {
  .pager {
    justify-content: center;
  }
}
</style>
