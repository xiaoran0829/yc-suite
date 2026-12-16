<template>
  <div class="page">
    <ListSearchBar :active-count="activeCount" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="标题">
        <el-input v-model="query.title" placeholder="公文标题" clearable style="width: 180px" />
      </el-form-item>
      <el-form-item label="文种">
        <el-select v-model="query.docType" clearable placeholder="全部" style="width: 120px">
          <el-option v-for="t in docTypes" :key="t" :label="t" :value="t" />
        </el-select>
      </el-form-item>
      <template #advanced>
        <el-form-item label="状态">
          <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
            <el-option v-for="(v, k) in ST" :key="k" :label="v.t" :value="Number(k)" />
          </el-select>
        </el-form-item>
      </template>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:doc:add"><el-button type="primary" @click="openEdit()">拟稿</el-button></PermissionGate>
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
      <el-table-column prop="docNo" label="发文字号" width="160" />
      <el-table-column prop="docType" label="文种" width="80" />
      <el-table-column prop="title" label="标题" min-width="240" show-overflow-tooltip />
      <el-table-column label="密级" width="90">
        <template #default="{ row }">
          <el-tag v-if="row.secrecy !== 'PUBLIC'" size="small" type="danger">
            {{ row.secrecy === 'SECRET' ? '秘密' : '内部' }}
          </el-tag>
          <span v-else class="dim">公开</span>
        </template>
      </el-table-column>
      <el-table-column label="紧急" width="80">
        <template #default="{ row }">
          <el-tag v-if="row.urgency === 'FLASH'" size="small" type="danger">特急</el-tag>
          <el-tag v-else-if="row.urgency === 'URGENT'" size="small" type="warning">急件</el-tag>
          <span v-else class="dim">普通</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="stType(row.status)" size="small">{{ stText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">查看</el-button>
          <el-button link type="warning" @click="openPrint(row)">红头版式</el-button>
          <PermissionGate code="oa:doc:add"><el-button v-if="row.status === 0 || row.status === 6" link type="success" @click="onSubmit(row)">提交</el-button></PermissionGate>
          <PermissionGate code="oa:doc:check"><el-button v-if="row.status === 1" link type="success" @click="onCheck(row)">核稿</el-button></PermissionGate>
          <PermissionGate code="oa:doc:sign"><el-button v-if="row.status === 2" link type="success" @click="onSign(row)">签发</el-button></PermissionGate>
          <PermissionGate code="oa:doc:issue"><el-button v-if="row.status === 3" link type="success" @click="onIssue(row)">分发</el-button></PermissionGate>
          <PermissionGate code="oa:doc:archive"><el-button v-if="row.status === 4" link type="success" @click="onArchive(row)">归档</el-button></PermissionGate>
          <PermissionGate code="oa:doc:back"><el-button v-if="row.status !== 5" link type="danger" @click="onBack(row)">退回</el-button></PermissionGate>
        </template>
      </el-table-column>
      <template #actions="{ row }">
        <el-button size="small" @click="openDetail(row)">查看</el-button>
        <PermissionGate code="oa:doc:add"><el-button v-if="row.status === 0 || row.status === 6" size="small" type="success" plain @click="onSubmit(row)">提交</el-button></PermissionGate>
        <PermissionGate code="oa:doc:check"><el-button v-if="row.status === 1" size="small" type="success" plain @click="onCheck(row)">核稿</el-button></PermissionGate>
        <PermissionGate code="oa:doc:sign"><el-button v-if="row.status === 2" size="small" type="success" plain @click="onSign(row)">签发</el-button></PermissionGate>
        <PermissionGate code="oa:doc:issue"><el-button v-if="row.status === 3" size="small" type="success" plain @click="onIssue(row)">分发</el-button></PermissionGate>
        <PermissionGate code="oa:doc:archive"><el-button v-if="row.status === 4" size="small" type="success" plain @click="onArchive(row)">归档</el-button></PermissionGate>
        <PermissionGate code="oa:doc:back"><el-button v-if="row.status !== 5" size="small" type="danger" plain @click="onBack(row)">退回</el-button></PermissionGate>
      </template>
    </ProTable>

    <el-pagination class="pager" background layout="total, prev, pager, next"
      :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
      @current-change="load" />

    <!-- 拟稿 -->
    <AppDialog v-model="editVisible" :title="form.id ? '修改公文' : '拟稿'" size="lg" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="90px">
        <el-form-item label="文种">
          <el-select v-model="form.docType" style="width: 160px">
            <el-option v-for="t in docTypes" :key="t" :label="t" :value="t" />
          </el-select>
          <span class="tip" style="margin-left: 16px">密级</span>
          <el-select v-model="form.secrecy" style="width: 110px; margin-left: 8px">
            <el-option label="公开" value="PUBLIC" />
            <el-option label="内部" value="INTERNAL" />
            <el-option label="秘密" value="SECRET" />
          </el-select>
          <span class="tip" style="margin-left: 16px">紧急</span>
          <el-select v-model="form.urgency" style="width: 100px; margin-left: 8px">
            <el-option label="普通" value="NORMAL" />
            <el-option label="急件" value="URGENT" />
            <el-option label="特急" value="FLASH" />
          </el-select>
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="200" placeholder="关于……的通知" />
        </el-form-item>
        <el-form-item label="主送">
          <el-input v-model="form.mainTo" placeholder="主送单位，多个用顿号分隔" />
        </el-form-item>
        <el-form-item label="抄送">
          <el-input v-model="form.copyTo" placeholder="抄送单位（可空）" />
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="form.content" type="textarea" :rows="14"
            placeholder="正文内容（支持 Markdown）" />
        </el-form-item>
      </el-form>
    </AppDialog>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.title || '公文详情'" size="lg">
      <div class="doc-head">
        <span class="doc-no">{{ detail?.docNo }}</span>
        <el-tag :type="stType(detail?.status)" size="small">{{ stText(detail?.status) }}</el-tag>
      </div>
      <el-descriptions :column="2" border size="small" style="margin-bottom: 12px">
        <el-descriptions-item label="文种">{{ detail?.docType }}</el-descriptions-item>
        <el-descriptions-item label="紧急">{{ detail?.urgency === 'NORMAL' ? '普通' : detail?.urgency === 'URGENT' ? '急件' : '特急' }}</el-descriptions-item>
        <el-descriptions-item label="主送">{{ detail?.mainTo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="抄送">{{ detail?.copyTo || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div class="doc-body">{{ detail?.content }}</div>
      <div v-if="detail?.backReason" class="back-reason">
        退回原因：{{ detail.backReason }}
      </div>
      <template #footer>
        <el-button type="primary" @click="detailVisible = false">关闭</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import ProTable from '@/components/pro/ProTable.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { TABLE_WIDTH } from '@/components/pro/table-width'
import { computed, onMounted, ref } from 'vue'
import {
  pageDocs, getDoc, saveDoc, submitDoc, checkDoc, signDoc, issueDoc, archiveDoc, backDoc,
  type Doc
} from '@/api/doc'
import { useFeedback } from '@/composables/useFeedback'
import { useRouter } from 'vue-router'

const fb = useFeedback()
const router = useRouter()

const loading = ref(false)
const saving = ref(false)
const error = ref<unknown>()
const rows = ref<Doc[]>([])
const total = ref(0)
const query = ref<any>({ title: '', docType: '', status: undefined, pageNum: 1, pageSize: 10 })

const editVisible = ref(false)
const detailVisible = ref(false)
const detail = ref<Doc>()
const form = ref<any>({ docType: '通知', title: '', secrecy: 'PUBLIC', urgency: 'NORMAL', mainTo: '', copyTo: '', content: '' })

const docTypes = ['通知', '请示', '报告', '批复', '函', '纪要', '决定', '意见']

const ST: Record<number, { t: string; type: any }> = {
  0: { t: '拟稿', type: 'info' },
  1: { t: '核稿', type: 'warning' },
  2: { t: '待签发', type: 'warning' },
  3: { t: '已签发', type: 'primary' },
  4: { t: '已分发', type: 'success' },
  5: { t: '已归档', type: 'info' },
  6: { t: '已退回', type: 'danger' }
}
const stText = (s?: number) => ST[s ?? 0]?.t || '-'
const stType = (s?: number) => ST[s ?? 0]?.type || 'info'

/** 卡片列（移动端与表格共用） */
const columns = [
  { key: 'title', label: '标题', card: 'title' as const },
  { key: 'docNo', label: '发文字号', kind: 'code' as const },
  { key: 'docType', label: '文种', card: 'summary' as const },
  { key: 'status', label: '状态', kind: 'status' as const, formatter: (r: Doc) => stText(r.status) }
]

const activeCount = computed(
  () => [query.value.title, query.value.docType, query.value.status].filter((v) => v !== '' && v != null).length
)
const emptyText = computed(() => (activeCount.value > 0 ? '没有符合条件的公文' : '还没有公文，点「拟稿」新建'))

function search() {
  query.value.pageNum = 1
  load()
}
function reset() {
  query.value.title = ''
  query.value.docType = ''
  query.value.status = undefined
  query.value.pageNum = 1
  load()
}

async function load() {
  loading.value = true
  error.value = undefined
  try {
    const res: any = await pageDocs(query.value)
    rows.value = res?.rows || []
    total.value = res?.total || 0
  } catch (e) {
    // 之前把错误吞掉并清空 rows，接口失败看起来像"没有公文"；现在交给 ProTable 显示失败态
    error.value = e
  } finally {
    loading.value = false
  }
}

const formSnapshot = ref('')
const editDirty = computed(() => editVisible.value && JSON.stringify(form.value) !== formSnapshot.value)

function openEdit(d?: Doc) {
  form.value = d ? { ...d } : { docType: '通知', title: '', secrecy: 'PUBLIC', urgency: 'NORMAL', mainTo: '', copyTo: '', content: '' }
  formSnapshot.value = JSON.stringify(form.value)
  editVisible.value = true
}

function openPrint(row: any) {
  router.push({ path: '/oa/doc/print', query: { id: row.id } })
}

async function openDetail(row: Doc) {
  try {
    detail.value = (await getDoc(row.id as number)) as any
    detailVisible.value = true
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  }
}

async function onSave() {
  if (!form.value.title) {
    fb.warn('请填标题')
    return
  }
  saving.value = true
  try {
    await saveDoc(form.value)
    fb.ok('已保存')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function act(fn: () => Promise<any>, okMsg: string) {
  try {
    await fn()
    fb.ok(okMsg)
    load()
  } catch (e: any) {
    fb.fail(e?.message || '操作失败')
  }
}

const onSubmit = (r: Doc) => act(() => submitDoc(r.id as number), '已提交核稿')
const onCheck = (r: Doc) => act(() => checkDoc(r.id as number), '核稿通过')
const onSign = (r: Doc) => act(() => signDoc(r.id as number), '已签发')
const onIssue = (r: Doc) => act(() => issueDoc(r.id as number), '已分发')
const onArchive = (r: Doc) => act(() => archiveDoc(r.id as number), '已归档')

async function onBack(r: Doc) {
  const { value } = await fb.prompt('退回公文', '请填写退回原因', '退回', 'textarea').catch(() => ({ value: null }))
  if (!value) return
  act(() => backDoc(r.id as number, value), '已退回')
}

onMounted(load)
</script>

<style scoped>
.page { padding: 4px 0; }
.bar { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.dim { color: var(--text-3); font-size: 12.5px; }
.tip { font-size: 12.5px; color: var(--text-3); }
.doc-head { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.doc-no { font-family: var(--font-mono); font-size: 14px; color: var(--primary); font-weight: 600; }
.doc-body { white-space: pre-wrap; font-size: 14px; line-height: 1.9; max-height: 460px; overflow-y: auto; padding: 12px 14px; background: #f7f8fa; border-radius: 8px; }
.back-reason { margin-top: 12px; padding: 10px 14px; background: #fef2f2; color: #b91c1c; border-radius: 8px; font-size: 13.5px; }
</style>
