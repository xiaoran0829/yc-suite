<template>
  <div class="page">
    <!-- 打卡卡片 -->
    <div class="punch">
      <div class="left">
        <div class="date">{{ todayText }}</div>
        <div class="clock">{{ clock }}</div>
        <div class="state" v-if="today.checkIn">
          签到 {{ fmt(today.checkIn) }}
          <span v-if="today.checkOut"> · 签退 {{ fmt(today.checkOut) }}</span>
          <el-tag :type="stType(today.status)" size="small" style="margin-left: 8px">
            {{ stText(today.status) }}
          </el-tag>
        </div>
        <div class="state" v-else>今天还没签到</div>
        <div class="hours" v-if="today.workMinutes">
          有效工时 <b>{{ (today.workMinutes / 60).toFixed(1) }}</b> 小时（已扣午休 1.5h）
        </div>
      </div>
      <div class="right">
        <template v-if="!today.checkOut">
          <PermissionGate code="oa:att:check">
            <el-button v-if="!today.checkIn" type="primary" size="large" :loading="busy" @click="onCheckIn">签到</el-button>
            <el-button v-else type="success" size="large" :loading="busy" @click="onCheckOut">签退</el-button>
          </PermissionGate>
        </template>
        <el-tag v-else type="info" size="large">今日已完成</el-tag>
      </div>
    </div>

    <!-- 考勤记录 -->
    <el-tabs v-model="tab">
      <el-tab-pane label="我的考勤" name="mine">
        <ProTable :rows="mine" :columns="mineColumns" :loading="loading" :error="mineError" :empty-text="mine.length ? '' : '还没有考勤记录'" row-key="id" @retry="loadMine">
          <el-table-column prop="workDate" label="日期" width="140" />
          <el-table-column label="签到" width="110">
            <template #default="{ row }">{{ fmt(row.checkIn) }}</template>
          </el-table-column>
          <el-table-column label="签退" width="110">
            <template #default="{ row }">{{ fmt(row.checkOut) }}</template>
          </el-table-column>
          <el-table-column label="有效工时" width="120" align="right">
            <template #default="{ row }">{{ row.workMinutes ? (row.workMinutes / 60).toFixed(1) + ' h' : '-' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="stType(row.status)" size="small">{{ stText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        </ProTable>
      </el-tab-pane>

      <el-tab-pane label="考勤统计" name="stat">
        <el-form :inline="true" class="filter">
          <el-form-item label="日期区间">
            <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD"
              start-placeholder="开始" end-placeholder="结束" style="width: 260px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="statLoading" @click="loadStat">统计</el-button>
          </el-form-item>
        </el-form>
        <el-table :data="statRows" v-loading="statLoading" border>
          <el-table-column prop="userId" label="用户 ID" width="100" />
          <el-table-column prop="days" label="出勤天数" width="110" align="right" />
          <el-table-column prop="hours" label="总工时" width="110" align="right">
            <template #default="{ row }">{{ row.hours }} h</template>
          </el-table-column>
          <el-table-column prop="late" label="迟到" width="90" align="right" />
          <el-table-column prop="early" label="早退" width="90" align="right" />
          <el-table-column prop="absent" label="缺卡" width="90" align="right" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import ProTable from '@/components/pro/ProTable.vue'
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { todayAttendance, checkIn, checkOut, pageAttendance, attendanceStat, type Attendance } from '@/api/attendance'
import { useUserStore } from '@/store/user'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const userStore = useUserStore()
const loading = ref(false)
const busy = ref(false)
const statLoading = ref(false)
const tab = ref('mine')
const today = ref<Attendance>({})
const mine = ref<Attendance[]>([])
const mineError = ref<unknown>()
const statRows = ref<any[]>([])
const clock = ref('')
const range = ref<[string, string]>()

const todayText = computed(() => {
  const d = new Date()
  const w = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日 · 星期${w}`
})

const ST: Record<string, { t: string; type: any }> = {
  NORMAL: { t: '正常', type: 'success' },
  LATE: { t: '迟到', type: 'warning' },
  EARLY: { t: '早退', type: 'warning' },
  ABSENT: { t: '缺卡', type: 'danger' },
  LEAVE: { t: '请假', type: 'info' },
  TRAVEL: { t: '出差', type: 'info' }
}
const stText = (s?: string) => ST[s || 'NORMAL']?.t || '正常'
const stType = (s?: string) => ST[s || 'NORMAL']?.type || 'success'

function fmt(v?: string) {
  return v ? v.replace('T', ' ').slice(11, 16) : '-'
}

let timer: any = null
function tick() {
  const d = new Date()
  clock.value = [d.getHours(), d.getMinutes(), d.getSeconds()]
    .map((n) => String(n).padStart(2, '0')).join(':')
}

async function loadToday() {
  try {
    today.value = (await todayAttendance()) as any
  } catch {
    today.value = {}
  }
}

const mineColumns = [
  { key: 'workDate', label: '日期', kind: 'date' as const, card: 'title' as const },
  { key: 'status', label: '状态', kind: 'status' as const, formatter: (r: Attendance) => stText(r.status) },
  { key: 'checkIn', label: '签到', formatter: (r: Attendance) => fmt(r.checkIn), card: 'summary' as const },
  { key: 'checkOut', label: '签退', formatter: (r: Attendance) => fmt(r.checkOut), card: 'summary' as const }
]

async function loadMine() {
  loading.value = true
  mineError.value = undefined
  try {
    const uid = userStore.userId || undefined
    const res: any = await pageAttendance({ userId: uid, pageNum: 1, pageSize: 30 })
    mine.value = res?.rows || []
  } catch (e) {
    mineError.value = e
    mine.value = []
  } finally {
    loading.value = false
  }
}

async function onCheckIn() {
  busy.value = true
  try {
    today.value = (await checkIn()) as any
    fb.ok('已签到')
    loadMine()
  } catch (e: any) {
    fb.fail(e?.message || '签到失败')
  } finally {
    busy.value = false
  }
}

async function onCheckOut() {
  busy.value = true
  try {
    today.value = (await checkOut()) as any
    fb.ok('已签退')
    loadMine()
  } catch (e: any) {
    fb.fail(e?.message || '签退失败')
  } finally {
    busy.value = false
  }
}

async function loadStat() {
  if (!range.value || range.value.length !== 2) {
    fb.warn('请选择日期区间')
    return
  }
  statLoading.value = true
  try {
    statRows.value = (await attendanceStat(range.value[0], range.value[1])) as any
  } catch {
    statRows.value = []
  } finally {
    statLoading.value = false
  }
}

onMounted(() => {
  tick()
  timer = setInterval(tick, 1000)
  loadToday()
  loadMine()
})
onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.page { padding: 4px 0; }
.punch { display: flex; justify-content: space-between; align-items: center; background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); padding: 22px 26px; margin-bottom: 18px; }
.date { font-size: 13.5px; color: var(--text-3); }
.clock { font-size: 34px; font-weight: 700; letter-spacing: -0.5px; margin: 4px 0 6px; font-variant-numeric: tabular-nums; }
.state { font-size: 14px; color: var(--text-2); }
.hours { font-size: 13px; color: var(--text-3); margin-top: 6px; }
.hours b { color: var(--primary); font-size: 15px; }
.filter { margin-bottom: 4px; }
</style>
