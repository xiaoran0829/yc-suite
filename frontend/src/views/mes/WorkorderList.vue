<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="工单号">
        <el-input v-model="query.keyword" placeholder="工单号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="车间">
        <el-input v-model="query.workshop" placeholder="车间" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="mes:order:add"><el-button type="primary" @click="openCreate">新建工单</el-button></PermissionGate>
      <span class="tip">报工累加完成数，超过计划量会被拒绝；已报工的工单不能删</span>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有生产工单，点右上「新建工单」"
      row-key="id"
      @retry="load"
    >
      <el-table-column prop="woNo" label="工单号" width="150" />
      <el-table-column prop="workshop" label="车间" width="110" />
      <el-table-column label="计划数量" width="100" align="right">
        <template #default="{ row }">{{ num(row.planQty) }}</template>
      </el-table-column>
      <el-table-column label="已完工" width="110" align="right">
        <template #default="{ row }">
          <span :class="{ done: row.status === 2 }">{{ num(row.doneQty) }}</span>
          <span v-if="row.planQty" class="pct">
            {{ Math.round((Number(row.doneQty || 0) / Number(row.planQty)) * 100) }}%
          </span>
        </template>
      </el-table-column>
      <el-table-column label="不良数" width="90" align="right">
        <template #default="{ row }">{{ num(row.ngQty) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="计划开工" width="160">
        <template #default="{ row }">{{ (row.planStart || '').slice(0, 16) || '-' }}</template>
      </el-table-column>
      <el-table-column label="计划完工" width="160">
        <template #default="{ row }">{{ (row.planEnd || '').slice(0, 16) || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="mes:order:report"><el-button link type="primary" :disabled="row.status === 2 || row.status === 3" @click="openReport(row)">报工</el-button></PermissionGate>
          <PermissionGate code="mes:order:stockin"><el-button v-if="row.status === 2" link type="success" @click="openStockIn(row)">入库</el-button></PermissionGate>
          <PermissionGate code="mes:order:edit"><el-button link type="primary" :disabled="row.status === 3" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="mes:order:remove"><el-button link type="danger" @click="onRemove(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <PermissionGate code="mes:order:report"><el-button size="small" :disabled="row.status === 2 || row.status === 3" @click="openReport(row)">报工</el-button></PermissionGate>
        <PermissionGate code="mes:order:stockin"><el-button v-if="row.status === 2" size="small" type="success" plain @click="openStockIn(row)">入库</el-button></PermissionGate>
        <PermissionGate code="mes:order:edit"><el-button size="small" :disabled="row.status === 3" @click="openEdit(row)">编辑</el-button></PermissionGate>
        <PermissionGate code="mes:order:remove"><el-button size="small" type="danger" plain @click="onRemove(row)">删除</el-button></PermissionGate>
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

    <AppDialog v-model="dialogVisible" :title="form.id ? '编辑工单' : '新建工单'" size="sm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="工单号">
          <el-input v-model="form.woNo" maxlength="40" placeholder="留空自动生成 WO+日期+序号" />
        </el-form-item>
        <el-form-item label="物料" prop="materialId">
          <el-select v-model="form.materialId" filterable placeholder="选择物料" style="width: 100%">
            <el-option v-for="m in materials" :key="m.id" :label="`${m.materialNo} ${m.materialName}`" :value="m.id as number" />
          </el-select>
        </el-form-item>
        <el-form-item label="计划数量" prop="planQty">
          <el-input-number v-model="form.planQty" :min="0.01" :precision="2" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="车间">
          <el-input v-model="form.workshop" maxlength="64" />
        </el-form-item>
        <el-form-item label="计划开工">
          <el-date-picker v-model="form.planStart" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="计划完工">
          <el-date-picker v-model="form.planEnd" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
      </template>
    </AppDialog>

    <AppDialog v-model="stockInVisible" title="完工入库" size="sm">
      <div v-if="current" class="report-head">
        <b>{{ current.woNo }}</b>
        <span>完工 {{ num(current.doneQty) }} / 已入库 {{ num(current.stockInQty) }}</span>
      </div>
      <el-form label-width="96px" style="margin-top:12px">
        <el-form-item label="入库仓库">
          <el-select v-model="stockInWarehouseId" placeholder="选择仓库" style="width: 100%">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.whName" :value="w.id as number" />
          </el-select>
        </el-form-item>
        <el-form-item label="批次号">
          <el-input v-model="stockInBatchNo" maxlength="40" placeholder="可留空" />
        </el-form-item>
      </el-form>
      <p class="hint">
        本次将入库 <b>{{ pendingQty }}</b>（完工 − 已入库）。入库后可在「库存查询」看到，流水来源记为 WORKORDER。
      </p>
      <template #footer>
        <el-button @click="stockInVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onStockIn">确认入库</el-button>
      </template>
    </AppDialog>

    <AppDialog v-model="reportVisible" title="报工" size="sm">
      <div v-if="current" class="report-head">
        <b>{{ current.woNo }}</b>
        <span>计划 {{ num(current.planQty) }} / 已完工 {{ num(current.doneQty) }}</span>
      </div>
      <el-form label-width="96px" style="margin-top:12px">
        <el-form-item label="本次完成">
          <el-input-number v-model="reportForm.doneQty" :min="0" :precision="2" :step="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="本次不良">
          <el-input-number v-model="reportForm.ngQty" :min="0" :precision="2" :step="1" style="width: 100%" />
        </el-form-item>
      </el-form>
      <p class="hint">累计完成不能超过计划量；报满后工单自动置为「已完工」。</p>
      <template #footer>
        <el-button @click="reportVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onReport">提交报工</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import {
  pageWorkorders, createWorkorder, updateWorkorder, reportWorkorder, removeWorkorder,
  stockInWorkorder, type Workorder
} from '@/api/mes'
import { pageMaterials, type Material } from '@/api/erp'
import { listWarehouses } from '@/api/stock'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()


