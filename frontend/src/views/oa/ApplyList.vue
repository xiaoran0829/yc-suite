<template>
  <div class="page">
    <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="单号 / 标题" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="query.bizType" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="t in bizTypes" :key="t.value" :label="t.label" :value="t.value" />
        </el-select>
      </el-form-item>
      <template #advanced>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="s in statusList" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
        </el-form-item>
      </template>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:apply:add"><el-button type="primary" @click="openCreate">发起申请</el-button></PermissionGate>
      <el-button @click="colPref.open()">列设置</el-button>
      <el-button :loading="exporting" @click="onExport">导出</el-button>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="error"
      :empty-text="emptyText"
      row-key="id"
      @retry="load"
    >
      <el-table-column v-if="colPref.visible('applyNo')" prop="applyNo" label="单号" :width="TABLE_WIDTH.code" />
      <el-table-column label="类型" :width="90">
        <template #default="{ row }">{{ bizText(row.bizType) }}</template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('title')" prop="title" label="标题" min-width="200" show-overflow-tooltip />
      <el-table-column label="状态" :width="TABLE_WIDTH.status">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('applyTime')" prop="applyTime" label="申请时间" :width="TABLE_WIDTH.date" />
      <el-table-column label="操作" :width="TABLE_WIDTH.actions" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="oa:apply:edit"><el-button v-if="row.status === 0" link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="oa:apply:submit"><el-button v-if="row.status === 0" link type="success" @click="onSubmit(row)">提交审批</el-button></PermissionGate>
          <el-button v-if="row.status === 1" link type="warning" @click="onRevoke(row)">撤销</el-button>
          <PermissionGate code="oa:apply:remove"><el-button v-if="row.status === 0" link type="danger" @click="onDelete(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <template #actions="{ row }">
        <PermissionGate code="oa:apply:edit"><el-button v-if="row.status === 0" size="small" type="primary" plain @click="openEdit(row)">编辑</el-button></PermissionGate>
        <PermissionGate code="oa:apply:submit"><el-button v-if="row.status === 0" size="small" type="success" plain @click="onSubmit(row)">提交审批</el-button></PermissionGate>
        <el-button v-if="row.status === 1" size="small" type="warning" plain @click="onRevoke(row)">撤销</el-button>
        <PermissionGate code="oa:apply:remove"><el-button v-if="row.status === 0" size="small" type="danger" plain @click="onDelete(row)">删除</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination
      class="pager"
      background
      layout="total, prev, pager, next, sizes"
      :total="total"
      :current-page="pageNum"
      :page-size="pageSize"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <AppDialog
      v-model="editVisible"
      :title="form.id ? '编辑申请' : '发起申请'"
      size="md"
      :dirty="formDirty"
      :loading="saving"
      @submit="onSave"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="类型" prop="bizType">
          <el-select v-model="form.bizType" placeholder="请选择" style="width: 100%">
            <el-option v-for="t in bizTypes" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="事由">
          <el-input v-model="form.formJson" type="textarea" :rows="4" placeholder="简单描述申请事由" />
        </el-form-item>
      </el-form>

      <AttachmentPanel v-if="form.id" biz-type="oa_apply" :biz-id="form.id as number" />
    </AppDialog>
    <ColumnSetting :pref="colPref" />
  </div>
</template>

<script setup lang="ts">
import { download } from '@/api/request'
import AttachmentPanel from '@/components/AttachmentPanel.vue'
import ColumnSetting from '@/components/ColumnSetting.vue'
import PermissionGate from '@/components/PermissionGate.vue'
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { TABLE_WIDTH, type ProColumn } from '@/components/pro/table-width'
import { useListPage } from '@/composables/useListPage'
import { useTablePref } from '@/composables/useTablePref'
import { useFeedback } from '@/composables/useFeedback'
import { computed, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createApply,
  deleteApply,
  pageApplies,
  revokeApply,
  submitApply,
  updateApply,
  type Apply
} from '@/api/oa'

const fb = useFeedback()

const bizTypes = [
  { label: '请假', value: 'leave' },
  { label: '报销', value: 'expense' },
  { label: '用章', value: 'seal' },
  { label: '采购', value: 'purchase' }
]

