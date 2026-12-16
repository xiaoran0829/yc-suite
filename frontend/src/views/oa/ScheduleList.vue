<template>
  <div class="page">
    <div class="bar">
      <div class="left">
        <el-button-group>
          <el-button @click="shift(-1)">‹ 上月</el-button>
          <el-button @click="goToday">今天</el-button>
          <el-button @click="shift(1)">下月 ›</el-button>
        </el-button-group>
        <b class="month">{{ year }} 年 {{ month }} 月</b>
      </div>
      <PermissionGate code="oa:sch:add"><el-button type="primary" @click="openEdit()">新建日程</el-button></PermissionGate>
    </div>

    <div class="cal">
      <div class="wk" v-for="w in ['一','二','三','四','五','六','日']" :key="w">{{ w }}</div>
      <div v-for="d in cells" :key="d.key" class="cell" :class="{ dim: !d.inMonth, today: d.isToday }"
        @click="openDay(d.date)">
        <div class="dn">{{ d.day }}</div>
        <div class="evts">
          <div v-for="e in d.items.slice(0, 3)" :key="e.id" class="evt" :style="{ borderLeftColor: e.color || '#4f46e5' }">
            {{ e.title }}
          </div>
          <div v-if="d.items.length > 3" class="more">+{{ d.items.length - 3 }}</div>
        </div>
      </div>
    </div>

    <div class="side">
      <div class="sh">{{ selectedDate }} 的日程</div>
      <div v-if="!dayItems.length" class="dim" style="padding: 12px 0">这天没有日程</div>
      <div v-for="e in dayItems" :key="e.id" class="item">
        <div class="tm">{{ e.allDay ? '全天' : fmt(e.startTime) }}</div>
        <div class="body">
          <b>{{ e.title }}</b>
          <span v-if="e.location"> · {{ e.location }}</span>
          <p v-if="e.content">{{ e.content }}</p>
        </div>
        <PermissionGate code="oa:sch:del"><el-button link type="danger" size="small" @click.stop="onRemove(e)">删</el-button></PermissionGate>
      </div>
    </div>

    <!-- 新建 -->
    <AppDialog v-model="editVisible" title="新建日程" size="sm" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="90px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="时间">
          <el-date-picker v-model="range" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss"
            start-placeholder="开始" end-placeholder="结束" style="width: 100%" />
        </el-form-item>
        <el-form-item label="全天">
          <el-switch v-model="allDay" />
        </el-form-item>
        <el-form-item label="地点">
          <el-input v-model="form.location" />
        </el-form-item>
        <el-form-item label="可见范围">
          <el-radio-group v-model="form.scope">
            <el-radio-button value="PRIVATE">仅自己</el-radio-button>
            <el-radio-button value="DEPT">本部门</el-radio-button>
            <el-radio-button value="PUBLIC">全员</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="颜色">
          <el-color-picker v-model="form.color" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.content" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import AppDialog from '@/components/pro/AppDialog.vue'
import { computed, onMounted, ref } from 'vue'
import { rangeSchedules, daySchedules, saveSchedule, removeSchedule, type Schedule } from '@/api/schedule'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const saving = ref(false)
const cursor = ref(new Date())
const items = ref<Schedule[]>([])
const selectedDate = ref(new Date().toISOString().slice(0, 10))
const dayItems = ref<Schedule[]>([])

const editVisible = ref(false)
const form = ref<any>({ title: '', location: '', scope: 'PRIVATE', color: '#4f46e5', content: '' })
const range = ref<[string, string]>()
const allDay = ref(false)
const formSnapshot = ref('')
const editDirty = computed(() => editVisible.value && JSON.stringify(form.value) !== formSnapshot.value)

const year = computed(() => cursor.value.getFullYear())
const month = computed(() => cursor.value.getMonth() + 1)

const cells = computed(() => {
  const y = year.value
  const m = month.value - 1
  const first = new Date(y, m, 1)
  // 周一为一周起点
  const offset = (first.getDay() + 6) % 7
  const start = new Date(y, m, 1 - offset)
  const today = new Date().toISOString().slice(0, 10)
  const out: any[] = []
  for (let i = 0; i < 42; i++) {
    const d = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i)
    const ds = d.toISOString().slice(0, 10)
    out.push({
      key: ds,
      date: ds,
      day: d.getDate(),
      inMonth: d.getMonth() === m,
      isToday: ds === today,
      items: items.value.filter((e) => (e.startTime || '').slice(0, 10) === ds)
    })
  }
  return out
})

