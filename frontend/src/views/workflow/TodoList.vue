<template>
  <div class="page">
    <el-tabs v-model="activeTab" @tab-change="onTabChange">
      <el-tab-pane label="我的待办" name="todo" />
      <el-tab-pane label="我的已办" name="done" />
    </el-tabs>

    <div class="biz-tabs" role="tablist" aria-label="业务分类">
      <button
        v-for="b in bizTabs"
        :key="b.value"
        type="button"
        role="tab"
        :aria-selected="currentBiz === b.value"
        class="biz-tab"
        :class="{ 'is-active': currentBiz === b.value }"
        @click="onBizTab(b.value)"
      >
        {{ b.label }}
        <em v-if="bizCount(b.value) > 0">{{ bizCount(b.value) }}</em>
      </button>
    </div>

    <div v-if="activeTab === 'todo' && selected.length" class="toolbar batch-bar">
      <span class="batch-tip">已选 {{ selected.length }} 项</span>
      <PermissionGate code="wf:task:approve"><el-button type="success" size="small" :loading="batching" @click="onBatch('agree')">批量同意</el-button></PermissionGate>
      <PermissionGate code="wf:task:reject"><el-button type="danger" size="small" :loading="batching" @click="onBatch('reject')">批量驳回</el-button></PermissionGate>
      <el-button size="small" @click="clearSelection">取消选择</el-button>
    </div>

    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="流程标题" clearable style="width: 200px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
        <el-button @click="colPref.open()">列设置</el-button>
      </el-form-item>
    </el-form>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      :empty-text="activeTab === 'todo' ? '没有待处理的任务' : '还没有已办记录'"
      row-key="id"
      ref="tableRef"
      @retry="load"
      @selection-change="onSelectionChange"
    >
      <el-table-column v-if="activeTab === 'todo'" type="selection" width="46" :selectable="() => true" />
      <el-table-column v-if="colPref.visible('title')" prop="title" label="流程标题" min-width="220" show-overflow-tooltip />
      <el-table-column label="业务类型" width="110">
        <template #default="{ row }">{{ bizText(row.bizType) }}</template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('nodeName')" prop="nodeName" label="节点" width="130" />
      <el-table-column v-if="colPref.visible('startTime')" prop="startTime" label="发起时间" width="140" />
      <el-table-column v-if="activeTab === 'done'" label="处理结果" width="110">
        <template #default="{ row }">
          <el-tag :type="actionTag(row.action)">{{ actionText(row.action) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="activeTab === 'done' && colPref.visible('opinion')" prop="opinion" label="审批意见" min-width="160" show-overflow-tooltip />
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <template v-if="activeTab === 'todo'">
            <PermissionGate code="wf:task:approve"><el-button link type="success" @click="openHandle(row, 'agree')">同意</el-button></PermissionGate>
            <PermissionGate code="wf:task:reject"><el-button link type="danger" @click="openHandle(row, 'reject')">驳回</el-button></PermissionGate>
            <PermissionGate code="wf:task:transfer"><el-button link type="warning" @click="openTransfer(row)">转办</el-button></PermissionGate>
          </template>
          <el-button link type="primary" @click="openRecords(row)">审批记录</el-button>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <template v-if="activeTab === 'todo'">
          <el-checkbox
            :model-value="isCardSelected(row)"
            aria-label="选择该待办"
            @change="toggleCardSelection(row)"
            @click.stop
          />
          <PermissionGate code="wf:task:approve"><el-button size="small" type="success" plain @click="openHandle(row, 'agree')">同意</el-button></PermissionGate>
          <PermissionGate code="wf:task:reject"><el-button size="small" type="danger" plain @click="openHandle(row, 'reject')">驳回</el-button></PermissionGate>
          <PermissionGate code="wf:task:transfer"><el-button size="small" type="warning" plain @click="openTransfer(row)">转办</el-button></PermissionGate>
        </template>
        <el-button size="small" type="primary" plain @click="openRecords(row)">审批记录</el-button>
      </template>
    </ProTable>

    <el-pagination
      class="pager"
      background
      layout="total, prev, pager, next, sizes"
      :total="total"
      :current-page="query.pageNum"
      :page-size="query.pageSize"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <AppDialog v-model="handleVisible" :title="handleAction === 'agree' ? '审批同意' : '审批驳回'" size="sm">
      <p class="dlg-tip">{{ current?.title }} / {{ current?.nodeName }}</p>
      <el-input v-model="opinion" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请填写审批意见" />
      <template #footer>
        <el-button @click="handleVisible = false">取消</el-button>
        <el-button :type="handleAction === 'agree' ? 'success' : 'danger'" :loading="saving" @click="onHandleSubmit">
          确定{{ handleAction === 'agree' ? '同意' : '驳回' }}
        </el-button>
      </template>
    </AppDialog>

    <AppDialog v-model="transferVisible" title="转办" size="sm">
      <el-form label-width="90px">
        <el-form-item label="转办给">
          <el-select
            v-model="transferTo"
            filterable
            remote
            reserve-keyword
            clearable
            :remote-method="remoteSearchUser"
            :loading="userSearching"
            placeholder="输入姓名/账号搜索"
            style="width: 100%"
          >
            <el-option v-for="u in userOptionsList" :key="u.id" :label="userLabel(u)" :value="u.id">
              <span>{{ userLabel(u) }}</span>
              <span v-if="u.deptName" class="opt-dept">{{ u.deptName }}</span>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="转办说明">
          <el-input v-model="opinion" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="transferVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onTransferSubmit">确定</el-button>
      </template>
    </AppDialog>

    <el-drawer v-model="recordVisible" title="审批记录" size="520px">
      <el-timeline v-if="records.length">
        <el-timeline-item
          v-for="r in records"
          :key="r.id"
          :timestamp="r.recordTime"
          :type="actionTag(r.action)"
        >
          <div class="rec-node">{{ r.nodeName }} · {{ actionText(r.action) }}</div>
          <div class="rec-opinion">{{ r.opinion || '—' }}</div>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="暂无流转记录" />
    </el-drawer>
    <ColumnSetting :pref="colPref" />
  </div>
</template>

<script setup lang="ts">
import ColumnSetting from '@/components/ColumnSetting.vue'
import { useTablePref } from '@/composables/useTablePref'
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import { ElMessage } from 'element-plus'
import { useFeedback } from '@/composables/useFeedback'
import {

  approveTask,
  batchHandleTasks,
  listRecords,
  pageDone,
  pageTodo,
  todoCounts,
  rejectTask,
  transferTask,
  userOptions,
  type UserOption,
  type WfRecord,
  type WfTask
} from '@/api/workflow'

const fb = useFeedback()

const bizTypes = [
  { label: 'OA 申请单', value: 'oa_apply' },
  { label: '合同', value: 'contract' },
  { label: '采购', value: 'purchase' }
]

const todoCountsData = ref<Record<string, number>>({})
const bizTabs = computed(() => [{ label: '全部', value: '' }, ...bizTypes])
const currentBiz = computed(() => query.bizType || '')
function bizCount(v: string) {
  return v === '' ? (todoCountsData.value.all || 0) : (todoCountsData.value[v] || 0)
}
function onBizTab(v: string) {
  query.bizType = v || undefined
  query.pageNum = 1
  load()
}
async function loadTodoCounts() {
  try {
    todoCountsData.value = await todoCounts()
  } catch {
    todoCountsData.value = {}
  }
}

const loading = ref(false)
const loadError = ref('')
/** 选中行（批量审批用） */
const selected = ref<WfTask[]>([])
const batching = ref(false)
const tableRef = ref()

function onSelectionChange(list: WfTask[]) {
  selected.value = list
}
function clearSelection() {
  selected.value = []
  tableRef.value?.clearSelection?.()
}
/** 移动端卡片勾选：与桌面端共用 selected 数组 */
function isCardSelected(row: WfTask) {
  return selected.value.some((x) => x.id === row.id)
}
function toggleCardSelection(row: WfTask) {
  if (isCardSelected(row)) selected.value = selected.value.filter((x) => x.id !== row.id)
  else selected.value = [...selected.value, row]
}
/** 批量同意/驳回：逐条结果汇总，失败项单独提示 */
async function onBatch(action: 'agree' | 'reject') {
  if (!selected.value.length) return
  const label = action === 'agree' ? '同意' : '驳回'
  try {
    await fb.confirm(
      '批量' + label,
      '将对选中的 ' + selected.value.length + ' 条任务执行「' + label + '」，每条独立生效，失败的不影响其它。',
      '批量' + label
    )
  } catch {
    return
  }
  batching.value = true
  try {
    const res = await batchHandleTasks(selected.value.map((t) => t.id as number), action)
    if (res.failed.length) {
      ElMessage.warning('成功 ' + res.success + ' 条，失败 ' + res.failed.length + ' 条：' + res.failed[0].reason)
    } else {
      ElMessage.success('已' + label + ' ' + res.success + ' 条')
    }
    clearSelection()
    load()
  } finally {
    batching.value = false
  }
}
const saving = ref(false)
const activeTab = ref<'todo' | 'done'>('todo')
const rows = ref<WfTask[]>([])
const total = ref(0)

const query = reactive({
  keyword: '',
  bizType: undefined as string | undefined,
  pageNum: 1,
  pageSize: 10
})

const handleVisible = ref(false)
const transferVisible = ref(false)
const recordVisible = ref(false)
const handleAction = ref<'agree' | 'reject'>('agree')
const opinion = ref('')
const transferTo = ref<number>()
const userOptionsList = ref<UserOption[]>([])
const userSearching = ref(false)
const current = ref<WfTask>()
const records = ref<WfRecord[]>([])

/** 移动端卡片字段：标题=流程标题，状态=已办结果/待办中，摘要=业务类型/节点/时间 */
const columns = computed<ProColumn<WfTask>[]>(() => {
  const base: ProColumn<WfTask>[] = [
    { key: 'title', label: '流程标题', card: 'title' },
    { key: 'bizType', label: '业务类型', formatter: (r) => bizText(r.bizType) },
    { key: 'nodeName', label: '节点' },
    { key: 'startTime', label: '发起时间', kind: 'date', formatter: (r) => (r.startTime ? String(r.startTime).replace('T', ' ').slice(0, 16) : '—') }
  ]
  if (activeTab.value === 'done') {
    base.push(
      { key: 'action', label: '处理结果', kind: 'status', formatter: (r) => actionText(r.action) },
      { key: 'opinion', label: '审批意见' }
    )
  } else {
    base.push({ key: 'status', label: '状态', kind: 'status', formatter: () => '待处理' })
  }
  base.push({ key: 'actions', label: '操作', kind: 'actions', card: 'hidden' })
  return base
})

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = activeTab.value === 'todo' ? await pageTodo(query) : await pageDone(query)
    rows.value = res.rows
    total.value = res.total
    if (activeTab.value === 'todo') loadTodoCounts()
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onTabChange() {
  query.pageNum = 1
  load()
}

function onReset() {
  query.keyword = ''
  query.bizType = undefined
  query.pageNum = 1
  load()
}

function onPageChange(page: number) {
  query.pageNum = page
  load()
}

function onSizeChange(size: number) {
  query.pageSize = size
  query.pageNum = 1
  load()
}

function bizText(v?: string) {
  return bizTypes.find((b) => b.value === v)?.label ?? v ?? '-'
}

function actionText(action?: string) {
  const map: Record<string, string> = {
    submit: '提交',
    agree: '同意',
    reject: '驳回',
    transfer: '转办',
    revoke: '撤销',
    cancel: '已关闭'
  }
  return action ? map[action] ?? action : '待处理'
}

function actionTag(action?: string) {
  if (action === 'agree') return 'success'
  if (action === 'reject') return 'danger'
  if (action === 'transfer') return 'warning'
  if (action === 'revoke' || action === 'cancel') return 'info'
  return 'primary'
}

function openHandle(row: WfTask, action: 'agree' | 'reject') {
  current.value = row
  handleAction.value = action
  opinion.value = ''
  handleVisible.value = true
}

function openTransfer(row: WfTask) {
  current.value = row
  opinion.value = ''
  transferTo.value = undefined
  userOptionsList.value = []
  transferVisible.value = true
  // 预拉一屏同一部门的候选，避免弹窗打开时下拉是空的
  remoteSearchUser('')
}

/** 姓名（账号）：转办下拉展示文案 */
function userLabel(u: UserOption) {
  const name = u.nickname || u.username || `#${u.id}`
  return u.username && u.username !== name ? `${name}（${u.username}）` : name
}

/** el-select 远程模糊搜索：按姓名/账号查可选人员 */
async function remoteSearchUser(query: string) {
  userSearching.value = true
  try {
    userOptionsList.value = await userOptions(query)
  } catch {
    userOptionsList.value = []
  } finally {
    userSearching.value = false
  }
}

async function onHandleSubmit() {
  const row = current.value
  if (!row?.id) return
  if (handleAction.value === 'reject' && !opinion.value) {
    ElMessage.warning('驳回请填写意见')
    return
  }
  saving.value = true
  try {
    if (handleAction.value === 'agree') {
      await approveTask(row.id, opinion.value)
    } else {
      await rejectTask(row.id, opinion.value)
    }
    ElMessage.success('处理成功')
    handleVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onTransferSubmit() {
  const row = current.value
  if (!row?.id) return
  if (!transferTo.value) {
    ElMessage.warning('请选择接办人')
    return
  }
  const picked = userOptionsList.value.find((u) => u.id === transferTo.value)
  await fb.confirm(
    '转办任务',
    `转办给 ${picked ? userLabel(picked) : transferTo.value}？转办后该任务从你的待办移出，由对方处理。`,
    '转办'
  )
  saving.value = true
  try {
    await transferTask(row.id, transferTo.value, opinion.value)
    ElMessage.success('已转办')
    transferVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openRecords(row: WfTask) {
  // 没有实例号时不能静默不响应，用户会以为按钮坏了
  if (!row.instanceId) {
    ElMessage.warning('该任务缺少流程实例号，无法查看记录')
    return
  }
  records.value = await listRecords(row.instanceId)
  recordVisible.value = true
}

// 列显隐/顺序，存 sys_user_pref
const colPref = useTablePref('todo', [
  { prop: 'title', label: '单据标题' },  { prop: 'nodeName', label: '当前节点' },  { prop: 'startTime', label: '发起时间' },  { prop: 'opinion', label: '审批意见', defaultVisible: false }
])

onMounted(load)
</script>

<style scoped>
.page {
  background: #fff;
  padding: 16px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.dlg-tip {
  margin: 0 0 10px;
  color: #666;
  font-size: 13px;
}
.rec-node {
  font-weight: 500;
}
.rec-opinion {
  color: #666;
  font-size: 13px;
  margin-top: 4px;
}
.opt-dept {
  float: right;
  color: #999;
  font-size: 12px;
  margin-left: 12px;
}
</style>

<style scoped>
.biz-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin: 0 0 12px;
}
.biz-tab {
  border: 1px solid #e2e8f0;
  background: #fff;
  color: #475569;
  border-radius: 16px;
  padding: 4px 12px;
  font-size: 12px;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.biz-tab em {
  font-style: normal;
  background: #fee2e2;
  color: #dc2626;
  border-radius: 8px;
  padding: 0 5px;
  font-size: 11px;
}
.biz-tab.is-active {
  border-color: var(--brand, #4F46E5);
  color: var(--brand, #4F46E5);
  background: #eef2ff;
  font-weight: 600;
}
</style>
