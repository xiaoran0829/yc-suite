<template>
  <div class="page">
    <div class="stats">
      <div class="stat"><div class="v">{{ ov.count || 0 }}</div><div class="k">资产总数</div></div>
      <div class="stat"><div class="v">{{ money(ov.totalValue) }}</div><div class="k">原值合计</div></div>
      <div class="stat"><div class="v ok">{{ money(ov.netValue) }}</div><div class="k">净值合计</div></div>
      <div class="stat"><div class="v">{{ ov.inUse || 0 }}</div><div class="k">在用</div></div>
      <div class="stat"><div class="v">{{ ov.inStore || 0 }}</div><div class="k">在库</div></div>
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
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 110px">
            <el-option label="在库" :value="0" />
            <el-option label="在用" :value="1" />
            <el-option label="维修中" :value="2" />
            <el-option label="已报废" :value="3" />
          </el-select>
        </el-form-item>
      </template>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:asset:add"><el-button type="primary" @click="openEdit()">新增资产</el-button></PermissionGate>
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
      <el-table-column prop="assetNo" label="资产编号" width="150" />
      <el-table-column prop="assetName" label="名称" min-width="180" show-overflow-tooltip />
      <el-table-column label="类别" width="90">
        <template #default="{ row }">{{ CAT[row.category] || row.category }}</template>
      </el-table-column>
      <el-table-column label="原值" width="120" align="right">
        <template #default="{ row }">{{ money(row.originalValue) }}</template>
      </el-table-column>
      <el-table-column label="净值" width="120" align="right">
        <template #default="{ row }"><span class="ok">{{ money(row.netValue) }}</span></template>
      </el-table-column>
      <el-table-column prop="location" label="位置" width="120" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="stType(row.status)" size="small">{{ stText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <PermissionGate code="oa:asset:use"><el-button v-if="row.status === 0" link type="success" @click="openReceive(row)">领用</el-button></PermissionGate>
          <PermissionGate code="oa:asset:use"><el-button v-if="row.status === 1" link type="warning" @click="onReturn(row)">归还</el-button></PermissionGate>
          <PermissionGate code="oa:asset:transfer"><el-button v-if="row.status < 3" link type="primary" @click="openTransfer(row)">调拨</el-button></PermissionGate>
          <PermissionGate code="oa:asset:scrap"><el-button v-if="row.status < 3" link type="danger" @click="onScrap(row)">报废</el-button></PermissionGate>
        </template>
      </el-table-column>
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">详情</el-button>
        <PermissionGate code="oa:asset:use"><el-button v-if="row.status === 0" size="small" type="success" plain @click="openReceive(row)">领用</el-button></PermissionGate>
        <PermissionGate code="oa:asset:use"><el-button v-if="row.status === 1" size="small" type="warning" plain @click="onReturn(row)">归还</el-button></PermissionGate>
        <PermissionGate code="oa:asset:transfer"><el-button v-if="(row.status ?? 0) < 3" size="small" plain @click="openTransfer(row)">调拨</el-button></PermissionGate>
        <PermissionGate code="oa:asset:scrap"><el-button v-if="(row.status ?? 0) < 3" size="small" type="danger" plain @click="onScrap(row)">报废</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination class="pager" background layout="total, prev, pager, next"
      :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
      @current-change="load" />

    <!-- 新增 -->
    <AppDialog v-model="editVisible" :title="form.id ? '编辑资产' : '新增资产'" size="md" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="100px">
        <el-form-item label="资产名称">
          <el-input v-model="form.assetName" maxlength="200" />
        </el-form-item>
        <el-form-item label="类别">
          <el-select v-model="form.category" style="width: 140px">
            <el-option v-for="(v, k) in CAT" :key="k" :label="v" :value="k" />
          </el-select>
          <span class="tip">规格</span>
          <el-input v-model="form.spec" style="width: 200px; margin-left: 8px" />
        </el-form-item>
        <el-form-item label="购置日期">
          <el-date-picker v-model="form.purchaseDate" type="date" value-format="YYYY-MM-DD" style="width: 160px" />
        </el-form-item>
        <el-form-item label="原值">
          <el-input-number v-model="form.originalValue" :min="0" :precision="2" :step="1000" style="width: 150px" />
          <span class="tip">残值率(%)</span>
          <el-input-number v-model="form.residualRate" :min="0" :max="100" :precision="2"
            style="width: 110px; margin-left: 8px" />
        </el-form-item>
        <el-form-item label="折旧月数">
          <el-input-number v-model="form.usefulMonths" :min="1" :max="360" />
          <span class="tip">默认 60（5 年）</span>
        </el-form-item>
        <el-form-item label="存放地点">
          <el-input v-model="form.location" placeholder="如：办公楼 3 楼" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>

    <!-- 领用 -->
    <AppDialog v-model="receiveVisible" title="资产领用" size="sm">
      <p class="hint">{{ current?.assetNo }} · {{ current?.assetName }}</p>
      <el-form label-width="80px">
        <el-form-item label="使用人">
          <el-select v-model="receiveUserId" filterable style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="receiveRemark" placeholder="领用原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="receiveVisible = false">取消</el-button>
        <el-button type="primary" @click="onReceive">确认领用</el-button>
      </template>
    </AppDialog>

    <!-- 调拨 -->
    <AppDialog v-model="transferVisible" title="资产调拨" size="sm">
      <p class="hint">{{ current?.assetNo }} · {{ current?.assetName }}</p>
      <el-form label-width="80px">
        <el-form-item label="调给">
          <el-select v-model="transferUserId" filterable clearable placeholder="选人（留空则回库）" style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因">
          <el-input v-model="transferRemark" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="transferVisible = false">取消</el-button>
        <el-button type="primary" @click="onTransfer">确认调拨</el-button>
      </template>
    </AppDialog>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.assetName || '资产详情'" size="md">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="资产编号">{{ detail?.assetNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ stText(detail?.status) }}</el-descriptions-item>
        <el-descriptions-item label="原值">{{ money(detail?.originalValue) }}</el-descriptions-item>
        <el-descriptions-item label="净值">{{ money(detail?.netValue) }}</el-descriptions-item>
        <el-descriptions-item label="月折旧">{{ money(detail?.monthDepreciation) }}</el-descriptions-item>
        <el-descriptions-item label="累计折旧">{{ money(detail?.accumulatedDepreciation) }}</el-descriptions-item>
        <el-descriptions-item label="购置日期">{{ detail?.purchaseDate }}</el-descriptions-item>
        <el-descriptions-item label="折旧月数">{{ detail?.usefulMonths }} 月</el-descriptions-item>
      </el-descriptions>
      <div class="block">
        <b>变动记录</b>
        <el-table :data="changes" size="small" border style="margin-top: 8px" max-height="260">
          <el-table-column prop="changeDate" label="日期" width="140" />
          <el-table-column label="动作" width="90">
            <template #default="{ row }">{{ ACT[row.action] || row.action }}</template>
          </el-table-column>
          <el-table-column prop="amount" label="金额" width="130" align="right">
            <template #default="{ row }">{{ row.amount ? money(row.amount) : '-' }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="说明" min-width="180" show-overflow-tooltip />
        </el-table>
      </div>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { computed, onMounted, ref } from 'vue'
import {
  pageAssets, getAsset, assetChanges, saveAsset, receiveAsset, returnAsset,
  transferAsset, scrapAsset, assetOverview, type Asset, type AssetChange
} from '@/api/asset'
import { pageUsers } from '@/api/system'
import { money } from '@/utils/format'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const loading = ref(false)
const error = ref<unknown>()
const saving = ref(false)
const rows = ref<Asset[]>([])
const total = ref(0)
const users = ref<any[]>([])
const ov = ref<Record<string, any>>({})
const query = ref<any>({ keyword: '', category: '', status: undefined, pageNum: 1, pageSize: 10 })

const editVisible = ref(false)
const receiveVisible = ref(false)
const transferVisible = ref(false)
const detailVisible = ref(false)
const form = ref<any>({ assetName: '', category: 'EQ', spec: '', originalValue: 0, residualRate: 5, usefulMonths: 60, location: '', remark: '' })
const current = ref<Asset>()
const detail = ref<Asset>()
const changes = ref<AssetChange[]>([])
const receiveUserId = ref<number>()
const receiveRemark = ref('')
const transferUserId = ref<number>()
const transferRemark = ref('')

const CAT: Record<string, string> = { EQ: '设备', IT: '电脑办公', FURN: '家具', VEH: '车辆', OTHER: '其他' }
const ACT: Record<string, string> = { RECEIVE: '领用', RETURN: '归还', TRANSFER: '调拨', REPAIR: '维修', SCRAP: '报废' }
const ST: Record<number, { t: string; type: any }> = {
  0: { t: '在库', type: 'info' },
  1: { t: '在用', type: 'success' },
  2: { t: '维修中', type: 'warning' },
  3: { t: '已报废', type: 'danger' },
  4: { t: '已调拨', type: 'primary' }
}
const stText = (s?: number) => ST[s ?? 0]?.t || '-'
const stType = (s?: number) => ST[s ?? 0]?.type || 'info'

const columns = [
  { key: 'assetName', label: '资产名称', card: 'title' as const },
  { key: 'assetNo', label: '资产编号', kind: 'code' as const },
  { key: 'originalValue', label: '原值', kind: 'amount' as const, formatter: (r: Asset) => money(r.originalValue) },
  { key: 'location', label: '位置', card: 'summary' as const },
  { key: 'status', label: '状态', kind: 'status' as const, formatter: (r: Asset) => stText(r.status) }
]

const activeCount = computed(
  () => [query.value.keyword, query.value.category, query.value.status].filter((v) => v !== '' && v != null).length
)
const emptyText = computed(() => (activeCount.value > 0 ? '没有符合条件的资产' : '还没有资产，点「新增资产」建档'))

function search() {
  query.value.pageNum = 1
  load()
}
function reset() {
  query.value.keyword = ''
  query.value.category = ''
  query.value.status = undefined
  query.value.pageNum = 1
  load()
}

async function load() {
  loading.value = true
  error.value = undefined
  try {
    const res: any = await pageAssets(query.value)
    rows.value = res?.rows || []
    total.value = res?.total || 0
    ov.value = (await assetOverview()) as any
  } catch (e) {
    error.value = e
  } finally {
    loading.value = false
  }
}

const formSnapshot = ref('')
const editDirty = computed(() => editVisible.value && JSON.stringify(form.value) !== formSnapshot.value)

function openEdit() {
  form.value = { assetName: '', category: 'EQ', spec: '', originalValue: 0, residualRate: 5, usefulMonths: 60, location: '', remark: '' }
  formSnapshot.value = JSON.stringify(form.value)
  editVisible.value = true
}

async function onSave() {
  if (!form.value.assetName) {
    fb.warn('请填资产名称')
    return
  }
  saving.value = true
  try {
    await saveAsset(form.value)
    fb.ok('已保存')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function openReceive(row: Asset) {
  current.value = row
  receiveUserId.value = undefined
  receiveRemark.value = ''
  receiveVisible.value = true
}

async function onReceive() {
  if (!current.value?.id || !receiveUserId.value) {
    fb.warn('请选使用人')
    return
  }
  try {
    await receiveAsset(current.value.id, undefined, receiveUserId.value, receiveRemark.value)
    fb.ok('已领用')
    receiveVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '领用失败')
  }
}

async function onReturn(row: Asset) {
  const yes = await fb.confirmDanger('归还资产', `确认「${row.assetName}」归还入库？`, '归还')
  if (!yes) return
  try {
    await returnAsset(row.id as number)
    fb.ok('已归还')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '归还失败')
  }
}

function openTransfer(row: Asset) {
  current.value = row
  transferUserId.value = row.keeperId
  transferRemark.value = ''
  transferVisible.value = true
}

async function onTransfer() {
  if (!current.value?.id) return
  try {
    await transferAsset(current.value.id, undefined, transferUserId.value, transferRemark.value)
    fb.ok('已调拨')
    transferVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '调拨失败')
  }
}

async function onScrap(row: Asset) {
  const yes = await fb.confirmDanger('报废资产', `确认报废「${row.assetName}」？报废后不可恢复。`, '报废')
  if (!yes) return
  try {
    await scrapAsset(row.id as number, 0, '人工报废')
    fb.ok('已报废')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '报废失败')
  }
}

async function openDetail(row: Asset) {
  try {
    detail.value = (await getAsset(row.id as number)) as any
    changes.value = (await assetChanges(row.id as number)) as any
    detailVisible.value = true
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
.stats { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; margin-bottom: 16px; }
.stat { background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); padding: 14px 16px; }
.stat .v { font-size: 20px; font-weight: 700; }
.stat .v.ok { color: #16a34a; }
.stat .k { font-size: 12.5px; color: var(--text-3); margin-top: 2px; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.tip { font-size: 12.5px; color: var(--text-3); margin-left: 12px; }
.hint { font-size: 13px; color: var(--text-3); margin: 0 0 12px; }
.block { margin-top: 14px; }
.block b { font-size: 13.5px; }
.ok { color: #16a34a; }
</style>
