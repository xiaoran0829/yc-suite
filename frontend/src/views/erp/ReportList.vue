<template>
  <div class="page">
    <el-tabs v-model="tab">
      <el-tab-pane label="采购对账" name="purchase">
        <el-form :inline="true" class="filter">
          <el-form-item label="下单日期">
            <el-date-picker
              v-model="range"
              type="daterange"
              value-format="YYYY-MM-DD"
              start-placeholder="开始"
              end-placeholder="结束"
              style="width: 260px"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="loading" @click="loadPurchase">查询</el-button>
            <el-button @click="onResetPurchase">重置</el-button>
            <el-button @click="exportPurchase">导出 CSV</el-button>
          </el-form-item>
        </el-form>

        <div class="sum-bar">
          <span>供应商 <b>{{ purchaseRows.length }}</b> 家</span>
          <span>采购总额 <b>{{ money(totalAmount) }}</b></span>
          <span>已收货 <b class="ok">{{ money(sumReceived) }}</b></span>
          <span>未收 <b class="warn">{{ money(sumPending) }}</b></span>
        </div>

        <ProTable :rows="purchaseRows" :columns="purchaseColumns" :loading="loading" :error="purchaseError" show-summary :summary-method="purchaseSummaryRow" empty-text="没有采购汇总数据" row-key="supplierName" @retry="loadPurchase">
          <el-table-column prop="supplierName" label="供应商" min-width="220" show-overflow-tooltip />
          <el-table-column prop="docCount" label="单数" width="90" align="right" />
          <el-table-column label="采购总额" width="140" align="right">
            <template #default="{ row }">{{ money(row.totalAmount) }}</template>
          </el-table-column>
          <el-table-column label="已收货金额" width="130" align="right">
            <template #default="{ row }"><span class="ok">{{ money(row.receivedAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="未收金额" width="130" align="right">
            <template #default="{ row }"><span class="warn">{{ money(row.pendingAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="收货进度" width="150">
            <template #default="{ row }">
              <el-progress
                :percentage="percent(row.receivedAmount, row.totalAmount)"
                :stroke-width="10"
                :status="percent(row.receivedAmount, row.totalAmount) >= 100 ? 'success' : undefined"
              />
            </template>
          </el-table-column>
        </ProTable>
      </el-tab-pane>

      <el-tab-pane label="应收" name="receivable">
        <el-form :inline="true" class="filter">
          <el-form-item label="下单日期">
            <el-date-picker v-model="finRange" type="daterange" value-format="YYYY-MM-DD"
              start-placeholder="开始" end-placeholder="结束" style="width: 260px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="finLoading" @click="loadReceivable">查询</el-button>
          </el-form-item>
        </el-form>
        <div class="sum-bar">
          <span>客户 <b>{{ receivableRows.length }}</b> 家</span>
          <span>单据总额 <b>{{ money(sumOf(receivableRows, 'totalAmount')) }}</b></span>
          <span>已发金额 <b class="ok">{{ money(sumOf(receivableRows, 'settledAmount')) }}</b></span>
          <span>未收（应收） <b class="warn">{{ money(sumOf(receivableRows, 'openAmount')) }}</b></span>
        </div>
        <ProTable :rows="receivableRows" :columns="receivableColumns" :loading="finLoading" :error="finError" empty-text="没有应收数据" row-key="partyId" @retry="loadReceivable">
          <el-table-column prop="partyName" label="客户" min-width="220" show-overflow-tooltip />
          <el-table-column prop="docCount" label="单据数" width="90" align="right" />
          <el-table-column label="单据总额" width="140" align="right">
            <template #default="{ row }">{{ money(row.totalAmount) }}</template>
          </el-table-column>
          <el-table-column label="已发金额" width="130" align="right">
            <template #default="{ row }"><span class="ok">{{ money(row.settledAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="应收余额" width="140" align="right">
            <template #default="{ row }"><span class="warn">{{ money(row.openAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="已收款" width="130" align="right">
            <template #default="{ row }"><span class="ok">{{ money(row.paidAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="实收余额" width="140" align="right">
            <template #default="{ row }">
              <b :class="{ warn: Number(row.actualOpenAmount) > 0 }">{{ money(row.actualOpenAmount) }}</b>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <PermissionGate code="erp:payment:receive"><el-button link type="primary" @click="openPay(row, 'RECEIVE')">登记收款</el-button></PermissionGate>
            </template>
          </el-table-column>
        
      <template #actions="{ row }">
        <PermissionGate code="erp:payment:receive"><el-button size="small" @click="openPay(row, 'RECEIVE')">登记收款</el-button></PermissionGate>
      </template>
    </ProTable>
      </el-tab-pane>

      <el-tab-pane label="应付" name="payable">
        <el-form :inline="true" class="filter">
          <el-form-item label="下单日期">
            <el-date-picker v-model="finRange" type="daterange" value-format="YYYY-MM-DD"
              start-placeholder="开始" end-placeholder="结束" style="width: 260px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="finLoading" @click="loadPayable">查询</el-button>
          </el-form-item>
        </el-form>
        <div class="sum-bar">
          <span>供应商 <b>{{ payableRows.length }}</b> 家</span>
          <span>采购总额 <b>{{ money(sumOf(payableRows, 'totalAmount')) }}</b></span>
          <span>已收金额 <b class="ok">{{ money(sumOf(payableRows, 'settledAmount')) }}</b></span>
          <span>未付（应付） <b class="warn">{{ money(sumOf(payableRows, 'openAmount')) }}</b></span>
        </div>
        <ProTable :rows="payableRows" :columns="payableColumns" :loading="finLoading" :error="finError" empty-text="没有应付数据" row-key="partyId" @retry="loadPayable">
          <el-table-column prop="partyName" label="供应商" min-width="220" show-overflow-tooltip />
          <el-table-column prop="docCount" label="单数" width="90" align="right" />
          <el-table-column label="采购总额" width="140" align="right">
            <template #default="{ row }">{{ money(row.totalAmount) }}</template>
          </el-table-column>
          <el-table-column label="已收金额" width="130" align="right">
            <template #default="{ row }"><span class="ok">{{ money(row.settledAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="应付余额" width="140" align="right">
            <template #default="{ row }"><span class="warn">{{ money(row.openAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="已付款" width="130" align="right">
            <template #default="{ row }"><span class="ok">{{ money(row.paidAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="实付余额" width="140" align="right">
            <template #default="{ row }">
              <b :class="{ warn: Number(row.actualOpenAmount) > 0 }">{{ money(row.actualOpenAmount) }}</b>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <PermissionGate code="erp:payment:pay"><el-button link type="primary" @click="openPay(row, 'PAY')">登记付款</el-button></PermissionGate>
            </template>
          </el-table-column>
        
      <template #actions="{ row }">
        <PermissionGate code="erp:payment:pay"><el-button size="small" @click="openPay(row, 'PAY')">登记付款</el-button></PermissionGate>
      </template>
    </ProTable>
      </el-tab-pane>

      <el-tab-pane label="收付款流水" name="payments">
        <el-form :inline="true" class="filter">
          <el-form-item label="类型">
            <el-select v-model="payType" placeholder="全部" clearable style="width: 130px" @change="loadPayments">
              <el-option label="收款" value="RECEIVE" />
              <el-option label="付款" value="PAY" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="payLoading" @click="loadPayments">刷新</el-button>
          </el-form-item>
        </el-form>
        <ProTable :rows="paymentRows" :columns="paymentColumns" :loading="payLoading" :error="payError" empty-text="没有收付款流水" row-key="id" @retry="loadPayments">
          <el-table-column prop="payNo" label="单号" width="150" />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">
              <el-tag :type="row.payType === 'RECEIVE' ? 'success' : 'warning'" size="small">
                {{ row.payType === 'RECEIVE' ? '收款' : '付款' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="130" align="right">
            <template #default="{ row }">{{ money(row.amount) }}</template>
          </el-table-column>
          <el-table-column prop="payDate" label="日期" width="140" />
          <el-table-column prop="method" label="方式" width="120" />
          <el-table-column prop="reference" label="流水号" min-width="160" show-overflow-tooltip />
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <el-button link type="danger" @click="onRemovePayment(row)">撤销</el-button>
            </template>
          </el-table-column>
        
      <template #actions="{ row }">
        <el-button size="small" type="danger" plain @click="onRemovePayment(row)">撤销</el-button>
      </template>
    </ProTable>
      </el-tab-pane>

      <el-tab-pane label="库存周转" name="turnover">
        <el-form :inline="true" class="filter">
          <el-form-item label="统计区间">
            <el-select v-model="days" style="width: 140px" @change="loadTurnover">
              <el-option label="近 7 天" :value="7" />
              <el-option label="近 30 天" :value="30" />
              <el-option label="近 90 天" :value="90" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="loading" @click="loadTurnover">刷新</el-button>
            <el-button @click="exportTurnover">导出 CSV</el-button>
          </el-form-item>
        </el-form>

        <ProTable :rows="turnoverRows" :columns="turnoverColumns" :loading="loading" :error="turnError" empty-text="没有库存周转数据" row-key="materialNo" @retry="loadTurnover">
          <el-table-column prop="materialNo" label="物料编码" width="150" />
          <el-table-column prop="materialName" label="物料名称" min-width="170" show-overflow-tooltip />
          <el-table-column label="期末库存" width="120" align="right">
            <template #default="{ row }">
              <span :class="{ warn: row.belowSafe }">{{ num(row.stockQty) }}</span>
              <span class="unit">{{ row.unit || '' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="期间入库" width="110" align="right">
            <template #default="{ row }">{{ num(row.inQty) }}</template>
          </el-table-column>
          <el-table-column label="期间出库" width="110" align="right">
            <template #default="{ row }">{{ num(row.outQty) }}</template>
          </el-table-column>
          <el-table-column label="日均出库" width="110" align="right">
            <template #default="{ row }">{{ num(row.dailyOut) }}</template>
          </el-table-column>
          <el-table-column label="周转天数" width="120" align="right">
            <template #default="{ row }">
              <span v-if="row.turnoverDays === null || row.turnoverDays === undefined">—</span>
              <span v-else :class="{ warn: row.turnoverDays < 7 }">{{ row.turnoverDays }} 天</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.belowSafe" type="danger" size="small">低于安全库存</el-tag>
              <el-tag v-else-if="row.turnoverDays !== null && row.turnoverDays < 7" type="warning" size="small">周转偏快</el-tag>
              <el-tag v-else type="info" size="small">正常</el-tag>
            </template>
          </el-table-column>
        </ProTable>
        <p class="hint">
          周转天数 = 期末库存 ÷ 日均出库；无出库的物料显示「—」（不用 0 或无穷大冒充）。
          周转天数 &lt; 7 天标黄，意味着快断货。
        </p>
      </el-tab-pane>
    </el-tabs>

    <AppDialog v-model="payVisible" :title="payForm.payType === 'RECEIVE' ? '登记收款' : '登记付款'" size="sm">
      <div class="pay-head">{{ payForm.partyName }}</div>
      <el-form label-width="96px" style="margin-top:10px">
        <el-form-item label="金额">
          <el-input-number v-model="payForm.amount" :min="0.01" :precision="2" :step="1000" style="width: 100%" />
        </el-form-item>
        <el-form-item label="日期">
          <el-date-picker v-model="payForm.payDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="方式">
          <el-select v-model="payForm.method" style="width: 100%">
            <el-option label="银行转账" value="银行转账" />
            <el-option label="现金" value="现金" />
            <el-option label="承兑汇票" value="承兑汇票" />
            <el-option label="其他" value="其他" />
          </el-select>
        </el-form-item>
        <el-form-item label="流水号">
          <el-input v-model="payForm.reference" maxlength="128" placeholder="银行流水/凭证号，可空" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="payForm.remark" type="textarea" :rows="2" maxlength="200" />
        </el-form-item>
      </el-form>
      <p class="hint">登记后会出现在「收付款流水」，应收/应付的实收余额同步更新。</p>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="paySaving" @click="onSavePayment">确认登记</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import PermissionGate from '@/components/PermissionGate.vue'
import type { ProColumn } from '@/components/pro/table-width'
import { purchaseSummary, stockTurnover, receivable, payable, pagePayments, createPayment, removePayment, type PurchaseSummaryRow, type StockTurnoverRow, type FinanceRow, type ErpPayment } from '@/api/report'
import { money } from '@/utils/format'
import { useFeedback } from '@/composables/useFeedback'

import { download } from '@/api/request'

const fb = useFeedback()

const tab = ref('purchase')
const loading = ref(false)
const purchaseError = ref('')
const finError = ref('')
const payError = ref('')
const turnError = ref('')
const range = ref<[string, string] | undefined>()
const purchaseRows = ref<PurchaseSummaryRow[]>([])
const turnoverRows = ref<StockTurnoverRow[]>([])
const days = ref(30)
const finRange = ref<[string, string] | undefined>()
const finLoading = ref(false)
const receivableRows = ref<FinanceRow[]>([])
const payableRows = ref<FinanceRow[]>([])

/** 经营报表各表的移动端卡片列 */
const purchaseColumns = computed<ProColumn<PurchaseSummaryRow>[]>(() => [
  { key: 'supplierName', label: '供应商', card: 'title' },
  { key: 'docCount', label: '单数', card: 'meta', formatter: (r) => String(r.docCount ?? 0) },
  { key: 'totalAmount', label: '采购总额', kind: 'amount', formatter: (r) => money(r.totalAmount) },
  { key: 'receivedAmount', label: '已收货金额', kind: 'amount', formatter: (r) => money(r.receivedAmount) },
  { key: 'pendingAmount', label: '未收金额', kind: 'amount', formatter: (r) => money(r.pendingAmount) },
  { key: 'progress', label: '收货进度', kind: 'status', formatter: (r) => `${percent(r.receivedAmount, r.totalAmount)}%` }
])
const receivableColumns = computed<ProColumn<FinanceRow>[]>(() => [
  { key: 'partyName', label: '客户', card: 'title' },
  { key: 'docCount', label: '单据数', formatter: (r) => String(r.docCount ?? 0) },
  { key: 'totalAmount', label: '单据总额', kind: 'amount', formatter: (r) => money(r.totalAmount) },
  { key: 'settledAmount', label: '已发金额', kind: 'amount', formatter: (r) => money(r.settledAmount) },
  { key: 'openAmount', label: '应收余额', kind: 'amount', formatter: (r) => money(r.openAmount) },
  { key: 'paidAmount', label: '已收款', kind: 'amount', formatter: (r) => money(r.paidAmount) },
  { key: 'actualOpenAmount', label: '实收余额', kind: 'status', formatter: (r) => money(r.actualOpenAmount) },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])
const payableColumns = computed<ProColumn<FinanceRow>[]>(() => [
  { key: 'partyName', label: '供应商', card: 'title' },
  { key: 'docCount', label: '单数', formatter: (r) => String(r.docCount ?? 0) },
  { key: 'totalAmount', label: '采购总额', kind: 'amount', formatter: (r) => money(r.totalAmount) },
  { key: 'settledAmount', label: '已收金额', kind: 'amount', formatter: (r) => money(r.settledAmount) },
  { key: 'openAmount', label: '应付余额', kind: 'amount', formatter: (r) => money(r.openAmount) },
  { key: 'paidAmount', label: '已付款', kind: 'amount', formatter: (r) => money(r.paidAmount) },
  { key: 'actualOpenAmount', label: '实付余额', kind: 'status', formatter: (r) => money(r.actualOpenAmount) },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])
const paymentColumns = computed<ProColumn<ErpPayment>[]>(() => [
  { key: 'payNo', label: '单号', card: 'title' },
  { key: 'payType', label: '类型', kind: 'status', formatter: (r) => (r.payType === 'RECEIVE' ? '收款' : '付款') },
  { key: 'amount', label: '金额', kind: 'amount', formatter: (r) => money(r.amount) },
  { key: 'payDate', label: '日期', kind: 'date', formatter: (r) => (r.payDate ? String(r.payDate).slice(0, 10) : '—') },
  { key: 'method', label: '方式' },
  { key: 'reference', label: '流水号' },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])
const turnoverColumns = computed<ProColumn<StockTurnoverRow>[]>(() => [
  { key: 'materialName', label: '物料名称', card: 'title' },
  { key: 'materialNo', label: '物料编码', kind: 'code', card: 'meta' },
  { key: 'stockQty', label: '期末库存', kind: 'amount', formatter: (r) => `${num(r.stockQty)}${r.unit || ''}` },
  { key: 'inQty', label: '期间入库', kind: 'amount', formatter: (r) => String(num(r.inQty)) },
  { key: 'outQty', label: '期间出库', kind: 'amount', formatter: (r) => String(num(r.outQty)) },
  { key: 'dailyOut', label: '日均出库', kind: 'amount', formatter: (r) => String(num(r.dailyOut)) },
  { key: 'turnoverDays', label: '周转天数', formatter: (r) => (r.turnoverDays == null ? '—' : `${r.turnoverDays} 天`) },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => (r.belowSafe ? '低于安全库存' : (r.turnoverDays != null && r.turnoverDays < 7 ? '周转偏快' : '正常')) }
])

function sumOf(rows: any[], key: string) {
  return rows.reduce((s, r) => s + Number(r[key] || 0), 0)
}

async function loadReceivable() {
  finLoading.value = true
  finError.value = ''
  try {
    receivableRows.value = (await receivable({ from: finRange.value?.[0], to: finRange.value?.[1] })) as any
  } catch (e) {
    receivableRows.value = []
    finError.value = (e as Error)?.message || '加载失败'
  } finally {
    finLoading.value = false
  }
}

// ---------- 收付款登记 ----------
const payVisible = ref(false)
const paySaving = ref(false)
const payLoading = ref(false)
const payType = ref<string>()
const paymentRows = ref<ErpPayment[]>([])
const payForm = ref<any>({ payType: 'RECEIVE', partyId: undefined, partyName: '', amount: 0, payDate: '', method: '银行转账', reference: '', remark: '' })

function openPay(row: FinanceRow, type: 'RECEIVE' | 'PAY') {
  payForm.value = {
    payType: type,
    partyId: row.partyId,
    partyName: row.partyName,
    amount: Math.max(0, Number(row.actualOpenAmount || row.openAmount || 0)),
    payDate: new Date().toISOString().slice(0, 10),
    method: '银行转账',
    reference: '',
    remark: ''
  }
  payVisible.value = true
}

async function onSavePayment() {
  if (!payForm.value.amount || payForm.value.amount <= 0) {
    fb.warn('请填写金额')
    return
  }
  paySaving.value = true
  try {
    await createPayment(payForm.value)
    fb.ok('已登记')
    payVisible.value = false
    loadReceivable()
    loadPayable()
    loadPayments()
  } catch (e: any) {
    fb.fail(e?.message || '登记失败')
  } finally {
    paySaving.value = false
  }
}

async function loadPayments() {
  payLoading.value = true
  payError.value = ''
  try {
    const res: any = await pagePayments({ payType: payType.value, pageNum: 1, pageSize: 50 })
    paymentRows.value = res?.rows || []
  } catch (e) {
    paymentRows.value = []
    payError.value = (e as Error)?.message || '加载失败'
  } finally {
    payLoading.value = false
  }
}

async function onRemovePayment(row: ErpPayment) {
  const yes = await fb.confirmDanger('撤销记录', `确认撤销「${row.payNo}」（${row.amount}）？撤销后实收余额会重新变大。`, '撤销')
  if (!yes) return
  try {
    await removePayment(row.id as number)
    fb.ok('已撤销')
    loadPayments()
    loadReceivable()
    loadPayable()
  } catch (e: any) {
    fb.fail(e?.message || '撤销失败')
  }
}

async function loadPayable() {
  finLoading.value = true
  finError.value = ''
  try {
    payableRows.value = (await payable({ from: finRange.value?.[0], to: finRange.value?.[1] })) as any
  } catch (e) {
    payableRows.value = []
    finError.value = (e as Error)?.message || '加载失败'
  } finally {
    finLoading.value = false
  }
}

const totalAmount = computed(() => purchaseRows.value.reduce((s, r) => s + Number(r.totalAmount || 0), 0))
const sumReceived = computed(() => purchaseRows.value.reduce((s, r) => s + Number(r.receivedAmount || 0), 0))
const sumPending = computed(() => purchaseRows.value.reduce((s, r) => s + Number(r.pendingAmount || 0), 0))

function num(v: any) {
  return v === null || v === undefined ? '-' : v
}
function percent(a?: number, b?: number) {
  const bb = Number(b || 0)
  if (!bb) return 0
  return Math.min(100, Math.round((Number(a || 0) / bb) * 100))
}
function purchaseSummaryRow({ columns, data }: any) {
  const sums: string[] = []
  columns.forEach((col: any, i: number) => {
    if (i === 0) { sums[i] = '合计'; return }
    if (col.property === 'docCount') {
      sums[i] = String(data.reduce((s: number, r: any) => s + Number(r.docCount || 0), 0))
      return
    }
    sums[i] = ''
  })
  return sums
}

async function loadPurchase() {
  loading.value = true
  purchaseError.value = ''
  try {
    purchaseRows.value = (await purchaseSummary({
      from: range.value?.[0] || undefined,
      to: range.value?.[1] || undefined
    })) as any
  } catch (e) {
    purchaseRows.value = []
    purchaseError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onResetPurchase() {
  range.value = undefined
  loadPurchase()
}

async function loadTurnover() {
  loading.value = true
  turnError.value = ''
  try {
    turnoverRows.value = (await stockTurnover(days.value)) as any
  } catch (e) {
    turnoverRows.value = []
    turnError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function exportPurchase() {
  download('/erp/reports/purchase-summary/export', {
    from: range.value?.[0] || undefined,
    to: range.value?.[1] || undefined
  }, '采购对账.csv')
}

function exportTurnover() {
  download('/erp/reports/stock-turnover/export', { days: days.value }, '库存周转.csv')
}

onMounted(() => {
  loadPurchase()
  loadTurnover()
  loadReceivable()
  loadPayable()
  loadPayments()
})
</script>

<style scoped>
.sum-bar {
  display: flex; gap: 26px; padding: 10px 14px; margin-bottom: 12px;
  background: #f8fafc; border: 1px solid var(--line); border-radius: 10px; font-size: 13px;
}
.sum-bar b { font-size: 15px; }
.ok { color: #12b76a; }
.warn { color: #d92d20; }
.unit { font-size: 11.5px; color: var(--muted); margin-left: 3px; }
.hint { font-size: 12.5px; color: var(--muted); margin-top: 10px; }
</style>
