<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="物料编码 / 名称" clearable style="width: 190px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="erp:material:add"><el-button type="primary" @click="openCreate">新建物料</el-button></PermissionGate>
      <span class="tip">编码唯一；删除为逻辑删除，历史单据不受影响</span>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有物料，点击右上角新建"
      row-key="id"
      @retry="load"
    >
      <el-table-column prop="materialNo" label="物料编码" width="150" />
      <el-table-column prop="materialName" label="物料名称" min-width="180" show-overflow-tooltip />
      <el-table-column prop="spec" label="规格" min-width="140" show-overflow-tooltip />
      <el-table-column prop="unit" label="单位" width="90" />
      <el-table-column label="安全库存" width="110" align="right">
        <template #default="{ row }">{{ num(row.safeStock) }}</template>
      </el-table-column>
      <el-table-column label="单价(元)" width="130" align="right">
        <template #default="{ row }">{{ money(row.price) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="erp:material:edit"><el-button link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="erp:material:remove"><el-button link type="danger" @click="onRemove(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <PermissionGate code="erp:material:edit"><el-button size="small" @click="openEdit(row)">编辑</el-button></PermissionGate>
        <PermissionGate code="erp:material:remove"><el-button size="small" type="danger" plain @click="onRemove(row)">删除</el-button></PermissionGate>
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

    <AppDialog v-model="dialogVisible" :title="form.id ? '编辑物料' : '新建物料'" size="sm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="物料编码" prop="materialNo">
          <el-input v-model="form.materialNo" maxlength="64" placeholder="如 M-1001" />
        </el-form-item>
        <el-form-item label="物料名称" prop="materialName">
          <el-input v-model="form.materialName" maxlength="128" />
        </el-form-item>
        <el-form-item label="规格">
          <el-input v-model="form.spec" maxlength="128" />
        </el-form-item>
        <el-form-item label="单位">
          <el-input v-model="form.unit" maxlength="16" placeholder="件 / kg / 米" />
        </el-form-item>
        <el-form-item label="安全库存">
          <el-input-number v-model="form.safeStock" :min="0" :precision="2" :step="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="单价(元)">
          <el-input-number v-model="form.price" :min="0" :precision="2" :step="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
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
import { pageMaterials, createMaterial, updateMaterial, removeMaterial, type Material } from '@/api/erp'
import { money } from '@/utils/format'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()


const statusOptions = [
  { label: '启用', value: 1 },
  { label: '停用', value: 0 }
]

const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const rows = ref<Material[]>([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref<any>(null)

const query = reactive<{ keyword?: string; status?: number; pageNum: number; pageSize: number }>({
  keyword: '',
  status: undefined,
  pageNum: 1,
  pageSize: 10
})

const form = reactive<any>({
  id: undefined,
  materialNo: '',
  materialName: '',
  spec: '',
  unit: '',
  safeStock: 0,
  price: 0,
  status: 1,
  remark: ''
})

const rules = {
  materialNo: [{ required: true, message: '请填写物料编码', trigger: 'blur' }],
  materialName: [{ required: true, message: '请填写物料名称', trigger: 'blur' }]
}

function num(v: any) {
  return v === null || v === undefined ? '-' : v
}

/** 移动端卡片字段：标题=物料名称，状态=启停，摘要=规格/单价 */
const columns = computed<ProColumn<Material>[]>(() => [
  { key: 'materialName', label: '物料名称', card: 'title' },
  { key: 'materialNo', label: '物料编码', kind: 'code', card: 'meta' },
  { key: 'spec', label: '规格' },
  { key: 'unit', label: '单位', card: 'meta' },
  { key: 'safeStock', label: '安全库存', kind: 'amount', formatter: (r) => String(num(r.safeStock)) },
  { key: 'price', label: '单价(元)', kind: 'amount', formatter: (r) => money(r.price) },
  {
    key: 'status',
    label: '状态',
    kind: 'status',
    formatter: (r) => (r.status === 1 ? '启用' : '停用')
  },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await pageMaterials(query as any)
    rows.value = res?.records || res?.rows || []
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

function onPageChange(p: number) {
  query.pageNum = p
  load()
}

function onSizeChange(s: number) {
  query.pageSize = s
  query.pageNum = 1
  load()
}

function resetForm() {
  Object.assign(form, {
    id: undefined, materialNo: '', materialName: '', spec: '', unit: '',
    safeStock: 0, price: 0, status: 1, remark: ''
  })
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: Material) {
  resetForm()
  Object.assign(form, row)
  dialogVisible.value = true
}

async function onSubmit() {
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  saving.value = true
  try {
    if (form.id) {
      await updateMaterial(form.id, form)
      fb.ok('已保存')
    } else {
      await createMaterial(form)
      fb.ok('已新建物料')
    }
    dialogVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onRemove(row: Material) {
  const yes = await fb.confirmDanger(
    '删除物料',
    `确认删除「${row.materialName}」？删除后历史单据仍保留该物料信息。`,
    '删除'
  )
  if (!yes) return
  try {
    await removeMaterial(row.id as number)
    fb.ok('已删除')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '删除失败')
  }
}

onMounted(load)
</script>

<style scoped>
.tip {
  font-size: 12.5px;
  color: var(--muted);
  margin-left: 8px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>
