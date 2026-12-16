<template>
  <div class="page">
    <el-form :inline="true" class="filter">
      <el-form-item label="单据号">
        <el-input v-model="query.keyword" placeholder="销售单号" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="erp:sales:add"><el-button type="primary" @click="openCreate">新建销售单</el-button></PermissionGate>
      <el-button @click="colPref.open()">列设置</el-button>
      <span class="tip">发货后自动加库存并写流水，可回溯到销售单号</span>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有销售单，点右上「新建销售单」"
      row-key="id"
      @retry="load"
    >
      <el-table-column v-if="colPref.visible('orderNo')" prop="orderNo" label="销售单号" width="150" />
      <el-table-column label="客户" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">{{ customerName(row.customerId) }}</template>
      </el-table-column>
      <el-table-column label="金额(元)" width="130" align="right">
        <template #default="{ row }">{{ money(row.totalAmount) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="下单日期" width="140">
        <template #default="{ row }">{{ row.orderDate || '-' }}</template>
      </el-table-column>
      <el-table-column label="预计发货" width="120">
        <template #default="{ row }">{{ row.expectDate || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">明细</el-button>
          <PermissionGate code="erp:sales:edit">
            <el-button v-if="row.status === 0" link type="primary" @click="onSubmitDoc(row)">下达</el-button>
          </PermissionGate>
          <PermissionGate code="erp:sales:ship">
            <el-button v-if="row.status === 1 || row.status === 2" link type="primary" @click="openShip(row)">发货</el-button>
          </PermissionGate>
          <PermissionGate code="erp:sales:edit">
            <el-button v-if="row.status !== 3 && row.status !== 4" link type="danger" @click="onCancel(row)">取消</el-button>
          </PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">明细</el-button>
        <PermissionGate code="erp:sales:edit"><el-button v-if="row.status === 0" size="small" type="primary" plain @click="onSubmitDoc(row)">下达</el-button></PermissionGate>
        <PermissionGate code="erp:sales:ship"><el-button v-if="row.status === 1 || row.status === 2" size="small" type="primary" plain @click="openShip(row)">发货</el-button></PermissionGate>
        <PermissionGate code="erp:sales:edit"><el-button v-if="row.status !== 3 && row.status !== 4" size="small" type="danger" plain @click="onCancel(row)">取消</el-button></PermissionGate>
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

    <!-- 新建：单头 + 明细行 -->
    <AppDialog v-model="createVisible" title="新建销售单" size="lg">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="客户" prop="customerId">
              <el-select v-model="form.customerId" filterable placeholder="选择客户" style="width: 100%">
                <el-option v-for="s in suppliers" :key="s.id" :label="s.customerName" :value="s.id as number" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预计发货">
              <el-date-picker v-model="form.expectDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="lines-head">
        <b>销售明细</b>
        <el-button link type="primary" @click="addLine">+ 加一行</el-button>
      </div>
      <el-table :data="form.items" border size="small" style="width: 100%">
        <el-table-column label="物料" min-width="200">
          <template #default="{ row }">
            <el-select v-model="row.materialId" filterable placeholder="选择物料" size="small" style="width: 100%">
              <el-option v-for="m in materials" :key="m.id" :label="m.materialNo + ' ' + m.materialName" :value="m.id as number" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="140">
          <template #default="{ row }">
            <el-input-number v-model="row.qty" :min="0.01" :precision="2" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="单价(元)" width="130">
          <template #default="{ row }">
            <el-input-number v-model="row.price" :min="0" :precision="2" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="金额" width="130" align="right">
          <template #default="{ row }">{{ money((row.qty || 0) * (row.price || 0)) }}</template>
        </el-table-column>
        <el-table-column width="70" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeLine($index)">删</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="total-line">
        合计：<b>{{ money(totalAmount) }}</b>
        <span class="hint">金额由后端重算，前端仅预览</span>
      </div>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button :loading="saving" @click="onSave(false)">存草稿</el-button>
        <el-button type="primary" :loading="saving" @click="onSave(true)">保存并下达</el-button>
      </template>
    </AppDialog>

    <!-- 明细抽屉 -->
    <el-drawer v-model="detailVisible" title="销售明细" size="620px">
      <el-table :data="detailItems" border size="small">
        <el-table-column label="物料" min-width="180">
          <template #default="{ row }">{{ materialName(row.materialId) }}</template>
        </el-table-column>
        <el-table-column label="销售" width="90" align="right">
          <template #default="{ row }">{{ num(row.qty) }}</template>
        </el-table-column>
        <el-table-column label="已发" width="90" align="right">
          <template #default="{ row }">
            <span :class="{ full: row.shippedQty >= row.qty }">{{ num(row.shippedQty) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="单价" width="130" align="right">
          <template #default="{ row }">{{ num(row.price) }}</template>
        </el-table-column>
        <el-table-column label="金额" width="130" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
      </el-table>

      <AttachmentPanel v-if="current?.id" biz-type="erp_purchase" :biz-id="current.id" />
    </el-drawer>

    <!-- 发货 -->
    <AppDialog v-model="shipVisible" title="发货出库" size="md">
      <div class="recv-head">
        <b>{{ current?.orderNo }}</b>
        <el-select v-model="shipWarehouseId" placeholder="发货仓库" size="small" style="width: 160px">
          <el-option v-for="w in warehouses" :key="w.id" :label="w.whName" :value="w.id as number" />
        </el-select>
      </div>
      <el-table :data="shipLines" border size="small" style="margin-top:10px">
        <el-table-column label="物料" min-width="180">
          <template #default="{ row }">{{ materialName(row.materialId) }}</template>
        </el-table-column>
        <el-table-column label="未发" width="90" align="right">
          <template #default="{ row }">{{ num((row.qty || 0) - (row.shippedQty || 0)) }}</template>
        </el-table-column>
        <el-table-column label="本次发货" width="130">
          <template #default="{ row }">
            <el-input-number v-model="row.shipQty" :min="0" :precision="2" :max="(row.qty || 0) - (row.shippedQty || 0)" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="批次号" width="140">
          <template #default="{ row }">
            <el-input v-model="row.batchNo" size="small" maxlength="40" placeholder="可空" />
          </template>
        </el-table-column>
      </el-table>
      <p class="hint">发货后自动加库存并写流水；超收会被拒绝；收满自动置「已完成」。</p>
      <template #footer>
        <el-button @click="shipVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onShip">确认发货</el-button>
      </template>
    </AppDialog>
    <ColumnSetting :pref="colPref" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import PermissionGate from '@/components/PermissionGate.vue'
import {
  pageSales, listSalesItems, createSales,
  submitSales, cancelSales, shipSales,
  type Sales, type SalesItem
} from '@/api/sales'
import { pageMaterials, type Material } from '@/api/erp'
import { pageCustomers, type Customer } from '@/api/crm'
import { listWarehouses, type Warehouse } from '@/api/stock'
import { money } from '@/utils/format'
import AttachmentPanel from '@/components/AttachmentPanel.vue'
import ColumnSetting from '@/components/ColumnSetting.vue'
import { useTablePref } from '@/composables/useTablePref'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()


const colPref = useTablePref('purchase', [
  { prop: 'orderNo', label: '销售单号' },  { prop: 'totalAmount', label: '金额' },  { prop: 'status', label: '状态' },  { prop: 'orderDate', label: '下单日期' },  { prop: 'expectDate', label: '预计发货' }
])

const statusOptions = [
  { label: '草稿', value: 0 },
  { label: '待发货', value: 1 },
  { label: '部分发货', value: 2 },
  { label: '已完成', value: 3 },
  { label: '已取消', value: 4 }
]

const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const rows = ref<Sales[]>([])
const total = ref(0)
const suppliers = ref<Customer[]>([])
const materials = ref<Material[]>([])
const warehouses = ref<Warehouse[]>([])
const createVisible = ref(false)
const detailVisible = ref(false)
const shipVisible = ref(false)
const detailItems = ref<SalesItem[]>([])
const shipLines = ref<any[]>([])
const current = ref<Sales | null>(null)
const shipWarehouseId = ref<number>()
const formRef = ref<any>(null)

const query = reactive<{ keyword?: string; status?: number; pageNum: number; pageSize: number }>({
  keyword: '', status: undefined, pageNum: 1, pageSize: 10
})

const form = reactive<any>({ customerId: undefined, expectDate: '', items: [] as any[] })
const rules = { customerId: [{ required: true, message: '请选择客户', trigger: 'change' }] }

const totalAmount = computed(() =>
  (form.items || []).reduce((s: number, r: any) => s + (r.qty || 0) * (r.price || 0), 0)
)

function num(v: any) {
  return v === null || v === undefined ? '-' : v
}
function statusText(s?: number) {
  return statusOptions.find((x) => x.value === s)?.label || '-'
}
function statusTag(s?: number) {
  if (s === 3) return 'success'
  if (s === 2) return 'warning'
  if (s === 4) return 'info'
  if (s === 1) return 'primary'
  return ''
}
function customerName(id?: number) {
  const c = suppliers.value.find((x: any) => x.id === id)
  return (c as any)?.customerName || '-'
}
function materialName(id?: number) {
  const m = materials.value.find((x) => x.id === id)
  return m ? `${m.materialNo} ${m.materialName}` : '-'
}

async function loadBase() {
  try {
    const res: any = await pageCustomers({ pageNum: 1, pageSize: 300 })
    suppliers.value = res?.records || res?.rows || []
  } catch { suppliers.value = [] }
  try {
    const res: any = await pageMaterials({ pageNum: 1, pageSize: 300, status: 1 })
    materials.value = res?.records || res?.rows || []
  } catch { materials.value = [] }
  try { warehouses.value = (await listWarehouses()) as any } catch { warehouses.value = [] }
}

/** 移动端卡片字段：标题=销售单号，状态=状态标签，摘要=客户/金额/日期 */
const columns = computed<ProColumn<Sales>[]>(() => [
  { key: 'orderNo', label: '销售单号', card: 'title' },
  { key: 'customerId', label: '客户', formatter: (r) => customerName(r.customerId) },
  { key: 'totalAmount', label: '金额(元)', kind: 'amount', formatter: (r) => money(r.totalAmount) },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => statusText(r.status) },
  { key: 'orderDate', label: '下单日期', kind: 'date', formatter: (r) => (r.orderDate ? String(r.orderDate).slice(0, 10) : '—') },
  { key: 'expectDate', label: '预计发货', kind: 'date', formatter: (r) => (r.expectDate ? String(r.expectDate).slice(0, 10) : '—') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await pageSales(query as any)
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
  query.status = undefined
  query.pageNum = 1
  load()
}
function onPageChange(p: number) { query.pageNum = p; load() }
function onSizeChange(s: number) { query.pageSize = s; query.pageNum = 1; load() }

function openCreate() {
  form.customerId = undefined
  form.expectDate = ''
  form.items = [{ materialId: undefined, qty: 1, price: 0 }]
  createVisible.value = true
  if (!suppliers.value.length) loadBase()
}
function addLine() {
  form.items.push({ materialId: undefined, qty: 1, price: 0 })
}
function removeLine(i: number) {
  form.items.splice(i, 1)
}

async function onSave(submit: boolean) {
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  if (!form.items.length || form.items.some((r: any) => !r.materialId)) {
    fb.warn('请补全销售明细（每行都要选物料）')
    return
  }
  saving.value = true
  try {
    await createSales({
      customerId: form.customerId,
      expectDate: form.expectDate || null,
      submit,
      items: form.items.map((r: any) => ({ materialId: r.materialId, qty: r.qty, price: r.price }))
    })
    fb.ok(submit ? '已保存并下达' : '已存为草稿')
    createVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function openDetail(row: Sales) {
  current.value = row
  detailVisible.value = true
  try { detailItems.value = (await listSalesItems(row.id as number)) as any } catch { detailItems.value = [] }
}

async function onSubmitDoc(row: Sales) {
  try {
    await submitSales(row.id as number)
    fb.ok('已下达')
    load()
  } catch (e: any) { fb.fail(e?.message || '下达失败') }
}

async function onCancel(row: Sales) {
  const yes = await fb.confirmDanger('取消销售单', `确认取消「${row.orderNo}」？已有发货记录的单不能取消。`, '取消单据')
  if (!yes) return
  try {
    await cancelSales(row.id as number)
    fb.ok('已取消')
    load()
  } catch (e: any) { fb.fail(e?.message || '取消失败') }
}

async function openShip(row: Sales) {
  current.value = row
  shipWarehouseId.value = warehouses.value[0]?.id
  try {
    const items: any = await listSalesItems(row.id as number)
    shipLines.value = items.map((i: any) => ({ ...i, shipQty: 0, batchNo: '' }))
  } catch { shipLines.value = [] }
  shipVisible.value = true
  if (!warehouses.value.length) loadBase()
}

async function onShip() {
  const lines = shipLines.value
    .filter((r) => (r.shipQty || 0) > 0)
    .map((r) => ({ itemId: r.id, qty: r.shipQty, batchNo: r.batchNo || null }))
  if (!lines.length) {
    fb.warn('请填写本次发货数量')
    return
  }
  saving.value = true
  try {
    const st: any = await shipSales(current.value!.id as number, {
      warehouseId: shipWarehouseId.value,
      lines
    })
    fb.ok(st === 3 ? '已发完，单据已完成' : '发货成功（部分发货）')
    shipVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '发货失败')
  } finally {
    saving.value = false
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
.lines-head { display: flex; justify-content: space-between; align-items: center; margin: 6px 0 8px; font-size: 13px; }
.total-line { margin-top: 10px; font-size: 14px; }
.hint { font-size: 12.5px; color: var(--muted); margin-left: 8px; }
.recv-head { display: flex; justify-content: space-between; align-items: center; font-size: 13px; }
.full { color: #12b76a; font-weight: 600; }
</style>
