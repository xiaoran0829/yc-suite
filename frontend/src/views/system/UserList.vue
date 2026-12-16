<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="账号 / 姓名" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="部门">
        <el-tree-select
          v-model="query.deptId"
          :data="deptOptions"
          :props="{ label: 'deptName', children: 'children' }"
          node-key="id"
          check-strictly
          clearable
          placeholder="全部"
          style="width: 180px"
        />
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
      <PermissionGate code="sys:user:add"><el-button type="primary" @click="openCreate">新增用户</el-button></PermissionGate>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有用户，点右上「新增用户」"
      row-key="id"
      @retry="load"
    >
      <el-table-column v-if="colPref.visible('username')" prop="username" label="账号" width="150" />
      <el-table-column v-if="colPref.visible('nickname')" prop="nickname" label="姓名" width="150" show-overflow-tooltip />
      <el-table-column label="部门" width="150">
        <template #default="{ row }">{{ deptName(row.deptId) }}</template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('mobile')" prop="mobile" label="手机号" width="140" />
      <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('createTime')" prop="createTime" label="创建时间" width="140" show-overflow-tooltip />
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="sys:user:edit"><el-button link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <el-dropdown trigger="click" @command="(c: string) => onRowCommand(c, row)">
            <el-button link type="primary">更多 ▾</el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <PermissionGate code="sys:user:edit"><el-dropdown-item command="role">分配角色</el-dropdown-item></PermissionGate>
                <PermissionGate code="sys:user:resetPwd"><el-dropdown-item command="pwd">重置密码</el-dropdown-item></PermissionGate>
                <PermissionGate code="sys:user:edit"><el-dropdown-item command="toggle">{{ row.status === 1 ? '停用账号' : '启用账号' }}</el-dropdown-item></PermissionGate>
                <PermissionGate code="sys:user:remove"><el-dropdown-item command="delete" divided>删除账号</el-dropdown-item></PermissionGate>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <PermissionGate code="sys:user:edit"><el-button size="small" @click="openEdit(row)">编辑</el-button></PermissionGate>
        <el-dropdown trigger="click" @command="(c: string) => onRowCommand(c, row)">
          <el-button size="small" type="primary" plain>更多 ▾</el-button>
          <template #dropdown>
            <el-dropdown-menu>
              <PermissionGate code="sys:user:edit"><el-dropdown-item command="role">分配角色</el-dropdown-item></PermissionGate>
              <PermissionGate code="sys:user:resetPwd"><el-dropdown-item command="pwd">重置密码</el-dropdown-item></PermissionGate>
              <PermissionGate code="sys:user:edit"><el-dropdown-item command="toggle">{{ row.status === 1 ? '停用账号' : '启用账号' }}</el-dropdown-item></PermissionGate>
              <PermissionGate code="sys:user:remove"><el-dropdown-item command="delete" divided>删除账号</el-dropdown-item></PermissionGate>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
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

    <!-- 新增 / 编辑 -->
    <AppDialog v-model="editVisible" :title="form.id ? '编辑用户' : '新增用户'" size="md">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="账号" prop="username">
          <el-input v-model="form.username" :disabled="!!form.id" maxlength="50" />
        </el-form-item>
        <el-form-item label="姓名" prop="nickname">
          <el-input v-model="form.nickname" maxlength="50" />
        </el-form-item>
        <el-form-item v-if="!form.id" label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password maxlength="64" placeholder="登录初始密码" />
        </el-form-item>
        <el-form-item label="部门">
          <el-tree-select
            v-model="form.deptId"
            :data="deptOptions"
            :props="{ label: 'deptName', children: 'children' }"
            node-key="id"
            check-strictly
            clearable
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.mobile" maxlength="20" />
        </el-form-item>
        <el-form-item label="邮箱">
          <el-input v-model="form.email" maxlength="100" />
        </el-form-item>
        <el-form-item label="企微 UserID">
          <el-input v-model="form.wecomUserId" maxlength="64" placeholder="推送审批消息用，可留空" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple placeholder="可多选" style="width: 100%">
            <el-option v-for="r in roleOptions" :key="r.id" :label="r.roleName" :value="r.id!" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>

    <!-- 分配角色 -->
    <AppDialog v-model="roleVisible" title="分配角色" size="sm">
      <el-select v-model="roleIds" multiple placeholder="可多选" style="width: 100%">
        <el-option v-for="r in roleOptions" :key="r.id" :label="r.roleName" :value="r.id!" />
      </el-select>
      <template #footer>
        <el-button @click="roleVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onAssignRole">保存</el-button>
      </template>
    </AppDialog>

    <!-- 重置密码 -->
    <AppDialog v-model="pwdVisible" title="重置密码" size="sm">
      <el-form label-width="90px">
        <el-form-item label="新密码">
          <el-input v-model="newPassword" type="password" show-password maxlength="64" placeholder="6-64 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onResetPwd">确定</el-button>
      </template>
    </AppDialog>
    <ColumnSetting :pref="colPref" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import PermissionGate from '@/components/PermissionGate.vue'
