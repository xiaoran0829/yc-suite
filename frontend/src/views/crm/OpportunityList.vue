<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="商机名 / 编号" clearable style="width: 190px" />
      </el-form-item>
      <el-form-item label="客户ID">
        <el-input-number v-model="query.customerId" :min="1" :controls="false" style="width: 120px" placeholder="全部" />
      </el-form-item>
      <el-form-item label="阶段">
        <el-select v-model="query.stage" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="s in stages" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="crm:opp:add">
        <el-button type="primary" @click="openCreate">新建商机</el-button>
      </PermissionGate>
      <el-button @click="colPref.open()">列设置</el-button>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有商机，点击右上角新建"
      row-key="id"
      @retry="load"
    >
      <el-table-column v-if="colPref.visible('oppNo')" prop="oppNo" label="商机编号" width="150" />
      <el-table-column v-if="colPref.visible('oppName')" prop="oppName" label="商机名称" min-width="200" show-overflow-tooltip />
      <el-table-column label="预计金额" width="130" align="right">
        <template #default="{ row }">{{ money(row.amount) }}</template>
      </el-table-column>
      <el-table-column label="阶段" width="100">
        <template #default="{ row }">
          <el-tag :type="stageTag(row.stage)">{{ stageText(row.stage) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="赢单率" width="90">
        <template #default="{ row }">{{ row.winRate ?? 0 }}%</template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('expectDate')" prop="expectDate" label="预计成交" width="130" />
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="crm:opp:edit"><el-button link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="crm:opp:edit"><el-button link type="success" @click="openStage(row)">推进阶段</el-button></PermissionGate>
          <PermissionGate code="crm:opp:remove"><el-button link type="danger" @click="onDelete(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <PermissionGate code="crm:opp:edit"><el-button size="small" @click="openEdit(row)">编辑</el-button></PermissionGate>
        <PermissionGate code="crm:opp:edit"><el-button size="small" type="success" plain @click="openStage(row)">推进阶段</el-button></PermissionGate>
        <PermissionGate code="crm:opp:remove"><el-button size="small" type="danger" plain @click="onDelete(row)">删除</el-button></PermissionGate>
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

    <AppDialog v-model="editVisible" :title="form.id ? '编辑商机' : '新建商机'" size="md">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="商机名称" prop="oppName">
          <el-input v-model="form.oppName" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="客户ID" v-if="colPref.visible('customerId')" prop="customerId">
          <el-input-number v-model="form.customerId" :min="1" :controls="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="预计金额">
          <el-input-number v-model="form.amount" :min="0" :precision="2" :controls="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="赢单率">
          <el-input-number v-model="form.winRate" :min="0" :max="100" :controls="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="预计成交">
          <el-date-picker v-model="form.expectDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>

    <AppDialog v-model="stageVisible" title="推进阶段" size="sm">
      <p class="dlg-tip">{{ current?.oppName }} · 当前 {{ stageText(current?.stage) }}</p>
      <el-form label-width="90px">
        <el-form-item label="目标阶段">
          <el-select v-model="targetStage" style="width: 100%">
            <el-option v-for="s in stages" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="targetStage > 0 && targetStage < 5" label="赢单率">
          <el-input-number v-model="targetWinRate" :min="0" :max="100" :controls="false" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stageVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onStageSubmit">确定</el-button>
      </template>
    </AppDialog>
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
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useFeedback } from '@/composables/useFeedback'
import {
  changeOppStage,
  createOpportunity,
  deleteOpportunity,
  pageOpportunities,
  updateOpportunity,
  type Opportunity
} from '@/api/crm'
import { money } from '@/utils/format'

const fb = useFeedback()


const stages = [
  { label: '初步接触', value: 0 },
  { label: '需求确认', value: 1 },
  { label: '方案报价', value: 2 },
  { label: '商务谈判', value: 3 },
  { label: '赢单', value: 5 },
  { label: '输单', value: -1 }
]

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const rows = ref<Opportunity[]>([])
const total = ref(0)

const query = reactive({
  keyword: '',
  customerId: undefined as number | undefined,
  stage: undefined as number | undefined,
  pageNum: 1,
  pageSize: 10
})

const editVisible = ref(false)
const stageVisible = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<Opportunity>({ oppName: '', customerId: undefined, amount: 0, winRate: 10 })
const current = ref<Opportunity>()
const targetStage = ref<number>(0)
const targetWinRate = ref<number>(10)

const rules: FormRules = {
  oppName: [{ required: true, message: '商机名称不能为空', trigger: 'blur' }],
  customerId: [{ required: true, message: '必须选择客户', trigger: 'change' }]
}

function fmtTime(v?: string | null) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : '—'
}

/** 移动端卡片字段：标题=商机名称，状态=阶段标签，摘要=金额/赢单率 */
const columns = computed<ProColumn<Opportunity>[]>(() => [
  { key: 'oppName', label: '商机名称', card: 'title' },
  { key: 'oppNo', label: '商机编号', kind: 'code', card: 'meta' },
  { key: 'amount', label: '预计金额', kind: 'amount', formatter: (r) => money(r.amount) },
  {
    key: 'stage',
    label: '阶段',
    kind: 'status',
    formatter: (r) => stageText(r.stage)
  },
  { key: 'winRate', label: '赢单率', formatter: (r) => `${r.winRate ?? 0}%` },
  { key: 'expectDate', label: '预计成交', kind: 'date', formatter: (r) => fmtTime(r.expectDate) },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await pageOpportunities(query)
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
  query.customerId = undefined
  query.stage = undefined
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


function stageText(v?: number) {
  return stages.find((s) => s.value === v)?.label ?? '初步接触'
}

function stageTag(v?: number) {
  if (v === 5) return 'success'
  if (v === -1) return 'danger'
  if (v === 3) return 'warning'
  return 'primary'
}

function openCreate() {
  form.id = undefined
  form.oppName = ''
  form.customerId = undefined
  form.amount = 0
  form.winRate = 10
  form.expectDate = undefined
  editVisible.value = true
}

function openEdit(row: Opportunity) {
  form.id = row.id
  form.oppName = row.oppName
  form.customerId = row.customerId
  form.amount = row.amount
  form.winRate = row.winRate
  form.expectDate = row.expectDate
  editVisible.value = true
}

async function onSave() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (form.id) {
      await updateOpportunity(form.id, { ...form })
    } else {
      await createOpportunity({ ...form })
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

function openStage(row: Opportunity) {
  current.value = row
  targetStage.value = row.stage ?? 0
  targetWinRate.value = row.winRate ?? 10
  stageVisible.value = true
}

async function onStageSubmit() {
  const row = current.value
  if (!row?.id) return
  saving.value = true
  try {
    await changeOppStage(row.id, targetStage.value, targetWinRate.value)
    ElMessage.success('阶段已更新')
    stageVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onDelete(row: Opportunity) {
  if (!row.id) return
  await fb.confirmDanger('删除商机', `确认删除商机「${row.oppName}」？删除后跟进记录一并隐藏，且不可恢复。`, '删除')
  await deleteOpportunity(row.id)
  ElMessage.success('已删除')
  load()
}

// 列显隐/顺序，存 sys_user_pref
const colPref = useTablePref('opportunity', [
  { prop: 'oppNo', label: '商机编号' },  { prop: 'oppName', label: '商机名称' },  { prop: 'customerId', label: '客户' },  { prop: 'expectDate', label: '预计成交' }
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
.dlg-tip {
  margin: 0 0 10px;
  color: #666;
  font-size: 13px;
}
</style>
