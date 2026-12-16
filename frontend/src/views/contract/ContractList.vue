<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="编号 / 名称 / 对方单位" clearable style="width: 200px" />
      </el-form-item>
      <el-form-item label="类别">
        <el-select v-model="query.category" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="c in categories" :key="c.value" :label="c.label" :value="c.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="ct:contract:add"><el-button type="primary" @click="openCreate">新建合同</el-button></PermissionGate>
      <el-button @click="openOcr">合同识别（OCR）</el-button>
      <el-button :loading="exporting" @click="onExport">导出台账</el-button>
      <el-button @click="colPref.open()">列设置</el-button>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有合同，点右上「新建合同」录入第一份"
      row-key="id"
      @retry="load"
    >
      <el-table-column v-if="colPref.visible('contractNo')" prop="contractNo" label="合同编号" width="150" />
      <el-table-column v-if="colPref.visible('contractName')" prop="contractName" label="合同名称" min-width="200" show-overflow-tooltip />
      <el-table-column prop="customerName" label="对方单位" min-width="160" show-overflow-tooltip />
      <el-table-column label="类别" width="90">
        <template #default="{ row }">{{ categoryText(row.category) }}</template>
      </el-table-column>
      <el-table-column label="金额(元)" width="130" align="right">
        <template #default="{ row }">{{ money(row.amount) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <!-- 状态不对的按钮不显示，别让用户在列表页乱点 -->
          <el-button link type="primary" @click="openItems(row)">明细</el-button>
          <el-dropdown trigger="click" @command="(c: string) => onRowCommand(c, row)">
            <el-button link type="primary">更多 ▾</el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <PermissionGate code="ct:contract:submit"><el-dropdown-item v-if="row.status === 0" command="submit">提交审批</el-dropdown-item></PermissionGate>
                <PermissionGate code="ct:contract:submit"><el-dropdown-item v-if="row.status === 1" command="revoke">撤回</el-dropdown-item></PermissionGate>
                <PermissionGate code="ct:contract:archive"><el-dropdown-item v-if="row.status === 2" command="archive">归档</el-dropdown-item></PermissionGate>
                <PermissionGate code="ct:contract:edit"><el-dropdown-item v-if="row.status === 0" command="edit">编辑</el-dropdown-item></PermissionGate>
                <PermissionGate code="ct:contract:remove"><el-dropdown-item v-if="row.status === 0" command="delete" divided>删除</el-dropdown-item></PermissionGate>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <el-button size="small" @click="openItems(row)">明细</el-button>
        <el-dropdown trigger="click" @command="(c: string) => onRowCommand(c, row)">
          <el-button size="small" type="primary" plain>更多 ▾</el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <PermissionGate code="ct:contract:submit"><el-dropdown-item v-if="row.status === 0" command="submit">提交审批</el-dropdown-item></PermissionGate>
              <PermissionGate code="ct:contract:submit"><el-dropdown-item v-if="row.status === 1" command="revoke">撤回</el-dropdown-item></PermissionGate>
              <PermissionGate code="ct:contract:archive"><el-dropdown-item v-if="row.status === 2" command="archive">归档</el-dropdown-item></PermissionGate>
              <PermissionGate code="ct:contract:edit"><el-dropdown-item v-if="row.status === 0" command="edit">编辑</el-dropdown-item></PermissionGate>
              <PermissionGate code="ct:contract:remove"><el-dropdown-item v-if="row.status === 0" command="delete" divided>删除</el-dropdown-item></PermissionGate>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </template>
    </ProTable>

    <el-pagination
      class="yc-pager"
      background
      layout="total, prev, pager, next, sizes"
      :total="total"
      :page-size="query.pageSize"
      :current-page="query.pageNum"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <AppDialog v-model="editVisible" :title="form.id ? '编辑合同' : '新建合同'" size="lg">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="合同名称" prop="contractName">
              <el-input v-model="form.contractName" maxlength="200" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="类别" v-if="colPref.visible('category')" prop="category">
              <el-select v-model="form.category" style="width: 100%">
                <el-option v-for="c in categories" :key="c.value" :label="c.label" :value="c.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="对方单位">
              <el-input v-model="form.customerName" maxlength="200" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="签署日期">
              <el-date-picker v-model="form.signDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生效日期">
              <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="到期日期">
              <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">合同明细（金额由明细合计，保存时后端重算）</el-divider>
        <el-table :data="items" border size="small">
          <el-table-column label="名称" min-width="150">
            <template #default="{ row }">
              <el-input v-model="row.itemName" placeholder="如：数控刀柄" />
            </template>
          </el-table-column>
          <el-table-column label="规格" width="140">
            <template #default="{ row }">
              <el-input v-model="row.spec" />
            </template>
          </el-table-column>
          <el-table-column label="数量" width="120">
            <template #default="{ row }">
              <el-input-number v-model="row.qty" :min="0" :precision="2" :controls="false" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column label="单价" width="130">
            <template #default="{ row }">
              <el-input-number v-model="row.price" :min="0" :precision="2" :controls="false" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column label="行金额" width="130" align="right">
            <template #default="{ row }">{{ money(itemAmount(row)) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="250">
            <template #default="{ $index }">
              <el-button link type="danger" @click="items.splice($index, 1)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="item-foot">
          <el-button link type="primary" @click="addItem">+ 添加一行</el-button>
          <span class="total">合计：{{ money(itemsTotal) }} 元</span>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>

    <el-drawer v-model="itemVisible" title="合同明细" size="560px">
      <p class="dlg-tip">{{ current?.contractNo }} · {{ current?.contractName }}</p>
      <el-table :data="items" border size="small">
        <el-table-column prop="itemName" label="名称" min-width="140" />
        <el-table-column prop="spec" label="规格" width="120" />
        <el-table-column prop="qty" label="数量" width="90" align="right" />
        <el-table-column prop="price" label="单价" width="130" align="right" />
        <el-table-column label="行金额" width="130" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!items.length" description="暂无明细" />
      <p class="total" v-if="items.length">合计：{{ money(itemsTotal) }} 元</p>

      <AttachmentPanel v-if="current?.id" biz-type="ct_contract" :biz-id="current.id" />
    </el-drawer>

    <el-drawer v-model="ocrVisible" title="合同识别（本机离线 OCR）" size="660px">
      <el-upload
        drag
        :show-file-list="false"
        :auto-upload="false"
        accept=".png,.jpg,.jpeg,.pdf"
        :disabled="ocrLoading"
        :on-change="onOcrFile"
      >
        <div class="ocr-drop">
          <p>拖拽或点击上传合同图片 / PDF</p>
          <p class="ocr-hint">本机识别，不上传外部服务；图片 png/jpg，PDF 取前 3 页</p>
        </div>
      </el-upload>

      <p v-if="ocrLoading" class="ocr-loading">识别中…（本地 Tesseract，首次稍慢）</p>

      <template v-if="ocrResult">
        <el-alert
          v-if="ocrResult.ok === false"
          type="error"
          :closable="false"
          :title="'识别失败：' + (ocrResult.error || '未知错误')"
        />
        <template v-else>
          <el-divider content-position="left">识别要素</el-divider>
          <el-descriptions v-if="ocrFieldList.length" :column="1" border size="small">
            <el-descriptions-item v-for="f in ocrFieldList" :key="f.key" :label="f.label">{{ f.value }}</el-descriptions-item>
          </el-descriptions>
          <el-empty v-else description="未识别到要素，请查看原文" :image-size="60" />

          <el-divider content-position="left">简述</el-divider>
          <p class="ocr-summary">{{ ocrResult.summary || '-' }}</p>

          <el-divider content-position="left">风险提示</el-divider>
          <div class="ocr-risks">
            <el-tag v-for="(r, i) in ocrResult.risks || []" :key="i" :type="riskTag(r.level)" class="ocr-risk">
              {{ r.level }}·{{ r.message }}
            </el-tag>
            <span v-if="!(ocrResult.risks || []).length" class="ocr-hint">未命中风险规则</span>
          </div>

          <el-collapse class="ocr-raw">
            <el-collapse-item title="识别原文">
              <pre class="ocr-text">{{ ocrResult.text }}</pre>
            </el-collapse-item>
          </el-collapse>

          <div class="ocr-foot">
            <span class="ocr-hint">引擎：{{ ocrResult.engine }} / {{ ocrResult.lang }}</span>
            <el-button type="primary" @click="applyOcr">填入新建合同</el-button>
          </div>
        </template>
      </template>
    </el-drawer>
    <ColumnSetting :pref="colPref" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import PermissionGate from '@/components/PermissionGate.vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import type { UploadFile } from 'element-plus'
