<template>
  <el-form :model="model" label-width="110px" class="fr">
    <el-row :gutter="16">
      <el-col v-for="f in fields" :key="f.key" :span="f.span || 12">
        <el-form-item :label="f.label" :required="f.required">
          <!-- 单行文本 -->
          <el-input v-if="f.type === 'TEXT'" v-model="model[f.key]" :placeholder="f.placeholder || ''"
            :disabled="readonly" clearable />
          <!-- 多行文本 -->
          <el-input v-else-if="f.type === 'TEXTAREA'" v-model="model[f.key]" type="textarea"
            :rows="f.rows || 3" :placeholder="f.placeholder || ''" :disabled="readonly" />
          <!-- 数字 -->
          <el-input-number v-else-if="f.type === 'NUMBER'" v-model="model[f.key]"
            :precision="f.precision ?? 0" :controls="false" :disabled="readonly" style="width: 100%" />
          <!-- 日期 -->
          <el-date-picker v-else-if="f.type === 'DATE'" v-model="model[f.key]" type="date"
            value-format="YYYY-MM-DD" :disabled="readonly" style="width: 100%" />
          <!-- 日期时间 -->
          <el-date-picker v-else-if="f.type === 'DATETIME'" v-model="model[f.key]" type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss" :disabled="readonly" style="width: 100%" />
          <!-- 下拉 -->
          <el-select v-else-if="f.type === 'SELECT'" v-model="model[f.key]" clearable
            :disabled="readonly" style="width: 100%">
            <el-option v-for="o in f.options || []" :key="o" :label="o" :value="o" />
          </el-select>
          <!-- 单选 -->
          <el-radio-group v-else-if="f.type === 'RADIO'" v-model="model[f.key]" :disabled="readonly">
            <el-radio v-for="o in f.options || []" :key="o" :value="o">{{ o }}</el-radio>
          </el-radio-group>
          <!-- 多选 -->
          <el-checkbox-group v-else-if="f.type === 'CHECKBOX'" v-model="model[f.key]" :disabled="readonly">
            <el-checkbox v-for="o in f.options || []" :key="o" :value="o">{{ o }}</el-checkbox>
          </el-checkbox-group>
          <!-- 人员 -->
          <el-select v-else-if="f.type === 'USER'" v-model="model[f.key]" filterable clearable
            :disabled="readonly" style="width: 100%">
            <el-option v-for="u in users" :key="u.id" :label="u.nickname || u.username" :value="u.id" />
          </el-select>
          <!-- 部门 -->
          <el-select v-else-if="f.type === 'DEPT'" v-model="model[f.key]" filterable clearable
            :disabled="readonly" style="width: 100%">
            <el-option v-for="d in depts" :key="d.id" :label="d.deptName" :value="d.id" />
          </el-select>
          <!-- 附件 -->
          <el-input v-else-if="f.type === 'UPLOAD'" v-model="model[f.key]" placeholder="附件地址（可粘贴 URL）"
            :disabled="readonly" />
          <!-- 兜底 -->
          <el-input v-else v-model="model[f.key]" :disabled="readonly" />
        </el-form-item>
      </el-col>
    </el-row>
  </el-form>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { pageUsers, deptTree } from '@/api/system'
import type { FormField } from '@/api/form'

const props = defineProps<{
  fields: FormField[]
  modelValue: Record<string, any>
  readonly?: boolean
}>()
const emit = defineEmits<{ (e: 'update:modelValue', v: Record<string, any>): void }>()

const model = ref<Record<string, any>>({ ...props.modelValue })
const users = ref<any[]>([])
const depts = ref<any[]>([])

watch(model, (v) => emit('update:modelValue', v), { deep: true })
watch(() => props.modelValue, (v) => {
  if (JSON.stringify(v) !== JSON.stringify(model.value)) model.value = { ...v }
}, { deep: true })

function flatten(nodes: any[]): any[] {
  const out: any[] = []
  nodes.forEach((n) => {
    out.push({ id: n.id, deptName: n.deptName })
    if (n.children?.length) out.push(...flatten(n.children))
  })
  return out
}

onMounted(async () => {
  const needUser = props.fields.some((f) => f.type === 'USER')
  const needDept = props.fields.some((f) => f.type === 'DEPT')
  try {
    if (needUser) {
      const res: any = await pageUsers({ pageNum: 1, pageSize: 300 })
      users.value = res?.rows || []
    }
    if (needDept) {
      const tree: any = await deptTree()
      depts.value = flatten(tree || [])
    }
  } catch {
    // 无权限时降级为普通输入
  }
})
</script>

<style scoped>
.fr { padding: 4px 0; }
</style>