const statusList = [
  { label: '草稿', value: 0 },
  { label: '审批中', value: 1 },
  { label: '已通过', value: 2 },
  { label: '已驳回', value: 3 },
  { label: '已撤销', value: 4 }
]

/* 列表状态 */
const {
  query,
  rows,
  total,
  pageNum,
  pageSize,
  loading,
  error,
  load,
  search,
  reset,
  onPageChange,
  onSizeChange,
  reloadAfterDelete
} = useListPage<{ keyword: string; bizType?: string; status?: number }, Apply>({
  initialQuery: () => ({ keyword: '', bizType: undefined, status: undefined }),
  fetcher: (params) => pageApplies(params),
  defaultPageSize: 10
})

const activeCount = computed(
  () => [query.keyword, query.bizType, query.status].filter((v) => v !== '' && v != null).length
)
const emptyText = computed(() => (activeCount.value > 0 ? '没有符合条件的申请单' : '还没有申请单，点「发起申请」'))

const columns: ProColumn<Apply>[] = [
  { key: 'title', label: '标题', card: 'title' },
  { key: 'applyNo', label: '单号', kind: 'code' },
  { key: 'bizType', label: '类型', formatter: (r) => bizText(r.bizType), card: 'summary' },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => statusText(r.status) },
  { key: 'applyTime', label: '申请时间', kind: 'date' }
]

/* 表单 */
const editVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<Apply>({ bizType: 'leave', title: '' })
const formSnapshot = ref('')

const formDirty = computed(() => editVisible.value && JSON.stringify({ ...form }) !== formSnapshot.value)

const rules: FormRules = {
  bizType: [{ required: true, message: '请选择类型', trigger: 'change' }],
  title: [{ required: true, message: '标题不能为空', trigger: 'blur' }]
}

function bizText(v?: string) {
  return bizTypes.find((t) => t.value === v)?.label ?? v ?? '-'
}
function statusText(status?: number) {
  return statusList.find((s) => s.value === status)?.label ?? '草稿'
}
function statusTag(status?: number) {
  if (status === 2) return 'success'
  if (status === 3) return 'danger'
  if (status === 1) return 'primary'
  return 'info'
}

function snapshot() {
  formSnapshot.value = JSON.stringify({ ...form })
}

function openCreate() {
  form.id = undefined
  form.bizType = 'leave'
  form.title = ''
  form.formJson = ''
  editVisible.value = true
  snapshot()
}

function openEdit(row: Apply) {
  form.id = row.id
  form.bizType = row.bizType
  form.title = row.title
  form.formJson = row.formJson
  editVisible.value = true
  snapshot()
}

async function onSave() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await updateApply(form.id, { ...form })
    } else {
      await createApply({ ...form })
    }
    fb.ok('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onSubmit(row: Apply) {
  if (!row.id) return
  try {
    await fb.confirm('提交审批', '提交后进入审批流程，审批期间不能编辑；驳回后可修改再提交。', '提交')
  } catch {
    return
  }
  await submitApply(row.id)
  fb.ok('已提交审批')
  load()
}

async function onRevoke(row: Apply) {
  if (!row.id) return
  try {
    await fb.confirmDanger('撤销申请', '撤销后审批流程终止，需要重新发起；已审批的节点记录保留。', '撤销')
  } catch {
    return
  }
  await revokeApply(row.id)
  fb.ok('已撤销')
  load()
}

async function onDelete(row: Apply) {
  if (!row.id) return
  try {
    await fb.confirmDanger('删除申请', '删除后申请单与流程实例一并撤销，不可恢复。', '删除')
  } catch {
    return
  }
  await deleteApply(row.id)
  fb.ok('已删除')
  await reloadAfterDelete()
}

const exporting = ref(false)
async function onExport() {
  exporting.value = true
  try {
    await download('/oa/applies/export', { ...query, pageNum: 1, pageSize: 5000 }, '审批单据')
  } finally {
    exporting.value = false
  }
}

const colPref = useTablePref('apply', [
  { prop: 'applyNo', label: '申请编号' },
  { prop: 'title', label: '标题' },
  { prop: 'bizType', label: '类型' },
  { prop: 'applyTime', label: '申请时间' }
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
  display: flex;
  gap: 8px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
@media (max-width: 767px) {
  .page {
    padding: 12px;
    background: transparent;
  }
  .pager {
    justify-content: center;
  }
}
</style>