import {
  archiveContract,
  createContract,
  deleteContract,
  listContractItems,
  ocrLite,
  pageContracts,
  revokeContract,
  saveContractItems,
  submitContract,
  updateContract,
  type Contract,
  type ContractItem,
  type OcrResult
} from '@/api/contract'
import { download } from '@/api/request'
import { money } from '@/utils/format'
import AttachmentPanel from '@/components/AttachmentPanel.vue'
import ColumnSetting from '@/components/ColumnSetting.vue'
import { useTablePref } from '@/composables/useTablePref'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const categories = [
  { label: '销售合同', value: 'sale' },
  { label: '采购合同', value: 'purchase' },
  { label: '其他', value: 'other' }
]

const statusOptions = [
  { value: 0, label: '草稿' },
  { value: 1, label: '审批中' },
  { value: 2, label: '已生效' },
  { value: 3, label: '已终止' },
  { value: 4, label: '已归档' }
]

const loading = ref(false)
const loadError = ref('')

// 列显隐/顺序，存 sys_user_pref（跟账号走）
const colPref = useTablePref('contract', [
  { prop: 'contractNo', label: '合同编号' },
  { prop: 'contractName', label: '合同名称' },
  { prop: 'partyName', label: '对方单位' },
  { prop: 'amount', label: '金额' },
  { prop: 'status', label: '状态' },
  { prop: 'signDate', label: '签订日期' },
  { prop: 'createTime', label: '创建时间', defaultVisible: false }
])
const saving = ref(false)
const rows = ref<Contract[]>([])
const total = ref(0)
const query = reactive({
  keyword: '',
  category: undefined as string | undefined,
  status: undefined as number | undefined,
  pageNum: 1,
  pageSize: 10
})

