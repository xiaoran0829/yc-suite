<template>
  <div class="page">
    <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="标题">
        <el-input v-model="query.keyword" placeholder="公告标题" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="query.noticeType" placeholder="全部" clearable style="width: 120px">
          <el-option label="通知" :value="1" />
          <el-option label="公告" :value="2" />
        </el-select>
      </el-form-item>
      <template #advanced>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="草稿" :value="0" />
            <el-option label="已发布" :value="1" />
            <el-option label="已撤回" :value="2" />
          </el-select>
        </el-form-item>
      </template>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:notice:add"><el-button type="primary" @click="openCreate">新增公告</el-button></PermissionGate>
      <el-button @click="colPref.open()">列设置</el-button>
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
      <el-table-column v-if="colPref.visible('title')" prop="title" label="标题" min-width="220" show-overflow-tooltip />
      <el-table-column label="类型" :width="90">
        <template #default="{ row }">{{ row.noticeType === 2 ? '公告' : '通知' }}</template>
      </el-table-column>
      <el-table-column label="状态" :width="TABLE_WIDTH.status">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="colPref.visible('publishTime')" prop="publishTime" label="发布时间" :width="TABLE_WIDTH.date" />
      <el-table-column label="操作" :width="TABLE_WIDTH.actions" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看</el-button>
          <PermissionGate code="oa:notice:edit"><el-button v-if="row.status === 0" link type="primary" @click="openEdit(row)">编辑</el-button></PermissionGate>
          <PermissionGate code="oa:notice:publish"><el-button v-if="row.status === 0" link type="success" @click="onPublish(row)">发布</el-button></PermissionGate>
          <PermissionGate code="oa:notice:publish"><el-button v-if="row.status === 1" link type="warning" @click="onRevoke(row)">撤回</el-button></PermissionGate>
          <PermissionGate code="oa:notice:remove"><el-button v-if="row.status !== 1" link type="danger" @click="onDelete(row)">删除</el-button></PermissionGate>
        </template>
      </el-table-column>

      <!-- 移动端卡片里的操作区 -->
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">查看</el-button>
        <PermissionGate code="oa:notice:edit"><el-button v-if="row.status === 0" size="small" type="primary" plain @click="openEdit(row)">编辑</el-button></PermissionGate>
        <PermissionGate code="oa:notice:publish"><el-button v-if="row.status === 0" size="small" type="success" plain @click="onPublish(row)">发布</el-button></PermissionGate>
        <PermissionGate code="oa:notice:publish"><el-button v-if="row.status === 1" size="small" type="warning" plain @click="onRevoke(row)">撤回</el-button></PermissionGate>
        <PermissionGate code="oa:notice:remove"><el-button v-if="row.status !== 1" size="small" type="danger" plain @click="onDelete(row)">删除</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination
      class="pager"
      background
      layout="total, prev, pager, next, sizes"
      :total="total"
      :current-page="pageNum"
      :page-size="pageSize"
      @current-change="onPageChange"
      @size-change="onSizeChange"
    />

    <AppDialog v-model="editVisible" :title="form.id ? '编辑公告' : '新增公告'" size="md" :dirty="formDirty" :loading="saving" @submit="onSave">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="类型" prop="noticeType">
          <el-radio-group v-model="form.noticeType">
            <el-radio :value="1">通知</el-radio>
            <el-radio :value="2">公告</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="form.content" type="textarea" :rows="6" />
        </el-form-item>
      </el-form>
    </AppDialog>

    <el-drawer v-model="detailVisible" title="公告详情" size="min(520px, 100vw)">
      <h3>{{ detail.title }}</h3>
      <p class="meta">{{ detail.noticeType === 2 ? '公告' : '通知' }} · {{ statusText(detail.status) }}</p>
      <div class="content">{{ detail.content }}</div>
      <p class="meta">已读 {{ readCount }} 人</p>
    </el-drawer>
    <ColumnSetting :pref="colPref" />
  </div>
</template>

<script setup lang="ts">
import ColumnSetting from '@/components/ColumnSetting.vue'
import PermissionGate from '@/components/PermissionGate.vue'
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { TABLE_WIDTH, type ProColumn } from '@/components/pro/table-width'
import { useListPage } from '@/composables/useListPage'
import { useTablePref } from '@/composables/useTablePref'
import { useFeedback } from '@/composables/useFeedback'
import { computed, onMounted, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createNotice,
  deleteNotice,
  getNotice,
  getNoticeReadCount,
  pageNotices,
  publishNotice,
  revokeNotice,
  updateNotice,
  type Notice
} from '@/api/oa'

const fb = useFeedback()

