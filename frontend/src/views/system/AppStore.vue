<template>
  <div class="store">
    <div class="head">
      <div>
        <h2>应用市场</h2>
        <p class="sub">装了就出现在左侧菜单和工作台；卸了数据保留，随时能装回来。</p>
      </div>
      <el-input v-model="keyword" placeholder="搜索应用名、描述、标识" clearable
        style="width: 260px" @input="load">
        <template #prefix>🔍</template>
      </el-input>
    </div>

    <div class="filters">
      <span v-for="c in categories" :key="c.value" class="chip"
        :class="{ on: category === c.value }" @click="category = c.value; load()">
        {{ c.label }}
      </span>
      <span class="divider"></span>
      <span class="chip" :class="{ on: onlyInstalled }" @click="onlyInstalled = !onlyInstalled; load()">
        只看已装
      </span>
    </div>

    <div v-loading="loading" class="grid">
      <div v-for="a in apps" :key="a.appKey" class="card">
        <div class="cover" :style="{ background: a.color || '#4F46E5' }">
          <span class="ver">{{ a.version || 'V1.0' }}</span>
          <span class="txt">{{ a.appName.slice(0, 1) }}</span>
        </div>
        <div class="body">
          <div class="row1">
            <b>{{ a.appName }}</b>
            <el-tag v-if="a.required === 1" size="small" type="info">基础</el-tag>
            <el-tag v-else-if="a.appType === 'EXTERNAL'" size="small" type="warning">外部</el-tag>
          </div>
          <p class="desc">{{ a.appDesc || '—' }}</p>
          <div class="meta">
            <span>👁 {{ a.viewCount || 0 }}</span>
            <span>⤓ {{ a.installCount || 0 }}</span>
            <span>{{ a.author || '慧淞信息技术' }}</span>
          </div>
          <div class="act">
            <el-button v-if="a.installed && a.route" size="small" type="primary" plain @click="open(a)">
              打开
            </el-button>
            <template v-if="!a.installed">
              <PermissionGate code="sys:app:install"><el-button size="small" type="primary" :loading="busy === a.appKey" @click="onInstall(a)">安装</el-button></PermissionGate>
            </template>
            <template v-else-if="a.required !== 1">
              <PermissionGate code="sys:app:install"><el-button size="small" text type="danger" :loading="busy === a.appKey" @click="onUninstall(a)">卸载</el-button></PermissionGate>
            </template>
            <el-tag v-else size="small" type="success">已装</el-tag>
          </div>
        </div>
      </div>
    </div>

    <el-empty v-if="!loading && !apps.length" description="没有匹配的应用" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listApps, installApp, uninstallApp, type SysApp } from '@/api/app'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const router = useRouter()
const loading = ref(false)
const busy = ref('')
const apps = ref<SysApp[]>([])
const keyword = ref('')
const category = ref('')
const onlyInstalled = ref(false)

const categories = [
  { label: '全部', value: '' },
  { label: '协同办公', value: 'office' },
  { label: '业务应用', value: 'biz' },
  { label: '运维工具', value: 'ops' },
  { label: '系统', value: 'sys' }
]

async function load() {
  loading.value = true
  try {
    const res = (await listApps({
      category: category.value || undefined,
      keyword: keyword.value || undefined,
      installedOnly: onlyInstalled.value || undefined
    })) as unknown as SysApp[]
    apps.value = res || []
  } catch {
    apps.value = []
  } finally {
    loading.value = false
  }
}

function open(a: SysApp) {
  if (a.appType === 'EXTERNAL' && a.entryUrl) {
    window.open(a.entryUrl, '_blank')
    return
  }
  if (a.route) router.push(a.route)
}

async function onInstall(a: SysApp) {
  busy.value = a.appKey
  try {
    await installApp(a.appKey)
    window.dispatchEvent(new CustomEvent('yc:apps-changed'))
    fb.ok(`已安装「${a.appName}」，左侧菜单已出现`)
    load()
  } catch (e: any) {
    fb.fail(e?.message || '安装失败')
  } finally {
    busy.value = ''
  }
}

async function onUninstall(a: SysApp) {
  const yes = await fb.confirmDanger('卸载应用',
    `确认卸载「${a.appName}」？菜单会隐藏，数据保留，随时可重新安装。`, '卸载')
  if (!yes) return
  busy.value = a.appKey
  try {
    await uninstallApp(a.appKey)
    window.dispatchEvent(new CustomEvent('yc:apps-changed'))
    fb.ok('已卸载，数据保留')
    load()
  } catch (e: any) {
    fb.fail(e?.message || '卸载失败')
  } finally {
    busy.value = ''
  }
}

onMounted(load)
</script>

<style scoped>
.store { padding: 4px 0; }
.head { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 16px; gap: 20px; }
.head h2 { font-size: 20px; margin: 0 0 4px; }
.sub { color: var(--text-3); font-size: 13.5px; margin: 0; }
.filters { display: flex; align-items: center; gap: 8px; margin-bottom: 18px; flex-wrap: wrap; }
.chip { padding: 6px 14px; border-radius: 8px; font-size: 13.5px; color: var(--text-2); cursor: pointer; background: #fff; border: 1px solid var(--line); }
.chip.on { background: var(--primary); color: #fff; border-color: var(--primary); }
.divider { width: 1px; height: 18px; background: var(--line); margin: 0 4px; }
.grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 16px; }
.card { background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); overflow: hidden; display: flex; flex-direction: column; }
.cover { height: 96px; position: relative; display: grid; place-items: center; }
.cover .txt { font-size: 34px; font-weight: 700; color: rgba(255,255,255,.92); }
.cover .ver { position: absolute; left: 10px; top: 8px; font-size: 11.5px; color: #fff; background: rgba(0,0,0,.22); padding: 2px 7px; border-radius: 5px; font-family: var(--font-mono); }
.body { padding: 14px 16px 16px; flex: 1; display: flex; flex-direction: column; }
.row1 { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.row1 b { font-size: 15px; }
.desc { margin: 0 0 10px; font-size: 13px; color: var(--text-3); line-height: 1.6; min-height: 42px; }
.meta { display: flex; gap: 14px; font-size: 12px; color: var(--text-3); margin-bottom: 12px; }
.act { margin-top: auto; display: flex; gap: 8px; }
</style>