const editVisible = ref(false)
const itemVisible = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<Contract>({ contractName: '', category: 'sale' })
const items = ref<ContractItem[]>([])
const current = ref<Contract>()

const rules: FormRules = {
  contractName: [{ required: true, message: '合同名称不能为空', trigger: 'blur' }],
  category: [{ required: true, message: '请选择类别', trigger: 'change' }]
}

const itemsTotal = computed(() => items.value.reduce((sum, i) => sum + itemAmount(i), 0))

function itemAmount(row: ContractItem) {
  const qty = row.qty ?? 0
  const price = row.price ?? 0
  return Math.round(qty * price * 100) / 100
}

/** 移动端卡片字段：标题=合同名称，状态=状态标签，摘要=金额/对方单位 */
const columns = computed<ProColumn<Contract>[]>(() => [
  { key: 'contractName', label: '合同名称', card: 'title' },
  { key: 'contractNo', label: '合同编号', kind: 'code', card: 'meta' },
  { key: 'customerName', label: '对方单位' },
  { key: 'category', label: '类别', formatter: (r) => categoryText(r.category) },
  { key: 'amount', label: '金额(元)', kind: 'amount', formatter: (r) => money(r.amount) },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => statusText(r.status) },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await pageContracts(query)
    rows.value = res.rows
    total.value = res.total
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onReset() {
  query.keyword = ''
  query.category = undefined
  query.status = undefined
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

function categoryText(v?: string) {
  return categories.find((c) => c.value === v)?.label ?? '-'
}

function statusText(status?: number) {
  return statusOptions.find((s) => s.value === status)?.label ?? '未知'
}

function statusTag(status?: number) {
  const map: Record<number, string> = { 0: 'info', 1: 'warning', 2: 'success', 3: 'danger', 4: 'primary' }
  return (status != null && map[status]) || 'info'
}


function addItem() {
  items.value.push({ itemName: '', qty: 1, price: 0 })
}

function openCreate() {
  form.id = undefined
  form.contractName = ''
  form.category = 'sale'
  form.customerName = ''
  form.signDate = undefined
  form.startDate = undefined
  form.endDate = undefined
  form.remark = ''
  items.value = []
  editVisible.value = true
}

async function openEdit(row: Contract) {
  if (!row.id) return
  Object.assign(form, row)
  items.value = await listContractItems(row.id)
  editVisible.value = true
}

async function onSave() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    let id = form.id
    if (id) {
      await updateContract(id, { ...form })
    } else {
      id = await createContract({ ...form })
    }
    // 明细单独存，保存成功后后端按明细重算主表金额
    if (items.value.length) {
      await saveContractItems(id as number, items.value)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

/** 导出当前筛选结果（CSV，Excel 可直接打开） */
const exporting = ref(false)
async function onExport() {
  exporting.value = true
  try {
    await download('/ct/contracts/export', { ...query, pageNum: 1, pageSize: 5000 }, '合同台账.csv')
    fb.ok('导出已开始，请留意浏览器下载')
  } finally {
    exporting.value = false
  }
}

/** 操作列「更多」下拉分发 */
function onRowCommand(cmd: string, row: Contract) {
  if (cmd === 'submit') return onSubmit(row)
  if (cmd === 'revoke') return onRevoke(row)
  if (cmd === 'archive') return onArchive(row)
  if (cmd === 'edit') return openEdit(row)
  if (cmd === 'delete') return onDelete(row)
}

async function onSubmit(row: Contract) {
  if (!row.id) return
  await fb.confirm('提交审批', '提交后将进入审批流程，审批期间不能编辑。', '提交')
  await submitContract(row.id)
  fb.ok('已提交审批')
  load()
}

async function onRevoke(row: Contract) {
  if (!row.id) return
  await fb.confirmDanger('撤回合同', '撤回后合同回到草稿，审批流程实例同步撤销；如需重新审批需要再次提交。', '撤回')
  await revokeContract(row.id)
  fb.ok('已撤回')
  load()
}

async function onArchive(row: Contract) {
  if (!row.id) return
  await fb.confirmDanger('归档合同', '归档后合同不可再修改，也不能重新提交审批。', '归档')
  await archiveContract(row.id)
  fb.ok('已归档')
  load()
}

async function onDelete(row: Contract) {
  if (!row.id) return
  await fb.confirmDanger('删除合同', '删除后合同与明细行都不再显示，历史审批记录仍保留。', '删除')
  await deleteContract(row.id)
  fb.ok('已删除')
  load()
}

async function openItems(row: Contract) {
  if (!row.id) return
  current.value = row
  items.value = await listContractItems(row.id)
  itemVisible.value = true
}

// ---- 合同识别（OCR-lite，本机离线） ----
const ocrVisible = ref(false)
const ocrLoading = ref(false)
const ocrResult = ref<OcrResult>()

const ocrFieldLabels: Record<string, string> = {
  partyA: '甲方',
  partyB: '乙方',
  contractNo: '合同编号',
  amount: '金额',
  signDate: '签署日期',
  period: '期限'
}

const ocrFieldList = computed(() => {
  const f = ocrResult.value?.fields || {}
  return Object.keys(f).map((key) => ({ key, label: ocrFieldLabels[key] || key, value: f[key] }))
})

function riskTag(level?: string) {
  if (level === '高') return 'danger'
  if (level === '中') return 'warning'
  return 'info'
}

function openOcr() {
  ocrResult.value = undefined
  ocrVisible.value = true
}

async function onOcrFile(file: UploadFile) {
  if (!file.raw) return
  ocrLoading.value = true
  ocrResult.value = undefined
  try {
    ocrResult.value = await ocrLite(file.raw)
  } finally {
    ocrLoading.value = false
  }
}

function applyOcr() {
  const f = ocrResult.value?.fields || {}
  openCreate()
  if (f.contractNo) form.contractName = `合同 ${f.contractNo}`
  if (f.partyA || f.partyB) form.customerName = f.partyB || f.partyA
  if (f.signDate) form.signDate = normalizeDate(f.signDate)
  if (f.period) form.remark = `期限：${f.period}`
  ocrVisible.value = false
  ElMessage.success('已带入新建表单，请核对后保存')
}

function normalizeDate(v: string) {
  const m = v.match(/(\d{4})\D+(\d{1,2})\D+(\d{1,2})/)
  if (!m) return undefined
  const p = (s: string) => s.padStart(2, '0')
  return `${m[1]}-${p(m[2])}-${p(m[3])}`
}

onMounted(() => {
  colPref.load()
  load()
})
</script>

<style scoped>
.page {
  background: #fff;
  padding: 16px;
}
.toolbar {
  margin-bottom: 12px;
}
.yc-pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.item-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}
.total {
  font-weight: 600;
}
.dlg-tip {
  margin: 0 0 10px;
  color: #666;
  font-size: 13px;
}
.ocr-drop {
  padding: 24px 0;
  text-align: center;
}
.ocr-drop p {
  margin: 4px 0;
}
.ocr-hint {
  color: #999;
  font-size: 12px;
}
.ocr-loading {
  color: #409eff;
  font-size: 13px;
}
.ocr-summary {
  margin: 0;
  line-height: 1.6;
}
.ocr-risks {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.ocr-risk {
  margin: 0;
}
.ocr-raw {
  margin-top: 12px;
}
.ocr-text {
  max-height: 220px;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-all;
  font-size: 12px;
  color: #555;
  margin: 0;
}
.ocr-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 14px;
}
</style>
