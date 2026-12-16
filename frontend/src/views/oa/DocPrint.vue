<template>
  <div class="wrap">
    <div class="toolbar no-print">
      <el-button @click="back">返回</el-button>
      <el-button type="primary" @click="doPrint">打印 / 另存 PDF</el-button>
      <span class="tip">版式依据 GB/T 9704-2012（A4 · 页边距 上37 下35 左28 右26 mm）</span>
    </div>

    <div v-loading="loading" class="paper" id="docPaper" v-if="doc">
      <!-- 眉首：发文机关标志 + 发文字号 + 红色分隔线 -->
      <div class="head">
        <div class="org">{{ orgName }}</div>
        <div class="docno">{{ doc.docNo }}　　　　{{ secrecyText }}</div>
        <div class="redline"></div>
      </div>

      <!-- 标题 -->
      <h1 class="title">{{ doc.title }}</h1>

      <!-- 主送机关 -->
      <div class="main-to">{{ doc.mainTo }}：</div>

      <!-- 正文 -->
      <div class="content" v-html="rendered"></div>

      <!-- 附件说明 -->
      <div v-if="doc.attachUrl" class="attach">附件：{{ doc.attachUrl }}</div>

      <!-- 落款 -->
      <div class="sign">
        <div class="org-sign">{{ orgName }}</div>
        <div class="date">{{ signDate }}</div>
      </div>

      <!-- 版记 -->
      <div class="foot">
        <div class="foot-line"></div>
        <div class="foot-row">
          <span>抄送：{{ doc.copyTo || '（无）' }}</span>
        </div>
        <div class="foot-row foot-flex">
          <span>{{ orgName }}办公室</span>
          <span>{{ printDate }}印发</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getDoc } from '@/api/doc'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()
const route = useRoute()
const router = useRouter()
const loading = ref(false)
const doc = ref<any>()
const orgName = ref('慧淞信息技术有限公司')

const SEC: Record<string, string> = { PUBLIC: '公开', INTERNAL: '内部', SECRET: '秘密', CONFIDENTIAL: '机密' }
const secrecyText = computed(() => {
  const s = SEC[doc.value?.secrecy] || ''
  return s ? s + '★' : ''
})

const rendered = computed(() => {
  const c = doc.value?.content || ''
  // 正文按段输出；简单转义后换行
  return c
    .split(/\n+/)
    .map((p: string) => '<p>' + p.replace(/&/g, '&amp;').replace(/</g, '&lt;') + '</p>')
    .join('')
})

const signDate = computed(() => {
  const t = doc.value?.issueTime || doc.value?.createTime || ''
  if (!t) return ''
  const d = new Date(t.replace(/-/g, '/'))
  const y = d.getFullYear(), m = d.getMonth() + 1, dd = d.getDate()
  const cn = ['一','二','三','四','五','六','七','八','九','十']
  const num = (n: number) => n <= 10 ? (n === 10 ? '十' : cn[n - 1]) : (n < 20 ? '十' + cn[n - 11] : cn[Math.floor(n / 10) - 1] + '十' + (n % 10 ? cn[n % 10 - 1] : ''))
  return `${y}年${num(m)}月${num(dd)}日`
})

const printDate = computed(() => {
  const d = new Date()
  return `${d.getFullYear()}年${d.getMonth() + 1}月${d.getDate()}日`
})

function back() {
  router.back()
}

function doPrint() {
  window.print()
}

onMounted(async () => {
  const id = route.query.id
  if (!id) {
    fb.warn('缺少公文编号')
    return
  }
  loading.value = true
  try {
    doc.value = (await getDoc(Number(id))) as any
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.wrap { background: #f2f3f5; min-height: 100vh; padding: 20px 0; }
.toolbar { max-width: 210mm; margin: 0 auto 12px; display: flex; gap: 10px; align-items: center; }
.tip { font-size: 12.5px; color: var(--text-3); margin-left: auto; }
.paper {
  width: 210mm;
  min-height: 297mm;
  margin: 0 auto;
  padding: 37mm 26mm 35mm 28mm;
  box-sizing: border-box;
  background: #fff;
  box-shadow: 0 2px 16px rgba(0, 0, 0, .08);
  font-family: "FangSong", "仿宋", "仿宋_GB2312", serif;
  font-size: 16px;
  line-height: 1.75;
  color: #000;
  position: relative;
}
.head { text-align: center; }
.org { font-family: "SimSun", "宋体", serif; font-size: 26px; font-weight: 700; color: #e60012; letter-spacing: 2px; }
.docno { margin-top: 10px; font-size: 16px; }
.redline { height: 2px; background: #e60012; margin-top: 8px; }
.title { font-family: "SimSun", "宋体", serif; font-size: 22px; font-weight: 700; text-align: center; margin: 24px 0 18px; line-height: 1.5; }
.main-to { font-size: 16px; margin-bottom: 4px; }
.content :deep(p) { text-indent: 2em; margin: 0 0 4px; }
.content :deep(p):empty { display: none; }
.attach { margin-top: 12px; font-size: 16px; }
.sign { margin-top: 36px; text-align: right; }
.sign .org-sign { margin-right: 2em; }
.sign .date { margin-right: 2em; margin-top: 4px; }
.foot { position: relative; margin-top: 40px; font-size: 14px; }
.foot-line { height: 1px; background: #000; margin-bottom: 4px; }
.foot-row { padding: 2px 0; }
.foot-flex { display: flex; justify-content: space-between; }

@media print {
  .no-print { display: none !important; }
  .wrap { background: #fff; padding: 0; }
  .paper { box-shadow: none; margin: 0; width: auto; min-height: auto; }
  @page { size: A4; margin: 0; }
}
</style>
