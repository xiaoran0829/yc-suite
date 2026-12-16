<template>
  <div class="page">
    <div class="toolbar">
      <span class="title">运维台（只读）</span>
      <el-button type="primary" :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-row :gutter="16">
      <el-col :span="12">
        <el-card shadow="never" header="JVM 运行状态">
          <el-descriptions :column="1" border>
            <el-descriptions-item label="运行时长">{{ overview?.uptimeText ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="启动时间">{{ overview?.startTime ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="堆内存">
              {{ overview ? `${overview.heapUsedMb} MB / ${overview.heapMaxMb > 0 ? overview.heapMaxMb + ' MB' : '未限制'}` : '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="线程数">
              {{ overview ? `${overview.threadCount}（峰值 ${overview.peakThreadCount}）` : '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="CPU 核数">{{ overview?.availableProcessors ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="Java 版本">{{ overview?.javaVersion ?? '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="never" header="主机资源">
          <el-descriptions :column="1" border>
            <el-descriptions-item label="磁盘">
              {{ overview ? `${overview.diskUsedGb} GB / ${overview.diskTotalGb} GB（${overview.diskUsedPct}%）` : '-' }}
              <el-progress v-if="overview" :percentage="overview.diskUsedPct" :stroke-width="8"
                :status="overview.diskUsedPct > 85 ? 'exception' : undefined" style="margin-top:6px" />
            </el-descriptions-item>
            <el-descriptions-item label="内存">
              {{ overview ? `${overview.memUsedMb} MB / ${overview.memTotalMb} MB（${overview.memUsedPct}%）` : '-' }}
              <el-progress v-if="overview" :percentage="overview.memUsedPct" :stroke-width="8"
                :status="overview.memUsedPct > 85 ? 'exception' : undefined" style="margin-top:6px" />
            </el-descriptions-item>
            <el-descriptions-item label="负载（1 分钟）">{{ overview?.loadAverage ?? '-' }}</el-descriptions-item>
          </el-descriptions>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="never" header="库统计（只读）">
          <ProTable :rows="dbRows" :columns="dbColumns" :loading="loading" :error="loadError" empty-text="暂无库统计" row-key="label" @retry="load">
            <el-table-column prop="label" label="指标" min-width="160" />
            <el-table-column prop="value" label="数值" width="140" align="right" />
          </ProTable>
          <p class="hint">统计来自 information_schema 与元数据表，仅 SELECT COUNT。</p>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="license-card" header="授权（License）">
      <el-descriptions :column="3" border>
        <el-descriptions-item label="版本">{{ license.edition || '-' }}</el-descriptions-item>
        <el-descriptions-item label="客户">{{ license.customerName || '社区版' }}</el-descriptions-item>
        <el-descriptions-item label="到期">{{ license.expireAt || (license.licensed ? '永久' : '-') }}</el-descriptions-item>
        <el-descriptions-item label="用户上限">{{ license.maxUsers === 0 ? '不限' : license.maxUsers }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ license.reason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="机器码">
          <code>{{ license.machineCode }}</code>
        </el-descriptions-item>
      </el-descriptions>
      <p class="hint">申请授权时把「机器码」发给厂商；收到 license 文件放到服务器后重启生效（社区版限 20 人）。</p>
    </el-card>

    <el-card shadow="never" class="log-card" header="应用日志尾部">
      <div class="log-path">{{ overview?.logPath ?? '-' }}</div>
      <pre class="log-body">{{ overview?.logTail ?? '加载中…' }}</pre>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { get } from '@/api/request'
import { getOpsDbStats, getOpsOverview, type OpsDbStats, type OpsOverview } from '@/api/ops'
import ProTable from '@/components/pro/ProTable.vue'
import type { ProColumn } from '@/components/pro/table-width'

const loading = ref(false)
const loadError = ref('')
const license = ref<any>({})
const overview = ref<OpsOverview>()
const dbStats = ref<OpsDbStats>()

const dbColumns = computed<ProColumn<{ label: string; value: any }>[]>(() => [
  { key: 'label', label: '指标', card: 'title' },
  { key: 'value', label: '数值', kind: 'amount', formatter: (r) => String(r.value ?? '—') }
])

const dbRows = computed(() => {
  const s = dbStats.value
  return [
    { label: '表数量（BASE TABLE）', value: s ? s.tableCount : '-' },
    { label: '已应用迁移数（flyway）', value: s ? s.flywayCount : '-' },
    { label: '附件数（yc_sys_attachment）', value: s ? s.attachmentCount : '-' }
  ]
})

async function loadLicense() {
  try {
    license.value = await get('/sys/license/status')
  } catch {
    license.value = {}
  }
}

async function load() {
  loading.value = true
  loadError.value = ''
  loadLicense()
  try {
    const [o, d] = await Promise.all([getOpsOverview(), getOpsDbStats()])
    overview.value = o
    dbStats.value = d
  } catch (e) {
    loadError.value = (e as Error)?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page {
  padding: 16px;
}
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.title {
  font-size: 16px;
  font-weight: 600;
}
.log-card {
  margin-top: 16px;
}
.log-path {
  color: #909399;
  font-size: 12px;
  margin-bottom: 8px;
}
.log-body {
  max-height: 360px;
  overflow: auto;
  margin: 0;
  padding: 12px;
  background: #1e1e1e;
  color: #d4d4d4;
  border-radius: 4px;
  font-size: 12px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}
.hint {
  color: #909399;
  font-size: 12px;
  margin: 8px 0 0;
}
</style>
