<template>
  <div class="designer">
    <!-- 左：字段类型 -->
    <aside class="palette">
      <div class="ph">字段类型</div>
      <div class="types">
        <div v-for="t in FIELD_TYPES" :key="t.type" class="ftype" @click="addField(t)">
          <span class="ico">{{ t.icon }}</span>
          <span>{{ t.label }}</span>
        </div>
      </div>
      <div class="ph" style="margin-top: 18px">表单设置</div>
      <el-form label-width="72px" size="small" class="meta">
        <el-form-item label="标识">
          <el-input v-model="form.formKey" placeholder="leave_apply" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="form.formName" placeholder="请假申请" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.formDesc" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="enabled" />
        </el-form-item>
      </el-form>
    </aside>

    <!-- 中：画布 -->
    <main class="canvas">
      <div class="bar">
        <div>
          <b>{{ form.formName || '未命名表单' }}</b>
          <span class="dim"> · {{ fields.length }} 个字段</span>
        </div>
        <div>
          <el-button @click="preview">预览</el-button>
          <PermissionGate :code="form.id ? 'sys:form:edit' : 'sys:form:add'"><el-button type="primary" :loading="saving" @click="onSave">保存</el-button></PermissionGate>
        </div>
      </div>

      <div class="paper" :class="{ empty: !fields.length }">
        <el-empty v-if="!fields.length" description="从左侧点字段类型添加" />
        <el-form v-else label-width="110px">
          <el-row :gutter="16">
            <el-col v-for="(f, i) in fields" :key="f.key" :span="f.span || 12">
              <div class="field" :class="{ on: activeIndex === i }" @click="activeIndex = i">
                <el-form-item :label="f.label" :required="f.required">
                  <div class="ph-box">{{ typeLabel(f.type) }}{{ f.options ? "：" + (f.options || []).join("/") : "" }}</div>
                </el-form-item>
                <div class="fops">
                  <span class="fkey">{{ f.key }}</span>
                  <el-button link size="small" @click.stop="moveUp(i)" :disabled="i === 0">↑</el-button>
                  <el-button link size="small" @click.stop="moveDown(i)" :disabled="i === fields.length - 1">↓</el-button>
                  <el-button link size="small" type="danger" @click.stop="removeField(i)">删</el-button>
                </div>
              </div>
            </el-col>
          </el-row>
        </el-form>
      </div>
    </main>

    <!-- 右：字段属性 -->
    <aside class="props">
      <div class="ph">字段属性</div>
      <div v-if="activeField" class="pform">
        <el-form label-width="72px" size="small">
          <el-form-item label="标识">
            <el-input v-model="activeField.key" @change="normalizeKey" />
          </el-form-item>
          <el-form-item label="名称">
            <el-input v-model="activeField.label" />
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="activeField.type" style="width: 100%">
              <el-option v-for="t in FIELD_TYPES" :key="t.type" :label="t.label" :value="t.type" />
            </el-select>
          </el-form-item>
          <el-form-item label="必填">
            <el-switch v-model="activeField.required" />
          </el-form-item>
          <el-form-item label="宽度">
            <el-radio-group v-model="activeField.span">
              <el-radio-button :value="12">半行</el-radio-button>
              <el-radio-button :value="24">整行</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="提示">
            <el-input v-model="activeField.placeholder" placeholder="占位提示" />
          </el-form-item>
          <el-form-item v-if="hasOptions" label="选项">
            <el-input v-model="optionsText" type="textarea" :rows="4"
              placeholder="每行一个选项" @change="applyOptions" />
          </el-form-item>
          <el-form-item v-if="activeField.type === 'NUMBER'" label="小数位">
            <el-input-number v-model="activeField.precision" :min="0" :max="4" />
          </el-form-item>
          <el-form-item v-if="activeField.type === 'TEXTAREA'" label="行数">
            <el-input-number v-model="activeField.rows" :min="2" :max="10" />
          </el-form-item>
        </el-form>
      </div>
      <div v-else class="dim pempty">点中间画布里的字段来编辑属性</div>
    </aside>

    <!-- 预览 -->
    <AppDialog v-model="previewVisible" :title="form.formName || '表单预览'" size="lg">
      <FormRenderer :fields="fields" v-model="previewModel" />
      <template #footer>
        <el-button @click="previewVisible = false">关闭</el-button>
      </template>
    </AppDialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { useRoute, useRouter } from 'vue-router'
import { FIELD_TYPES, getForm, saveForm, type FormField } from '@/api/form'
import FormRenderer from '@/components/FormRenderer.vue'
import { useFeedback } from '@/composables/useFeedback'

const route = useRoute()
const router = useRouter()
const saving = ref(false)
const previewVisible = ref(false)
const previewModel = ref<Record<string, any>>({})
const form = ref<any>({ formKey: '', formName: '', formDesc: '', layout: 'GRID' })
const enabled = ref(true)
const fields = ref<FormField[]>([])
const activeIndex = ref(-1)

