<template>
  <main class="login-page">
    <section class="brand-panel" aria-labelledby="brand-title">
      <div class="brand-grid" aria-hidden="true"></div>
      <div class="brand-glow brand-glow-one" aria-hidden="true"></div>
      <div class="brand-glow brand-glow-two" aria-hidden="true"></div>

      <div class="brand-content">
        <header class="brand-header">
          <div class="brand-mark" aria-hidden="true">
            <svg viewBox="0 0 48 48" role="img">
              <rect width="48" height="48" rx="14" fill="white" fill-opacity=".12" />
              <path d="M13 14h22v5H18v5h15v5H18v5h17v5H13V14Z" fill="white" />
              <path d="M28 14h7v25h-7z" fill="white" fill-opacity=".42" />
            </svg>
          </div>
          <div>
            <strong>慧淞信息技术</strong>
            <span>YC Suite 企业管理系统</span>
          </div>
        </header>

        <div class="brand-main">
          <p class="eyebrow">PRIVATE ENTERPRISE PLATFORM</p>
          <h1 id="brand-title">一套系统，管好企业经营的每个环节</h1>
          <p class="brand-intro">
            审批、合同、客户、进销存与生产协同统一管理，
            数据完整保留在您自己的服务器。
          </p>

          <ul class="benefit-list">
            <li>
              <span class="benefit-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24">
                  <path d="M12 3 5 6v5c0 4.8 2.9 8.3 7 10 4.1-1.7 7-5.2 7-10V6l-7-3Z" />
                  <path d="m9 12 2 2 4-5" />
                </svg>
              </span>
              <span>
                <strong>数据留在企业内部</strong>
                <small>私有化部署，断开外网仍可使用</small>
              </span>
            </li>
            <li>
              <span class="benefit-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24">
                  <rect x="6" y="3" width="12" height="18" rx="2" />
                  <path d="M9 7h6M10 17h4" />
                </svg>
              </span>
              <span>
                <strong>审批不受地点限制</strong>
                <small>手机处理待办，企微消息及时送达</small>
              </span>
            </li>
            <li>
              <span class="benefit-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24">
                  <path d="M4 19V8l8-4 8 4v11" />
                  <path d="M8 19v-6h8v6M3 19h18" />
                </svg>
              </span>
              <span>
                <strong>每次操作都有依据</strong>
                <small>权限细化到部门与个人，全程留痕</small>
              </span>
            </li>
          </ul>
        </div>

        <footer class="brand-footer">
          <span>YC Suite · V1.0</span>
          <span class="footer-dot" aria-hidden="true"></span>
          <span>渝ICP备2026024738号</span>
        </footer>
      </div>
    </section>

    <section class="login-panel" aria-labelledby="login-title">
      <div class="mobile-brand">
        <span class="mobile-mark">慧</span>
        <span>
          <strong>慧淞信息技术</strong>
          <small>YC Suite</small>
        </span>
      </div>

      <div class="login-card">
        <div class="login-heading">
          <div class="heading-row">
            <h2 id="login-title">欢迎登录 YC Suite</h2>
                      </div>
          <p>使用企业分配的账号进入管理系统</p>
        </div>

        <div
          v-if="errorMessage"
          class="form-alert"
          role="alert"
          aria-live="assertive"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="12" cy="12" r="9" />
            <path d="M12 7v6M12 17h.01" />
          </svg>
          <span>{{ errorMessage }}</span>
        </div>

        <el-form
          ref="loginFormRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="login-form"
          @submit.prevent="onLogin"
        >
          

          <el-form-item label="账号" prop="username">
            <el-input
              v-model.trim="form.username"
              size="large"
              autocomplete="username"
              placeholder="请输入账号"
              aria-label="登录账号"
            />
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              size="large"
              autocomplete="current-password"
              placeholder="请输入密码"
              show-password
              aria-label="登录密码"
              @keyup.enter="onLogin"
            />
          </el-form-item>

          <el-button
            class="login-button"
            type="primary"
            native-type="submit"
            :loading="loading"
            :disabled="loading"
          >
            {{ loading ? "正在验证…" : "进入系统" }}
          </el-button>
        </el-form>

        <p class="password-help">
          忘记密码？请联系本企业系统管理员重置。
        </p>

        <div class="security-note">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <rect x="5" y="10" width="14" height="10" rx="2" />
            <path d="M8 10V7a4 4 0 0 1 8 0v3" />
          </svg>
          <span>连接受保护，请勿在公共设备上保存密码</span>
        </div>
      </div>

      <footer class="login-footer">
        © 2026 慧淞信息技术 · YC Suite V1.0
      </footer>
    </section>
  </main>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const errorMessage = ref('')
