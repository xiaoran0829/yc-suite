import { del, get, post, put } from './request'

/** 合同列表项，字段与后端 CtContract 对齐 */
export interface Contract {
  id?: number
  contractNo?: string
  contractName: string
  category: string
  customerId?: number
  customerName?: string
  amount?: number
  signDate?: string
  startDate?: string
  endDate?: string
  status?: number
  signType?: number
  ownerId?: number
  remark?: string
  createTime?: string
}

/** 合同明细行 */
export interface ContractItem {
  id?: number
  contractId?: number
  itemName?: string
  spec?: string
  qty?: number
  price?: number
  amount?: number
  sort?: number
}

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  rows: T[]
}

export function pageContracts(params: Record<string, unknown>) {
  return get<PageResult<Contract>>('/ct/contracts', params)
}

export function getContract(id: number) {
  return get<Contract>(`/ct/contracts/${id}`)
}

export function createContract(data: Partial<Contract>) {
  return post<number>('/ct/contracts', data)
}

export function updateContract(id: number, data: Partial<Contract>) {
  return put<void>(`/ct/contracts/${id}`, data)
}

export function deleteContract(id: number) {
  return del<void>(`/ct/contracts/${id}`)
}

/** OCR-lite 识别结果（后端 /ct/contracts/ocr-lite） */
export interface OcrRisk {
  code?: string
  level?: string
  message?: string
}

export interface OcrResult {
  engine?: string
  lang?: string
  ok?: boolean
  error?: string
  text?: string
  fields?: Record<string, string>
  summary?: string
  risks?: OcrRisk[]
}

/** 上传合同图片/PDF，走本机离线识别（不落库） */
export function ocrLite(file: File) {
  const data = new FormData()
  data.append('file', file)
  return post<OcrResult>('/ct/contracts/ocr-lite', data, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 120000
  })
}

export function submitContract(id: number, flowKey = 'contract_approve') {
  return post<void>(`/ct/contracts/${id}/submit`, { flowKey })
}

/** 撤回：审批中的合同退回草稿 */
export function revokeContract(id: number) {
  return post<void>(`/ct/contracts/${id}/revoke`)
}

export function archiveContract(id: number) {
  return post<void>(`/ct/contracts/${id}/archive`)
}

/** 合同明细 */
export function listContractItems(id: number) {
  return get<ContractItem[]>(`/ct/contracts/${id}/items`)
}

/** 覆盖式保存明细，金额由后端按明细重算 */
export function saveContractItems(id: number, items: ContractItem[]) {
  return put<void>(`/ct/contracts/${id}/items`, items)
}
