<template>
  <div class="page">
    <ListSearchBar :active-count="query.keyword ? 1 : 0" :loading="loading" @search="search" @reset="reset">
      <el-form-item label="搜索">
        <el-input v-model="query.keyword" placeholder="标题或内容" clearable style="width: 240px" />
      </el-form-item>
    </ListSearchBar>

    <div class="toolbar">
      <PermissionGate code="oa:forum:add"><el-button type="primary" @click="openPost">发帖</el-button></PermissionGate>
    </div>

    <!-- 加载失败要说清楚，不能让用户以为"论坛没帖子" -->
    <div v-if="error" class="state">
      <p class="state-title">帖子加载失败</p>
      <p class="state-desc">{{ (error as Error)?.message || '网络异常或服务不可用' }}</p>
      <el-button type="primary" plain @click="load">重试</el-button>
    </div>

    <div v-else v-loading="loading" class="list">
      <div v-for="p in rows" :key="p.id" class="post" @click="openDetail(p)">
        <div class="phead">
          <el-tag v-if="p.topFlag" size="small" type="danger">置顶</el-tag>
          <b>{{ p.title }}</b>
        </div>
        <p class="pcontent">{{ (p.content || '').slice(0, 120) }}</p>
        <div class="pmeta">
          <span>浏览 {{ p.viewCount || 0 }}</span>
          <span>回复 {{ p.replyCount || 0 }}</span>
          <span>{{ fmt(p.lastReplyAt || p.createTime) }}</span>
        </div>
      </div>
      <el-empty v-if="!loading && !rows.length" :description="emptyText" />
    </div>

    <el-pagination
      class="pager"
      background
      layout="total, prev, pager, next"
      :total="total"
      :current-page="pageNum"
      :page-size="pageSize"
      @current-change="onPageChange"
    />

    <!-- 发帖 -->
    <AppDialog v-model="postVisible" title="发帖" size="md" :dirty="postDirty" :loading="saving" @submit="onPost">
      <el-form label-width="70px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.content" type="textarea" :rows="8" placeholder="支持 Markdown" />
        </el-form-item>
      </el-form>
      <template #submitText>发布</template>
    </AppDialog>

    <!-- 详情 -->
    <AppDialog v-model="detailVisible" :title="detail?.title || '帖子详情'" size="lg">
      <div class="dmeta">{{ fmt(detail?.createTime) }} · 浏览 {{ detail?.viewCount || 0 }}</div>
      <div class="dcontent">{{ detail?.content }}</div>
      <div class="replies">
        <b>回复（{{ replies.length }}）</b>
        <div v-for="r in replies" :key="r.id" class="reply">
          <div class="rtime">{{ fmt(r.createTime) }}</div>
          <div class="rtext">{{ r.content }}</div>
        </div>
      </div>
      <div class="reply-box">
        <el-input v-model="replyText" type="textarea" :rows="3" placeholder="写回复…" />
        <PermissionGate code="oa:forum:reply"><el-button type="primary" style="margin-top: 8px" @click="onReply">回复</el-button></PermissionGate>
      </div>
      <template #footer>
        <el-button type="primary" @click="detailVisible = false">关闭</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import ListSearchBar from '@/components/pro/ListSearchBar.vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { useListPage } from '@/composables/useListPage'
import { useFeedback } from '@/composables/useFeedback'
import { computed, onMounted, ref } from 'vue'
import {
  pageForum,
  getForum,
  forumReplies,
  createForum,
  replyForum,
  type Forum,
  type ForumReply
} from '@/api/forum'

const fb = useFeedback()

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
} = useListPage<{ keyword: string }, Forum>({
  initialQuery: () => ({ keyword: '' }),
  fetcher: (params) => pageForum(params) as Promise<any>,
  defaultPageSize: 10
})

const emptyText = computed(() => (query.keyword ? '没有匹配的帖子' : '还没有帖子，发一个试试'))

const postVisible = ref(false)
const detailVisible = ref(false)
const saving = ref(false)
const form = ref<{ title: string; content: string }>({ title: '', content: '' })
const detail = ref<Forum>()
const replies = ref<ForumReply[]>([])
const replyText = ref('')

const postDirty = computed(() => postVisible.value && !!(form.value.title || form.value.content))

function fmt(v?: string) {
  return v ? v.replace('T', ' ').slice(0, 16) : ''
}

function openPost() {
  form.value = { title: '', content: '' }
  postVisible.value = true
}

async function onPost() {
  if (!form.value.title) {
    fb.warn('请填标题')
    return
  }
  saving.value = true
  try {
    await createForum(form.value)
    fb.ok('已发布')
    postVisible.value = false
    load()
  } catch (e: any) {
    fb.fail(e?.message || '发布失败')
  } finally {
    saving.value = false
  }
}

async function openDetail(p: Forum) {
  try {
    detail.value = (await getForum(p.id as number)) as any
    replies.value = (await forumReplies(p.id as number)) as any
    replyText.value = ''
    detailVisible.value = true
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  }
}

async function onReply() {
  if (!detail.value?.id || !replyText.value.trim()) return
  try {
    await replyForum(detail.value.id, replyText.value)
    replyText.value = ''
    replies.value = (await forumReplies(detail.value.id)) as any
    load()
  } catch (e: any) {
    fb.fail(e?.message || '回复失败')
  }
}

onMounted(load)
</script>

<style scoped>
.page {
  padding: 4px 0;
}
.toolbar {
  margin-bottom: 12px;
}
.list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-height: 160px;
}
.post {
  background: #fff;
  border: 1px solid var(--line, #e7ecf4);
  border-radius: 12px;
  padding: 14px 18px;
  cursor: pointer;
  transition: border-color 0.15s;
}
.post:hover {
  border-color: var(--brand, #2f6bff);
}
.phead {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.phead b {
  font-size: 15px;
}
.pcontent {
  margin: 0 0 8px;
  font-size: 13.5px;
  color: var(--muted, #5b6b82);
  line-height: 1.6;
}
.pmeta {
  display: flex;
  gap: 14px;
  font-size: 12px;
  color: var(--muted, #5b6b82);
}
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
.state {
  padding: 40px 16px;
  text-align: center;
}
.state-title {
  margin: 0 0 4px;
  font-size: 14px;
  color: var(--ink-2, #43536b);
}
.state-desc {
  margin: 0 0 10px;
  font-size: 12px;
  color: var(--muted, #5b6b82);
}
.dmeta {
  font-size: 12.5px;
  color: var(--muted, #5b6b82);
  margin-bottom: 10px;
}
.dcontent {
  white-space: pre-wrap;
  font-size: 14px;
  line-height: 1.85;
  padding: 12px 14px;
  background: #f7f8fa;
  border-radius: 8px;
}
.replies {
  margin-top: 16px;
}
.replies b {
  font-size: 13.5px;
}
.reply {
  padding: 8px 0;
  border-bottom: 1px solid #f2f3f6;
}
.reply:last-child {
  border-bottom: none;
}
.rtime {
  font-size: 12px;
  color: var(--muted, #5b6b82);
  margin-bottom: 2px;
}
.rtext {
  font-size: 13.5px;
}
.reply-box {
  margin-top: 14px;
}
@media (max-width: 767px) {
  .pager {
    justify-content: center;
  }
}
</style>
