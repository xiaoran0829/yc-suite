<template>
  <div class="page">
    <div class="toolbar">
      <PermissionGate code="sys:dept:add"><el-button type="primary" @click="openCreate()">新增部门</el-button></PermissionGate>
      <el-button @click="load">刷新</el-button>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有部门，点右上「新增部门」"
      row-key="id"
      default-expand-all
      mobile-mode="table"
      @retry="load"
    >
      <el-table-column prop="deptName" label="部门名称" min-width="220" />
      <el-table-column prop="leaderId" label="负责人ID" width="140">
        <template #default="{ row }">{{ row.leaderId ?? '-' }}</template>
      </el-table-column>
      <el-table-column prop="sort" label="排序" width="90" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="sys:dept:add"><el-button link type="primary" @click="openCreate(row)">新增下级</el-button></PermissionGate>
          <PermissionGate code="sys:dept:edit"><el-button link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="sys:dept:remove"><el-button link type="danger" @click="onDelete(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>
    </ProTable>

    <AppDialog v-model="editVisible" :title="form.id ? '编辑部门' : '新增部门'" size="sm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            :props="{ label: 'deptName', children: 'children' }"
            node-key="id"
            check-strictly
            clearable
            placeholder="不选=根部门"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门名称" prop="deptName">
          <el-input v-model="form.deptName" maxlength="50" />
        </el-form-item>
        <el-form-item label="负责人ID">
          <el-input-number v-model="form.leaderId" :min="0" :controls="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :controls="false" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import PermissionGate from '@/components/PermissionGate.vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useFeedback } from '@/composables/useFeedback'
import { createDept, deleteDept, deptTree, updateDept, type DeptNode } from '@/api/system'

const fb = useFeedback()


const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const rows = ref<DeptNode[]>([])

const editVisible = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<DeptNode>({ status: 1, sort: 0, parentId: 0 })

const rules: FormRules = {
  deptName: [{ required: true, message: '部门名称不能为空', trigger: 'blur' }]
}

/** 编辑时不能把自己挂到自己（清掉自身子树），简单起见编辑态禁用根选项 */
const parentOptions = computed(() => rows.value)

/** 树形部门表：卡片无法表达父子层级，手机端保留表格（可横向滚动） */
const columns = computed<ProColumn<any>[]>(() => [
  { key: 'deptName', label: '部门名称' },
  { key: 'leaderId', label: '负责人ID', formatter: (r) => (r.leaderId == null ? '—' : String(r.leaderId)) },
  { key: 'sort', label: '排序', card: 'meta', formatter: (r) => String(r.sort ?? '—') },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => (r.status === 1 ? '正常' : '停用') },
  { key: 'actions', label: '操作', kind: 'actions' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    rows.value = await deptTree()
  } catch (e) {
    rows.value = []
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function openCreate(parent?: DeptNode) {
  form.id = undefined
  form.parentId = parent?.id ?? 0
  form.deptName = ''
  form.leaderId = undefined
  form.sort = 0
  form.status = 1
  editVisible.value = true
}

function openEdit(row: DeptNode) {
  form.id = row.id
  form.parentId = row.parentId ?? 0
  form.deptName = row.deptName
  form.leaderId = row.leaderId
  form.sort = row.sort ?? 0
  form.status = row.status ?? 1
  editVisible.value = true
}

async function onSave() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { ...form, parentId: form.parentId || 0 }
    if (form.id) {
      await updateDept(form.id, payload)
    } else {
      await createDept(payload)
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onDelete(row: DeptNode) {
  if (!row.id) return
  await fb.confirmDanger('删除部门', `确认删除部门「${row.deptName}」？下级部门与部门内人员的归属会一并受影响，且不可恢复。`, '删除')
  await deleteDept(row.id)
  ElMessage.success('已删除')
  load()
}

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
</style>
