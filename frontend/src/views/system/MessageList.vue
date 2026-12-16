<template>
  <div class="page">
    <el-form :inline="true" class="filter">
      <el-form-item label="状态">
        <el-select v-model="query.readFlag" placeholder="全部" clearable style="width: 130px">
          <el-option label="未读" :value="0" />
          <el-option label="已读" :value="1" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button @click="onReset">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="toolbar">
      <el-button type="primary" :disabled="!unread" @click="readAll">全部标为已读</el-button>
      <span class="tip">未读 {{ unread }} 条</span>
    </div>

    <ProTable
      :rows="rows"
      :columns="columns"
      :loading="loading"
      :error="loadError"
      empty-text="没有消息"
      row-key="id"
      clickable
      @retry="load"
      @row-click="openRow"
    >
      <el-table-column width="70" label="状态">
        <template #default="{ row }">
          <el-tag v-if="row.readFlag === 0" type="danger" size="small">未读</el-tag>
          <el-tag v-else type="info" size="small">已读</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="title" label="标题" min-width="240" show-overflow-tooltip />
      <el-table-column prop="content" label="内容" min-width="260" show-overflow-tooltip />
      <el-table-column label="时间" width="140">
        <template #default="{ row }">{{ (row.createTime || '').slice(0, 16) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.readFlag === 0" link type="primary" @click.stop="markRead(row)">标为已读</el-button>
          <el-button v-if="row.link" link type="primary" @click.stop="go(row)">去处理</el-button>
        </template>
      </el-table-column>

      <!-- 移动端卡片操作区 -->
      <template #actions="{ row }">
        <el-button v-if="row.readFlag === 0" size="small" @click.stop="markRead(row)">标为已读</el-button>
        <el-button v-if="row.link" size="small" type="primary" plain @click.stop="go(row)">去处理</el-button>
      </template>
    </ProTable>

    <el-pagination
      class="yc-pager"
      background
      layout="total, prev, pager, next, sizes"
      :total="total"
      :page-size="query.pageSize"
      :current-page="query.pageNum"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'
import { get, post } from '@/api/request'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const router = useRouter()
const loading = ref(false)
const loadError = ref('')
const rows = ref<any[]>([])
const total = ref(0)
const unread = ref(0)
const query = reactive<{ readFlag?: number; pageNum: number; pageSize: number }>({ readFlag: undefined, pageNum: 1, pageSize: 10 })

/** 移动端卡片字段：标题=消息标题，状态=已读/未读，摘要=内容/时间 */
const columns = computed<ProColumn<any>[]>(() => [
  { key: 'title', label: '标题', card: 'title' },
  { key: 'content', label: '内容' },
  { key: 'readFlag', label: '状态', kind: 'status', formatter: (r) => (r.readFlag === 0 ? '未读' : '已读') },
  { key: 'createTime', label: '时间', kind: 'date', formatter: (r) => (r.createTime ? String(r.createTime).replace('T', ' ').slice(0, 16) : '—') },
  { key: 'actions', label: '操作', kind: 'actions', card: 'hidden' }
])

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res: any = await get('/sys/messages', query as any)
    rows.value = res?.rows || []
    total.value = res?.total || 0
    const c: any = await get('/sys/messages/unread-count')
    unread.value = c?.count || 0
  } catch (e) {
    rows.value = []
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}
function onReset() {
  query.readFlag = undefined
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
async function markRead(row: any) {
  if (row.readFlag === 0) await post('/sys/messages/' + row.id + '/read')
  load()
}
async function readAll() {
  await post('/sys/messages/read-all')
  fb.ok('已全部标为已读')
  load()
}
function go(row: any) {
  if (row.link) router.push(row.link)
}
function openRow(row: any) {
  if (row.readFlag === 0) markRead(row)
}
onMounted(load)
</script>

<style scoped>
.tip { font-size: 12.5px; color: var(--muted); margin-left: 8px; }
:deep(.el-table__row) { cursor: pointer; }
</style>