import ColumnSetting from '@/components/ColumnSetting.vue'
import { useTablePref } from '@/composables/useTablePref'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useFeedback } from '@/composables/useFeedback'
import { useUserStore } from '@/store/user'
import {

  changeUserStatus,
  createUser,
  deleteUser,
  deptTree,
  getUserRoleIds,
  pageRoles,
  pageUsers,
  resetUserPassword,
  updateUser,
  type DeptNode,
  type SysRole,
  type SysUser,
  type UserForm
} from '@/api/system'

const fb = useFeedback()
const userStore = useUserStore()

const loading = ref(false)
const loadError = ref('')

// 列显隐/顺序，存 sys_user_pref
const colPref = useTablePref('user', [
  { prop: 'username', label: '登录账号' },
  { prop: 'nickname', label: '姓名' },
  { prop: 'deptName', label: '部门' },
  { prop: 'mobile', label: '手机号' },
  { prop: 'email', label: '邮箱', defaultVisible: false },
  { prop: 'status', label: '状态' },
  { prop: 'createTime', label: '创建时间' }
])

const saving = ref(false)
const rows = ref<SysUser[]>([])
const total = ref(0)
const deptOptions = ref<DeptNode[]>([])
const roleOptions = ref<SysRole[]>([])

const query = reactive({
  keyword: '',
  deptId: undefined as number | undefined,
  status: undefined as number | undefined,
  pageNum: 1,
  pageSize: 10
})

const editVisible = ref(false)
const roleVisible = ref(false)
const pwdVisible = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<UserForm & { id?: number }>({ status: 1, roleIds: [] })
const currentRow = ref<SysUser>()
const roleIds = ref<number[]>([])
const newPassword = ref('')

const rules: FormRules = {
  username: [{ required: true, message: '账号不能为空', trigger: 'blur' }],
  nickname: [{ required: true, message: '姓名不能为空', trigger: 'blur' }],
  password: [{ required: true, message: '密码不能为空', trigger: 'blur' }]
}

