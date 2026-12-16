<template>
  <div class="page">
    <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="主题">
        <el-input v-model="query.title" placeholder="会议主题" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="日期">
        <el-date-picker v-model="query.date" type="date" value-format="YYYY-MM-DD" style="width: 150px" />
      </el-form-item>
      <template #advanced>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
            <el-option label="待开" :value="0" />
            <el-option label="已结束" :value="2" />
            <el-option label="已取消" :value="3" />
          </el-select>
        </el-form-item>
      </template>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:meeting:add"><el-button type="primary" @click="openCreate">新建会议</el-button></PermissionGate>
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
      <el-table-column prop="meetingNo" label="会议号" width="140" />
      <el-table-column prop="title" label="主题" min-width="200" show-overflow-tooltip />
      <el-table-column label="时间" width="140">
        <template #default="{ row }">
          <div>{{ fmtDT(row.startTime) }}</div>
          <div class="dim">至 {{ fmtTime(row.endTime) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="地点" width="150">
        <template #default="{ row }">{{ row.roomName || row.location || '-' }}</template>
      </el-table-column>
      <el-table-column prop="meetingType" label="类型" width="100" />
      <el-table-column prop="attendeeCount" label="参会" width="80" align="right" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="stType(row.status)" size="small">{{ stText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <PermissionGate code="oa:meeting:edit"><el-button v-if="row.status !== 2 && row.status !== 3" link type="success" @click="openMinutes(row)">纪要</el-button></PermissionGate>
          <PermissionGate code="oa:meeting:cancel"><el-button v-if="row.status === 0" link type="danger" @click="onCancel(row)">取消</el-button></PermissionGate>
        </template>
      </el-table-column>
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">详情</el-button>
        <PermissionGate code="oa:meeting:edit"><el-button v-if="row.status !== 2 && row.status !== 3" size="small" type="success" plain @click="openMinutes(row)">纪要</el-button></PermissionGate>
        <PermissionGate code="oa:meeting:cancel"><el-button v-if="row.status === 0" size="small" type="danger" plain @click="onCancel(row)">取消</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination class="pager" background layout="total, prev, pager, next"
      :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
      @current-change="load" />

    <!-- 新建/编辑 -->
    <AppDialog v-model="editVisible" title="新建会议" size="md" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="90px">
        <el-form-item label="会议主题">
          <el-input v-model="form.title" maxlength="100" placeholder="如：12 月生产经营调度会" />
        </el-form-item>
        <el-form-item label="会议时间">
          <el-date-picker v-model="range" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss"
            start-placeholder="开始" end-placeholder="结束" style="width: 100%" />
        </el-form-item>
        <el-form-item label="会议室">
          <el-select v-model="form.roomId" placeholder="选会议室（可留空手填地点）" clearable style="width: 100%">
            <el-option v-for="r in rooms" :key="r.id"
              :label="`${r.roomName}（${r.capacity} 人 · ${r.location}）`" :value="r.id as number" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!form.roomId" label="地点">
          <el-input v-model="form.location" placeholder="如：客户现场 / 线上视频" />
        </el-form-item>
        <el-form-item label="会议类型">
          <el-select v-model="form.meetingType" style="width: 100%">
            <el-option label="例会" value="例会" />
            <el-option label="专题会" value="专题会" />
            <el-option label="评审会" value="评审会" />
            <el-option label="培训" value="培训" />
            <el-option label="外部会议" value="外部会议" />
          </el-select>
        </el-form-item>
        <el-form-item label="参会人">
          <el-select v-model="attendeeIds" multiple filterable placeholder="选择参会人员" style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <p class="hint">同一会议室时间重叠会被拒绝；边界相接（前一场 10:00 结束、后一场 10:00 开始）允许。</p>
    </AppDialog>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.title || '会议详情'" size="md">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="会议号">{{ detail?.meetingNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ stText(detail?.status) }}</el-descriptions-item>
        <el-descriptions-item label="开始">{{ fmtDT(detail?.startTime) }}</el-descriptions-item>
        <el-descriptions-item label="结束">{{ fmtDT(detail?.endTime) }}</el-descriptions-item>
        <el-descriptions-item label="地点">{{ detail?.roomName || detail?.location || '-' }}</el-descriptions-item>
        <el-descriptions-item label="参会人数">{{ detail?.attendeeCount || 0 }}</el-descriptions-item>
      </el-descriptions>
      <template v-if="detail?.minutes">
        <h4 class="mt">会议纪要</h4>
        <div class="minutes">{{ detail.minutes }}</div>
      </template>
      <template v-if="detail?.resolution">
        <h4 class="mt">会议决议</h4>
        <div class="minutes">{{ detail.resolution }}</div>
      </template>
      <template #footer>
        <el-button type="primary" @click="detailVisible = false">关闭</el-button>
      </template>
    </AppDialog>

    <!-- 纪要 -->
    <AppDialog v-model="minutesVisible" title="会议纪要" size="md">
      <el-form label-width="80px">
        <el-form-item label="纪要">
          <el-input v-model="minutesForm.minutes" type="textarea" :rows="8"
            placeholder="讨论要点、结论、下一步" />
        </el-form-item>
        <el-form-item label="决议">
          <el-input v-model="minutesForm.resolution" type="textarea" :rows="3"
            placeholder="明确的责任人 + 时限" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="minutesVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSaveMinutes">保存并结束会议</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { computed, onMounted, ref } from 'vue'
import PermissionGate from '@/components/PermissionGate.vue'
import {
  pageMeetings, getMeeting, saveMeeting, saveMinutes, cancelMeeting, meetingRooms,
  type Meeting, type MeetingRoom
} from '@/api/meeting'
import { pageUsers } from '@/api/system'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const loading = ref(false)
const error = ref<unknown>()
const saving = ref(false)
const rows = ref<Meeting[]>([])
const total = ref(0)
const rooms = ref<MeetingRoom[]>([])
const users = ref<any[]>([])
const query = ref<any>({ title: '', date: '', status: undefined, pageNum: 1, pageSize: 10 })

const editVisible = ref(false)
const detailVisible = ref(false)
const minutesVisible = ref(false)
const detail = ref<Meeting>()
const form = ref<any>({ title: '', roomId: undefined, location: '', meetingType: '例会' })
const range = ref<[string, string] | undefined>()
const attendeeIds = ref<number[]>([])
const minutesForm = ref({ minutes: '', resolution: '' })
const current = ref<Meeting>()

const ST: Record<number, { t: string; type: any }> = {
  0: { t: '待开', type: 'primary' },
  1: { t: '进行中', type: 'warning' },
  2: { t: '已结束', type: 'info' },
  3: { t: '已取消', type: 'danger' }
}
const stText = (s?: number) => ST[s ?? 0]?.t || '-'
const stType = (s?: number) => ST[s ?? 0]?.type || 'info'

function fmtDT(v?: string) {
  return v ? v.replace('T', ' ').slice(0, 16) : '-'
}
function fmtTime(v?: string) {
  return v ? v.replace('T', ' ').slice(11, 16) : '-'
}

/** 移动端卡片列 */
const columns = [
  { key: 'title', label: '主题', card: 'title' as const },
  { key: 'meetingNo', label: '会议号', kind: 'code' as const },
  { key: 'startTime', label: '开始', kind: 'date' as const, formatter: (r: Meeting) => fmtDT(r.startTime) },
  { key: 'status', label: '状态', kind: 'status' as const, formatter: (r: Meeting) => stText(r.status) }
]

const activeCount = computed(
  () => [query.value.title, query.value.date, query.value.status].filter((v) => v !== '' && v != null).length
)
const emptyText = computed(() => (activeCount.value > 0 ? '没有符合条件的会议' : '还没有会议，点「新建会议」'))

function search() {
  query.value.pageNum = 1
  load()
}
function reset() {
  query.value.title = ''
  query.value.date = ''
  query.value.status = undefined
  query.value.pageNum = 1
  load()
}

async function load() {
  loading.value = true
  error.value = undefined
  try {
    const res: any = await pageMeetings(query.value)
    rows.value = res?.rows || []
    total.value = res?.total || 0
  } catch (e) {
    // 失败不再清空成"没有会议"，交给 ProTable 显示失败态
    error.value = e
  } finally {
    loading.value = false
  }
}

const formSnapshot = ref('')
const editDirty = computed(() => editVisible.value && JSON.stringify(form.value) !== formSnapshot.value)

function openCreate() {
  form.value = { title: '', roomId: undefined, location: '', meetingType: '例会' }
  range.value = undefined
  formSnapshot.value = JSON.stringify(form.value)
  attendeeIds.value = []
  editVisible.value = true
}

async function openDetail(row: Meeting) {
  try {
    detail.value = (await getMeeting(row.id as number)) as any
    detailVisible.value = true
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  }
}

function openMinutes(row: Meeting) {
  current.value = row
  minutesForm.value = { minutes: row.minutes || '', resolution: row.resolution || '' }
  minutesVisible.value = true
}

async function onSave() {
  if (!form.value.title) {
    fb.warn('请填会议主题')
    return
  }
  if (!range.value || range.value.length !== 2) {
    fb.warn('请选择会议时间')
    return
  }
  saving.value = true
  try {
    await saveMeeting({
      meeting: { ...form.value, startTime: range.value[0], endTime: range.value[1] },
      attendeeIds: attendeeIds.value
    })
    fb.ok('已创建')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '创建失败')
  } finally {
    saving.value = false
  }
}

async function onSaveMinutes() {
  if (!current.value?.id) return
  saving.value = true
  try {
    await saveMinutes(current.value.id, minutesForm.value.minutes, minutesForm.value.resolution)
    fb.ok('已保存，会议结束')
    minutesVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onCancel(row: Meeting) {
  const yes = await fb.confirmDanger('取消会议', `确认取消「${row.title}」？`, '取消会议')
  if (!yes) return
  try {
    await cancelMeeting(row.id as number)
    fb.ok('已取消')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '取消失败')
  }
}

onMounted(async () => {
  load()
  try {
    rooms.value = (await meetingRooms()) as any
    const res: any = await pageUsers({ pageNum: 1, pageSize: 300 })
    users.value = res?.rows || []
  } catch {
    rooms.value = []
    users.value = []
  }
})
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.dim { color: var(--text-3); font-size: 12.5px; }
.hint { font-size: 12.5px; color: var(--text-3); margin: 6px 0 0; }
.mt { margin: 16px 0 8px; font-size: 14px; }
.minutes { background: #f7f8fa; border-radius: 8px; padding: 12px 14px; font-size: 13.5px; line-height: 1.8; white-space: pre-wrap; }
</style>