const activeField = computed(() => (activeIndex.value >= 0 ? fields.value[activeIndex.value] : null))
const hasOptions = computed(() => ['SELECT', 'RADIO', 'CHECKBOX'].includes(activeField.value?.type || ''))
const optionsText = ref('')

function typeLabel(t: string) {
  const m = FIELD_TYPES.find((x) => x.type === t)
  return m ? m.label : t
}

function addField(t: { type: string; label: string }) {
  const n = fields.value.length + 1
  const f: FormField = {
    key: t.type.toLowerCase() + n,
    label: t.label,
    type: t.type,
    required: false,
    span: 12
  }
  if (['SELECT', 'RADIO', 'CHECKBOX'].includes(t.type)) f.options = ['选项一', '选项二']
  fields.value.push(f)
  activeIndex.value = fields.value.length - 1
}

function removeField(i: number) {
  fields.value.splice(i, 1)
  if (activeIndex.value >= fields.value.length) activeIndex.value = fields.value.length - 1
}

function moveUp(i: number) {
  if (i === 0) return
  const a = fields.value
  ;[a[i - 1], a[i]] = [a[i], a[i - 1]]
  activeIndex.value = i - 1
}

function moveDown(i: number) {
  if (i === fields.value.length - 1) return
  const a = fields.value
  ;[a[i], a[i + 1]] = [a[i + 1], a[i]]
  activeIndex.value = i + 1
}

function normalizeKey() {
  if (!activeField.value) return
  activeField.value.key = activeField.value.key.replace(/[^a-zA-Z0-9_]/g, '_')
}

function applyOptions() {
  if (!activeField.value) return
  activeField.value.options = optionsText.value.split('\n').map((s) => s.trim()).filter(Boolean)
}

function preview() {
  previewModel.value = {}
  previewVisible.value = true
}

async function onSave() {
  if (!form.value.formName) {
    fb.warn('请填表单名称')
    return
  }
  if (!fields.value.length) {
    fb.warn('至少加一个字段')
    return
  }
  const keys = fields.value.map((f) => f.key)
  if (new Set(keys).size !== keys.length) {
    fb.warn('字段标识有重复，请改一下')
    return
  }
  saving.value = true
  try {
    await saveForm({
      ...form.value,
      schemaJson: JSON.stringify({ fields: fields.value }),
      status: enabled.value ? 1 : 0
    })
    fb.ok('已保存')
    router.push('/system/forms')
  } catch (e: any) {
    fb.fail(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  const id = route.query.id
  if (id) {
    try {
      const d: any = await getForm(Number(id))
      form.value = { ...d }
      enabled.value = d.status === 1
      const schema = JSON.parse(d.schemaJson || '{"fields":[]}')
      fields.value = schema.fields || []
    } catch (e: any) {
      fb.fail(e?.message || '加载失败')
    }
  }
})

// 切换字段时同步 options 文本框
import { watch } from 'vue'

const fb = useFeedback()
watch(activeField, (f) => {
  optionsText.value = (f?.options || []).join('\n')
})
</script>

<style scoped>
.designer { display: flex; gap: 14px; height: calc(100vh - 140px); padding: 4px 0; }
.palette { width: 200px; flex-shrink: 0; overflow-y: auto; }
.props { width: 250px; flex-shrink: 0; overflow-y: auto; }
.ph { font-size: 13px; color: var(--text-3); margin-bottom: 8px; font-weight: 600; }
.types { display: flex; flex-direction: column; gap: 4px; }
.ftype { display: flex; align-items: center; gap: 8px; padding: 8px 12px; border-radius: 8px; background: #fff; border: 1px solid var(--line); cursor: pointer; font-size: 13.5px; }
.ftype:hover { border-color: var(--primary); color: var(--primary); }
.ftype .ico { width: 20px; text-align: center; }
.meta :deep(.el-form-item) { margin-bottom: 10px; }
.canvas { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.paper { flex: 1; overflow-y: auto; background: #fff; border: 1px solid var(--line); border-radius: var(--radius-card, 12px); padding: 20px 24px; }
.paper.empty { display: grid; place-items: center; }
.field { position: relative; padding: 8px; border: 1px dashed transparent; border-radius: 8px; margin-bottom: 4px; }
.field:hover { border-color: var(--primary); background: #fafbff; }
.field.on { border-color: var(--primary); border-style: solid; background: #f5f6ff; }
.fops { display: flex; align-items: center; gap: 6px; opacity: 0; transition: opacity .15s; }
.field:hover .fops, .field.on .fops { opacity: 1; }
.fkey { font-family: var(--font-mono); font-size: 11.5px; color: var(--text-3); margin-right: auto; }
.pform :deep(.el-form-item) { margin-bottom: 10px; }
.pempty { font-size: 13px; line-height: 1.7; }
.ph-box { color: var(--text-3); font-size: 13.5px; padding: 6px 12px; background: #f7f8fa; border-radius: 6px; border: 1px solid var(--line); }
.dim { color: var(--text-3); font-size: 12.5px; }
</style>