const statusOptions = [
  { label: '待生产', value: 0 },
  { label: '生产中', value: 1 },
  { label: '已完工', value: 2 },
  { label: '已关闭', value: 3 }
]

const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const rows = ref<Workorder[]>([])
const total = ref(0)
const materials = ref<Material[]>([])
const dialogVisible = ref(false)
const reportVisible = ref(false)
const stockInVisible = ref(false)
const stockInWarehouseId = ref<number>()
const stockInBatchNo = ref('')
const warehouses = ref<any[]>([])
const formRef = ref<any>(null)
const current = ref<Workorder | null>(null)

const query = reactive<{ keyword?: string; status?: number; workshop?: string; pageNum: number; pageSize: number }>({
  keyword: '', status: undefined, workshop: '', pageNum: 1, pageSize: 10
})

const form = reactive<any>({
  id: undefined, woNo: '', materialId: undefined, planQty: 10,
  workshop: '', planStart: '', planEnd: ''
})

const reportForm = reactive<{ doneQty: number; ngQty: number }>({ doneQty: 0, ngQty: 0 })

const rules = {
  materialId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  planQty: [{ required: true, message: '请填写计划数量', trigger: 'blur' }]
}

function num(v: any) {
  return v === null || v === undefined ? '-' : v
}

function statusText(s?: number) {
  return statusOptions.find((x) => x.value === s)?.label || '-'
}

function statusTag(s?: number) {
  if (s === 2) return 'success'
  if (s === 1) return 'warning'
  if (s === 3) return 'info'
  return ''
}

async function loadMaterials() {
  try {
    const res: any = await pageMaterials({ pageNum: 1, pageSize: 200, status: 1 })
    materials.value = res?.records || res?.rows || []
  } catch {
    materials.value = []
  }
}

