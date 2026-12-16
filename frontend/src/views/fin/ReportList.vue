<template>
  <div class="page">
    <div class="bar">
      <div class="left">
        <span class="lbl">会计期间</span>
        <el-date-picker v-model="period" type="month" value-format="YYYY-MM" style="width: 140px" @change="loadAll" />
        <el-button @click="loadAll">刷新</el-button>
        <el-tag v-if="bs?.totals" :type="bs.totals.balanced ? 'success' : 'danger'" size="small">
          {{ bs.totals.balanced ? '资产负债表平衡' : '资产负债表不平' }}
        </el-tag>
      </div>
      <el-button @click="exportCsv">导出当前表</el-button>
    </div>

    <el-tabs v-model="tab">
      <!-- 资产负债表 -->
      <el-tab-pane label="资产负债表" name="bs">
        <div class="sheet" v-loading="loading">
          <div class="head">
            <h3>资产负债表</h3>
            <div class="sub">编制单位：慧淞信息技术　　期间：{{ period }}　　单位：元</div>
          </div>
          <div class="two-col">
            <table class="rt">
              <thead>
                <tr><th class="nm">资产</th><th class="amt">期末余额</th></tr>
              </thead>
              <tbody>
                <tr v-for="(r, i) in bs?.assets || []" :key="'a' + i" :class="{ bold: r.bold }">
                  <td>{{ r.name }}</td>
                  <td class="amt">{{ money(r.amount) }}</td><td class="amt">{{ money(r.ytdAmount) }}</td>
                </tr>
                <tr class="total">
                  <td>资产总计</td>
                  <td class="amt">{{ money(bs?.totals?.totalAssets) }}</td>
                </tr>
              </tbody>
            </table>

            <table class="rt">
              <thead>
                <tr><th class="nm">负债和所有者权益</th><th class="amt">期末余额</th></tr>
              </thead>
              <tbody>
                <tr v-for="(r, i) in bs?.liabilities || []" :key="'l' + i" :class="{ bold: r.bold }">
                  <td>{{ r.name }}</td>
                  <td class="amt">{{ money(r.amount) }}</td>
                </tr>
                <tr class="gap"><td colspan="2"></td></tr>
                <tr v-for="(r, i) in bs?.equity || []" :key="'e' + i" :class="{ bold: r.bold }">
                  <td>{{ r.name }}</td>
                  <td class="amt">{{ money(r.amount) }}</td>
                </tr>
                <tr class="total">
                  <td>负债和所有者权益总计</td>
                  <td class="amt">{{ money(bs?.totals?.totalLiabAndEquity) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </el-tab-pane>

      <!-- 利润表 -->
      <el-tab-pane label="利润表" name="is">
        <div class="sheet" v-loading="loading">
          <div class="head">
            <h3>利润表</h3>
            <div class="sub">编制单位：慧淞信息技术　　期间：{{ period }}　　单位：元</div>
          </div>
          <table class="rt full">
            <thead>
              <tr><th class="nm">项目</th><th class="amt">本期金额</th><th class="amt">本年累计</th></tr>
            </thead>
            <tbody>
              <tr v-for="(r, i) in inc?.items || []" :key="'i' + i" :class="{ bold: r.bold }">
                <td>{{ r.name }}</td>
                <td class="amt">{{ money(r.amount) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </el-tab-pane>

      <!-- 科目余额表 -->
      <el-tab-pane label="科目余额表" name="tb">
        <ProTable :rows="tbRows" :columns="tbColumns" :loading="loading" :error="reportError" max-height="620" empty-text="没有科目余额数据" row-key="code" @retry="loadAll">
          <el-table-column prop="code" label="科目编码" width="110" />
          <el-table-column prop="name" label="科目名称" min-width="180" />
          <el-table-column label="类别" width="100">
            <template #default="{ row }">{{ CAT[row.category] || row.category }}</template>
          </el-table-column>
          <el-table-column label="期初余额" width="140" align="right">
            <template #default="{ row }">{{ money(row.opening) }}</template>
          </el-table-column>
          <el-table-column label="本期借方" width="140" align="right">
            <template #default="{ row }">{{ money(row.debit) }}</template>
          </el-table-column>
          <el-table-column label="本期贷方" width="140" align="right">
            <template #default="{ row }">{{ money(row.credit) }}</template>
          </el-table-column>
          <el-table-column label="期末余额" width="140" align="right">
            <template #default="{ row }">
              <b>{{ money(row.closing) }}</b>
            </template>
          </el-table-column>
        </ProTable>
      </el-tab-pane>
      <!-- 现金流量表 -->
      <el-tab-pane label="现金流量表" name="cf">
        <div class="sheet" v-loading="loading">
          <div class="head">
            <h3>现金流量表</h3>
            <div class="sub">编制单位：慧淞信息技术　　期间：{{ period }}　　单位：元</div>
          </div>
          <table class="rt full">
            <thead>
              <tr><th class="nm">项目</th><th class="amt">本期金额</th></tr>
            </thead>
            <tbody>
              <template v-for="sec in [cf?.operating, cf?.investing, cf?.financing]" :key="sec?.title || Math.random()">
                <tr v-if="sec" class="bold"><td>{{ sec.title }}</td><td class="amt"></td></tr>
                <tr v-for="(r, i) in sec?.rows || []" :key="(sec?.title || '') + i">
                  <td>　{{ r.name }}</td>
                  <td class="amt">{{ money(r.amount) }}</td>
                </tr>
                <tr v-if="sec">
                  <td>　{{ (sec.title || '').slice(2) }}产生的现金流量净额</td>
                  <td class="amt"><b>{{ money(sec.net) }}</b></td>
                </tr>
              </template>
              <tr class="total">
                <td>四、现金及现金等价物净增加额</td>
                <td class="amt">{{ money(cf?.totals?.netIncrease) }}</td>
              </tr>
              <tr><td>加：期初现金余额</td><td class="amt">{{ money(cf?.totals?.openingCash) }}</td></tr>
              <tr class="total">
                <td>五、期末现金余额</td>
                <td class="amt">{{ money(cf?.totals?.closingCash) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </el-tab-pane>

      <!-- 总账 -->
      <el-tab-pane label="总账" name="gl">
        <ProTable :rows="glRows" :columns="glColumns" :loading="loading" :error="reportError" max-height="620" empty-text="没有总账数据" row-key="code" @retry="loadAll">
          <el-table-column prop="code" label="科目编码" width="110" />
          <el-table-column prop="name" label="科目名称" min-width="180" />
          <el-table-column label="类别" width="100">
            <template #default="{ row }">{{ CAT[row.category] || row.category }}</template>
          </el-table-column>
          <el-table-column label="期初余额" width="140" align="right">
            <template #default="{ row }">{{ money(row.opening) }}</template>
          </el-table-column>
          <el-table-column label="本期借方" width="140" align="right">
            <template #default="{ row }">{{ money(row.debit) }}</template>
          </el-table-column>
          <el-table-column label="本期贷方" width="140" align="right">
            <template #default="{ row }">{{ money(row.credit) }}</template>
          </el-table-column>
          <el-table-column label="期末余额" width="140" align="right">
            <template #default="{ row }"><b>{{ money(row.closing) }}</b></template>
          </el-table-column>
        </ProTable>
      </el-tab-pane>

      <!-- 明细账 -->
      <el-tab-pane label="明细账" name="led">
        <div class="bar">
          <div class="left">
            <el-select v-model="ledSubject" filterable placeholder="选科目" style="width: 220px" @change="loadLedger">
              <el-option v-for="r in tbRows" :key="r.code" :label="r.code + ' ' + r.name" :value="r.code" />
            </el-select>
            <span class="lbl">期间</span>
            <el-date-picker v-model="ledFrom" type="month" value-format="YYYY-MM" style="width: 130px" />
            <span class="lbl">至</span>
            <el-date-picker v-model="ledTo" type="month" value-format="YYYY-MM" style="width: 130px" />
            <el-button @click="loadLedger">查询</el-button>
          </div>
        </div>
        <div v-if="ledRows.length" class="led-open">期初余额：<b>{{ money(ledOpening) }}</b></div>
        <ProTable :rows="ledRows" :columns="ledColumns" :loading="ledLoading" :error="ledError" max-height="580" empty-text="该科目期间内没有明细" row-key="voucherNo" @retry="loadLedger">
          <el-table-column prop="voucherDate" label="日期" width="110" />
          <el-table-column prop="voucherNo" label="凭证号" width="150" />
          <el-table-column prop="summary" label="摘要" min-width="240" show-overflow-tooltip />
          <el-table-column label="借方" width="140" align="right">
            <template #default="{ row }">{{ row.debit != null ? money(row.debit) : '' }}</template>
          </el-table-column>
          <el-table-column label="贷方" width="140" align="right">
            <template #default="{ row }">{{ row.credit != null ? money(row.credit) : '' }}</template>
          </el-table-column>
          <el-table-column label="余额" width="150" align="right">
            <template #default="{ row }"><b>{{ money(row.balance) }}</b></template>
          </el-table-column>
        </ProTable>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import {
  trialBalance, balanceSheet, incomeStatement, cashFlow, detailLedger, generalLedger,
  type TrialBalanceRow, type BalanceSheet, type IncomeStatement, type CashFlow, type LedgerRow, type GeneralLedgerRow
} from '@/api/fin-report'
import { useFeedback } from '@/composables/useFeedback'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'

const fb = useFeedback()
const loading = ref(false)
const tab = ref('bs')
const period = ref(new Date().toISOString().slice(0, 7))
const tbRows = ref<TrialBalanceRow[]>([])
const bs = ref<BalanceSheet>()
const inc = ref<IncomeStatement>()
const cf = ref<CashFlow>()
const ledRows = ref<LedgerRow[]>([])
const glRows = ref<GeneralLedgerRow[]>([])
const ledLoading = ref(false)
const reportError = ref('')
const ledError = ref('')
const ledSubject = ref('100201')
const ledFrom = ref(period.value)
const ledTo = ref(period.value)

/** 报表三张表的移动端卡片列 */
const tbColumns = computed<ProColumn<TrialBalanceRow>[]>(() => [
  { key: 'name', label: '科目名称', card: 'title' },
  { key: 'code', label: '科目编码', kind: 'code', card: 'meta' },
  { key: 'category', label: '类别', formatter: (r) => CAT[r.category] || r.category || '—' },
  { key: 'opening', label: '期初余额', kind: 'amount', formatter: (r) => money(r.opening) },
  { key: 'debit', label: '本期借方', kind: 'amount', formatter: (r) => money(r.debit) },
  { key: 'credit', label: '本期贷方', kind: 'amount', formatter: (r) => money(r.credit) },
  { key: 'closing', label: '期末余额', kind: 'amount', formatter: (r) => money(r.closing) }
])
const glColumns = computed<ProColumn<GeneralLedgerRow>[]>(() => [
  { key: 'name', label: '科目名称', card: 'title' },
  { key: 'code', label: '科目编码', kind: 'code', card: 'meta' },
  { key: 'category', label: '类别', formatter: (r) => CAT[r.category] || r.category || '—' },
  { key: 'opening', label: '期初余额', kind: 'amount', formatter: (r) => money(r.opening) },
  { key: 'debit', label: '本期借方', kind: 'amount', formatter: (r) => money(r.debit) },
  { key: 'credit', label: '本期贷方', kind: 'amount', formatter: (r) => money(r.credit) },
  { key: 'closing', label: '期末余额', kind: 'amount', formatter: (r) => money(r.closing) }
])
const ledColumns = computed<ProColumn<LedgerRow>[]>(() => [
  { key: 'summary', label: '摘要', card: 'title' },
  { key: 'voucherNo', label: '凭证号', kind: 'code', card: 'meta' },
  { key: 'voucherDate', label: '日期', kind: 'date', formatter: (r) => (r.voucherDate ? String(r.voucherDate).slice(0, 10) : '—') },
  { key: 'debit', label: '借方', kind: 'amount', formatter: (r) => (r.debit != null ? money(r.debit) : '—') },
  { key: 'credit', label: '贷方', kind: 'amount', formatter: (r) => (r.credit != null ? money(r.credit) : '—') },
  { key: 'balance', label: '余额', kind: 'amount', formatter: (r) => money(r.balance) }
])

const CAT: Record<string, string> = {
  ASSET: '资产', LIABILITY: '负债', EQUITY: '权益', COST: '成本', PROFIT: '损益'
}

function money(v?: number) {
  if (v === null || v === undefined) return '-'
  return Number(v).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

async function loadAll() {
  if (!period.value) return
  loading.value = true
  reportError.value = ''
  try {
    const [t, b, i] = await Promise.all([
      trialBalance(period.value),
      balanceSheet(period.value),
      incomeStatement(period.value)
    ])
    tbRows.value = t as any
    bs.value = b as any
    inc.value = i as any
    cf.value = (await cashFlow(period.value)) as any
    glRows.value = (await generalLedger(period.value)) as any
    ledFrom.value = period.value
    ledTo.value = period.value
    loadLedger()
  } catch (e: any) {
    reportError.value = e?.message || '加载失败'
    fb.fail(reportError.value)
  } finally {
    loading.value = false
  }
}

function exportCsv() {
  let rows: string[][] = []
  let name = ''
  if (tab.value === 'bs' && bs.value) {
    name = `资产负债表_${period.value}`
    rows.push(['资产', '金额', '负债和所有者权益', '金额'])
    const a = bs.value.assets || []
    const le = [...(bs.value.liabilities || []), ...(bs.value.equity || [])]
    const n = Math.max(a.length, le.length)
    for (let i = 0; i < n; i++) {
      rows.push([a[i]?.name || '', a[i] ? String(a[i].amount) : '', le[i]?.name || '', le[i] ? String(le[i].amount) : ''])
    }
  } else if (tab.value === 'is' && inc.value) {
    name = `利润表_${period.value}`
    rows.push(['项目', '金额'])
    for (const r of inc.value.items || []) rows.push([r.name, String(r.amount)])
  } else {
    name = `科目余额表_${period.value}`
    rows.push(['科目编码', '科目名称', '期初', '借方', '贷方', '期末'])
    for (const r of tbRows.value) {
      rows.push([r.code, r.name, String(r.opening), String(r.debit), String(r.credit), String(r.closing)])
    }
  }
  const csv = '\ufeff' + rows.map((r) => r.map((c) => `"${(c || '').replace(/"/g, '""')}"`).join(',')).join('\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = name + '.csv'
  a.click()
  URL.revokeObjectURL(url)
  fb.ok('已导出')
}

async function loadLedger() {
  if (!ledSubject.value || !ledFrom.value || !ledTo.value) return
  ledLoading.value = true
  ledError.value = ''
  try {
    ledRows.value = (await detailLedger(ledSubject.value, ledFrom.value, ledTo.value)) as any
  } catch (e) {
    ledRows.value = []
    ledError.value = (e as Error)?.message || '加载失败'
  } finally {
    ledLoading.value = false
  }
}

const ledOpening = computed(() => {
  if (!ledRows.value.length) return 0
  const f = ledRows.value[0]
  return Number(f.balance) - Number(f.debit || 0) + Number(f.credit || 0)
})

onMounted(loadAll)
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.left { display: flex; align-items: center; gap: 10px; }
.lbl { font-size: 13.5px; color: var(--text-2); }
.sheet { background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); padding: 20px 24px; }
.head { text-align: center; margin-bottom: 16px; }
.head h3 { margin: 0 0 6px; font-size: 18px; font-weight: 600; letter-spacing: 2px; }
.head .sub { font-size: 12.5px; color: var(--text-3); }
.two-col { display: grid; grid-template-columns: 1fr 1fr; gap: 24px; }
.rt { width: 100%; border-collapse: collapse; font-size: 13.5px; }
.rt th { background: #f7f8fa; padding: 8px 10px; border: 1px solid var(--line); font-weight: 600; }
.rt td { padding: 7px 10px; border: 1px solid var(--line); }
.rt .nm { text-align: left; }
.rt .amt { text-align: right; font-family: var(--font-mono); }
.rt tr.bold td { font-weight: 600; background: #fafbff; }
.rt tr.total td { font-weight: 700; background: #f5f6ff; border-top: 2px solid var(--primary); }
.rt tr.gap td { border: none; height: 6px; }
.rt.full { max-width: 720px; margin: 0 auto; }
.led-open { font-size: 13px; color: var(--text-2); margin-bottom: 10px; padding: 8px 12px; background: #f7f8fa; border-radius: 6px; }
</style>