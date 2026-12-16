<template>
  <div class="page">
    <el-tabs v-model="activeTab" @tab-change="onTabChange">
      <el-tab-pane label="全部客户" name="all" />
      <el-tab-pane label="我的客户" name="my" />
      <el-tab-pane label="下属客户" name="sub" />
      <el-tab-pane label="今日跟进" name="today" />
      <el-tab-pane label="公海" name="sea" />
    </el-tabs>

    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="客户名 / 编号" clearable style="width: 190px" />
      </el-form-item>
      <el-form-item label="等级">
        <el-select v-model="query.level" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="l in 5" :key="l" :label="`${l} 级`" :value="6 - l" />
        </el-select>
      </el-form-item>
      <el-form-item label="来源">
        <el-select v-model="query.source" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="s in sources" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="showMore" label="行业">
        <el-input v-model="query.industry" placeholder="客户行业" clearable style="width: 150px" @keyup.enter="load" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
        <el-button link type="primary" @click="showMore = !showMore">{{ showMore ? '收起筛选' : '高级筛选' }}</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="crm:customer:add">
        <el-button v-if="activeTab !== 'sea'" type="primary" @click="openCreate">新建客户</el-button>
      </PermissionGate>
      <PermissionGate v-if="activeTab !== 'sea' && selectedRows.length" code="crm:customer:toSea">
        <el-button type="warning" plain :loading="batching" @click="onBatchToSea">批量退回公海（{{ selectedRows.length }}）</el-button>
      </PermissionGate>
      <el-button @click="colPref.open()">列设置</el-button>
      <el-button :loading="exporting" @click="onExport">导出</el-button>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      :empty-text="activeTab === 'sea' ? '公海暂无客户' : '还没有客户，点击右上角新建'"
      row-key="id"
      @retry="load"
      @selection-change="onSelection"
    >
      <el-table-column v-if="activeTab !== 'sea'" type="selection" width="46" :selectable="() => true" />
      <el-table-column v-if="colPref.visible('customerNo')" prop="customerNo" label="客户编号" width="150" />
      <el-table-column v-if="colPref.visible('customerName')" prop="customerName" label="客户名称" min-width="200" show-overflow-tooltip />
      <el-table-column label="等级" width="80">
        <template #default="{ row }">{{ row.level ? `${row.level} 级` : '-' }}</template>
      </el-table-column>
      <el-table-column label="来源" width="110">
        <template #default="{ row }">{{ sourceText(row.source) }}</template>
      </el-table-column>
      <el-table-column v-if="activeTab === 'sea' && colPref.visible('seaInTime')" prop="seaInTime" label="入公海时间" width="140" />
      <el-table-column v-else v-if="colPref.visible('lastFollow')" label="最后跟进" width="170">
        <template #default="{ row }">{{ (row.lastFollow || '').replace('T', ' ').slice(0, 16) || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <template v-if="activeTab === 'sea'">
            <PermissionGate code="crm:customer:claim"><el-button link type="primary" @click="onClaim(row)">领取</el-button></PermissionGate>
            <PermissionGate code="crm:customer:assign"><el-button link type="warning" @click="openAssign(row)">分配</el-button></PermissionGate>
          </template>
          <template v-else>
            <PermissionGate code="crm:customer:edit"><el-button link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
            <PermissionGate code="crm:customer:toSea"><el-button link type="warning" @click="onToSea(row)">退回公海</el-button></PermissionGate>
            <PermissionGate code="crm:customer:remove"><el-button link type="danger" @click="onDelete(row)">删除</el-button></PermissionGate>
          </template>
          <PermissionGate code="crm:follow:add"><el-button link type="success" @click="openFollow(row)">跟进</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <template v-if="activeTab === 'sea'">
          <PermissionGate code="crm:customer:claim"><el-button size="small" @click="onClaim(row)">领取</el-button></PermissionGate>
          <PermissionGate code="crm:customer:assign"><el-button size="small" @click="openAssign(row)">分配</el-button></PermissionGate>
        </template>
        <template v-else>
          <PermissionGate code="crm:customer:edit"><el-button size="small" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="crm:customer:toSea"><el-button size="small" @click="onToSea(row)">退回公海</el-button></PermissionGate>
          <PermissionGate code="crm:customer:remove"><el-button size="small" type="danger" plain @click="onDelete(row)">删除</el-button></PermissionGate>
        </template>
        <PermissionGate code="crm:follow:add"><el-button size="small" type="success" plain @click="openFollow(row)">跟进</el-button></PermissionGate>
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

    <AppDialog v-model="editVisible" :title="form.id ? '编辑客户' : '新建客户'" size="md">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="客户名称" prop="customerName">
          <el-input v-model="form.customerName" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="所属行业">
          <el-input v-model="form.industry" maxlength="50" />
        </el-form-item>
        <el-form-item label="客户等级">
          <el-select v-model="form.level" style="width: 100%">
            <el-option v-for="l in 5" :key="l" :label="`${l} 级`" :value="6 - l" />
          </el-select>
        </el-form-item>
        <el-form-item label="客户来源">
          <el-select v-model="form.source" clearable style="width: 100%">
            <el-option v-for="s in sources" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>

    <AppDialog v-model="assignVisible" title="分配客户" size="sm">
      <el-form label-width="90px">
        <el-form-item label="归属人ID">
          <el-input-number v-model="assignTo" :min="1" :controls="false" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onAssignSubmit">确定</el-button>
      </template>
    </AppDialog>

    <el-drawer v-model="followVisible" title="跟进记录" size="540px">
      <el-form :model="followForm" label-width="90px">
        <el-form-item label="跟进方式">
          <el-select v-model="followForm.followType" style="width: 100%">
            <el-option v-for="t in followTypes" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="跟进内容">
          <el-input v-model="followForm.content" type="textarea" :rows="3" maxlength="1000" show-word-limit />
        </el-form-item>
        <el-form-item label="下次跟进">
          <el-date-picker v-model="followForm.nextTime" type="datetime" style="width: 100%" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="onFollowSubmit">记录跟进</el-button>
        </el-form-item>
      </el-form>
      <el-divider content-position="left">历史跟进</el-divider>
      <el-timeline v-if="follows.length">
        <el-timeline-item v-for="f in follows" :key="f.id" :timestamp="f.createTime">
          <div class="rec-node">{{ followTypeText(f.followType) }}</div>
          <div class="rec-opinion">{{ f.content }}</div>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-else description="还没有跟进记录" />
    </el-drawer>
    <ColumnSetting :pref="colPref" />
  </div>
