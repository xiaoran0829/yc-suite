<template>
  <div class="kb">
    <aside class="cats">
      <div class="cat-head">
        <span>分类</span>
        <PermissionGate code="oa:kb:cat"><el-button link type="primary" size="small" @click="openCat()">+ 新建</el-button></PermissionGate>
      </div>
      <div class="cat" :class="{ on: !query.categoryId }" @click="pickCat(undefined)">
        全部文档
      </div>
      <div v-for="c in cats" :key="c.id" class="cat" :class="{ on: query.categoryId === c.id }"
        @click="pickCat(c.id)">
        {{ c.catName }}
        <span class="cnt" v-if="c.catDesc">{{ c.catDesc }}</span>
      </div>
    </aside>

    <main class="main">
      <ListSearchBar :active-count="query.keyword ? 1 : 0" :loading="loading" @search="search" @reset="reset">
        <el-form-item label="搜索">
          <el-input v-model="query.keyword" placeholder="标题、摘要、标签" clearable style="width: 240px" />
        </el-form-item>
      </ListSearchBar>

      <div class="toolbar">
        <PermissionGate code="oa:kb:add"><el-button type="primary" @click="openDoc()">写文档</el-button></PermissionGate>
      </div>

      <div v-if="loadError" class="kb-error">
        <p>{{ loadError }}</p>
        <el-button type="primary" plain @click="load">重试</el-button>
      </div>
      <div v-else v-loading="loading" class="list">
        <div v-for="d in rows" :key="d.id" class="item" @click="openDetail(d)">
          <div class="top">
            <b>{{ d.title }}</b>
            <el-tag v-if="d.scope !== 'PUBLIC'" size="small" type="info">
              {{ d.scope === 'DEPT' ? '本部门' : '仅自己' }}
            </el-tag>
          </div>
          <p class="sum">{{ d.summary || (d.content || '').slice(0, 90) }}</p>
          <div class="meta">
            <span v-if="d.categoryName">{{ d.categoryName }}</span>
            <span v-if="d.tags"># {{ d.tags }}</span>
            <span>v{{ d.version || 1 }}</span>
            <span>👁 {{ d.viewCount || 0 }}</span>
            <span>{{ fmt(d.updateTime) }}</span>
          </div>
        </div>
        <el-empty v-if="!loading && !rows.length" description="还没有文档，点右上角写一篇" />
      </div>

      <el-pagination class="pager" background layout="total, prev, pager, next"
        :total="total" v-model:current-page="query.pageNum" v-model:page-size="query.pageSize"
        @current-change="load" />
    </main>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.title || '文档详情'" size="lg">
      <div class="doc-meta">
        {{ detail?.categoryName }} · v{{ detail?.version || 1 }} ·
        👁 {{ detail?.viewCount || 0 }} · {{ fmt(detail?.updateTime) }}
      </div>
      <div class="doc-body">{{ detail?.content }}</div>
      <template #footer>
        <el-button v-if="detail?.authorId === userStore.userId" type="primary" @click="editDoc(detail)">
          编辑
        </el-button>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </AppDialog>

    <!-- 编辑 -->
    <AppDialog v-model="editVisible" :title="form.id ? '编辑文档' : '写文档'" size="lg" :dirty="editDirty" :loading="saving" @submit="onSave">
      <el-form label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.categoryId" style="width: 100%">
            <el-option v-for="c in cats" :key="c.id" :label="c.catName" :value="c.id as number" />
          </el-select>
        </el-form-item>
        <el-form-item label="可见范围">
          <el-radio-group v-model="form.scope">
            <el-radio-button value="PUBLIC">全员</el-radio-button>
            <el-radio-button value="DEPT">本部门</el-radio-button>
            <el-radio-button value="PRIVATE">仅自己</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="摘要">
          <el-input v-model="form.summary" maxlength="200" placeholder="一句话说明这篇文档讲什么" />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.tags" placeholder="逗号分隔，如 部署,排查" />
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="form.content" type="textarea" :rows="14"
            placeholder="支持 Markdown 语法（标题、列表、代码块、表格）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </AppDialog>

    <!-- 分类 -->
    <AppDialog v-model="catVisible" title="新建分类" size="sm">
      <el-form label-width="80px">
        <el-form-item label="名称">
          <el-input v-model="catForm.catName" maxlength="64" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="catForm.catDesc" maxlength="255" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="catForm.sort" :min="0" :max="999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="catVisible = false">取消</el-button>
        <el-button type="primary" @click="onSaveCat">保存</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { computed, onMounted, ref } from 'vue'