/* ---------- 列表状态：搜索/分页/加载/错误/竞态统一交给 useListPage ---------- */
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
  onPageChange,
  onSizeChange,
  reloadAfterDelete
} = useListPage<{ keyword: string; noticeType?: number; status?: number }, Notice>({
  initialQuery: () => ({ keyword: '', noticeType: undefined, status: undefined }),
  fetcher: (params) => pageNotices(params),
  defaultPageSize: 10
})

/** 折叠时也能看出"有筛选在生效" */
const activeCount = computed(() => [query.keyword, query.noticeType, query.status].filter((v) => v !== '' && v != null).length)

const emptyText = computed(() =>
  activeCount.value > 0 ? '没有符合条件的公告，试试放宽筛选' : '还没有公告，点「新增公告」创建第一条'
)

/* ---------- 列声明：桌面表格与手机卡片共用一份 ---------- */
const columns: ProColumn<Notice>[] = [
  { key: 'title', label: '标题', card: 'title' },
  { key: 'noticeType', label: '类型', formatter: (r) => (r.noticeType === 2 ? '公告' : '通知'), card: 'summary' },
  { key: 'status', label: '状态', kind: 'status', formatter: (r) => statusText(r.status) },
  { key: 'publishTime', label: '发布时间', kind: 'date' }
]

/* ---------- 表单 ---------- */
const editVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<Notice>({ title: '', content: '', noticeType: 1 })
const formSnapshot = ref('')

const formDirty = computed(() => editVisible.value && JSON.stringify({ ...form }) !== formSnapshot.value)

const rules: FormRules = {
  title: [{ required: true, message: '标题不能为空', trigger: 'blur' }],
  noticeType: [{ required: true, message: '请选择类型', trigger: 'change' }]
}

function snapshotForm() {
  formSnapshot.value = JSON.stringify({ ...form })
}

function openCreate() {
  form.id = undefined
  form.title = ''
  form.content = ''
  form.noticeType = 1
  editVisible.value = true
  snapshotForm()
}

function openEdit(row: Notice) {
  form.id = row.id
  form.title = row.title
  form.content = row.content
  form.noticeType = row.noticeType ?? 1
  editVisible.value = true
  snapshotForm()
}

async function onSave() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    // 校验失败留在弹窗里，ElForm 会自己标红字段
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await updateNotice(form.id, { ...form })
    } else {
      await createNotice({ ...form })
    }
    fb.ok('保存成功')
    editVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

/* ---------- 详情与行内操作 ---------- */
const detailVisible = ref(false)
const readCount = ref(0)
const detail = ref<Notice>({ title: '' })

async function openDetail(row: Notice) {
  if (!row.id) return
  detail.value = await getNotice(row.id)
  readCount.value = await getNoticeReadCount(row.id)
  detailVisible.value = true
}

async function onPublish(row: Notice) {
  if (!row.id) return
  try {
    await fb.confirm('发布公告', '发布后员工端立即可见；已读统计从现在开始记录。', '发布')
  } catch {
    return
  }
  await publishNotice(row.id)
  fb.ok('已发布')
  load()
}

async function onRevoke(row: Notice) {
  if (!row.id) return
  try {
    await fb.confirmDanger('撤回公告', '撤回后公告立即从员工端消失，已读记录保留；再次发布需重新选择范围。', '撤回')
  } catch {
    return
  }
  await revokeNotice(row.id)
  fb.ok('已撤回')
  load()
}

async function onDelete(row: Notice) {
  if (!row.id) return
  try {
    await fb.confirmDanger('删除公告', '删除后公告与已读记录一并清除，不可恢复。', '删除')
  } catch {
    return
  }
  await deleteNotice(row.id)
  fb.ok('已删除')
  // 删掉当前页最后一条时自动回退一页，不会停在空白页
  await reloadAfterDelete()
}

/* ---------- 列显隐偏好 ---------- */
const colPref = useTablePref('notice', [
  { prop: 'title', label: '标题' },
  { prop: 'noticeType', label: '类型' },
  { prop: 'publishTime', label: '发布时间' }
])

function statusText(status?: number) {
  return status === 1 ? '已发布' : status === 2 ? '已撤回' : '草稿'
}

function statusTag(status?: number) {
  return status === 1 ? 'success' : status === 2 ? 'info' : 'warning'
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
  display: flex;
  gap: 8px;
}
.pager {
  margin-top: 14px;
  justify-content: flex-end;
}
.meta {
  color: var(--muted, #5b6b82);
  font-size: 13px;
}
.content {
  white-space: pre-wrap;
  line-height: 1.7;
  margin: 12px 0;
}
@media (max-width: 767px) {
  .page {
    padding: 12px;
    background: transparent;
  }
  .pager {
    justify-content: center;
  }
}
</style>
