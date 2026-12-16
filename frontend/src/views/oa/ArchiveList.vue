<template>
  <div class="page">
    <el-tabs v-model="tab">
      <el-tab-pane label="档案库" name="list">
        <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
          <el-form-item label="检索">
            <el-input v-model="query.title" placeholder="档号或题名" clearable style="width: 200px" />
          </el-form-item>
          <el-form-item label="类别">
            <el-select v-model="query.category" clearable placeholder="全部" style="width: 120px">
              <el-option v-for="(v, k) in CAT" :key="k" :label="v" :value="k" />
            </el-select>
          </el-form-item>
          <template #advanced>
            <el-form-item label="年度">
              <el-input-number v-model="query.year" :min="2000" :max="2100" :controls="false"
                placeholder="2026" style="width: 100px" />
            </el-form-item>
          </template>
        </ListSearchBar>

        <div class="toolbar">
          <PermissionGate code="oa:arc:add"><el-button type="primary" @click="openEdit()">归档立卷</el-button></PermissionGate>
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
          <el-table-column prop="archiveNo" label="档号" width="150" />
          <el-table-column prop="title" label="题名" min-width="220" show-overflow-tooltip />
          <el-table-column label="类别" width="90">
            <template #default="{ row }">{{ CAT[row.category] || row.category }}</template>
          </el-table-column>
          <el-table-column prop="year" label="年度" width="80" align="center" />
          <el-table-column label="保管期限" width="100">
            <template #default="{ row }">{{ KEEP[row.keepPeriod] || row.keepPeriod }}</template>
          </el-table-column>
          <el-table-column prop="itemCount" label="件数" width="80" align="right" />
          <el-table-column prop="location" label="存放位置" width="140" show-overflow-tooltip />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.status === 1 && row.borrowed" size="small" type="warning">已借出</el-tag>
              <el-tag v-else-if="row.status === 1" size="small" type="success">在库</el-tag>
              <el-tag v-else size="small" type="info">已销毁</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">查看</el-button>
              <PermissionGate code="oa:arc:borrow"><el-button v-if="row.status === 1 && !row.borrowed" link type="success" @click="openBorrow(row)">借阅</el-button></PermissionGate>
              <PermissionGate code="oa:arc:destroy"><el-button v-if="row.status === 1" link type="danger" @click="openDestroy(row)">销毁</el-button></PermissionGate>
            </template>
          </el-table-column>

          <template #actions="{ row }">
            <el-button size="small" @click="openDetail(row)">查看</el-button>
            <PermissionGate code="oa:arc:borrow"><el-button v-if="row.status === 1 && !row.borrowed" size="small" type="success" plain @click="openBorrow(row)">借阅</el-button></PermissionGate>
            <PermissionGate code="oa:arc:destroy"><el-button v-if="row.status === 1" size="small" type="danger" plain @click="openDestroy(row)">销毁</el-button></PermissionGate>
          </template>
        </ProTable>

        <el-pagination class="pager" background layout="total, prev, pager, next"
          :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
          @current-change="load" />
      </el-tab-pane>

      <el-tab-pane label="借阅记录" name="borrow">
        <div class="bar">
          <el-radio-group v-model="borrowStatus" @change="loadBorrows">
            <el-radio-button :value="undefined">全部</el-radio-button>
            <el-radio-button :value="0">借出中</el-radio-button>
            <el-radio-button :value="1">已归还</el-radio-button>
            <el-radio-button :value="2">逾期</el-radio-button>
          </el-radio-group>
        </div>
        <el-table :data="borrows" v-loading="borrowLoading" border>
          <el-table-column prop="archiveNo" label="档号" width="150" />
          <el-table-column prop="archiveTitle" label="题名" min-width="200" show-overflow-tooltip />
          <el-table-column prop="borrowDate" label="借出" width="110" />
          <el-table-column prop="dueDate" label="应还" width="110" />
          <el-table-column label="实际归还" width="110">
            <template #default="{ row }">{{ row.returnDate || '-' }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="事由" min-width="140" show-overflow-tooltip />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : row.status === 2 ? 'danger' : 'warning'" size="small">
                {{ row.status === 1 ? '已归还' : row.status === 2 ? '逾期' : '借出中' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <PermissionGate code="oa:arc:return"><el-button v-if="row.status !== 1" link type="primary" @click="onReturn(row)">归还</el-button></PermissionGate>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 归档 -->
    <AppDialog v-model="editVisible" title="归档立卷" size="lg" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="90px">
        <el-form-item label="题名">
          <el-input v-model="form.title" maxlength="200" placeholder="如：2026年度安全生产管理文件" />
        </el-form-item>
        <el-form-item label="类别">
          <el-select v-model="form.category" style="width: 140px">
            <el-option v-for="(v, k) in CAT" :key="k" :label="v" :value="k" />
          </el-select>
          <span class="tip">年度</span>
          <el-input-number v-model="form.year" :min="2000" :max="2100" :controls="false" style="width: 100px; margin-left: 8px" />
          <span class="tip">保管</span>
          <el-select v-model="form.keepPeriod" style="width: 110px; margin-left: 8px">
            <el-option label="永久" value="PERM" />
            <el-option label="30 年" value="D30" />
            <el-option label="10 年" value="D10" />
          </el-select>
        </el-form-item>
        <el-form-item label="存放位置">
          <el-input v-model="form.location" placeholder="如：1号库-3排-2层" />
        </el-form-item>
        <el-form-item label="卷内文件">
          <el-table :data="form.items" size="small" border style="width: 100%">
            <el-table-column label="题名" min-width="240">
              <template #default="{ row }"><el-input v-model="row.title" size="small" /></template>
            </el-table-column>
            <el-table-column label="页数" width="100">
              <template #default="{ row }">
                <el-input-number v-model="row.pageCount" :min="1" :controls="false" size="small" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="" width="60">
              <template #default="{ $index }">
                <el-button link type="danger" size="small" @click="form.items.splice($index, 1)">删</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-button size="small" style="margin-top: 8px" @click="form.items.push({ title: '', pageCount: 1 })">
            + 加一件
          </el-button>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">归档</el-button>
      </template>
    </AppDialog>

    <!-- 借阅 -->
    <AppDialog v-model="borrowVisible" title="借阅" size="sm">
      <p class="hint">{{ current?.archiveNo }} · {{ current?.title }}</p>
      <el-form label-width="80px">
        <el-form-item label="借期">
          <el-input-number v-model="borrowDays" :min="1" :max="180" /> <span class="tip">天</span>
        </el-form-item>
        <el-form-item label="事由">
          <el-input v-model="borrowReason" placeholder="如：配合审计查阅" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="borrowVisible = false">取消</el-button>
        <el-button type="primary" @click="onBorrow">确认借阅</el-button>
      </template>
    </AppDialog>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.title || '档案详情'" size="md">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="档号">{{ detail?.archiveNo }}</el-descriptions-item>
        <el-descriptions-item label="件数">{{ detail?.itemCount }}</el-descriptions-item>
        <el-descriptions-item label="年度">{{ detail?.year }}</el-descriptions-item>
        <el-descriptions-item label="保管期限">{{ KEEP[detail?.keepPeriod || 'D10'] }}</el-descriptions-item>
        <el-descriptions-item label="存放位置">{{ detail?.location || '-' }}</el-descriptions-item>
        <el-descriptions-item label="密级">{{ detail?.secrecy }}</el-descriptions-item>
      </el-descriptions>
      <div class="block">
        <b>卷内文件</b>
        <el-table :data="items" size="small" border style="margin-top: 8px">
          <el-table-column prop="itemNo" label="件号" width="70" />
          <el-table-column prop="title" label="题名" min-width="240" />
          <el-table-column prop="pageCount" label="页数" width="80" align="right" />
        </el-table>
      </div>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import {
  pageArchives, getArchive, archiveItems, saveArchive, borrowArchive, returnArchive,
  listBorrows, destroyArchive, type Archive, type ArchiveItem, type ArchiveBorrow
} from '@/api/archive'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const tab = ref('list')
const loading = ref(false)
const error = ref<unknown>()
const saving = ref(false)
const borrowLoading = ref(false)
const rows = ref<Archive[]>([])
const total = ref(0)
const borrows = ref<ArchiveBorrow[]>([])
const borrowStatus = ref<number | undefined>()
const items = ref<ArchiveItem[]>([])
const query = ref<any>({ title: '', category: '', year: undefined, pageNum: 1, pageSize: 10 })

const editVisible = ref(false)
const borrowVisible = ref(false)
const detailVisible = ref(false)
const detail = ref<Archive>()
const current = ref<Archive>()
const form = ref<any>({ title: '', category: 'WS', year: new Date().getFullYear(), keepPeriod: 'D10', location: '', items: [] })
const borrowDays = ref(30)
const borrowReason = ref('')

const CAT: Record<string, string> = { WS: '文书', KJ: '科技', CW: '财务', RS: '人事', GC: '工程', QT: '其他' }
const KEEP: Record<string, string> = { PERM: '永久', D30: '30 年', D10: '10 年' }

const columns = [
  { key: 'title', label: '题名', card: 'title' as const },
  { key: 'archiveNo', label: '档号', kind: 'code' as const },
  { key: 'category', label: '类别', formatter: (r: any) => CAT[r.category] || r.category, card: 'summary' as const },
  { key: 'year', label: '年度', card: 'meta' as const },
  { key: 'status', label: '状态', kind: 'status' as const, formatter: (r: any) => (r.status === 1 ? (r.borrowed ? '已借出' : '在库') : '已销毁') }
]

const activeCount = computed(
  () => [query.value.title, query.value.category, query.value.year].filter((v) => v !== '' && v != null).length
)
const emptyText = computed(() => (activeCount.value > 0 ? '没有符合条件的档案' : '还没有档案，点「归档立卷」'))

function search() {
  query.value.pageNum = 1
  load()
}
function reset() {
  query.value.title = ''
  query.value.category = ''
  query.value.year = undefined
  query.value.pageNum = 1
  load()
}

async function load() {
  loading.value = true
  error.value = undefined
  try {
    const res: any = await pageArchives({ ...query.value })
    rows.value = res?.rows || []
    total.value = res?.total || 0
  } catch (e) {
    error.value = e
  } finally {
    loading.value = false
  }
}

async function loadBorrows() {
  borrowLoading.value = true
  try {
    borrows.value = (await listBorrows(borrowStatus.value === undefined ? {} : { status: borrowStatus.value })) as any
  } catch {
    borrows.value = []
  } finally {
    borrowLoading.value = false
  }
}

const formSnapshot = ref('')
const editDirty = computed(() => editVisible.value && JSON.stringify(form.value) !== formSnapshot.value)

function openEdit() {
  form.value = { title: '', category: 'WS', year: new Date().getFullYear(), keepPeriod: 'D10', location: '', items: [{ title: '', pageCount: 1 }] }
  editVisible.value = true
}

async function onSave() {
  if (!form.value.title) {
    fb.warn('请填题名')
    return
  }
  saving.value = true
  try {
    await saveArchive({ archive: form.value, items: form.value.items.filter((i: any) => i.title) })
    fb.ok('已归档')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '归档失败')
  } finally {
    saving.value = false
  }
}

function openBorrow(row: Archive) {
  current.value = row
  borrowDays.value = 30
  borrowReason.value = ''
  borrowVisible.value = true
}

async function onBorrow() {
  if (!current.value?.id) return
  try {
    await borrowArchive(current.value.id, borrowDays.value, borrowReason.value)
    fb.ok('已借出')
    borrowVisible.value = false
    load()
    loadBorrows()
  } catch (e: any) {
    fb.fail(e?.message || '借阅失败')
  }
}

async function onReturn(row: ArchiveBorrow) {
  try {
    await returnArchive(row.id as number)
    fb.ok('已归还')
    loadBorrows()
    load()
  } catch (e: any) {
    fb.fail(e?.message || '归还失败')
  }
}

async function openDestroy(row: Archive) {
  const yes = await fb.confirmDanger('销毁案卷', `确认销毁「${row.archiveNo} ${row.title}」？销毁后状态不可逆。`, '销毁')
  if (!yes) return
  try {
    await destroyArchive(row.id as number, '人工销毁')
    fb.ok('已销毁')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '销毁失败')
  }
}

async function openDetail(row: Archive) {
  try {
    detail.value = (await getArchive(row.id as number)) as any
    items.value = (await archiveItems(row.id as number)) as any
    detailVisible.value = true
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  }
}

onMounted(() => {
  load()
  loadBorrows()
})
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.tip { font-size: 12.5px; color: var(--text-3); margin-left: 12px; }
.hint { font-size: 13px; color: var(--text-3); margin: 0 0 12px; }
.block { margin-top: 14px; }
.block b { font-size: 13.5px; }
</style>
