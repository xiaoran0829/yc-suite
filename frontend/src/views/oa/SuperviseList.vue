<template>
  <div class="page">
    <div class="stats">
      <div class="stat"><div class="v">{{ ov.total || 0 }}</div><div class="k">全部</div></div>
      <div class="stat"><div class="v">{{ ov.waiting || 0 }}</div><div class="k">待办</div></div>
      <div class="stat"><div class="v">{{ ov.doing || 0 }}</div><div class="k">进行中</div></div>
      <div class="stat" :class="{ warn: (ov.overdue || 0) > 0 }">
        <div class="v">{{ ov.overdue || 0 }}</div><div class="k">超期</div>
      </div>
      <div class="stat"><div class="v ok">{{ ov.done || 0 }}</div><div class="k">已办结</div></div>
    </div>

    <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="事项">
        <el-input v-model="query.title" placeholder="督办事项" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
          <el-option label="待办" :value="0" />
          <el-option label="进行中" :value="1" />
          <el-option label="已办结" :value="2" />
          <el-option label="已取消" :value="4" />
        </el-select>
      </el-form-item>
      <template #advanced>
        <el-form-item label="超期">
          <el-checkbox v-model="query.overdueOnly">只看超期</el-checkbox>
        </el-form-item>
      </template>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:sp:add"><el-button type="primary" @click="openEdit">立项</el-button></PermissionGate>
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
      <el-table-column prop="spNo" label="督办编号" width="150" />
      <el-table-column label="事项" min-width="220">
        <template #default="{ row }">
          <div class="t">
            <el-tag v-if="row.priority === 'HIGH'" size="small" type="danger">重点</el-tag>
            <span>{{ row.title }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="ownerName" label="责任人" width="110" />
      <el-table-column label="要求完成" width="130">
        <template #default="{ row }">
          <span :class="{ overdue: row.overdue }">{{ row.dueDate }}</span>
          <el-tag v-if="row.overdue" size="small" type="danger" style="margin-left: 4px">超期</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="进度" width="150">
        <template #default="{ row }">
          <el-progress :percentage="row.progress || 0" :stroke-width="8"
            :status="row.status === 2 ? 'success' : row.overdue ? 'exception' : undefined" />
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="stType(row.status, row.overdue)" size="small">{{ stText(row.status, row.overdue) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="催办" width="80" align="right">
        <template #default="{ row }">{{ row.urgeCount || 0 }} 次</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <PermissionGate code="oa:sp:progress"><el-button v-if="(row.status ?? 0) < 2" link type="success" @click="openProgress(row)">进度</el-button></PermissionGate>
          <PermissionGate code="oa:sp:urge"><el-button v-if="(row.status ?? 0) < 2" link type="warning" @click="onUrge(row)">催办</el-button></PermissionGate>
          <PermissionGate code="oa:sp:finish"><el-button v-if="(row.status ?? 0) < 2" link type="danger" @click="openFinish(row)">办结</el-button></PermissionGate>
        </template>
      </el-table-column>
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">详情</el-button>
        <PermissionGate code="oa:sp:progress"><el-button v-if="(row.status ?? 0) < 2" size="small" type="success" plain @click="openProgress(row)">进度</el-button></PermissionGate>
        <PermissionGate code="oa:sp:urge"><el-button v-if="(row.status ?? 0) < 2" size="small" type="warning" plain @click="onUrge(row)">催办</el-button></PermissionGate>
        <PermissionGate code="oa:sp:finish"><el-button v-if="(row.status ?? 0) < 2" size="small" type="danger" plain @click="openFinish(row)">办结</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination class="pager" background layout="total, prev, pager, next"
      :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
      @current-change="load" />

    <!-- 立项 -->
    <AppDialog v-model="editVisible" title="督办立项" size="md" :dirty="editDirty" :loading="saving" @submit="onCreate">
      <el-form label-width="100px">
        <el-form-item label="督办事项">
          <el-input v-model="form.title" maxlength="200" placeholder="如：完成 12 月安全生产检查整改" />
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="form.source" style="width: 160px">
            <el-option label="会议决议" value="MEETING" />
            <el-option label="领导批示" value="LEADER" />
            <el-option label="公文要求" value="DOC" />
            <el-option label="检查发现" value="CHECK" />
            <el-option label="其他" value="OTHER" />
          </el-select>
          <el-input v-model="form.sourceRef" placeholder="来源单号/会议号（可空）" style="width: 260px; margin-left: 12px" />
        </el-form-item>
        <el-form-item label="责任人">
          <el-select v-model="form.ownerId" filterable style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="要求完成">
          <el-date-picker v-model="form.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 180px" />
          <el-checkbox v-model="isHigh" style="margin-left: 16px">重点督办</el-checkbox>
        </el-form-item>
        <el-form-item label="事项说明">
          <el-input v-model="form.content" type="textarea" :rows="5" placeholder="具体要求、验收标准" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onCreate">立项</el-button>
      </template>
    </AppDialog>

    <!-- 进度 -->
    <AppDialog v-model="progressVisible" title="更新进度" size="sm">
      <p class="hint">{{ current?.title }}</p>
      <el-slider v-model="progressVal" :step="10" show-stops />
      <el-input v-model="progressNote" placeholder="进展说明（可空）" style="margin-top: 12px" />
      <template #footer>
        <el-button @click="progressVisible = false">取消</el-button>
        <el-button type="primary" @click="onProgress">保存</el-button>
      </template>
    </AppDialog>

    <!-- 办结 -->
    <AppDialog v-model="finishVisible" title="办结" size="sm">
      <p class="hint">{{ current?.title }}</p>
      <el-input v-model="finishResult" type="textarea" :rows="4" placeholder="办理结果" />
      <template #footer>
        <el-button @click="finishVisible = false">取消</el-button>
        <el-button type="primary" @click="onFinish">确认办结</el-button>
      </template>
    </AppDialog>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.title || '督办详情'" size="md">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="编号">{{ detail?.spNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ stText(detail?.status, detail?.overdue) }}</el-descriptions-item>
        <el-descriptions-item label="责任人">{{ detail?.ownerName || detail?.ownerId }}</el-descriptions-item>
        <el-descriptions-item label="要求完成">{{ detail?.dueDate }}</el-descriptions-item>
        <el-descriptions-item label="来源">{{ detail?.source }}</el-descriptions-item>
        <el-descriptions-item label="催办">{{ detail?.urgeCount || 0 }} 次</el-descriptions-item>
      </el-descriptions>
      <div v-if="detail?.content" class="block">
        <b>事项说明</b>
        <p>{{ detail.content }}</p>
      </div>
      <div v-if="detail?.result" class="block">
        <b>办理结果</b>
        <p>{{ detail.result }}</p>
      </div>
      <div class="block">
        <b>流转记录</b>
        <div v-for="l in logs" :key="l.id" class="log-line">
          <span class="dim">{{ (l.createTime || '').replace('T', ' ').slice(0, 16) }}</span>
          <span>{{ l.content }}</span>
        </div>
      </div>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { computed, onMounted, ref } from 'vue'
import {
  pageSupervise, getSupervise, superviseLogs, createSupervise, updateProgress,
  urgeSupervise, finishSupervise, superviseOverview, type Supervise, type SuperviseLog
} from '@/api/supervise'
import { pageUsers } from '@/api/system'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const loading = ref(false)
const saving = ref(false)
const error = ref<unknown>()
const rows = ref<Supervise[]>([])
const total = ref(0)
const users = ref<any[]>([])
const ov = ref<Record<string, number>>({})
const query = ref<any>({ title: '', status: undefined, overdueOnly: false, pageNum: 1, pageSize: 10 })

const editVisible = ref(false)
const progressVisible = ref(false)
const finishVisible = ref(false)
const detailVisible = ref(false)
const form = ref<any>({ title: '', source: 'MEETING', ownerId: undefined, dueDate: '', content: '' })
const isHigh = ref(false)
const current = ref<Supervise>()
const detail = ref<Supervise>()
const logs = ref<SuperviseLog[]>([])
const progressVal = ref(0)
const progressNote = ref('')
const finishResult = ref('')

const ST: Record<number, { t: string; type: any }> = {
  0: { t: '待办', type: 'info' },
  1: { t: '进行中', type: 'primary' },
  2: { t: '已办结', type: 'success' },
  3: { t: '已超期', type: 'danger' },
  4: { t: '已取消', type: 'info' }
}
const stText = (s?: number, overdue?: boolean) =>
  overdue && (s === 0 || s === 1) ? '已超期' : ST[s ?? 0]?.t || '-'
const stType = (s?: number, overdue?: boolean) =>
  overdue && (s === 0 || s === 1) ? 'danger' : ST[s ?? 0]?.type || 'info'

const columns = [
  { key: 'title', label: '督办事项', card: 'title' as const },
  { key: 'spNo', label: '督办编号', kind: 'code' as const },
  { key: 'ownerName', label: '责任人', card: 'summary' as const },
  { key: 'dueDate', label: '要求完成', kind: 'date' as const },
  { key: 'status', label: '状态', kind: 'status' as const, formatter: (r: Supervise) => stText(r.status, r.overdue) }
]

const activeCount = computed(
  () => [query.value.title, query.value.status, query.value.overdueOnly].filter((v) => v !== '' && v != null && v !== false).length
)
const emptyText = computed(() => (activeCount.value > 0 ? '没有符合条件的督办事项' : '还没有督办事项，点「立项」'))

function search() {
  query.value.pageNum = 1
  load()
}
function reset() {
  query.value.title = ''
  query.value.status = undefined
  query.value.overdueOnly = false
  query.value.pageNum = 1
  load()
}

async function load() {
  loading.value = true
  error.value = undefined
  try {
    const res: any = await pageSupervise({ ...query.value })
    rows.value = res?.rows || []
    total.value = res?.total || 0
    ov.value = (await superviseOverview()) as any
  } catch (e) {
    error.value = e
  } finally {
    loading.value = false
  }
}

const formSnapshot = ref('')
const editDirty = computed(() => editVisible.value && JSON.stringify(form.value) !== formSnapshot.value)

function openEdit() {
  form.value = { title: '', source: 'MEETING', ownerId: undefined, dueDate: '', content: '' }
  isHigh.value = false
  editVisible.value = true
}

async function onCreate() {
  if (!form.value.title || !form.value.ownerId || !form.value.dueDate) {
    fb.warn('事项、责任人、要求完成时间为必填')
    return
  }
  saving.value = true
  try {
    await createSupervise({ ...form.value, priority: isHigh.value ? 'HIGH' : 'NORMAL' })
    fb.ok('已立项')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '立项失败')
  } finally {
    saving.value = false
  }
}

function openProgress(row: Supervise) {
  current.value = row
  progressVal.value = row.progress || 0
  progressNote.value = ''
  progressVisible.value = true
}

async function onProgress() {
  if (!current.value?.id) return
  try {
    await updateProgress(current.value.id, progressVal.value, progressNote.value)
    fb.ok('已更新')
    progressVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '更新失败')
  }
}

async function onUrge(row: Supervise) {
  try {
    await urgeSupervise(row.id as number, '请尽快推进')
    fb.ok('已催办')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '催办失败')
  }
}