import {
  kbCategories, saveKbCategory, pageKbDocs, getKbDoc, saveKbDoc,
  type KbCategory, type KbDoc
} from '@/api/kb'
import { useUserStore } from '@/store/user'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const userStore = useUserStore()
const loading = ref(false)
const loadError = ref('')
const saving = ref(false)
const cats = ref<KbCategory[]>([])
const rows = ref<KbDoc[]>([])
const total = ref(0)
const query = ref<any>({ categoryId: undefined, keyword: '', pageNum: 1, pageSize: 12 })

const detailVisible = ref(false)
const editVisible = ref(false)
const catVisible = ref(false)
const detail = ref<KbDoc>()
const form = ref<any>({ title: '', categoryId: undefined, scope: 'PUBLIC', summary: '', tags: '', content: '' })
const catForm = ref<any>({ catName: '', catDesc: '', sort: 100 })
const formSnapshot = ref('')
const editDirty = computed(() => editVisible.value && JSON.stringify(form.value) !== formSnapshot.value)

function fmt(v?: string) {
  return v ? v.replace('T', ' ').slice(0, 16) : ''
}

async function load() {
  loading.value = true
  try {
    const res: any = await pageKbDocs({
      categoryId: query.value.categoryId,
      keyword: query.value.keyword || undefined,
      pageNum: query.value.pageNum,
      pageSize: query.value.pageSize
    })
    rows.value = res?.rows || []
    total.value = res?.total || 0
    loadError.value = ''
  } catch (e: any) {
    // 接口失败不能显示成"还没有文档"
    loadError.value = e?.message || '文档加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function search() {
  query.value.pageNum = 1
  load()
}
function reset() {
  query.value.keyword = ''
  query.value.pageNum = 1
  load()
}

function pickCat(id?: number) {
  query.value.categoryId = id
  query.value.pageNum = 1
  load()
}

function openDoc() {
  form.value = { title: '', categoryId: cats.value[0]?.id, scope: 'PUBLIC', summary: '', tags: '', content: '' }
  editVisible.value = true
}

function editDoc(d?: KbDoc) {
  if (!d) return
  form.value = { ...d }
  detailVisible.value = false
  editVisible.value = true
}

async function openDetail(d: KbDoc) {
  try {
    detail.value = (await getKbDoc(d.id as number)) as any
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
    await saveKbDoc(form.value)
    fb.ok('已保存')
    editVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

function openCat() {
  catForm.value = { catName: '', catDesc: '', sort: 100 }
  catVisible.value = true
}

async function onSaveCat() {
  try {
    await saveKbCategory(catForm.value)
    fb.ok('已创建')
    catVisible.value = false
    cats.value = (await kbCategories()) as any
  } catch (e: any) {
    fb.fail(e?.message || '创建失败')
  }
}

onMounted(async () => {
  load()
  try {
    cats.value = (await kbCategories()) as any
  } catch {
    cats.value = []
  }
})
</script>

<style scoped>
.kb { display: flex; gap: 18px; padding: 4px 0; }
.cats { width: 190px; flex-shrink: 0; }
.cat-head { display: flex; justify-content: space-between; align-items: center; font-size: 13px; color: var(--text-3); margin-bottom: 8px; }
.cat { padding: 9px 12px; border-radius: 8px; cursor: pointer; font-size: 14px; color: var(--text-2); margin-bottom: 2px; }
.cat:hover { background: #f6f7f9; }
.cat.on { background: var(--primary-soft); color: var(--primary); font-weight: 600; }
.cat .cnt { display: block; font-size: 11.5px; font-weight: 400; color: var(--text-3); margin-top: 2px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.main { flex: 1; min-width: 0; }
.bar { display: flex; gap: 10px; margin-bottom: 12px; }
.list { display: flex; flex-direction: column; gap: 10px; min-height: 200px; }
.item { background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); padding: 14px 18px; cursor: pointer; transition: all .15s; }
.item:hover { border-color: var(--primary); box-shadow: 0 4px 14px rgba(79,70,229,.08); }
.top { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.top b { font-size: 15px; }
.sum { margin: 0 0 8px; font-size: 13.5px; color: var(--text-3); line-height: 1.6; overflow: hidden; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
.meta { display: flex; gap: 14px; font-size: 12px; color: var(--text-3); }
.pager { margin-top: 14px; justify-content: flex-end; }
.doc-meta { font-size: 12.5px; color: var(--text-3); margin-bottom: 12px; }
.doc-body { white-space: pre-wrap; font-size: 14px; line-height: 1.85; max-height: 520px; overflow-y: auto; }
</style>