/** 移动端卡片字段：标题=工单号，状态=工单状态，摘要=车间/进度/日期 */
const columns = computed<ProColumn<Workorder>[]>(() => [
  { key: 'woNo', label: '工单号', card: 'title' },
  { key: 'workshop', label: '车间' },
  { key: 'planQty', label: '计划数量', kind: 'amount', formatter: (r) => String(num(r.planQty)) },
  {
    key: 'doneQty',
    label: '已完工',
    kind: 'amount',
    formatter: (r) => {
      const pct = r.planQty ? Math.round((Number(r.doneQty || 0) / Number(r.planQty)) * 100) : 0
      return `${num(r.doneQty)}（${pct}%）`
    }
  },
  { key: 'ngQty', label: '不良数', formatter: (r) => String(num(r.ngQty)) },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => statusText(r.status) },
  { key: 'planStart', label: '计划开工', kind: 'date', formatter: (r) => fmtTime(r.planStart) },
  { key: 'planEnd', label: '计划完工', kind: 'date', formatter: (r) => fmtTime(r.planEnd) },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

function fmtTime(v?: string | null) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : '—'
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await pageWorkorders(query as any)
    rows.value = res?.records || res?.rows || []
    total.value = res?.total || 0
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onReset() {
  query.keyword = ''
  query.status = undefined
  query.workshop = ''
  query.pageNum = 1
  load()
}

function onPageChange(p: number) {
  query.pageNum = p
  load()
}

function onSizeChange(s: number) {
  query.pageSize = s
  query.pageNum = 1
  load()
}

function resetForm() {
  Object.assign(form, {
    id: undefined, woNo: '', materialId: undefined, planQty: 10,
    workshop: '', planStart: '', planEnd: ''
  })
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
  if (!materials.value.length) loadMaterials()
}

function openEdit(row: Workorder) {
  resetForm()
  Object.assign(form, row)
  dialogVisible.value = true
  if (!materials.value.length) loadMaterials()
}

async function onSubmit() {
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  saving.value = true
  try {
    if (form.id) {
      await updateWorkorder(form.id, form)
      fb.ok('已保存')
    } else {
      await createWorkorder(form)
      fb.ok('已新建工单')
    }
    dialogVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function openReport(row: Workorder) {
  current.value = row
  reportForm.doneQty = 0
  reportForm.ngQty = 0
  reportVisible.value = true
}

async function onReport() {
  if (!current.value?.id) return
  if (reportForm.doneQty <= 0 && reportForm.ngQty <= 0) {
    fb.warn('请填写本次完成或不良数量')
    return
  }
  saving.value = true
  try {
    await reportWorkorder(current.value.id, reportForm.doneQty, reportForm.ngQty)
    fb.ok('报工已提交')
    reportVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '报工失败')
  } finally {
    saving.value = false
  }
}

function openStockIn(row: Workorder) {
  current.value = row
  stockInBatchNo.value = ''
  stockInWarehouseId.value = warehouses.value[0]?.id
  stockInVisible.value = true
  if (!warehouses.value.length) {
    listWarehouses().then((r: any) => (warehouses.value = r)).catch(() => (warehouses.value = []))
  }
}

const pendingQty = computed(() => {
  const c: any = current.value
  if (!c) return 0
  return Math.max(0, Number(c.doneQty || 0) - Number(c.stockInQty || 0))
})

async function onStockIn() {
  if (!current.value?.id) return
  if (!stockInWarehouseId.value) {
    fb.warn('请选择入库仓库')
    return
  }
  saving.value = true
  try {
    const qty: any = await stockInWorkorder(current.value.id, stockInWarehouseId.value, stockInBatchNo.value || undefined)
    fb.ok('已入库 ' + qty)
    stockInVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '入库失败')
  } finally {
    saving.value = false
  }
}

async function onRemove(row: Workorder) {
  const yes = await fb.confirmDanger(
    '删除工单',
    `确认删除「${row.woNo}」？已有报工记录的工单不能删除，请改为关闭。`,
    '删除'
  )
  if (!yes) return
  try {
    await removeWorkorder(row.id as number)
    fb.ok('已删除')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '删除失败')
  }
}

onMounted(() => {
  load()
  loadMaterials()
})
</script>

<style scoped>
.tip { font-size: 12.5px; color: var(--muted); margin-left: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
.pct { font-size: 11.5px; color: var(--muted); margin-left: 5px; }
.done { color: var(--success, #12b76a); font-weight: 600; }
.report-head { display: flex; justify-content: space-between; font-size: 13px; color: var(--ink-2); }
.hint { font-size: 12.5px; color: var(--muted); margin: 4px 0 0; }
</style>
