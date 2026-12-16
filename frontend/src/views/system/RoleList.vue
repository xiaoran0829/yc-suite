<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="角色名 / 权限字符" clearable style="width: 200px" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 110px">
          <el-option label="正常" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="sys:role:add">
        <el-button type="primary" @click="openCreate">新增角色</el-button>
      </PermissionGate>
      <el-button @click="colPref.open()">列设置</el-button>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="没有找到匹配的角色"
      row-key="id"
      @retry="load"
    >
      <el-table-column v-if="colPref.visible('roleName')" prop="roleName" label="角色名称" min-width="160" />
      <el-table-column v-if="colPref.visible('roleKey')" prop="roleKey" label="权限字符" width="160" />
      <el-table-column label="数据范围" width="140">
        <template #default="{ row }">{{ scopeText(row.dataScope) }}</template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('sort')" prop="sort" label="排序" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('createTime')" prop="createTime" label="创建时间" width="140" />
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="sys:role:edit"><el-button link type="primary" :disabled="row.roleKey === 'admin'" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="sys:role:edit"><el-button link type="primary" :disabled="row.roleKey === 'admin'" @click="openMenus(row)">分配菜单</el-button></PermissionGate>
          <PermissionGate code="sys:role:remove"><el-button link type="danger" :disabled="row.roleKey === 'admin'" @click="onDelete(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <PermissionGate code="sys:role:edit"><el-button size="small" :disabled="row.roleKey === 'admin'" @click="openEdit(row)">编辑</el-button></PermissionGate>
        <PermissionGate code="sys:role:edit"><el-button size="small" type="primary" plain :disabled="row.roleKey === 'admin'" @click="openMenus(row)">分配菜单</el-button></PermissionGate>
        <PermissionGate code="sys:role:remove"><el-button size="small" type="danger" plain :disabled="row.roleKey === 'admin'" @click="onDelete(row)">删除</el-button></PermissionGate>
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

    <AppDialog v-model="editVisible" :title="form.id ? '编辑角色' : '新增角色'" size="sm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" maxlength="50" />
        </el-form-item>
        <el-form-item label="权限字符" prop="roleKey">
          <el-input v-model="form.roleKey" :disabled="!!form.id" maxlength="50" placeholder="如 sales、finance" />
        </el-form-item>
        <el-form-item label="数据范围">
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option v-for="s in scopes" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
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

    <!-- 分配菜单权限 -->
    <AppDialog v-model="menuVisible" title="分配菜单权限" size="sm">
      <el-tree
        ref="menuTreeRef"
        :data="menuOptions"
        :props="{ label: 'menuName', children: 'children' }"
        node-key="id"
        show-checkbox
        default-expand-all
      />
      <template #footer>
        <el-button @click="menuVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onAssignMenus">保存</el-button>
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
import { useUserStore } from '@/store/user'
import type { ElTree } from 'element-plus'
import {

  assignRoleMenus,
  createRole,
  deleteRole,
  getRoleMenuIds,
  menuTree,
  pageRoles,
  updateRole,
  type MenuNode,
  type RoleForm,
  type SysRole
} from '@/api/system'

const fb = useFeedback()
const userStore = useUserStore()

const scopes = [
  { label: '全部数据', value: 1 },
  { label: '本部门', value: 2 },
  { label: '本部门及以下', value: 3 },
  { label: '仅本人', value: 4 },
  { label: '自定义', value: 5 }
]

const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const rows = ref<SysRole[]>([])
const total = ref(0)
const menuOptions = ref<MenuNode[]>([])

const query = reactive({
  keyword: '',
  status: undefined as number | undefined,
  pageNum: 1,
  pageSize: 10
})

const editVisible = ref(false)
const menuVisible = ref(false)
const formRef = ref<FormInstance>()
const menuTreeRef = ref<InstanceType<typeof ElTree>>()
const form = reactive<RoleForm & { id?: number }>({ dataScope: 1, sort: 0, status: 1 })
const currentRow = ref<SysRole>()

const rules: FormRules = {
  roleName: [{ required: true, message: '角色名称不能为空', trigger: 'blur' }],
  roleKey: [{ required: true, message: '权限字符不能为空', trigger: 'blur' }]
}

