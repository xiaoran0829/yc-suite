<template>
  <div class="page">
    <div class="toolbar">
      <el-input
        v-model="query.keyword"
        placeholder="模块标题 / 操作人"
        clearable
        style="width: 220px"
        @keyup.enter="onSearch"
      />
      <el-select v-model="query.businessType" placeholder="操作类型" clearable style="width: 140px">
        <el-option label="新增" value="INSERT" />
        <el-option label="修改" value="UPDATE" />
        <el-option label="删除" value="DELETE" />
      </el-select>
      <el-form-item label="操作人">
        <el-input v-model="query.operName" placeholder="姓名 / ID" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="时间">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始"
          end-placeholder="结束"
          style="width: 240px"
        />
      </el-form-item>
      <el-select v-model="query.status" placeholder="结果" clearable style="width: 120px">
        <el-option label="成功" :value="1" />
        <el-option label="失败" :value="0" />
      </el-select>
      <el-button type="primary" @click="onSearch">查询</el-button>
      <el-button @click="onReset">重置</el-button>
      <PermissionGate code="sys:log:remove"><el-button type="danger" plain @click="cleanVisible = true">清理历史</el-button></PermissionGate>
    </div>

    <div class="stat-row" v-if="statCards">
      <div class="stat-card">
        <div class="stat-label">今日操作</div>
        <div class="stat-value">{{ statCards.today }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">今日失败</div>
        <div class="stat-value" :class="{ bad: statCards.todayFail > 0 }">{{ statCards.todayFail }}</div>
      </div>
      <div class="stat-card wide">
        <div class="stat-label">近 7 天趋势</div>
        <div class="bars">
          <span v-for="d in statCards.daily" :key="d.date" class="bar" :style="{ height: barHeight(d.count) }" :title="d.date + '：' + d.count + ' 条'" />
        </div>
      </div>
      <div class="stat-card wide">
        <div class="stat-label">活跃模块 TOP5</div>
        <div class="top-list">
          <span v-for="t in statCards.topModules" :key="t.title" class="top-item">{{ t.title }} <b>{{ t.count }}</b></span>
          <span v-if="!statCards.topModules.length" class="muted">暂无数据</span>
        </div>
      </div>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="没有匹配的操作日志"
      row-key="id"
      @retry="load"
    >
      <el-table-column prop="title" label="模块标题" min-width="150" />
      <el-table-column prop="businessType" label="类型" width="90">
        <template #default="{ row }">{{ typeText(row.businessType) }}</template>
      </el-table-column>
      <el-table-column prop="operName" label="操作人" width="200">
        <template #default="{ row }">{{ row.operName || '-' }}</template>
      </el-table-column>
      <el-table-column label="请求" min-width="280">
        <template #default="{ row }">
          <div class="req">
            <span class="req-method">{{ shortMethod(row.method) }}</span>
            <span class="req-url">{{ row.requestUrl }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="结果" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'">
            {{ row.status === 1 ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="costMs" label="耗时(ms)" width="100">
        <template #default="{ row }">{{ row.costMs ?? '-' }}</template>
      </el-table-column>
      <el-table-column prop="operTime" label="操作时间" min-width="200" />
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">详情</el-button>
      </template>
    </ProTable>

    <AppDialog v-model="cleanVisible" title="清理历史日志" size="sm">
      <p class="clean-tip">
        删除早于指定天数的日志。清理后不可恢复，建议先导出留存。
      </p>
      <el-form label-width="110px">
        <el-form-item label="保留最近">
          <el-input-number v-model="keepDays" :min="1" :max="3650" :step="30" style="width: 150px" />
          <span class="unit">天</span>
        </el-form-item>
      </el-form>
      <p class="clean-warn">
        将删除 <b>{{ keepDays }}</b> 天前的全部日志。
      </p>
      <template #footer>
        <el-button @click="cleanVisible = false">取消</el-button>
        <el-button type="danger" :loading="cleaning" @click="onClean">确认清理</el-button>
      </template>
    </AppDialog>

    <AppDialog v-model="detailVisible" title="操作详情" size="md" :show-footer="false">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="模块">{{ detail?.title }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ typeText(detail?.businessType) }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ detail?.operName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="结果">
          <el-tag :type="detail?.status === 1 ? 'success' : 'danger'">
            {{ detail?.status === 1 ? '成功' : '失败' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="耗时">{{ detail?.costMs ?? '-' }} ms</el-descriptions-item>
        <el-descriptions-item label="操作时间">{{ detail?.operTime }}</el-descriptions-item>
        <el-descriptions-item label="方法" :span="2">{{ detail?.method || '-' }}</el-descriptions-item>
        <el-descriptions-item label="请求地址" :span="2">{{ detail?.requestUrl || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="params-title">请求参数</div>
      <pre class="params-body">{{ detail?.params || '（无）' }}</pre>
      <p v-if="detail?.errorMsg" class="err">错误：{{ detail.errorMsg }}</p>
    </AppDialog>

    <el-pagination
      background
      layout="total, prev, pager, next, sizes"
      :total="total"
      :current-page="query.pageNum"
      :page-size="query.pageSize"
      :page-sizes="[10, 20, 50, 100]"
      @current-change="onPage"
      @size-change="onSize"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import { ElMessage } from 'element-plus'
import { cleanOperLogs, pageOperLogs, type OperLog, type OperLogQuery } from '@/api/system'
import { get } from '@/api/request'

const loading = ref(false)
const loadError = ref('')
const rows = ref<OperLog[]>([])
const total = ref(0)

const statCards = ref<any>(null)
const cleanVisible = ref(false)
const cleanDays = ref(90)
const keepDays = ref(90)
const cleaning = ref(false)

function barHeight(v: number) {
  const max = Math.max(...((statCards.value?.daily || []).map((d: any) => d.count)), 1)
  const h = Math.round((v / max) * 34)
  return Math.max(2, h) + 'px'
}

async function loadStat() {
  try {
    const res: any = await get('/system/logs/stat')
    statCards.value = res
  } catch {
    statCards.value = null
  }
}

const detailVisible = ref(false)
const detail = ref<any>(null)
const dateRange = ref<[string, string] | undefined>()

function openDetail(row: any) {
  detail.value = row
  detailVisible.value = true
}

const query = reactive<OperLogQuery>({
  keyword: '',
  businessType: undefined,
  status: undefined,
  pageNum: 1,
  pageSize: 10
})

const TYPE_MAP: Record<string, string> = { INSERT: '新增', UPDATE: '修改', DELETE: '删除' }
function typeText(t?: string) {
  return t ? TYPE_MAP[t] || t : '-'
}

/** 移动端卡片字段：标题=模块标题，状态=结果，摘要=操作人/请求/耗时/时间 */
const columns = computed<ProColumn<OperLog>[]>(() => [
  { key: 'title', label: '模块标题', card: 'title' },
  { key: 'operName', label: '操作人', formatter: (r) => r.operName || '—' },
  { key: 'businessType', label: '类型', formatter: (r) => typeText(r.businessType) },
  {
    key: 'requestUrl',
    label: '请求',
    formatter: (r) => `${shortMethod(r.method)} ${r.requestUrl || ''}`
  },
  { key: 'status', label: '结果', kind: 'status', formatter: (r) => (r.status === 1 ? '成功' : '失败') },
  { key: 'costMs', label: '耗时(ms)', kind: 'amount', formatter: (r) => (r.costMs == null ? '—' : String(r.costMs)) },
  { key: 'operTime', label: '操作时间', kind: 'date', formatter: (r) => (r.operTime ? String(r.operTime).replace('T', ' ').slice(0, 16) : '—') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loadStat()
  // 日期范围拆成起止日期（后端按天收口）
  ;(query as any).startDate = dateRange.value?.[0]
  ;(query as any).endDate = dateRange.value?.[1]
  loading.value = true
  loadError.value = ''
  try {
    const res = await pageOperLogs(query)
    rows.value = res.rows
    total.value = res.total
  } catch (e) {
    rows.value = []
    total.value = 0
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.pageNum = 1
  load()
}

function onReset() {
  query.keyword = ''
  query.businessType = undefined
  query.status = undefined
  onSearch()
}

function onPage(page: number) {
  query.pageNum = page
  load()
}

function onSize(size: number) {
  query.pageSize = size
  query.pageNum = 1
  load()
}

async function onClean() {
  cleaning.value = true
  try {
    await cleanOperLogs(keepDays.value)
    ElMessage.success(`已清理 ${keepDays.value} 天前的日志`)
    cleanVisible.value = false
    load()
  } catch (e: any) {
    ElMessage.error(e?.message || '清理失败')
  } finally {
    cleaning.value = false
  }
}

/** 表格里只显示方法名最后一段，避免和 URL 粘在一起 */
function shortMethod(m?: string) {
  if (!m) return '-'
  const parts = m.split('.')
  return parts[parts.length - 1] + '()'
}

onMounted(load)
</script>

<style scoped>
.page {
  padding: 12px;
}
.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
.el-pagination {
  margin-top: 12px;
  justify-content: flex-end;
}

.stat-row { display: grid; grid-template-columns: 130px 130px 1fr 1fr; gap: 12px; margin-bottom: 14px; }
.stat-card { background: #fff; border: 1px solid var(--line); border-radius: 12px; padding: 12px 14px; }
.stat-label { font-size: 12px; color: var(--muted); margin-bottom: 6px; }
.stat-value { font-size: 22px; font-weight: 700; color: var(--ink); }
.stat-value.bad { color: #d92d20; }
.bars { display: flex; align-items: flex-end; gap: 6px; height: 40px; }
.bar { flex: 1; background: linear-gradient(180deg, #6ea8ff, #2f6bff); border-radius: 3px 3px 0 0; }
.top-list { display: flex; flex-wrap: wrap; gap: 8px; }
.top-item { font-size: 12.5px; color: var(--ink-2); background: #f2f6fd; padding: 3px 9px; border-radius: 999px; }
.top-item b { color: var(--brand); }
.muted { color: var(--muted); font-size: 12.5px; }
@media (max-width: 767px) { .stat-row { grid-template-columns: 1fr 1fr; } }

.req { display: flex; flex-direction: column; gap: 1px; line-height: 1.35; }
.req-method { font-size: 12px; color: var(--ink-2); font-weight: 600; }
.req-url { font-size: 12px; color: #909399; word-break: break-all; }
.clean-tip { font-size: 13px; color: var(--ink-2); margin: 0 0 14px; line-height: 1.7; }
.clean-warn { font-size: 13px; color: #d92d20; margin: 6px 0 0; }
.clean-warn b { font-size: 15px; }
.unit { margin-left: 6px; color: var(--muted); }
</style>
