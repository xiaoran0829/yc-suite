<template>
  <div class="page">
    <div class="bar">
      <el-form :inline="true">
        <el-form-item label="检索">
          <el-input v-model="query.keyword" placeholder="表单名或标识" clearable style="width: 200px" @keyup.enter="load" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px" @change="load">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item><el-button @click="load">查询</el-button></el-form-item>
      </el-form>
      <PermissionGate code="sys:form:add"><el-button type="primary" @click="openDesigner()">新建表单</el-button></PermissionGate>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有表单，点右上「新建表单」设计一个"
      row-key="id"
      @retry="load"
    >
      <el-table-column prop="formName" label="表单名称" min-width="180" />
      <el-table-column prop="formKey" label="标识" width="160">
        <template #default="{ row }"><span class="mono">{{ row.formKey }}</span></template>
      </el-table-column>
      <el-table-column prop="formDesc" label="说明" min-width="200" show-overflow-tooltip />
      <el-table-column prop="version" label="版本" width="80" align="center">
        <template #default="{ row }">v{{ row.version }}</template>
      </el-table-column>
      <el-table-column prop="dataCount" label="数据" width="80" align="right" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="sys:form:edit"><el-button link type="primary" @click="openDesigner(row)">设计</el-button></PermissionGate>
          <PermissionGate code="sys:form:fill"><el-button v-if="row.status === 1" link type="success" @click="openFill(row)">填单</el-button></PermissionGate>
          <el-button link type="primary" @click="openData(row)">数据</el-button>
          <PermissionGate code="sys:form:del"><el-button link type="danger" @click="onRemove(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <PermissionGate code="sys:form:edit"><el-button size="small" @click="openDesigner(row)">设计</el-button></PermissionGate>
        <PermissionGate code="sys:form:fill"><el-button v-if="row.status === 1" size="small" type="success" plain @click="openFill(row)">填单</el-button></PermissionGate>
        <el-button size="small" type="primary" plain @click="openData(row)">数据</el-button>
        <PermissionGate code="sys:form:del"><el-button size="small" type="danger" plain @click="onRemove(row)">删除</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination class="pager" background layout="total, prev, pager, next"
      :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
      @current-change="load" />

    <!-- 填单 -->
    <AppDialog v-model="fillVisible" :title="'填写：' + current?.formName" size="lg">
      <FormRenderer v-if="current" :fields="fillFields" v-model="fillModel" />
      <template #footer>
        <el-button @click="fillVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">提交</el-button>
      </template>
    </AppDialog>

    <!-- 数据列表 -->
    <AppDialog v-model="dataVisible" :title="'数据：' + current?.formName" size="lg" :show-footer="false">
      <el-table :data="dataRows" v-loading="dataLoading" border size="small" max-height="480">
        <el-table-column prop="id" label="#" width="60" />
        <el-table-column prop="bizNo" label="单号" width="150">
          <template #default="{ row }">{{ row.bizNo || 'FD' + row.id }}</template>
        </el-table-column>
        <el-table-column label="内容预览" min-width="320">
          <template #default="{ row }">{{ preview(row) }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="提交时间" width="140">
          <template #default="{ row }">{{ (row.createTime || '').replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="250">
          <template #default="{ row }">
            <el-button link type="danger" size="small" @click="onRemoveData(row)">删除</el-button>
          </template>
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
import { useRouter } from 'vue-router'
import {
  pageForms, removeForm, submitFormData, pageFormData, removeFormData,
  type FormDef, type FormData, type FormField
} from '@/api/form'
import FormRenderer from '@/components/FormRenderer.vue'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const dataLoading = ref(false)
const rows = ref<FormDef[]>([])
const total = ref(0)
const query = ref<any>({ keyword: '', status: undefined, pageNum: 1, pageSize: 10 })

const fillVisible = ref(false)
const dataVisible = ref(false)
const current = ref<FormDef>()
const fillFields = ref<FormField[]>([])
const fillModel = ref<Record<string, any>>({})
const dataRows = ref<FormData[]>([])

/** 移动端卡片字段：标题=表单名称，状态=启停，摘要=说明/数据量/版本 */
const columns = computed<ProColumn<FormDef>[]>(() => [
  { key: 'formName', label: '表单名称', card: 'title' },
  { key: 'formKey', label: '标识', kind: 'code', card: 'meta' },
  { key: 'formDesc', label: '说明' },
  { key: 'version', label: '版本', card: 'meta', formatter: (r) => `v${r.version}` },
  { key: 'dataCount', label: '数据', kind: 'amount', formatter: (r) => String(r.dataCount ?? 0) },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => (r.status === 1 ? '启用' : '停用') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await pageForms(query.value)
    rows.value = res?.rows || []
    total.value = res?.total || 0
  } catch (e) {
    rows.value = []
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function openDesigner(row?: FormDef) {
  router.push({ path: '/system/forms/design', query: row ? { id: row.id } : {} })
}

function openFill(row: FormDef) {
  current.value = row
  try {
    fillFields.value = (JSON.parse(row.schemaJson || '{"fields":[]}').fields || []) as FormField[]
  } catch {
    fillFields.value = []
  }
  fillModel.value = {}
  fillVisible.value = true
}

async function onSubmit() {
  if (!current.value?.formKey) return
  saving.value = true
  try {
    await submitFormData(current.value.formKey, fillModel.value)
    fb.ok('已提交')
    fillVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '提交失败')
  } finally {
    saving.value = false
  }
}

async function openData(row: FormDef) {
  current.value = row
  dataVisible.value = true
  dataLoading.value = true
  try {
    const res: any = await pageFormData({ formKey: row.formKey, pageNum: 1, pageSize: 100 })
    dataRows.value = res?.rows || []
  } catch {
    dataRows.value = []
  } finally {
    dataLoading.value = false
  }
}

function preview(row: FormData) {
  try {
    const obj = JSON.parse(row.dataJson || '{}')
    return Object.entries(obj).map(([k, v]) => `${k}: ${Array.isArray(v) ? v.join('/') : v}`).join('　')
  } catch {
    return row.dataJson
  }
}

async function onRemove(row: FormDef) {
  const yes = await fb.confirmDanger('删除表单', `确认删除「${row.formName}」？有数据的表单不能删，可改为停用。`, '删除')
  if (!yes) return
  try {
    await removeForm(row.id as number)
    fb.ok('已删除')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '删除失败')
  }
}

async function onRemoveData(row: FormData) {
  try {
    await removeFormData(row.id as number)
    dataRows.value = dataRows.value.filter((d) => d.id !== row.id)
    fb.ok('已删除')
  } catch (e: any) {
    fb.fail(e?.message || '删除失败')
  }
}

onMounted(load)
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.mono { font-family: var(--font-mono); font-size: 12.5px; color: var(--text-2); }
</style>
