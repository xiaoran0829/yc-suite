<template>
  <div class="page">
    <div class="bar">
      <el-radio-group v-model="category" @change="load">
        <el-radio-button :value="''">全部</el-radio-button>
        <el-radio-button :value="'ASSET'">资产</el-radio-button>
        <el-radio-button :value="'LIABILITY'">负债</el-radio-button>
        <el-radio-button :value="'EQUITY'">权益</el-radio-button>
        <el-radio-button :value="'COST'">成本</el-radio-button>
        <el-radio-button :value="'PROFIT'">损益</el-radio-button>
      </el-radio-group>
      <div class="right">
        <PermissionGate code="fin:account:add"><el-button type="primary" @click="openCreate()">新增科目</el-button></PermissionGate>
      </div>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="还没有会计科目，点右上「新增科目」"
      row-key="accountCode"
      mobile-mode="table"
      @retry="load"
    >
      <el-table-column prop="accountCode" label="科目编码" width="150" />
      <el-table-column prop="accountName" label="科目名称" min-width="200" />
      <el-table-column label="类别" width="100">
        <template #default="{ row }">{{ categoryText(row.category) }}</template>
      </el-table-column>
      <el-table-column label="余额方向" width="100">
        <template #default="{ row }">
          <el-tag :type="row.direction === 'DEBIT' ? 'primary' : 'success'" size="small">
            {{ row.direction === 'DEBIT' ? '借' : '贷' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="末级" width="90">
        <template #default="{ row }">
          <el-tag v-if="row.isDetail === 1" type="success" size="small">可记账</el-tag>
          <span v-else class="dim">汇总</span>
        </template>
      </el-table-column>
      <el-table-column label="辅助核算" width="130">
        <template #default="{ row }">
          <span class="dim">{{ row.auxTypes || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="fin:account:edit"><el-button link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="fin:account:edit"><el-button link type="danger" @click="onRemove(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>
    </ProTable>

    <AppDialog v-model="visible" :title="form.id ? '编辑科目' : '新增科目'" size="sm">
      <el-form label-width="96px">
        <el-form-item label="上级科目" v-if="!form.id">
          <el-input v-model="form.parentCode" placeholder="留空为一级科目（4 位编码）" />
        </el-form-item>
        <el-form-item label="科目编码">
          <el-input v-model="form.accountCode" :disabled="!!form.id" :placeholder="form.parentCode ? '留空自动生成' : '如 1003'" />
        </el-form-item>
        <el-form-item label="科目名称">
          <el-input v-model="form.accountName" maxlength="50" />
        </el-form-item>
        <el-form-item label="余额方向">
          <el-select v-model="form.direction" style="width: 100%">
            <el-option label="借方" value="DEBIT" />
            <el-option label="贷方" value="CREDIT" />
          </el-select>
        </el-form-item>
        <el-form-item label="辅助核算">
          <el-input v-model="form.auxTypes" placeholder="DEPT/CUSTOMER/SUPPLIER，多个用逗号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import PermissionGate from '@/components/PermissionGate.vue'
import { listAccounts, createAccount, updateAccount, removeAccount, type FinAccount } from '@/api/fin'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const category = ref('')
const rows = ref<any[]>([])
const visible = ref(false)
const form = ref<Partial<FinAccount>>({})

const CATEGORY: Record<string, string> = {
  ASSET: '资产', LIABILITY: '负债', EQUITY: '权益', COST: '成本', PROFIT: '损益'
}
function categoryText(c?: string) {
  return c ? CATEGORY[c] || c : '-'
}

/** 平铺列表转树：1002 → 100201 挂在 1002 下 */
function toTree(list: FinAccount[]) {
  const map = new Map<string, any>()
  const roots: any[] = []
  list.forEach((a) => map.set(a.accountCode as string, { ...a, children: [] }))
  list.forEach((a) => {
    const node = map.get(a.accountCode as string)
    if (a.parentCode && map.has(a.parentCode)) {
      map.get(a.parentCode).children.push(node)
    } else {
      roots.push(node)
    }
  })
  // 清掉空 children，避免表格显示展开箭头
  const clean = (arr: any[]): any[] =>
    arr.map((n) => {
      if (n.children?.length) return { ...n, children: clean(n.children) }
      const { children, ...rest } = n
      return rest
    })
  return clean(roots)
}

/** 树形科目表：ProTable 卡片无法表达父子层级，手机端保留表格（可横向滚动） */
const columns = computed<ProColumn<FinAccount>[]>(() => [
  { key: 'accountCode', label: '科目编码', kind: 'code' },
  { key: 'accountName', label: '科目名称' },
  { key: 'category', label: '类别', formatter: (r) => categoryText(r.category) },
  { key: 'direction', label: '余额方向', formatter: (r) => (r.direction === 'DEBIT' ? '借' : '贷') },
  { key: 'isDetail', label: '末级', formatter: (r) => (r.isDetail === 1 ? '可记账' : '汇总') },
  { key: 'auxTypes', label: '辅助核算', formatter: (r) => r.auxTypes || '—' },
  { key: 'actions', label: '操作', kind: 'actions' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const list = (await listAccounts(category.value || undefined)) as unknown as FinAccount[]
    rows.value = toTree(list || [])
  } catch (e) {
    rows.value = []
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function openCreate(parent?: FinAccount) {
  form.value = { parentCode: parent?.accountCode || '', direction: 'DEBIT' }
  visible.value = true
}

function openEdit(row: FinAccount) {
  form.value = { ...row }
  visible.value = true
}

async function onSave() {
  if (!form.value.accountName) {
    fb.warn('请填科目名称')
    return
  }
  saving.value = true
  try {
    if (form.value.id) {
      await updateAccount(form.value)
    } else {
      await createAccount(form.value)
    }
    fb.ok('已保存')
    visible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onRemove(row: FinAccount) {
  const yes = await fb.confirmDanger('删除科目', `确认删除「${row.accountCode} ${row.accountName}」？有下级科目或已记账的科目不能删。`, '删除')
  if (!yes) return
  try {
    await removeAccount(row.id as number)
    fb.ok('已删除')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '删除失败')
  }
}

onMounted(load)
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.right { display: flex; gap: 8px; }
.dim { color: var(--text-3); }
</style>
