<template>
  <div class="page">
    <el-alert v-if="hasReminder" type="warning" :closable="false" style="margin-bottom: 12px">
      <template #title>
        <span v-if="reminders.insurance?.length">保险 30 天内到期：{{ reminders.insurance.join('、') }}　</span>
        <span v-if="reminders.inspection?.length">年检 30 天内到期：{{ reminders.inspection.join('、') }}</span>
      </template>
    </el-alert>

    <el-tabs v-model="tab">
      <el-tab-pane label="用车申请" name="apply">
        <ListSearchBar :active-count="query.status != null ? 1 : 0" :loading="loading" @search="searchApply" @reset="resetApply">
          <el-form-item label="状态">
            <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
              <el-option label="待派车" :value="0" />
              <el-option label="已派车" :value="1" />
              <el-option label="出车中" :value="2" />
              <el-option label="已归队" :value="3" />
            </el-select>
          </el-form-item>
        </ListSearchBar>

        <div class="toolbar">
          <PermissionGate code="oa:veh:apply"><el-button type="primary" @click="openApply">用车申请</el-button></PermissionGate>
        </div>

        <ProTable
          :rows="applies"
          :columns="applyColumns"
          :loading="loading"
          :error="applyError"
          :empty-text="applyEmptyText"
          row-key="id"
          @retry="loadApply"
        >
          <el-table-column prop="applyNo" label="单号" width="150" />
          <el-table-column prop="reason" label="事由" min-width="160" show-overflow-tooltip />
          <el-table-column prop="destination" label="目的地" width="140" show-overflow-tooltip />
          <el-table-column label="时间" width="140">
            <template #default="{ row }">
              <div>{{ (row.startTime || '').replace('T', ' ').slice(5, 16) }}</div>
              <div class="dim">至 {{ (row.endTime || '').replace('T', ' ').slice(5, 16) }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="passengers" label="人数" width="70" align="right" />
          <el-table-column label="车辆" width="110">
            <template #default="{ row }">{{ row.vehiclePlate || '-' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="stType(row.status)" size="small">{{ stText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <PermissionGate code="oa:veh:dispatch"><el-button v-if="row.status === 0" link type="success" @click="openDispatch(row)">派车</el-button></PermissionGate>
              <PermissionGate code="oa:veh:dispatch"><el-button v-if="row.status === 1" link type="primary" @click="onDepart(row)">出车</el-button></PermissionGate>
              <PermissionGate code="oa:veh:return"><el-button v-if="row.status === 2" link type="warning" @click="openReturn(row)">归队</el-button></PermissionGate>
              <PermissionGate code="oa:veh:apply"><el-button v-if="row.status < 3" link type="danger" @click="onCancel(row)">取消</el-button></PermissionGate>
            </template>
          </el-table-column>

          <template #actions="{ row }">
            <PermissionGate code="oa:veh:dispatch"><el-button v-if="row.status === 0" size="small" type="success" plain @click="openDispatch(row)">派车</el-button></PermissionGate>
            <PermissionGate code="oa:veh:dispatch"><el-button v-if="row.status === 1" size="small" type="primary" plain @click="onDepart(row)">出车</el-button></PermissionGate>
            <PermissionGate code="oa:veh:return"><el-button v-if="row.status === 2" size="small" type="warning" plain @click="openReturn(row)">归队</el-button></PermissionGate>
            <PermissionGate code="oa:veh:apply"><el-button v-if="(row.status ?? 0) < 3" size="small" type="danger" plain @click="onCancel(row)">取消</el-button></PermissionGate>
          </template>
        </ProTable>

        <el-pagination class="pager" background layout="total, prev, pager, next"
          :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
          @current-change="loadApply" />
      </el-tab-pane>

      <el-tab-pane label="车辆台账" name="vehicle">
        <div class="bar">
          <span class="dim">共 {{ vehicles.length }} 辆</span>
          <PermissionGate code="oa:veh:add"><el-button type="primary" @click="openVehicle()">新增车辆</el-button></PermissionGate>
        </div>
        <el-table :data="vehicles" v-loading="vehLoading" border>
          <el-table-column prop="plateNo" label="车牌" width="130" />
          <el-table-column prop="model" label="车型" min-width="160" />
          <el-table-column prop="seats" label="座位" width="80" align="right" />
          <el-table-column label="当前里程" width="120" align="right">
            <template #default="{ row }">{{ row.currentMileage || 0 }} km</template>
          </el-table-column>
          <el-table-column label="保险到期" width="130">
            <template #default="{ row }">
              <span :class="{ warn: row.insuranceSoon }">{{ row.insuranceDue || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="年检到期" width="130">
            <template #default="{ row }">
              <span :class="{ warn: row.inspectionSoon }">{{ row.inspectionDue || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="vsType(row.status)" size="small">{{ vsText(row.status) }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 用车申请 -->
    <AppDialog v-model="applyVisible" title="用车申请" size="sm" :dirty="applyDirty">
      <el-form label-width="90px">
        <el-form-item label="用车事由">
          <el-input v-model="form.reason" maxlength="200" placeholder="如：到客户现场处理设备故障" />
        </el-form-item>
        <el-form-item label="目的地">
          <el-input v-model="form.destination" maxlength="200" />
        </el-form-item>
        <el-form-item label="用车时间">
          <el-date-picker v-model="range" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss"
            start-placeholder="开始" end-placeholder="结束" style="width: 100%" />
        </el-form-item>
        <el-form-item label="随行人数">
          <el-input-number v-model="form.passengers" :min="1" :max="30" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onApply">提交</el-button>
      </template>
    </AppDialog>

    <!-- 派车 -->
    <AppDialog v-model="dispatchVisible" title="派车" size="sm">
      <p class="hint">{{ current?.applyNo }} · {{ current?.destination }}（{{ current?.passengers }} 人）</p>
      <el-form label-width="80px">
        <el-form-item label="车辆">
          <el-select v-model="dispatchVehicleId" style="width: 100%">
            <el-option v-for="v in freeVehicles" :key="v.id"
              :label="`${v.plateNo}（${v.model || ''} · ${v.seats} 座）`" :value="v.id as number" />
          </el-select>
        </el-form-item>
        <el-form-item label="司机">
          <el-select v-model="dispatchDriverId" filterable clearable style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dispatchVisible = false">取消</el-button>
        <el-button type="primary" @click="onDispatch">确认派车</el-button>
      </template>
    </AppDialog>

    <!-- 归队 -->
    <AppDialog v-model="returnVisible" title="归队登记" size="sm">
      <p class="hint">{{ current?.applyNo }} · {{ current?.vehiclePlate }}</p>
      <el-form label-width="90px">
        <el-form-item label="本次里程">
          <el-input-number v-model="returnMileage" :min="0" :precision="1" :step="10" />
          <span class="tip">km</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnVisible = false">取消</el-button>
        <el-button type="primary" @click="onReturn">确认归队</el-button>
      </template>
    </AppDialog>

    <!-- 新增车辆 -->
    <AppDialog v-model="vehicleVisible" title="新增车辆" size="sm">
      <el-form label-width="90px">
        <el-form-item label="车牌号">
          <el-input v-model="vform.plateNo" placeholder="渝A12345" />
        </el-form-item>
        <el-form-item label="车型">
          <el-input v-model="vform.model" placeholder="别克GL8" />
        </el-form-item>
        <el-form-item label="座位数">
          <el-input-number v-model="vform.seats" :min="2" :max="60" />
        </el-form-item>
        <el-form-item label="保险到期">
          <el-date-picker v-model="vform.insuranceDue" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="年检到期">
          <el-date-picker v-model="vform.inspectionDue" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="vehicleVisible = false">取消</el-button>
        <el-button type="primary" @click="onSaveVehicle">保存</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { computed, onMounted, ref  } from 'vue'
import {
  listVehicles, saveVehicle, pageVehicleApplies, applyVehicle, dispatchVehicle,
  departVehicle, returnVehicle, cancelVehicleApply, vehicleReminders,
  type Vehicle, type VehicleApply
} from '@/api/vehicle'
import { pageUsers } from '@/api/system'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const tab = ref('apply')
const loading = ref(false)
const applyError = ref<unknown>()
const vehLoading = ref(false)
const saving = ref(false)
const vehicles = ref<Vehicle[]>([])
const applies = ref<VehicleApply[]>([])
const total = ref(0)
const users = ref<any[]>([])
const reminders = ref<{ insurance: string[]; inspection: string[] }>({ insurance: [], inspection: [] })
const query = ref<any>({ status: undefined, pageNum: 1, pageSize: 10 })

const applyVisible = ref(false)
const dispatchVisible = ref(false)
const returnVisible = ref(false)
const vehicleVisible = ref(false)
const form = ref<any>({ reason: '', destination: '', passengers: 1 })
const range = ref<[string, string]>()
const current = ref<VehicleApply>()
const dispatchVehicleId = ref<number>()
const dispatchDriverId = ref<number>()
const returnMileage = ref(0)
const vform = ref<any>({ plateNo: '', model: '', seats: 5, insuranceDue: '', inspectionDue: '' })

const hasReminder = computed(() =>
  (reminders.value.insurance?.length || 0) + (reminders.value.inspection?.length || 0) > 0)
const freeVehicles = computed(() => vehicles.value.filter((v) => v.status === 0))

const ST: Record<number, { t: string; type: any }> = {
  0: { t: '待派车', type: 'info' },
  1: { t: '已派车', type: 'primary' },
  2: { t: '出车中', type: 'warning' },
  3: { t: '已归队', type: 'success' },
  4: { t: '已取消', type: 'danger' }
}
const stText = (s?: number) => ST[s ?? 0]?.t || '-'
const stType = (s?: number) => ST[s ?? 0]?.type || 'info'

const VS: Record<number, { t: string; type: any }> = {
  0: { t: '空闲', type: 'success' },
  1: { t: '出车', type: 'warning' },
  2: { t: '维修', type: 'info' },
  3: { t: '停用', type: 'danger' }
}
const vsText = (s?: number) => VS[s ?? 0]?.t || '-'
const vsType = (s?: number) => VS[s ?? 0]?.type || 'info'

const applyColumns = [
  { key: 'reason', label: '用车事由', card: 'title' as const },
  { key: 'applyNo', label: '单号', kind: 'code' as const },
  { key: 'destination', label: '目的地', card: 'summary' as const },
  { key: 'status', label: '状态', kind: 'status' as const, formatter: (r: VehicleApply) => stText(r.status) },
  { key: 'startTime', label: '开始时间', kind: 'date' as const, formatter: (r: VehicleApply) => (r.startTime || '').replace('T', ' ').slice(5, 16) }
]

const applyEmptyText = computed(() => (query.value.status != null ? '该状态下没有用车申请' : '还没有用车申请'))
const applyDirty = computed(
  () => applyVisible.value && !!(form.value.reason || form.value.destination)
)

function searchApply() {
  query.value.pageNum = 1
  loadApply()
}
function resetApply() {
  query.value.status = undefined
  query.value.pageNum = 1
  loadApply()
}

async function loadApply() {
  loading.value = true
  applyError.value = undefined
  try {
    const res: any = await pageVehicleApplies(query.value)
    applies.value = res?.rows || []
    total.value = res?.total || 0
  } catch (e) {
    applyError.value = e
  } finally {
    loading.value = false
  }
}

async function loadVehicles() {
  vehLoading.value = true
  try {
    vehicles.value = (await listVehicles()) as any
    reminders.value = (await vehicleReminders()) as any
  } catch {
    vehicles.value = []
  } finally {
    vehLoading.value = false
  }
}

function openApply() {
  form.value = { reason: '', destination: '', passengers: 1 }
  range.value = undefined
  applyVisible.value = true
}

async function onApply() {
  if (!form.value.reason || !form.value.destination) {
    fb.warn('事由和目的地必填')
    return
  }
  if (!range.value || range.value.length !== 2) {
    fb.warn('请选用车时间')
    return
  }
  saving.value = true
  try {
    await applyVehicle({ ...form.value, startTime: range.value[0], endTime: range.value[1] })
    fb.ok('已提交')
    applyVisible.value = false
    loadApply()
  } catch (e: any) {
    fb.fail(e?.message || '提交失败')
  } finally {
    saving.value = false
  }
}

function openDispatch(row: VehicleApply) {
  current.value = row
  dispatchVehicleId.value = undefined
  dispatchDriverId.value = undefined
  dispatchVisible.value = true
}

async function onDispatch() {
  if (!current.value?.id || !dispatchVehicleId.value) {
    fb.warn('请选车辆')
    return
  }
  try {
    await dispatchVehicle(current.value.id, dispatchVehicleId.value, dispatchDriverId.value)
    fb.ok('已派车')
    dispatchVisible.value = false
    loadApply()
    loadVehicles()
  } catch (e: any) {
    fb.fail(e?.message || '派车失败')
  }
}

async function onDepart(row: VehicleApply) {
  try {
    await departVehicle(row.id as number)
    fb.ok('已出车')
    loadApply()
    loadVehicles()
  } catch (e: any) {
    fb.fail(e?.message || '操作失败')
  }
}

function openReturn(row: VehicleApply) {
  current.value = row
  returnMileage.value = 0
  returnVisible.value = true
}

async function onReturn() {
  if (!current.value?.id) return
  try {
    await returnVehicle(current.value.id, returnMileage.value)
    fb.ok('已归队')
    returnVisible.value = false
    loadApply()
    loadVehicles()
  } catch (e: any) {
    fb.fail(e?.message || '归队失败')
  }
}

async function onCancel(row: VehicleApply) {
  const yes = await fb.confirmDanger('取消用车', `确认取消「${row.applyNo}」？`, '取消')
  if (!yes) return
  try {
    await cancelVehicleApply(row.id as number, '申请人取消')
    fb.ok('已取消')
    loadApply()
  } catch (e: any) {
    fb.fail(e?.message || '取消失败')
  }
}

function openVehicle() {
  vform.value = { plateNo: '', model: '', seats: 5, insuranceDue: '', inspectionDue: '' }
  vehicleVisible.value = true
}

async function onSaveVehicle() {
  if (!vform.value.plateNo) {
    fb.warn('请填车牌')
    return
  }
  try {
    await saveVehicle(vform.value)
    fb.ok('已保存')
    vehicleVisible.value = false
    loadVehicles()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  }
}

onMounted(async () => {
  loadApply()
  loadVehicles()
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
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.dim { color: var(--text-3); font-size: 12.5px; }
.warn { color: #dc2626; font-weight: 600; }
.hint { font-size: 13px; color: var(--text-3); margin: 0 0 12px; }
.tip { font-size: 12.5px; color: var(--text-3); margin-left: 8px; }
</style>
