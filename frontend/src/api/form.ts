import { del, get, post } from './request'

/** 表单字段 */
export interface FormField {
  key: string
  label: string
  /** TEXT/TEXTAREA/NUMBER/DATE/DATETIME/SELECT/RADIO/CHECKBOX/USER/DEPT/UPLOAD */
  type: string
  required?: boolean
  placeholder?: string
  options?: string[]
  precision?: number
  rows?: number
  /** 栅格宽度 12 / 24 */
  span?: number
}

/** 表单定义 */
export interface FormDef {
  id?: number
  formKey: string
  formName: string
  formDesc?: string
  schemaJson: string
  layout?: string
  version?: number
  status?: number
  dataCount?: number
}

/** 表单数据 */
export interface FormData {
  id?: number
  formKey?: string
  formName?: string
  formVersion?: number
  dataJson?: string
  bizNo?: string
  creatorId?: number
  creatorName?: string
  status?: number
  createTime?: string
}

export function pageForms(params: Record<string, unknown>) {
  return get<{ total: number; rows: FormDef[] }>('/sys/forms', params)
}

export function enabledForms() {
  return get<FormDef[]>('/sys/forms/enabled')
}

export function getForm(id: number) {
  return get<FormDef>('/sys/forms/' + id)
}

export function getFormByKey(formKey: string) {
  return get<FormDef>('/sys/forms/key/' + formKey)
}

export function saveForm(data: Partial<FormDef>) {
  return post<number>('/sys/forms', data)
}

export function removeForm(id: number) {
  return del<void>('/sys/forms/' + id)
}

export function pageFormData(params: Record<string, unknown>) {
  return get<{ total: number; rows: FormData[] }>('/sys/forms/data', params)
}

export function getFormData(id: number) {
  return get<FormData>('/sys/forms/data/' + id)
}

export function submitFormData(formKey: string, values: Record<string, unknown>) {
  return post<number>('/sys/forms/data/' + formKey, values)
}

export function removeFormData(id: number) {
  return del<void>('/sys/forms/data/' + id)
}

/** 字段类型选项（设计器左侧面板） */
export const FIELD_TYPES = [
  { type: 'TEXT', label: '单行文本', icon: 'T' },
  { type: 'TEXTAREA', label: '多行文本', icon: '¶' },
  { type: 'NUMBER', label: '数字', icon: '#' },
  { type: 'DATE', label: '日期', icon: '📅' },
  { type: 'DATETIME', label: '日期时间', icon: '🕐' },
  { type: 'SELECT', label: '下拉选择', icon: '▾' },
  { type: 'RADIO', label: '单选', icon: '◉' },
  { type: 'CHECKBOX', label: '多选', icon: '☑' },
  { type: 'USER', label: '人员选择', icon: '👤' },
  { type: 'DEPT', label: '部门选择', icon: '🏢' },
  { type: 'UPLOAD', label: '附件', icon: '📎' }
]