const loginFormRef = ref()
const form = reactive({ username: '', password: '' })

const rules = {
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入登录密码', trigger: 'blur' }]
}

async function onLogin() {
  if (loading.value) return
  errorMessage.value = ''
  try {
    await loginFormRef.value?.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await userStore.login(form.username.trim(), form.password)
    await userStore.loadPermissions()
    ElMessage.success('登录成功')
    router.push('/')
  } catch (e: any) {
    errorMessage.value = e?.response?.data?.msg || e?.message || '账号或密码不正确，请检查后重试。'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
:global(*) {
  box-sizing: border-box;
}

.login-page {
  --primary: #4f46e5;
  --primary-hover: #4338ca;
  --text: #101828;
  --muted: #667085;
  min-height: 100vh;
  min-height: 100dvh;
  display: grid;
  grid-template-columns: minmax(520px, 1.15fr) minmax(460px, .85fr);
  background: #f8fafc;
  color: var(--text);
}

.brand-panel {
  position: relative;
  min-height: 100vh;
  overflow: hidden;
  color: #fff;
  background:
    radial-gradient(circle at 16% 15%, rgba(99, 102, 241, .24), transparent 32%),
    linear-gradient(145deg, #09142e 0%, #172554 56%, #312e81 120%);
}

.brand-grid {
  position: absolute;
  inset: 0;
  opacity: .11;
  background-image:
    linear-gradient(rgba(255,255,255,.18) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255,255,255,.18) 1px, transparent 1px);
  background-size: 56px 56px;
  mask-image: linear-gradient(to bottom right, #000, transparent 78%);
}

.brand-glow {
  position: absolute;
  border: 1px solid rgba(255,255,255,.12);
  border-radius: 50%;
}

.brand-glow-one {
  width: 430px;
  height: 430px;
  right: -190px;
  top: 22%;
  box-shadow: 0 0 100px rgba(99,102,241,.13) inset;
}

.brand-glow-two {
  width: 260px;
  height: 260px;
  right: 8%;
  bottom: -150px;
}

.brand-content {
  position: relative;
  z-index: 1;
  width: min(720px, 100%);
  min-height: 100vh;
  margin: 0 auto;
  padding: 52px clamp(48px, 7vw, 104px) 38px;
  display: flex;
  flex-direction: column;
}

.brand-header {
  display: flex;
  align-items: center;
  gap: 14px;
}

.brand-mark {
  width: 48px;
  height: 48px;
}

.brand-header div:last-child {
  display: grid;
  gap: 3px;
}

.brand-header strong {
  font-size: 17px;
  letter-spacing: .04em;
}

.brand-header span {
  color: rgba(255,255,255,.6);
  font-size: 12px;
  letter-spacing: .08em;
}

.brand-main {
  margin: auto 0;
  padding: 62px 0;
}

.eyebrow {
  margin: 0 0 20px;
  color: #a5b4fc;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: .18em;
}

.brand-main h1 {
  max-width: 600px;
  margin: 0;
  font-size: clamp(34px, 3.2vw, 48px);
  line-height: 1.2;
  letter-spacing: -.035em;
}

.brand-intro {
  max-width: 560px;
  margin: 22px 0 0;
  color: rgba(255,255,255,.68);
  font-size: 16px;
  line-height: 1.85;
}

.benefit-list {
  display: grid;
  gap: 18px;
  margin: 42px 0 0;
  padding: 0;
  list-style: none;
}

.benefit-list li {
  display: flex;
  align-items: center;
  gap: 15px;
}

.benefit-icon {
  flex: 0 0 auto;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border: 1px solid rgba(255,255,255,.15);
  border-radius: 12px;
  background: rgba(255,255,255,.07);
}

.benefit-icon svg {
  width: 21px;
  fill: none;
  stroke: #c7d2fe;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.benefit-list li > span:last-child {
  display: grid;
  gap: 5px;
}

.benefit-list strong {
  font-size: 15px;
}

.benefit-list small {
  color: rgba(255,255,255,.58);
  font-size: 13px;
}

.brand-footer {
  display: flex;
  align-items: center;
  gap: 11px;
  color: rgba(255,255,255,.44);
  font-size: 12px;
}

.footer-dot {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: currentColor;
}

.login-panel {
  min-height: 100vh;
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 52px clamp(40px, 6vw, 92px) 30px;
  background:
    radial-gradient(circle at 100% 0, rgba(79,70,229,.055), transparent 30%),
    #f8fafc;
}

.login-card {
  width: min(400px, 100%);
  margin: auto;
}

.mobile-brand {
  display: none;
}

.login-heading {
  margin-bottom: 28px;
}

.heading-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.login-heading h2 {
  margin: 0;
  font-size: 30px;
  line-height: 1.25;
  letter-spacing: -.035em;
}

.login-heading p {
  margin: 10px 0 0;
  color: var(--muted);
  font-size: 14px;
}

.edition-badge {
  padding: 4px 8px;
  border: 1px solid #c7d2fe;
  border-radius: 999px;
  color: #4338ca;
  background: #eef2ff;
  font-size: 11px;
  font-weight: 700;
}

.form-alert {
  display: flex;
  gap: 10px;
  margin-bottom: 20px;
  padding: 12px 14px;
  border: 1px solid #fecdca;
  border-radius: 10px;
  color: #b42318;
  background: #fef3f2;
  font-size: 13px;
  line-height: 1.5;
}

.form-alert svg {
  flex: 0 0 auto;
  width: 18px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 21px;
}

.login-form :deep(.el-form-item__label) {
  height: auto;
  margin-bottom: 8px;
  padding: 0;
  color: #344054;
  font-size: 14px;
  font-weight: 600;
  line-height: 1.4;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 48px;
  padding: 1px 14px;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 0 0 1px #d0d5dd inset;
  transition: box-shadow .18s ease;
}

.login-form :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #98a2b3 inset;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow:
    0 0 0 1px var(--primary) inset,
    0 0 0 4px rgba(79,70,229,.13);
}

.login-form :deep(.is-error .el-input__wrapper) {
  box-shadow: 0 0 0 1px #d92d20 inset;
}

.login-form :deep(.el-input__inner) {
  color: #101828;
  font-size: 15px;
}

.login-form :deep(.el-form-item__error) {
  padding-top: 6px;
  color: #d92d20;
  font-size: 12px;
}

.field-help {
  margin: 7px 0 0;
  color: #667085;
  font-size: 12px;
  line-height: 1.5;
}

.login-button {
  width: 100%;
  min-height: 48px;
  margin-top: 3px;
  border: 0;
  border-radius: 10px;
  background: var(--primary);
  box-shadow: 0 8px 18px rgba(79,70,229,.22);
  font-size: 15px;
  font-weight: 700;
}

.login-button:hover,
.login-button:focus {
  background: var(--primary-hover);
}

.login-button:focus-visible {
  outline: 3px solid rgba(79,70,229,.24);
  outline-offset: 3px;
}

.password-help {
  margin: 18px 0 0;
  color: #667085;
  text-align: center;
  font-size: 12px;
}

.security-note {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 7px;
  margin-top: 27px;
  padding-top: 22px;
  border-top: 1px solid #eaecf0;
  color: #98a2b3;
  font-size: 11px;
}

.security-note svg {
  width: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
}

.login-footer {
  margin-top: auto;
  padding-top: 44px;
  color: #98a2b3;
  text-align: center;
  font-size: 11px;
}

@media (max-width: 900px) {
  .login-page {
    grid-template-columns: minmax(420px, .9fr) minmax(400px, 1.1fr);
  }

  .brand-content {
    padding-inline: 44px;
  }

  .brand-main h1 {
    font-size: 34px;
  }
}

@media (max-width: 768px) {
  .login-page {
    display: block;
    background: #f8fafc;
  }

  .brand-panel {
    display: none;
  }

  .login-panel {
    min-height: 100dvh;
    justify-content: flex-start;
    padding: 24px 22px 20px;
  }

  .mobile-brand {
    display: flex;
    align-items: center;
    gap: 11px;
  }

  .mobile-mark {
    width: 40px;
    height: 40px;
    display: grid;
    place-items: center;
    border-radius: 11px;
    color: #fff;
    background: linear-gradient(145deg, #172554, #4f46e5);
    font-weight: 800;
  }

  .mobile-brand > span:last-child {
    display: grid;
    gap: 2px;
  }

  .mobile-brand strong {
    font-size: 15px;
  }

  .mobile-brand small {
    color: #667085;
    font-size: 11px;
  }

  .login-card {
    margin: auto;
    padding: 48px 0 36px;
  }

  .login-heading h2 {
    font-size: 27px;
  }

  .login-footer {
    margin-top: 0;
    padding-top: 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  *,
  *::before,
  *::after {
    scroll-behavior: auto !important;
    transition-duration: .01ms !important;
    animation-duration: .01ms !important;
  }
}
</style>