<template>
  <div class="page">
    <div class="stats">
      <div class="stat"><div class="v">{{ ov.count || 0 }}</div><div class="k">用品品种</div></div>
      <div class="stat" :class="{ warn: (ov.lowStock || 0) > 0 }">
        <div class="v">{{ ov.lowStock || 0 }}</div><div class="k">低于安全库存</div>
      </div>
      <div class="stat"><div class="v">{{ money(ov.totalValue) }}</div><div class="k">库存金额</div></div>
    </div>

    <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="检索">
        <el-input v-model="query.keyword" placeholder="编号或名称" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="类别">
        <el-select v-model="query.category" clearable placeholder="全部" style="width: 120px">
          <el-option v-for="(v, k) in CAT" :key="k" :label="v" :value="k" />
        </el-select>
      </el-form-item>
      <template #advanced>
        <el-form-item label="库存">
          <el-checkbox v-model="query.lowStockOnly">只看低库存</el-checkbox>
        </el-form-item>
      </template>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:sup:add"><el-button type="primary" @click="openEdit">新增用品</el-button></PermissionGate>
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
      <el-table-column prop="supplyNo" label="编号" width="150" />
      <el-table-column prop="supplyName" label="名称" min-width="160" show-overflow-tooltip />
      <el-table-column label="类别" width="90">
        <template #default="{ row }">{{ CAT[row.category] || row.category }}</template>
      </el-table-column>
      <el-table-column prop="spec" label="规格" width="140" show-overflow-tooltip />
      <el-table-column label="库存" width="110" align="right">
        <template #default="{ row }">
          <span :class="{ warn: row.lowStock }">{{ row.qty }} {{ row.unit }}</span>
        </template>
      </el-table-column>
      <el-table-column label="安全库存" width="100" align="right">
        <template #default="{ row }">{{ row.safeQty }} {{ row.unit }}</template>
      </el-table-column>
      <el-table-column label="单价" width="130" align="right">
        <template #default="{ row }">{{ money(row.price) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.lowStock" size="small" type="danger">需补货</el-tag>
          <el-tag v-else size="small" type="success">正常</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="oa:sup:in"><el-button link type="success" @click="openIn(row)">入库</el-button></PermissionGate>
          <PermissionGate code="oa:sup:out"><el-button link type="warning" @click="openOut(row)">领用</el-button></PermissionGate>
          <el-button link type="primary" @click="openRecords(row)">记录</el-button>
        </template>
      </el-table-column>
      <template #actions="{ row }">
        <PermissionGate code="oa:sup:in"><el-button size="small" type="success" plain @click="openIn(row)">入库</el-button></PermissionGate>
        <PermissionGate code="oa:sup:out"><el-button size="small" type="warning" plain @click="openOut(row)">领用</el-button></PermissionGate>
        <el-button size="small" plain @click="openRecords(row)">记录</el-button>
      </template>
    </ProTable>

    <el-pagination class="pager" background layout="total, prev, pager, next"
      :total="total"
      :current-page="pageNum"
      :page-size="pageSize"
      @current-change="onPageChange" />

    <!-- 新增 -->
    <AppDialog v-model="editVisible" title="新增用品" size="sm" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="90px">
        <el-form-item label="名称">
          <el-input v-model="form.supplyName" maxlength="200" />
        </el-form-item>
        <el-form-item label="类别">
          <el-select v-model="form.category" style="width: 140px">
            <el-option v-for="(v, k) in CAT" :key="k" :label="v" :value="k" />
          </el-select>
          <span class="tip">单位</span>
          <el-input v-model="form.unit" style="width: 90px; margin-left: 8px" placeholder="个" />
        </el-form-item>
        <el-form-item label="规格">
          <el-input v-model="form.spec" />
        </el-form-item>
        <el-form-item label="初始库存">
          <el-input-number v-model="form.qty" :min="0" :precision="2" />
          <span class="tip">安全库存</span>
          <el-input-number v-model="form.safeQty" :min="0" :precision="2" style="margin-left: 8px" />
        </el-form-item>
        <el-form-item label="单价">
          <el-input-number v-model="form.price" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="存放位置">
          <el-input v-model="form.location" placeholder="库房A架" />
        </el-form-item>
      </el-form>
    </AppDialog>

    <!-- 入库/领用 -->
    <AppDialog v-model="ioVisible" :title="ioAction === 'IN' ? '入库' : '领用'" size="sm">
      <p class="hint">{{ current?.supplyNo }} · {{ current?.supplyName }}（当前 {{ current?.qty }} {{ current?.unit }}）</p>
      <el-form label-width="80px">
        <el-form-item :label="ioAction === 'IN' ? '入库数量' : '领用数量'">
          <el-input-number v-model="ioQty" :min="0.01" :precision="2" />
          <span class="tip">{{ current?.unit }}</span>
        </el-form-item>
        <el-form-item v-if="ioAction === 'OUT'" label="领用人">
          <el-select v-model="ioUserId" filterable clearable style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="ioRemark" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="ioVisible = false">取消</el-button>
        <el-button type="primary" @click="onIO">确认</el-button>
      </template>
    </AppDialog>

    <!-- 记录 -->
    <AppDialog v-model="recordVisible" :title="'记录：' + (current?.supplyName || '全部')" size="md">
      <el-table :data="records" size="small" border max-height="440">
        <el-table-column prop="recordDate" label="日期" width="140" />
        <el-table-column label="动作" width="80">
          <template #default="{ row }">
            <el-tag :type="row.action === 'IN' ? 'success' : 'warning'" size="small">
              {{ row.action === 'IN' ? '入库' : '领用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="qty" label="数量" width="90" align="right" />
        <el-table-column label="变化" width="130" align="right">
          <template #default="{ row }">{{ row.beforeQty }} → {{ row.afterQty }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
      </el-table>
      <template #footer>
        <el-button type="primary" @click="recordVisible = false">关闭</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { TABLE_WIDTH, type ProColumn } from '@/components/pro/table-width'
import { useListPage } from '@/composables/useListPage'
import { computed, onMounted, ref } from 'vue'
import {
  pageSupplies, saveSupply, supplyIn, supplyOut, supplyRecords, supplyOverview,
  type Supply, type SupplyRecord
} from '@/api/supply'
import { pageUsers } from '@/api/system'
import { money } from '@/utils/format'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const saving = ref(false)
const users = ref<any[]>([])
const ov = ref<Record<string, any>>({})

const CAT: Record<string, string> = { OFFICE: '办公', CLEAN: '清洁', IT: 'IT耗材', OTHER: '其他' }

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
  onPageChange
} = useListPage<{ keyword: string; category: string; lowStockOnly: boolean }, Supply>({
  initialQuery: () => ({ keyword: '', category: '', lowStockOnly: false }),
  fetcher: async (params, signal) => {
    const res: any = await pageSupplies(params)
    if (!signal?.aborted) {
      // 统计卡跟列表一起刷，避免两个数字不同步
      supplyOverview().then((o) => (ov.value = o as any)).catch(() => {})
    }
    return res
  },
  defaultPageSize: 10
})

const activeCount = computed(
  () => (query.keyword ? 1 : 0) + (query.category ? 1 : 0) + (query.lowStockOnly ? 1 : 0)
)
const emptyText = computed(() =>
  activeCount.value > 0 ? '没有符合条件的用品' : '还没有办公用品，点「新增用品」建档'
)

/** 列声明：桌面表格与手机卡片共用 */
const columns: ProColumn<Supply>[] = [
  { key: 'supplyName', label: '名称', card: 'title' },
  { key: 'supplyNo', label: '编号', kind: 'code' },
  { key: 'category', label: '类别', formatter: (r) => CAT[r.category as string] || String(r.category ?? ''), card: 'summary' },
  { key: 'qty', label: '库存', formatter: (r) => `${r.qty} ${r.unit || ''}`, card: 'summary' },
  { key: 'lowStock', label: '状态', kind: 'status', formatter: (r) => (r.lowStock ? '需补货' : '正常') }
]

const editVisible = ref(false)
const ioVisible = ref(false)
const recordVisible = ref(false)
const form = ref<any>({ supplyName: '', category: 'OFFICE', spec: '', unit: '个', qty: 0, safeQty: 0, price: 0, location: '' })
const current = ref<Supply>()
const ioAction = ref<'IN' | 'OUT'>('IN')
const ioQty = ref(1)
const ioUserId = ref<number>()
const ioRemark = ref('')
const records = ref<SupplyRecord[]>([])
const editDirty = computed(
  () => editVisible.value && !!(form.value.supplyName || form.value.spec || form.value.location)
)


function openEdit() {
  form.value = { supplyName: '', category: 'OFFICE', spec: '', unit: '个', qty: 0, safeQty: 0, price: 0, location: '' }
  editVisible.value = true
}

async function onSave() {
  if (!form.value.supplyName) {
    fb.warn('请填名称')
    return
  }
  saving.value = true
  try {
    await saveSupply(form.value)
    fb.ok('已保存')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function openIn(row: Supply) {
  current.value = row
  ioAction.value = 'IN'
  ioQty.value = 1
  ioRemark.value = ''
  ioVisible.value = true
}

function openOut(row: Supply) {
  current.value = row
  ioAction.value = 'OUT'
  ioQty.value = 1
  ioUserId.value = undefined
  ioRemark.value = ''
  ioVisible.value = true
}

async function onIO() {
  if (!current.value?.id) return
  try {
    if (ioAction.value === 'IN') {
      await supplyIn(current.value.id, ioQty.value, ioRemark.value)
    } else {
      await supplyOut(current.value.id, ioQty.value, ioUserId.value, ioRemark.value)
    }
    fb.ok('已提交')
    ioVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '操作失败')
  }
}

async function openRecords(row?: Supply) {
  current.value = row
  try {
    records.value = (await supplyRecords({ supplyId: row?.id, limit: 100 })) as any
    recordVisible.value = true
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  }
}

onMounted(async () => {
  load()
  try {
    const res: any = await pageUsers({ pageNum: 1, pageSize: 300 })
    users.value = res?.rows || []
  } catch {
    users.value = []
  }
})
</script>

<style scoped>
.page { padding: 4px 0; }
.stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-bottom: 16px; }
.stat { background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); padding: 14px 16px; }
.stat.warn { border-color: #fecaca; background: #fef2f2; }
.stat .v { font-size: 22px; font-weight: 700; }
.stat .k { font-size: 12.5px; color: var(--text-3); margin-top: 2px; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.warn { color: #dc2626; font-weight: 600; }
.tip { font-size: 12.5px; color: var(--text-3); margin-left: 8px; }
.hint { font-size: 13px; color: var(--text-3); margin: 0 0 12px; }
</style>