/** 移动端卡片字段：标题=姓名，状态=账号状态，元信息=账号/部门/手机 */
const columns = computed<ProColumn<SysUser>[]>(() => [
  { key: 'nickname', label: '姓名', card: 'title' },
  { key: 'username', label: '账号', kind: 'code', card: 'meta' },
  { key: 'deptId', label: '部门', formatter: (r) => deptName(r.deptId) },
  { key: 'mobile', label: '手机号' },
  { key: 'email', label: '邮箱' },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => (r.status === 1 ? '正常' : '停用') },
  { key: 'createTime', label: '创建时间', kind: 'date', formatter: (r) => (r.createTime ? String(r.createTime).replace('T', ' ').slice(0, 16) : '—') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await pageUsers({ ...query })
    rows.value = res.rows
    total.value = res.total
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.pageNum = 1
  load()
}

function onReset() {
  query.keyword = ''
  query.deptId = undefined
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

/** deptId → 名称（树扁平查找） */
function deptName(id?: number) {
  if (!id) return '-'
  const find = (list: DeptNode[]): string | undefined => {
    for (const d of list) {
      if (d.id === id) return d.deptName
      const hit = d.children && find(d.children)
      if (hit) return hit
    }
    return undefined
  }
  return find(deptOptions.value) ?? '-'
}

function openCreate() {
  form.id = undefined
  form.username = ''
  form.nickname = ''
  form.password = ''
  form.deptId = undefined
  form.mobile = ''
  form.email = ''
  form.wecomUserId = ''
  form.status = 1
  form.remark = ''
  form.roleIds = []
  editVisible.value = true
}

/** 操作列「更多」下拉分发 */
function onRowCommand(cmd: string, row: SysUser) {
  if (cmd === 'role') return openRole(row)
  if (cmd === 'pwd') return openResetPwd(row)
  if (cmd === 'toggle') return onToggleStatus(row)
  if (cmd === 'delete') return onDelete(row)
}

async function openEdit(row: SysUser) {
  form.id = row.id
  form.username = row.username
  form.nickname = row.nickname
  form.password = undefined
  form.deptId = row.deptId
  form.mobile = row.mobile
  form.email = row.email
  form.status = row.status ?? 1
  form.remark = (row as UserForm).remark
  form.roleIds = row.id ? await getUserRoleIds(row.id) : []
  editVisible.value = true
}

async function onSave() {
  if (!formRef.value) return
  await formRef.value.validate()
  saving.value = true
  try {
    if (form.id) {
      const { password, ...rest } = form
      await updateUser(form.id, { ...rest })
    } else {
      await createUser({ ...form })
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openRole(row: SysUser) {
  currentRow.value = row
  roleIds.value = row.id ? await getUserRoleIds(row.id) : []
  roleVisible.value = true
}

async function onAssignRole() {
  const row = currentRow.value
  if (!row?.id) return
  saving.value = true
  try {
    await updateUser(row.id, { roleIds: roleIds.value })
    ElMessage.success('已保存角色')
    roleVisible.value = false
  } finally {
    saving.value = false
  }
}

function openResetPwd(row: SysUser) {
  currentRow.value = row
  newPassword.value = ''
  pwdVisible.value = true
}

async function onResetPwd() {
  const row = currentRow.value
  if (!row?.id) return
  if (!newPassword.value || newPassword.value.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  saving.value = true
  try {
    await resetUserPassword(row.id, newPassword.value)
    ElMessage.success('密码已重置')
    pwdVisible.value = false
  } finally {
    saving.value = false
  }
}

async function onToggleStatus(row: SysUser) {
  if (!row.id) return
  const next = row.status === 1 ? 0 : 1
  await changeUserStatus(row.id, next)
  ElMessage.success(next === 1 ? '已启用' : '已停用')
  load()
}

async function onDelete(row: SysUser) {
  if (!row.id) return
  await fb.confirmDanger('删除用户', `确认删除用户「${row.nickname || row.username}」？该账号将无法登录，历史单据保留但操作人显示为已删除，且不可恢复。`, '删除')
  await deleteUser(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  // 部门树 / 角色下拉是选填数据源：没有对应接口权限时不要让整页报 403
  try {
    deptOptions.value = await deptTree()
  } catch {
    deptOptions.value = []
  }
  // 没有角色管理权限的角色（例如 hr_admin）不请求角色列表，避免 403 控制台红字
  if (userStore.hasPermi('sys:role:list')) {
    try {
      const r = await pageRoles({ pageNum: 1, pageSize: 200 })
      roleOptions.value = r.rows
    } catch {
      roleOptions.value = []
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
