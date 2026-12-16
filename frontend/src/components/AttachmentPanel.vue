<template>
  <div class="attach-panel">
    <div class="head">
      <span class="title">附件 <em v-if="list.length">({{ list.length }})</em></span>
      <el-upload
        :show-file-list="false"
        :before-upload="onBeforeUpload"
        :http-request="onUpload"
      >
        <el-button size="small" type="primary" :loading="uploading">上传附件</el-button>
      </el-upload>
    </div>

    <div v-if="!list.length" class="empty">暂无附件</div>

    <ul class="list">
      <li v-for="a in list" :key="a.id">
        <span class="ico" :class="kindOf(a)">{{ iconText(a) }}</span>
        <span class="name" :title="a.fileName" @click="openPreview(a)">{{ a.fileName }}</span>
        <span class="size">{{ sizeText(a.fileSize) }}</span>
        <span class="ops">
          <el-button v-if="previewable(a)" link type="primary" @click="openPreview(a)">预览</el-button>
          <el-button link type="primary" @click="onDownload(a)">下载</el-button>
          <el-button link type="danger" @click="onRemove(a)">删除</el-button>
        </span>
      </li>
    </ul>

    <el-dialog v-model="previewVisible" :title="previewName" width="860px" top="6vh" destroy-on-close @closed="revoke">
      <div v-loading="previewLoading" class="preview-body">
        <img v-if="previewKind === 'image'" :src="previewUrl" class="preview-img" alt="预览" />
        <iframe v-else-if="previewKind === 'pdf'" :src="previewUrl" class="preview-pdf" />
        <div v-else class="preview-none">
          该类型不支持在线预览，请下载后查看。
          <el-button link type="primary" @click="onDownload(current!)">下载</el-button>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  listAttachments, uploadAttachment, removeAttachment, fetchPreviewUrl, fetchDownload,
  type Attachment
} from '@/api/attachment'
import { useFeedback } from '@/composables/useFeedback'

const props = defineProps<{ bizType: string; bizId: number }>()

const fb = useFeedback()
const list = ref<Attachment[]>([])
const uploading = ref(false)
const previewVisible = ref(false)
const previewLoading = ref(false)
const previewUrl = ref('')
const previewKind = ref<'image' | 'pdf' | 'other'>('other')
const previewName = ref('')
const current = ref<Attachment | null>(null)

function sizeText(v?: number) {
  if (!v) return '-'
  if (v < 1024) return v + ' B'
  if (v < 1024 * 1024) return (v / 1024).toFixed(1) + ' KB'
  return (v / 1024 / 1024).toFixed(1) + ' MB'
}

function kindOf(a: Attachment): string {
  const t = (a.mimeType || '').toLowerCase()
  if (t.startsWith('image/')) return 'img'
  if (t.includes('pdf')) return 'pdf'
  if (t.includes('word') || t.includes('excel') || t.includes('sheet')) return 'doc'
  return 'file'
}

function iconText(a: Attachment): string {
  const k = kindOf(a)
  if (k === 'img') return '图'
  if (k === 'pdf') return 'PDF'
  if (k === 'doc') return '文'
  return '件'
}

function previewable(a: Attachment) {
  const t = (a.mimeType || '').toLowerCase()
  return (t.startsWith('image/') && !t.includes('svg')) || t.includes('pdf')
}

async function load() {
  if (!props.bizId) {
    list.value = []
    return
  }
  try {
    list.value = (await listAttachments(props.bizType, props.bizId)) as any
  } catch {
    list.value = []
  }
}

function onBeforeUpload(file: File) {
  if (file.size > 20 * 1024 * 1024) {
    fb.warn('单个附件不能超过 20MB')
    return false
  }
  return true
}

async function onUpload(opt: any) {
  uploading.value = true
  try {
    await uploadAttachment(opt.file, props.bizType, props.bizId)
    fb.ok('上传成功')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '上传失败')
  } finally {
    uploading.value = false
  }
}

async function openPreview(a: Attachment) {
  if (!previewable(a)) {
    onDownload(a)
    return
  }
  current.value = a
  previewName.value = a.fileName || '预览'
  const t = (a.mimeType || '').toLowerCase()
  previewKind.value = t.startsWith('image/') ? 'image' : 'pdf'
  previewVisible.value = true
  previewLoading.value = true
  try {
    previewUrl.value = await fetchPreviewUrl(a.id as number)
  } catch (e: any) {
    fb.fail(e?.message || '预览失败')
    previewVisible.value = false
  } finally {
    previewLoading.value = false
  }
}

function revoke() {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
    previewUrl.value = ''
  }
}

async function onDownload(a: Attachment) {
  try {
    await fetchDownload(a.id as number, a.fileName || 'attachment')
  } catch (e: any) {
    fb.fail(e?.message || '下载失败')
  }
}

async function onRemove(a: Attachment) {
  const yes = await fb.confirmDanger('删除附件', `确认删除「${a.fileName}」？`, '删除')
  if (!yes) return
  try {
    await removeAttachment(a.id as number)
    fb.ok('已删除')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '删除失败')
  }
}

// 抽屉里打开：父组件可能先渲染面板再异步赋值 current，
// 只靠 onMounted 会漏掉「bizId 从空变成有值」这一次，必须监听
watch(() => [props.bizType, props.bizId], () => load(), { immediate: true })

onMounted(load)
onBeforeUnmount(revoke)
</script>

<style scoped>
.attach-panel { border-top: 1px solid var(--line-2); margin-top: 14px; padding-top: 12px; }
.head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.title { font-size: 13px; font-weight: 600; color: var(--ink); }
.title em { font-style: normal; color: var(--muted); font-weight: 400; }
.empty { font-size: 12.5px; color: var(--muted); padding: 8px 0; }
.list { list-style: none; margin: 0; padding: 0; }
.list li { display: flex; align-items: center; gap: 10px; padding: 8px 10px; border-radius: 8px; font-size: 13px; }
.list li:hover { background: #f5f8ff; }
.ico {
  width: 30px; height: 30px; border-radius: 8px; display: grid; place-items: center;
  font-size: 11px; font-weight: 700; flex: 0 0 auto;
  background: #eef2f9; color: #475569;
}
.ico.img { background: rgba(47,107,255,.12); color: #2f6bff; }
.ico.pdf { background: rgba(217,45,32,.1); color: #d92d20; }
.ico.doc { background: rgba(18,183,106,.12); color: #12b76a; }
.name { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; cursor: pointer; }
.name:hover { color: var(--brand); }
.size { color: var(--muted); font-size: 12px; width: 80px; text-align: right; }
.ops { display: flex; gap: 2px; }
.preview-body { min-height: 320px; display: grid; place-items: center; }
.preview-img { max-width: 100%; max-height: 70vh; }
.preview-pdf { width: 100%; height: 70vh; border: none; }
.preview-none { color: var(--muted); font-size: 13px; }
</style>
