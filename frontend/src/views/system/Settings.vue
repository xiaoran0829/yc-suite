<template>
  <div class="settings">
    <div class="head">
      <div>
        <h2>系统设置</h2>
        <p class="sub">改完点保存，刷新页面即生效。客户装完自己就能改，不用找我们。</p>
      </div>
      <PermissionGate code="sys:config:edit"><el-button type="primary" :loading="saving" @click="onSave">保存全部</el-button></PermissionGate>
    </div>

    <el-tabs v-model="tab">
      <el-tab-pane label="站点信息" name="site">
        <el-form label-width="140px" class="form">
          <el-form-item v-for="c in items('site')" :key="c.configKey" :label="c.remark || c.configKey">
            <el-input v-model="form[c.configKey]" :placeholder="c.configKey" />
            <div class="key">{{ c.configKey }}</div>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="主题外观" name="theme">
        <el-form label-width="140px" class="form">
          <el-form-item label="主题主色">
            <div class="row">
              <el-color-picker v-model="form['theme.primary']" />
              <el-input v-model="form['theme.primary']" style="width: 140px" />
              <span class="tip">影响按钮、选中态、Logo 底色</span>
            </div>
          </el-form-item>
          <el-form-item label="默认配色">
            <el-radio-group v-model="form['theme.mode']">
              <el-radio-button value="light">浅色</el-radio-button>
              <el-radio-button value="dark">深色</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="卡片圆角（px）">
            <el-input-number v-model="radiusNum" :min="0" :max="24" />
            <span class="tip">0 = 直角，12 = 现代，20 = 圆润</span>
          </el-form-item>
          <el-form-item label="侧栏宽度（px）">
            <el-input-number v-model="sidebarNum" :min="180" :max="320" :step="8" />
          </el-form-item>
          <el-form-item label="正文字号（px）">
            <el-input-number v-model="fontNum" :min="12" :max="18" />
            <span class="tip">客户年龄偏大建议 14 以上</span>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="登录页" name="login">
        <el-form label-width="140px" class="form">
          <el-form-item v-for="c in items('login')" :key="c.configKey" :label="c.remark || c.configKey">
            <el-input v-if="c.configKey !== 'login.notice'" v-model="form[c.configKey]" />
            <el-input v-else v-model="form[c.configKey]" type="textarea" :rows="3"
              placeholder="例如：本系统仅限内部员工使用，请勿外传账号" />
            <div class="key">{{ c.configKey }}</div>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="上传限制" name="upload">
        <el-form label-width="140px" class="form">
          <el-form-item label="单文件上限（MB）">
            <el-input-number v-model="uploadNum" :min="1" :max="2048" :step="10" />
          </el-form-item>
          <el-form-item label="允许的扩展名">
            <el-input v-model="form['upload.allow_ext']" type="textarea" :rows="3"
              placeholder="逗号分隔，如 jpg,png,pdf,docx" />
            <div class="key">留空表示不限制（不建议）</div>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="邮件通知" name="mail">
        <el-alert type="info" :closable="false" style="margin-bottom: 16px"
          title="配置后可用于忘记密码、审批通知、告警邮件。密码保存后显示为 ******，不改就保持原值。" />
        <el-form label-width="140px" class="form">
          <el-form-item label="启用邮件">
            <el-switch v-model="mailEnabled" />
          </el-form-item>
          <el-form-item label="SMTP 服务器">
            <el-input v-model="form['mail.host']" placeholder="smtp.exmail.qq.com" />
          </el-form-item>
          <el-form-item label="端口">
            <el-input v-model="form['mail.port']" style="width: 120px" />
            <span class="tip">SSL 一般 465，STARTTLS 一般 587</span>
          </el-form-item>
          <el-form-item label="账号">
            <el-input v-model="form['mail.username']" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form['mail.password']" type="password" show-password />
            <span class="tip">显示 ****** 表示未修改</span>
          </el-form-item>
          <el-form-item label="发件人">
            <el-input v-model="form['mail.from']" placeholder="noreply@yourcompany.com" />
          </el-form-item>
        </el-form>
      </el-tab-pane>
      <el-tab-pane label="消息推送" name="push">
        <el-form label-width="150px" style="max-width: 720px">
          <el-form-item label="启用外部推送">
            <el-switch v-model="pushEnabled" />
            <span class="tip">开启后，站内信会同时推到企业微信群</span>
          </el-form-item>
          <el-form-item label="企微群机器人 Webhook">
            <el-input v-model="form['msg.push.wecom.webhook']" placeholder="https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=xxx" />
            <div class="tip">在企业微信群内「群机器人」添加后复制 webhook 地址</div>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="saving" @click="onSave">保存设置</el-button>
            <el-button :loading="testing" @click="onTestPush">发送测试消息</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { listConfig, saveConfig, type SysConfig } from '@/api/config'
import { post } from '@/api/request'
import { loadSiteConfig } from '@/composables/useSiteConfig'
import { useFeedback } from '@/composables/useFeedback'

const fb = useFeedback()

const tab = ref('site')
const pushEnabled = ref(false)
const testing = ref(false)
const saving = ref(false)
const list = ref<SysConfig[]>([])
const form = ref<Record<string, string>>({})

const items = (g: string) => list.value.filter((c) => c.configGroup === g)

// 数值型配置用 input-number，提交前转字符串
const radiusNum = computed({
  get: () => Number(form.value['theme.radius'] || 12),
  set: (v: number) => (form.value['theme.radius'] = String(v))
})
const sidebarNum = computed({
  get: () => Number(form.value['theme.sidebar_width'] || 224),
  set: (v: number) => (form.value['theme.sidebar_width'] = String(v))
})
const fontNum = computed({
  get: () => Number(form.value['theme.font_size'] || 14),
  set: (v: number) => (form.value['theme.font_size'] = String(v))
})
const uploadNum = computed({
  get: () => Number(form.value['upload.max_size_mb'] || 50),
  set: (v: number) => (form.value['upload.max_size_mb'] = String(v))
})
const mailEnabled = computed({
  get: () => form.value['mail.enabled'] === 'true',
  set: (v: boolean) => (form.value['mail.enabled'] = v ? 'true' : 'false')
})

async function load() {
  try {
    const res = (await listConfig()) as unknown as SysConfig[]
    list.value = res || []
    const m: Record<string, string> = {}
    list.value.forEach((c) => (m[c.configKey] = c.configValue ?? ''))
    form.value = m
  } catch (e: any) {
    fb.fail(e?.message || '加载失败')
  }
}

async function onSave() {
  form.value['msg.push.enabled'] = pushEnabled.value ? 'true' : 'false'
  saving.value = true
  try {
    await saveConfig(form.value)
    fb.ok('已保存，刷新页面生效')
    await loadSiteConfig(true)
    load()
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onTestPush() {
  testing.value = true
  try {
    const webhook = form.value['msg.push.wecom.webhook'] || ''
    const r: any = await post('/sys/config/push/test', { webhook })
    fb.ok(r?.data || '已发送')
  } catch (e: any) {
    fb.fail(e?.message || '测试失败')
  } finally {
    testing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.settings { padding: 4px 0; }
.head { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 14px; }
.head h2 { font-size: 20px; margin: 0 0 4px; }
.sub { color: var(--text-3); font-size: 13.5px; margin: 0; }
.form { max-width: 640px; margin-top: 8px; }
.key { font-size: 12px; color: var(--text-3); font-family: var(--font-mono); margin-top: 2px; }
.tip { font-size: 12.5px; color: var(--text-3); margin-left: 10px; }
.row { display: flex; align-items: center; gap: 10px; }
</style>