</template>

<script setup lang="ts">
import { download } from '@/api/request'
import ColumnSetting from '@/components/ColumnSetting.vue'
import { useTablePref } from '@/composables/useTablePref'
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import PermissionGate from '@/components/PermissionGate.vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useFeedback } from '@/composables/useFeedback'
import {

  addFollow,
  assignCustomer,
  claimCustomer,
  createCustomer,
  customerToSea,
  deleteCustomer,
  pageCustomers,
  pageFollows,
  updateCustomer,
  type Customer,
  type Follow
} from '@/api/crm'

const fb = useFeedback()

const sources = [
  { label: '电话拜访', value: 'call' },
  { label: '展会', value: 'expo' },
  { label: '老客户介绍', value: 'referral' },
  { label: '官网', value: 'website' },
  { label: '其他', value: 'other' }
]

const followTypes = [
  { label: '电话', value: 1 },
  { label: '拜访', value: 2 },
  { label: '邮件', value: 3 },
  { label: '其他', value: 4 }
]

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const activeTab = ref<'all' | 'my' | 'sub' | 'today' | 'sea'>('all')
const showMore = ref(false)
const selectedRows = ref<Customer[]>([])
const batching = ref(false)
const rows = ref<Customer[]>([])
const total = ref(0)

const query = reactive({
  keyword: '',
  industry: '',
  level: undefined as number | undefined,
  source: undefined as string | undefined,
  pageNum: 1,
  pageSize: 10
})

const editVisible = ref(false)
const assignVisible = ref(false)
const followVisible = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<Customer>({ customerName: '', level: 3 })
const assignTo = ref<number>()
const currentRow = ref<Customer>()
const follows = ref<Follow[]>([])
const followForm = reactive<Partial<Follow>>({ followType: 1, content: '', nextTime: undefined })

const rules: FormRules = {
  customerName: [{ required: true, message: '客户名称不能为空', trigger: 'blur' }]
}

function fmtTime(v?: string | null) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : '—'
}

