<template>
  <div class="page">
    <el-alert
      v-if="usingMock"
      class="mock-tip"
      type="info"
      :closable="false"
      show-icon
      title="当前为本地 Mock 数据（后端未就绪）"
      description="数据存于浏览器 localStorage，可在页面右上「重置演示数据」恢复种子。联调时设置 VITE_WF_USE_MOCK=false 切换真接口。"
    />

    <el-form :inline="true" :model="query" class="filter">
      <el-form-item label="业务类型">
        <el-select v-model="query.bizType" placeholder="全部" clearable style="width: 150px" @change="onSearch">
          <el-option v-for="b in bizTypes" :key="b.value" :label="b.label" :value="b.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px" @change="onSearch">
          <el-option label="草稿" :value="0" />
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="2" />
        </el-select>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" placeholder="定义键 / 名称" clearable style="width: 200px" @keyup.enter="onSearch" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="onSearch">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <PermissionGate code="wf:def:edit"><el-button type="primary" @click="goCreate">新建流程定义</el-button></PermissionGate>
      <el-button v-if="usingMock" @click="onResetMock">重置演示数据</el-button>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="没有找到匹配的流程定义"
      row-key="id"
      @retry="load"
    >
      <el-table-column label="流程名称" min-width="230" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="def-name">{{ row.name || '未命名流程' }}</div>
          <div class="def-key">{{ row.defKey }}</div>
        </template>
      </el-table-column>
      <el-table-column label="业务类型" width="120">
        <template #default="{ row }">{{ bizTypeText(row.bizType) }}</template>
      </el-table-column>
      <el-table-column label="版本" width="80" align="center">
        <template #default="{ row }">v{{ row.version }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="更新时间" width="150">
        <template #default="{ row }">{{ fmtTime(row.updateTime || row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <PermissionGate code="wf:def:edit"><el-button link type="primary" @click="goDesign(row)">设计</el-button></PermissionGate>
          <PermissionGate code="wf:def:publish"><el-button link type="success" @click="onPublish(row)">发布</el-button></PermissionGate>
          <el-button link type="primary" @click="openVersions(row)">版本</el-button>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <PermissionGate code="wf:def:edit"><el-button size="small" @click="goDesign(row)">设计</el-button></PermissionGate>
        <PermissionGate code="wf:def:publish"><el-button size="small" type="success" plain @click="onPublish(row)">发布</el-button></PermissionGate>
        <el-button size="small" type="primary" plain @click="openVersions(row)">版本</el-button>
      </template>
    </ProTable>

    <el-pagination
      class="yc-pager"
      background
      layout="total, prev, pager, next, sizes"
      :total="total"
      :page-size="query.size"
      :current-page="query.page"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <el-drawer v-model="versionVisible" :title="`版本记录 · ${current?.name || ''}`" size="520px">
      <el-table :data="versions" border size="small" v-loading="versionLoading">
        <el-table-column label="版本" width="80" align="center">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="publishTime" label="发布时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.publishTime) }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
      </el-table>
      <el-empty v-if="!versionLoading && !versions.length" description="暂无版本记录（尚未发布）" />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useFeedback } from '@/composables/useFeedback'
import {

  BIZ_TYPE_OPTIONS,
  WF_USING_MOCK,
  bizTypeText,
  listDefVersions,
  pageDefs,
  publishDef,
  resetWfMock,
  validateDef,
  type WfDef,
  type WfDefStatus,
  type WfDefVersion
} from '@/api/wf'

const fb = useFeedback()

const router = useRouter()
const usingMock = WF_USING_MOCK
const bizTypes = BIZ_TYPE_OPTIONS

const loading = ref(false)
const loadError = ref('')
const rows = ref<WfDef[]>([])
const total = ref(0)
const query = reactive({
  bizType: '' as string,
  status: undefined as WfDefStatus | undefined,
  keyword: '',
  page: 1,
  size: 10
})

function fmtTime(v?: string | null) {
  return v ? String(v).replace('T', ' ').slice(0, 16) : '-'
}

/** 移动端卡片字段：标题=流程名称，状态=启停，元信息=定义键/更新时间 */
const columns = computed<ProColumn<WfDef>[]>(() => [
  { key: 'name', label: '流程名称', card: 'title', formatter: (r) => r.name || '未命名流程' },
  { key: 'defKey', label: '定义键', kind: 'code', card: 'meta' },
  { key: 'bizType', label: '业务类型', formatter: (r) => bizTypeText(r.bizType) },
  { key: 'version', label: '版本', card: 'meta', formatter: (r) => `v${r.version}` },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => statusText(r.status) },
  { key: 'updateTime', label: '更新时间', kind: 'date', formatter: (r) => fmtTime(r.updateTime || r.createTime) },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await pageDefs({
      bizType: query.bizType || undefined,
      status: query.status,
      keyword: query.keyword.trim() || undefined,
      page: query.page,
      size: query.size
    })
    rows.value = res.rows || []
    total.value = res.total
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.page = 1
  load()
}

function onReset() {
  query.bizType = ''
  query.status = undefined
  query.keyword = ''
  query.page = 1
  load()
}

function onPageChange(p: number) {
  query.page = p
  load()
}

function onSizeChange(s: number) {
  query.size = s
  query.page = 1
  load()
}

function statusText(status?: number) {
  return ({ 0: '草稿', 1: '启用', 2: '停用' } as Record<number, string>)[status ?? -1] ?? '未知'
}
function statusTag(status?: number) {
  return ({ 0: 'info', 1: 'success', 2: 'warning' } as Record<number, string>)[status ?? -1] ?? 'info'
}

function goCreate() {
  router.push({ name: 'WfDefCreate' })
}

function goDesign(row: WfDef) {
  router.push({ name: 'WfDefDesigner', params: { defKey: row.defKey } })
}

async function onPublish(row: WfDef) {
  const check = await validateDef(row.defKey)
  if (!check.valid) {
    fb.fail(`发布前校验未通过：${check.errors.join('；') || '未知原因'}`)
    return
  }
  await fb.confirm('发布流程', `确认发布「${row.name}」？发布后版本号 +1，只对新发起的实例生效。`, '发布')
  await publishDef(row.defKey)
  ElMessage.success('已发布')
  load()
}

// 删除入口 P1 下线：后端无 DELETE 端点（停用=发新版自动降级旧版）。
// `wf.ts#deleteDef` 保留供 P2 接线，此处不引用，避免误触发不存在的端点。

const versionVisible = ref(false)
const versionLoading = ref(false)
const versions = ref<WfDefVersion[]>([])
const current = ref<WfDef>()

async function openVersions(row: WfDef) {
  current.value = row
  versionVisible.value = true
  versionLoading.value = true
  try {
    versions.value = await listDefVersions(row.defKey)
  } finally {
    versionLoading.value = false
  }
}

function onResetMock() {
  resetWfMock()
  ElMessage.success('已恢复演示数据')
  load()
}

onMounted(load)
</script>

<style scoped>
.page {
  background: #fff;
  padding: 16px;
}
.mock-tip {
  margin-bottom: 12px;
}
.toolbar {
  margin-bottom: 12px;
}
.yc-pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.def-name {
  font-weight: 600;
  color: var(--ink, #16233a);
  line-height: 1.4;
}
.def-key {
  font-size: 12px;
  color: var(--muted, #5b6b82);
  line-height: 1.4;
}
</style>
