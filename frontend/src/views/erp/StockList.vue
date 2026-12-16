<template>
  <div class="page">
    <el-form :inline="true" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="物料编码 / 名称" clearable style="width: 190px" />
      </el-form-item>
      <el-form-item label="仓库">
        <el-select v-model="query.warehouseId" placeholder="全部" clearable style="width: 150px">
          <el-option v-for="w in warehouses" :key="w.id" :label="w.whName" :value="w.id as number" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-checkbox v-model="query.belowSafe">只看低于安全库存</el-checkbox>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="erp:stock:in"><el-button type="primary" @click="openIn">手工入库</el-button></PermissionGate>
      <el-button @click="colPref.open()">列设置</el-button>
      <PermissionGate code="erp:stock:out"><el-button @click="openOut">手工出库</el-button></PermissionGate>
      <span class="tip">入库会写一条流水，记录变动前后数量；库存低于安全库存标红</span>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有库存记录，可在「采购订单」里收货或点「手工入库」"
      row-key="id"
      @retry="load"
    >
      <el-table-column v-if="colPref.visible('materialNo')" prop="materialNo" label="物料编码" width="150" />
      <el-table-column v-if="colPref.visible('materialName')" prop="materialName" label="物料名称" min-width="170" show-overflow-tooltip />
      <el-table-column v-if="colPref.visible('spec')" prop="spec" label="规格" min-width="130" show-overflow-tooltip />
      <el-table-column v-if="colPref.visible('warehouseName')" prop="warehouseName" label="仓库" width="120" />
      <el-table-column v-if="colPref.visible('batchNo')" prop="batchNo" label="批次" width="130">
        <template #default="{ row }">{{ row.batchNo || '-' }}</template>
      </el-table-column>
      <el-table-column label="现存量" width="130" align="right">
        <template #default="{ row }">
          <span :class="{ warn: row.belowSafe }">{{ num(row.qty) }}</span>
          <span class="unit">{{ row.unit || '' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="安全库存" width="110" align="right">
        <template #default="{ row }">{{ num(row.safeStock) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.belowSafe" type="danger" size="small">低于安全库存</el-tag>
          <el-tag v-else type="success" size="small">正常</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openTxns(row)">流水</el-button>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <el-button size="small" @click="openTxns(row)">流水</el-button>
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

    <AppDialog v-model="inVisible" :title="mode === 'in' ? '手工入库' : '手工出库'" size="sm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="物料" prop="materialId">
          <el-select v-model="form.materialId" filterable placeholder="选择物料" style="width: 100%">
            <el-option v-for="m in materials" :key="m.id" :label="`${m.materialNo} ${m.materialName}`" :value="m.id as number" />
          </el-select>
        </el-form-item>
        <el-form-item label="仓库" prop="warehouseId">
          <el-select v-model="form.warehouseId" placeholder="选择仓库" style="width: 100%">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.whName" :value="w.id as number" />
          </el-select>
        </el-form-item>
        <el-form-item label="入库数量" v-if="colPref.visible('qty')" prop="qty">
          <el-input-number v-model="form.qty" :min="0.01" :precision="2" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="批次号">
          <el-input v-model="form.batchNo" maxlength="40" placeholder="可留空" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="inVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">{{ mode === 'in' ? '确认入库' : '确认出库' }}</el-button>
      </template>
    </AppDialog>

    <el-drawer v-model="txnVisible" title="库存流水" size="480px">
      <div v-if="current" class="txn-head">
        {{ current.materialName }} · {{ current.warehouseName }}
      </div>
      <el-timeline style="margin-top:14px">
        <el-timeline-item
          v-for="t in txns"
          :key="t.id"
          :timestamp="(t.txnTime || '').slice(0, 16)"
          :type="t.txnType === 1 ? 'success' : 'warning'"
        >
          <b>{{ t.txnType === 1 ? '入库' : '出库' }}</b>
          {{ num(t.qty) }}
          <span class="txn-flow">{{ num(t.beforeQty) }} → {{ num(t.afterQty) }}</span>
        </el-timeline-item>
        <el-timeline-item v-if="!txns.length" timestamp="">暂无流水</el-timeline-item>
      </el-timeline>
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
import PermissionGate from '@/components/PermissionGate.vue'
import { listWarehouses, pageStock, stockIn, stockOut, listStockTxns, type StockRow, type StockTxn, type Warehouse } from '@/api/stock'
import { pageMaterials, type Material } from '@/api/erp'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()


const colPref = useTablePref('stock', [
  { prop: 'materialNo', label: '物料编码' },  { prop: 'materialName', label: '物料名称' },  { prop: 'spec', label: '规格' },  { prop: 'warehouseName', label: '仓库' },  { prop: 'batchNo', label: '批次' },  { prop: 'qty', label: '现存量' },  { prop: 'safeStock', label: '安全库存' },  { prop: 'belowSafe', label: '状态' }
])

const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const rows = ref<StockRow[]>([])
const total = ref(0)
const warehouses = ref<Warehouse[]>([])
const materials = ref<Material[]>([])
const inVisible = ref(false)
const mode = ref<'in' | 'out'>('in')
const txnVisible = ref(false)
const txns = ref<StockTxn[]>([])
const current = ref<StockRow | null>(null)
const formRef = ref<any>(null)

const query = reactive<{ keyword?: string; warehouseId?: number; belowSafe: boolean; pageNum: number; pageSize: number }>({
  keyword: '', warehouseId: undefined, belowSafe: false, pageNum: 1, pageSize: 10
})

const form = reactive<any>({ materialId: undefined, warehouseId: undefined, qty: 10, batchNo: '', remark: '' })

const rules = {
  materialId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  warehouseId: [{ required: true, message: '请选择仓库', trigger: 'change' }],
  qty: [{ required: true, message: '请填写入库数量', trigger: 'blur' }]
}

function num(v: any) {
  return v === null || v === undefined ? '-' : v
}

async function loadBase() {
  try {
    warehouses.value = (await listWarehouses()) as any
  } catch {
    warehouses.value = []
  }
  try {
    const res: any = await pageMaterials({ pageNum: 1, pageSize: 200, status: 1 })
    materials.value = res?.records || res?.rows || []
  } catch {
    materials.value = []
  }
}

/** 移动端卡片字段：标题=物料名称，状态=库存预警，摘要=现存/安全库存/仓库 */
const columns = computed<ProColumn<StockRow>[]>(() => [
  { key: 'materialName', label: '物料名称', card: 'title' },
  { key: 'materialNo', label: '物料编码', kind: 'code', card: 'meta' },
  { key: 'spec', label: '规格' },
  { key: 'warehouseName', label: '仓库' },
  { key: 'batchNo', label: '批次', card: 'meta', formatter: (r) => r.batchNo || '—' },
  { key: 'qty', label: '现存量', kind: 'amount', formatter: (r) => String(num(r.qty)) },
  { key: 'safeStock', label: '安全库存', kind: 'amount', formatter: (r) => String(num(r.safeStock)) },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => (r.belowSafe ? '低于安全库存' : '正常') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await pageStock(query as any)
    rows.value = res?.rows || res?.records || []
    total.value = res?.total || 0
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onReset() {
  query.keyword = ''
  query.warehouseId = undefined
  query.belowSafe = false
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

function openOut() {
  mode.value = 'out'
  Object.assign(form, { materialId: undefined, warehouseId: warehouses.value[0]?.id, qty: 1, batchNo: '', remark: '' })
  inVisible.value = true
}

function openIn() {
  mode.value = 'in'
  Object.assign(form, { materialId: undefined, warehouseId: warehouses.value[0]?.id, qty: 10, batchNo: '', remark: '' })
  inVisible.value = true
}

async function onSubmit() {
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  saving.value = true
  try {
    if (mode.value === 'out') {
      await stockOut(form)
      fb.ok('出库成功')
    } else {
      await stockIn(form)
      fb.ok('入库成功')
    }
    inVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '入库失败')
  } finally {
    saving.value = false
  }
}

async function openTxns(row: StockRow) {
  current.value = row
  txnVisible.value = true
  try {
    txns.value = (await listStockTxns({ materialId: row.materialId, limit: 30 })) as any
  } catch {
    txns.value = []
  }
}

onMounted(() => {
  loadBase()
  load()
})
</script>

<style scoped>
.tip { font-size: 12.5px; color: var(--muted); margin-left: 8px; }
.pager { margin-top: 14px; justify-content: flex-end; }
.warn { color: #d92d20; font-weight: 600; }
.unit { font-size: 11.5px; color: var(--muted); margin-left: 3px; }
.txn-head { font-size: 13px; color: var(--ink-2); margin-bottom: 6px; }
.txn-flow { color: var(--muted); font-size: 12px; margin-left: 6px; }
</style>