/** 移动端卡片字段：标题=角色名称，状态=启停，元信息=权限字符/创建时间 */
const columns = computed<ProColumn<SysRole>[]>(() => [
  { key: 'roleName', label: '角色名称', card: 'title' },
  { key: 'roleKey', label: '权限字符', kind: 'code', card: 'meta' },
  { key: 'dataScope', label: '数据范围', formatter: (r) => scopeText(r.dataScope) },
  { key: 'sort', label: '排序', card: 'meta', formatter: (r) => String(r.sort ?? '—') },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => (r.status === 1 ? '正常' : '停用') },
  { key: 'createTime', label: '创建时间', kind: 'date', formatter: (r) => (r.createTime ? String(r.createTime).replace('T', ' ').slice(0, 16) : '—') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await pageRoles({ ...query })
    rows.value = res.rows
    total.value = res.total
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function scopeText(v?: number) {
  return scopes.find((s) => s.value === v)?.label ?? '-'
}

function onSearch() {
  query.pageNum = 1
  load()
}
function onReset() {
  query.keyword = ''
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

function openCreate() {
  form.id = undefined
  form.roleName = ''
  form.roleKey = ''
  form.dataScope = 1
  form.sort = 0
  form.status = 1
  editVisible.value = true
}

function openEdit(row: SysRole) {
  form.id = row.id
  form.roleName = row.roleName
  form.roleKey = row.roleKey
  form.dataScope = row.dataScope ?? 1
  form.sort = row.sort ?? 0
  form.status = row.status ?? 1
  editVisible.value = true
}

async function onSave() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (form.id) {
      await updateRole(form.id, { roleName: form.roleName, roleKey: form.roleKey, dataScope: form.dataScope, sort: form.sort, status: form.status })
    } else {
      await createRole({ ...form })
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openMenus(row: SysRole) {
  currentRow.value = row
  menuVisible.value = true
  const ids = row.id ? await getRoleMenuIds(row.id) : []
  // 只勾选叶子，父节点由半选自动带出，避免回显把父节点误设全选
  const leafIds = collectLeafIds(menuOptions.value)
  const checked = ids.filter((id) => leafIds.includes(id))
  menuTreeRef.value?.setCheckedKeys(checked)
}

function collectLeafIds(list: MenuNode[]): number[] {
  const out: number[] = []
  const walk = (nodes: MenuNode[]) => {
    for (const n of nodes) {
      if (n.children && n.children.length) walk(n.children)
      else if (n.id) out.push(n.id)
    }
  }
  walk(list)
  return out
}

async function onAssignMenus() {
  const row = currentRow.value
  if (!row?.id || !menuTreeRef.value) return
  const checked = menuTreeRef.value.getCheckedKeys(false) as number[]
  const half = menuTreeRef.value.getHalfCheckedKeys() as number[]
  saving.value = true
  try {
    await assignRoleMenus(row.id, [...half, ...checked])
    ElMessage.success('已保存菜单权限')
    menuVisible.value = false
  } finally {
    saving.value = false
  }
}

async function onDelete(row: SysRole) {
  if (!row.id) return
  await fb.confirmDanger('删除角色', `确认删除角色「${row.roleName}」？该角色下的用户会失去对应菜单与按钮权限，且不可恢复。`, '删除')
  await deleteRole(row.id)
  ElMessage.success('已删除')
  load()
}

// 列显隐/顺序，存 sys_user_pref
const colPref = useTablePref('role', [
  { prop: 'roleName', label: '角色名' },  { prop: 'roleKey', label: '权限字符' },  { prop: 'sort', label: '排序' },  { prop: 'createTime', label: '创建时间' }
])

onMounted(async () => {
  // 菜单树是「分配菜单」弹窗用：只有拥有菜单查看权限的角色才预取，避免无权限角色 403
  if (userStore.hasPermi('sys:menu:list')) {
    try {
      menuOptions.value = await menuTree()
    } catch {
      menuOptions.value = []
    }
  }
  await load()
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
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>
