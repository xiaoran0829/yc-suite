<template>
  <div class="page">
    <div class="bar">
      <el-form :inline="true">
        <el-form-item label="期间">
          <el-select v-model="query.period" clearable placeholder="全部" style="width: 130px" @change="load">
            <el-option v-for="p in periods" :key="p.period" :label="p.period" :value="p.period" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px" @change="load">
            <el-option label="草稿" :value="0" />
            <el-option label="已审核" :value="1" />
            <el-option label="已记账" :value="2" />
            <el-option label="已作废" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button @click="load">查询</el-button>
        </el-form-item>
      </el-form>
      <PermissionGate code="fin:voucher:add"><el-button type="primary" @click="openCreate">录入凭证</el-button></PermissionGate>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有凭证，点右上「录入凭证」"
      row-key="id"
      @retry="load"
    >
      <el-table-column prop="voucherNo" label="凭证号" width="150" />
      <el-table-column prop="voucherDate" label="日期" width="140" />
      <el-table-column prop="summary" label="摘要" min-width="220" show-overflow-tooltip />
      <el-table-column label="借方合计" width="130" align="right">
        <template #default="{ row }">{{ money(row.totalDebit) }}</template>
      </el-table-column>
      <el-table-column label="贷方合计" width="130" align="right">
        <template #default="{ row }">{{ money(row.totalCredit) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="来源" width="90">
        <template #default="{ row }">
          <span class="dim">{{ row.source === 'AUTO' ? '自动' : '手工' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看</el-button>
          <PermissionGate code="fin:voucher:audit"><el-button v-if="row.status === 0" link type="success" @click="onAudit(row)">审核</el-button></PermissionGate>
          <PermissionGate code="fin:voucher:post"><el-button v-if="row.status === 1" link type="success" @click="onPost(row)">记账</el-button></PermissionGate>
          <PermissionGate code="fin:voucher:post"><el-button v-if="row.status === 2" link type="warning" @click="onReverse(row)">红冲</el-button></PermissionGate>
          <PermissionGate code="fin:voucher:add"><el-button v-if="row.status === 0" link type="danger" @click="onRemove(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">查看</el-button>
        <PermissionGate code="fin:voucher:audit"><el-button v-if="row.status === 0" size="small" type="success" plain @click="onAudit(row)">审核</el-button></PermissionGate>
        <PermissionGate code="fin:voucher:post"><el-button v-if="row.status === 1" size="small" type="success" plain @click="onPost(row)">记账</el-button></PermissionGate>
        <PermissionGate code="fin:voucher:post"><el-button v-if="row.status === 2" size="small" type="warning" plain @click="onReverse(row)">红冲</el-button></PermissionGate>
        <PermissionGate code="fin:voucher:add"><el-button v-if="row.status === 0" size="small" type="danger" plain @click="onRemove(row)">删除</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination class="pager" background layout="total, prev, pager, next, sizes"
      :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
      :page-sizes="[20, 50, 100]" @current-change="load" @size-change="load" />

    <!-- 录入/编辑 -->
    <AppDialog v-model="editVisible" title="录入凭证" size="lg">
      <el-form label-width="80px" inline>
        <el-form-item label="凭证日期">
          <el-date-picker v-model="form.voucherDate" type="date" value-format="YYYY-MM-DD" style="width: 150px" />
        </el-form-item>
        <el-form-item label="摘要">
          <el-input v-model="form.summary" style="width: 380px" maxlength="100" placeholder="整张凭证摘要" />
        </el-form-item>
      </el-form>

      <el-table :data="form.items" border size="small" style="margin-top: 8px">
        <el-table-column label="摘要" width="200">
          <template #default="{ row }"><el-input v-model="row.summary" size="small" /></template>
        </el-table-column>
        <el-table-column label="科目" min-width="220">
          <template #default="{ row }">
            <el-select v-model="row.subjectCode" filterable placeholder="选择科目" size="small" style="width: 100%">
              <el-option v-for="a in accounts" :key="a.accountCode"
                :label="a.accountCode + ' ' + a.accountName" :value="a.accountCode" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="方向" width="100">
          <template #default="{ row }">
            <el-select v-model="row.direction" size="small">
              <el-option label="借" value="D" />
              <el-option label="贷" value="C" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="130">
          <template #default="{ row }">
            <el-input-number v-model="row.amount" :min="0" :precision="2" :controls="false" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="" width="60">
          <template #default="{ $index }">
            <el-button link type="danger" size="small" @click="form.items.splice($index, 1)">删</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="sum-line">
        <el-button size="small" @click="addLine">+ 加一行</el-button>
        <span>借方 {{ money(sumDebit) }}　贷方 {{ money(sumCredit) }}</span>
        <span :class="balanced ? 'ok' : 'bad'">{{ balanced ? '借贷平衡' : '借贷不平' }}</span>
      </div>

      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="!balanced" @click="onSave">保存草稿</el-button>
      </template>
    </AppDialog>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.voucherNo || '凭证详情'" size="lg" :show-footer="false">
      <el-descriptions :column="3" border size="small">
        <el-descriptions-item label="日期">{{ detail?.voucherDate }}</el-descriptions-item>
        <el-descriptions-item label="期间">{{ detail?.period }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusText(detail?.status) }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="detail?.items || []" border size="small" style="margin-top: 10px">
        <el-table-column prop="lineNo" label="#" width="50" />
        <el-table-column prop="summary" label="摘要" min-width="180" show-overflow-tooltip />
        <el-table-column label="科目" min-width="180">
          <template #default="{ row }">{{ row.subjectCode }} {{ row.subjectName }}</template>
        </el-table-column>
        <el-table-column label="方向" width="70">
          <template #default="{ row }">{{ row.direction === 'D' ? '借' : '贷' }}</template>
        </el-table-column>
        <el-table-column label="金额" width="130" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
      </el-table>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import PermissionGate from '@/components/PermissionGate.vue'
import {
  pageVouchers, getVoucher, saveVoucher, auditVoucher, postVoucher,
  reverseVoucher, removeVoucher, detailAccounts, listPeriods,
  type FinVoucher, type FinVoucherItem, type FinAccount
} from '@/api/fin'
import { money } from '@/utils/format'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const rows = ref<FinVoucher[]>([])
const total = ref(0)
const periods = ref<{ period: string; closed: boolean }[]>([])
const accounts = ref<FinAccount[]>([])
const query = ref<any>({ period: '', status: undefined, pageNum: 1, pageSize: 20 })

const editVisible = ref(false)
const detailVisible = ref(false)
const detail = ref<FinVoucher>()
const form = ref<any>({ voucherDate: '', summary: '', items: [] })

const STATUS: Record<number, { t: string; type: any }> = {
  0: { t: '草稿', type: 'info' },
  1: { t: '已审核', type: 'warning' },
  2: { t: '已记账', type: 'success' },
  3: { t: '已作废', type: 'danger' }
}
const statusText = (s?: number) => STATUS[s ?? 0]?.t || '-'
const statusType = (s?: number) => STATUS[s ?? 0]?.type || 'info'

const sumDebit = computed(() =>
  (form.value.items || []).filter((i: any) => i.direction === 'D').reduce((s: number, i: any) => s + Number(i.amount || 0), 0))
const sumCredit = computed(() =>
  (form.value.items || []).filter((i: any) => i.direction === 'C').reduce((s: number, i: any) => s + Number(i.amount || 0), 0))
const balanced = computed(() => sumDebit.value > 0 && Math.abs(sumDebit.value - sumCredit.value) < 0.005)

/** 移动端卡片字段：标题=摘要，状态=凭证状态，摘要=借贷合计/日期 */
const columns = computed<ProColumn<FinVoucher>[]>(() => [
  { key: 'summary', label: '摘要', card: 'title' },
  { key: 'voucherNo', label: '凭证号', kind: 'code', card: 'meta' },
  { key: 'voucherDate', label: '日期', kind: 'date', formatter: (r) => fmtDate(r.voucherDate) },
  { key: 'totalDebit', label: '借方合计', kind: 'amount', formatter: (r) => money(r.totalDebit) },
  { key: 'totalCredit', label: '贷方合计', kind: 'amount', formatter: (r) => money(r.totalCredit) },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => statusText(r.status) },
  { key: 'source', label: '来源', card: 'meta', formatter: (r) => (r.source === 'AUTO' ? '自动' : '手工') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

function fmtDate(v?: string | null) {
  return v ? String(v).slice(0, 10) : '—'
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await pageVouchers(query.value)
    rows.value = res?.rows || []
    total.value = res?.total || 0
  } catch (e) {
    rows.value = []
    total.value = 0
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function addLine() {
  form.value.items.push({ summary: form.value.summary || '', direction: 'D', amount: 0, subjectCode: '' })
}

function openCreate() {
  form.value = {
    voucherDate: new Date().toISOString().slice(0, 10),
    summary: '',
    items: [
      { summary: '', direction: 'D', amount: 0, subjectCode: '' },
      { summary: '', direction: 'C', amount: 0, subjectCode: '' }
    ]
  }
  editVisible.value = true
}

async function openDetail(row: FinVoucher) {
  try {
    detail.value = (await getVoucher(row.id as number)) as any
    detailVisible.value = true
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  }
}

async function onSave() {
  saving.value = true
  try {
    await saveVoucher(form.value)
    fb.ok('已保存草稿')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onAudit(row: FinVoucher) {
  try {
    await auditVoucher(row.id as number)
    fb.ok('已审核')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '审核失败')
  }
}

async function onPost(row: FinVoucher) {
  try {
    await postVoucher(row.id as number)
    fb.ok('已记账')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '记账失败')
  }
}

async function onReverse(row: FinVoucher) {
  const yes = await fb.confirmDanger('红冲凭证', `确认红冲「${row.voucherNo}」？系统会生成一张借贷相反的凭证，原凭证作废。`, '红冲')
  if (!yes) return
  try {
    await reverseVoucher(row.id as number)
    fb.ok('已红冲')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '红冲失败')
  }
}

async function onRemove(row: FinVoucher) {
  const yes = await fb.confirmDanger('删除凭证', `确认删除草稿「${row.voucherNo}」？`, '删除')
  if (!yes) return
  try {
    await removeVoucher(row.id as number)
    fb.ok('已删除')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '删除失败')
  }
}

onMounted(async () => {
  load()
  try {
    periods.value = (await listPeriods()) as any
    accounts.value = (await detailAccounts()) as any
  } catch {
    periods.value = []
    accounts.value = []
  }
})
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.sum-line { display: flex; align-items: center; gap: 16px; margin-top: 10px; font-size: 14px; }
.ok { color: var(--success, #16a34a); }
.bad { color: var(--danger, #dc2626); }
.dim { color: var(--text-3); }
</style>