/** 移动端卡片字段：标题=客户名称，状态=等级，其余进摘要/元信息 */
const columns = computed<ProColumn<Customer>[]>(() => [
  { key: 'customerName', label: '客户名称', card: 'title' },
  { key: 'customerNo', label: '客户编号', kind: 'code', card: 'meta' },
  {
    key: 'level',
    label: '等级',
    kind: 'status',
    formatter: (r) => (r.level ? `${r.level} 级` : '—')
  },
  { key: 'source', label: '来源', formatter: (r) => sourceText(r.source) },
  activeTab.value === 'sea'
    ? { key: 'seaInTime', label: '入公海时间', kind: 'date', formatter: (r) => fmtTime(r.seaInTime) }
    : { key: 'lastFollow', label: '最后跟进', kind: 'date', formatter: (r) => fmtTime(r.lastFollow) },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const params = {
      ...query,
      inSea: activeTab.value === 'sea' ? 1 : 0,
      view: activeTab.value === 'sea' ? undefined : activeTab.value
    }
    const res = await pageCustomers(params)
    rows.value = res.rows
    total.value = res.total
    selectedRows.value = []
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onTabChange() {
  query.pageNum = 1
  selectedRows.value = []
  load()
}

function onSelection(rows: Customer[]) {
  selectedRows.value = rows
}

function onReset() {
  query.keyword = ''
  query.industry = ''
  query.level = undefined
  query.source = undefined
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

function sourceText(v?: string) {
  return sources.find((s) => s.value === v)?.label ?? '-'
}

function followTypeText(v?: number) {
  return followTypes.find((t) => t.value === v)?.label ?? '其他'
}

function openCreate() {
  form.id = undefined
  form.customerName = ''
  form.industry = ''
  form.level = 3
  form.source = undefined
  editVisible.value = true
}

function openEdit(row: Customer) {
  form.id = row.id
  form.customerName = row.customerName
  form.industry = row.industry
  form.level = row.level
  form.source = row.source
  editVisible.value = true
}

async function onSave() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (form.id) {
      await updateCustomer(form.id, { ...form })
    } else {
      await createCustomer({ ...form })
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onDelete(row: Customer) {
  if (!row.id) return
  await fb.confirmDanger('删除客户', '删除后该客户档案不再显示，历史跟进记录一并隐藏，且不可恢复。', '删除')
  await deleteCustomer(row.id)
  ElMessage.success('已删除')
  load()
}

async function onBatchToSea() {
  const list = selectedRows.value.slice()
  if (!list.length) return
  try {
    await fb.confirmDanger('批量退回公海', `确认将选中的 ${list.length} 个客户退回公海？`, '退回公海')
  } catch {
    return
  }
  batching.value = true
  let ok = 0
  const failed: string[] = []
  try {
    for (const r of list) {
      if (!r.id) continue
      try {
        await customerToSea(r.id)
        ok++
      } catch (e) {
        failed.push(`${r.customerName || r.id}: ${(e as Error)?.message || '失败'}`)
      }
    }
    if (failed.length) {
      ElMessage.warning(`成功 ${ok} 个，失败 ${failed.length} 个：${failed.slice(0, 3).join('；')}`)
    } else {
      ElMessage.success(`已退回公海 ${ok} 个`)
    }
    load()
  } finally {
    batching.value = false
  }
}

async function onToSea(row: Customer) {
  if (!row.id) return
  await fb.confirmDanger('退回公海', '退回后该客户归属清空、进入公海供他人领取；历史跟进记录保留，但归属关系不可恢复。', '退回公海')
  await customerToSea(row.id)
  ElMessage.success('已退回公海')
  load()
}

async function onClaim(row: Customer) {
  if (!row.id) return
  await fb.confirm('领取客户', `确认领取「${row.customerName}」？领取后客户从公海移入你的名下。`, '领取')
  await claimCustomer(row.id)
  ElMessage.success('领取成功')
  load()
}

function openAssign(row: Customer) {
  currentRow.value = row
  assignTo.value = undefined
  assignVisible.value = true
}

async function onAssignSubmit() {
  const row = currentRow.value
  if (!row?.id) return
  if (!assignTo.value) {
    ElMessage.warning('请填写归属人ID')
    return
  }
  saving.value = true
  try {
    await assignCustomer(row.id, assignTo.value)
    ElMessage.success('已分配')
    assignVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openFollow(row: Customer) {
  currentRow.value = row
  followForm.followType = 1
  followForm.content = ''
  followForm.nextTime = undefined
  follows.value = []
  followVisible.value = true
  if (row.id) {
    const res = await pageFollows({ bizType: 'customer', bizId: row.id, pageNum: 1, pageSize: 20 })
    follows.value = res.rows
  }
}

async function onFollowSubmit() {
  const row = currentRow.value
  if (!row?.id) return
  if (!followForm.content) {
    ElMessage.warning('跟进内容不能为空')
    return
  }
  saving.value = true
  try {
    await addFollow({ ...followForm, bizType: 'customer', bizId: row.id })
    ElMessage.success('已记录跟进')
    followForm.content = ''
    followForm.nextTime = undefined
    const res = await pageFollows({ bizType: 'customer', bizId: row.id, pageNum: 1, pageSize: 20 })
    follows.value = res.rows
  } finally {
    saving.value = false
  }
}

const exporting = ref(false)
async function onExport() {
  exporting.value = true
  try {
    await download('/crm/customers/export', { ...query, pageNum: 1, pageSize: 5000 }, '客户档案.csv')
  } finally {
    exporting.value = false
  }
}

// 列显隐/顺序，存 sys_user_pref
const colPref = useTablePref('customer', [
  { prop: 'customerNo', label: '客户编号' },  { prop: 'customerName', label: '客户名称' },  { prop: 'lastFollow', label: '最近跟进' },  { prop: 'seaInTime', label: '入公海时间', defaultVisible: false }
])

onMounted(load)
</script>

<style scoped>
.page {
  background: #fff;
  padding: 16px;
}
.toolbar {
  margin-bottom: 12px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.rec-node {
  font-weight: 500;
}
.rec-opinion {
  color: #666;
  font-size: 13px;
  margin-top: 4px;
}
</style>