function openFinish(row: Supervise) {
  current.value = row
  finishResult.value = ''
  finishVisible.value = true
}

async function onFinish() {
  if (!current.value?.id || !finishResult.value.trim()) {
    fb.warn('请填写办理结果')
    return
  }
  try {
    await finishSupervise(current.value.id, finishResult.value)
    fb.ok('已办结')
    finishVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '办结失败')
  }
}

async function openDetail(row: Supervise) {
  try {
    detail.value = (await getSupervise(row.id as number)) as any
    logs.value = (await superviseLogs(row.id as number)) as any
    detailVisible.value = true
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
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
.page { padding: 4px 0; }
.stats { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; margin-bottom: 16px; }
.stat { background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); padding: 14px 18px; }
.stat.warn { border-color: #fecaca; background: #fef2f2; }
.stat .v { font-size: 24px; font-weight: 700; }
.stat .v.ok { color: #16a34a; }
.stat .k { font-size: 12.5px; color: var(--text-3); margin-top: 2px; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.t { display: flex; align-items: center; gap: 6px; }
.overdue { color: #dc2626; font-weight: 600; }
.pager { margin-top: 12px; justify-content: flex-end; }
.hint { font-size: 13px; color: var(--text-3); margin: 0 0 12px; }
.block { margin-top: 14px; }
.block b { font-size: 13.5px; }
.block p { margin: 6px 0 0; font-size: 13.5px; line-height: 1.75; color: var(--text-2); white-space: pre-wrap; }
.log-line { display: flex; gap: 12px; padding: 6px 0; border-bottom: 1px solid #f2f3f6; font-size: 13px; }
.log-line:last-child { border-bottom: none; }
.dim { color: var(--text-3); white-space: nowrap; }
</style>