function fmt(v?: string) {
  return v ? v.replace('T', ' ').slice(11, 16) : ''
}

function shift(n: number) {
  cursor.value = new Date(year.value, month.value - 1 + n, 1)
  load()
}

function goToday() {
  cursor.value = new Date()
  load()
}

async function load() {
  const y = year.value
  const m = month.value
  const from = new Date(y, m - 1, 1).toISOString().slice(0, 10)
  const to = new Date(y, m, 0).toISOString().slice(0, 10)
  try {
    items.value = (await rangeSchedules(from, to)) as any
  } catch {
    items.value = []
  }
  loadDay(selectedDate.value)
}

async function loadDay(d: string) {
  selectedDate.value = d
  try {
    dayItems.value = (await daySchedules(d)) as any
  } catch {
    dayItems.value = []
  }
}

function openDay(d: string) {
  loadDay(d)
}

function openEdit() {
  form.value = { title: '', location: '', scope: 'PRIVATE', color: '#4f46e5', content: '' }
  const d = selectedDate.value
  range.value = [`${d} 09:00:00`, `${d} 10:00:00`]
  allDay.value = false
  editVisible.value = true
}

async function onSave() {
  if (!form.value.title) {
    fb.warn('请填标题')
    return
  }
  if (!range.value || range.value.length !== 2) {
    fb.warn('请选时间')
    return
  }
  saving.value = true
  try {
    await saveSchedule({
      ...form.value,
      startTime: range.value[0],
      endTime: range.value[1],
      allDay: allDay.value ? 1 : 0
    })
    fb.ok('已保存')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onRemove(e: Schedule) {
  try {
    await removeSchedule(e.id as number)
    fb.ok('已删除')
    load()
  } catch (err: any) {
    fb.fail(err?.message || '删除失败')
  }
}

onMounted(load)
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.left { display: flex; align-items: center; gap: 14px; }
.month { font-size: 16px; }
.cal { display: grid; grid-template-columns: repeat(7, 1fr); gap: 1px; background: var(--line); border: 1px solid var(--line); border-radius: 12px; overflow: hidden; }
.wk { background: #f7f8fa; padding: 8px; text-align: center; font-size: 12.5px; color: var(--text-3); }
.cell { background: #fff; min-height: 92px; padding: 6px 8px; cursor: pointer; }
.cell:hover { background: #fafbff; }
.cell.dim { background: #fcfcfd; }
.cell.dim .dn { color: #c8ccd4; }
.cell.today { background: #f5f6ff; }
.cell.today .dn { color: var(--primary); font-weight: 700; }
.dn { font-size: 13px; color: var(--text-2); margin-bottom: 3px; }
.evts { display: flex; flex-direction: column; gap: 2px; }
.evt { font-size: 11.5px; padding: 1px 5px; border-left: 2px solid var(--primary); background: #f7f8fa; border-radius: 3px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.more { font-size: 11px; color: var(--text-3); }
.side { margin-top: 16px; background: #fff; border: 1px solid var(--line); border-radius: 12px; padding: 14px 18px; }
.sh { font-size: 14px; font-weight: 600; margin-bottom: 10px; }
.item { display: flex; gap: 12px; padding: 10px 0; border-bottom: 1px solid #f2f3f6; }
.item:last-child { border-bottom: none; }
.tm { font-family: var(--font-mono); font-size: 12.5px; color: var(--primary); width: 52px; flex-shrink: 0; }
.body { flex: 1; font-size: 13.5px; }
.body b { font-weight: 600; }
.body p { margin: 3px 0 0; font-size: 12.5px; color: var(--text-3); }
.dim { color: var(--text-3); font-size: 13px; }

@media (max-width: 767px) {
  .bar { flex-wrap: wrap; gap: 8px; }
  .cal { border-radius: 8px; }
  .cell { min-height: 62px; padding: 4px; }
  .cell .dn { font-size: 12px; }
  .evt { font-size: 10px; padding: 1px 4px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .more { font-size: 10px; }
  .side .item { flex-wrap: wrap; }
}
</style>
