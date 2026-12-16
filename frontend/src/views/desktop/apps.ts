/**
 * 桌面应用注册表（应用市场数据）
 *
 * 字段语义：
 *  - name/icon/desc   ↔ appname/appico/appdesc
 *  - path/url         ↔ appurl（内部路由走 path，外部系统走 url）
 *  - open             ↔ open（1=新窗口）
 *  - group            ↔ group/position（这里用于桌面分组）
 *  - perms            ↔ perms（无权限则不渲染）
 *
 * 第二阶段改为后端下发（yc_sys_menu 增加 icon/group 字段 + /system/menus/mine），
 * 前端只保留兜底表。
 */
export type AppGroup = '协同办公' | '业务流程' | '数据与管理' | '外部系统'

export interface DesktopApp {
  key: string
  name: string
  desc: string
  /** 内联 SVG 图标名（见 components/AppIcon.vue 的 PATHS），未登记回退宫格图标 */
  iconKey?: string
  /** 旧字段：保留作兜底（emoji），渲染优先 iconKey */
  icon: string
  color: string
  group: AppGroup
  path?: string
  url?: string
  open?: 'self' | 'blank'
  badge?: 'todo' | 'apply' | 'notice'
  perms?: string
}

export const APPS: DesktopApp[] = [
  { key: 'wf-todo', name: '待办审批', desc: '待我处理的任务', icon: '⏳', iconKey: 'todo', color: '#1747D1', group: '协同办公', path: '/wf/todo', badge: 'todo' },
  { key: 'oa-apply', name: '审批中心', desc: '我发起 / 我参与', icon: '📝', iconKey: 'apply', color: '#00A6C0', group: '协同办公', path: '/oa/apply', badge: 'apply' },
  { key: 'oa-notice', name: '公告通知', desc: '公司公告与制度', icon: '📢', iconKey: 'notice', color: '#E8792B', group: '协同办公', path: '/oa/notice', badge: 'notice' },

  { key: 'ct-contract', name: '合同台账', desc: '合同全生命周期', icon: '📄', iconKey: 'contract', color: '#6C4BD1', group: '业务流程', path: '/ct/contract' },
  { key: 'crm-customer', name: '客户档案', desc: '客户与联系人', icon: '👥', iconKey: 'customer', color: '#2E9E5B', group: '业务流程', path: '/crm/customer' },
  { key: 'crm-opportunity', name: '商机管理', desc: '销售漏斗', icon: '🎯', iconKey: 'opportunity', color: '#C2410C', group: '业务流程', path: '/crm/opportunity' },
  { key: 'mes-workorder', name: '生产工单', desc: '工单排产与报工', icon: '🏭', iconKey: 'workorder', color: '#0F766E', group: '业务流程', path: '/mes/workorder' },
  { key: 'erp-material', name: '物料资料', desc: '物料主数据', icon: '📦', iconKey: 'material', color: '#B45309', group: '业务流程', path: '/erp/material' },

  { key: 'wf-defs', name: '流程定义', desc: '流程建模与发布', icon: '🧩', iconKey: 'flow', color: '#6366F1', group: '数据与管理', path: '/wf/defs' },
  { key: 'sys-user', name: '用户管理', desc: '账号与权限', icon: '👤', iconKey: 'user', color: '#4F46E5', group: '数据与管理', path: '/system/user' },
  { key: 'sys-role', name: '角色管理', desc: '角色与授权', icon: '🛡️', iconKey: 'role', color: '#0891B2', group: '数据与管理', path: '/system/role' },
  { key: 'sys-dept', name: '部门管理', desc: '组织架构', icon: '🏢', iconKey: 'dept', color: '#7C3AED', group: '数据与管理', path: '/system/dept' },
  { key: 'sys-log', name: '操作日志', desc: '审计与追踪', icon: '🧾', iconKey: 'log', color: '#0F766E', group: '数据与管理', path: '/system/log' },

  { key: 'ext-erp', name: '设备进销存', desc: '外部系统 · 新窗口', icon: '🔧', color: '#0EA5E9', group: '外部系统', url: 'http://localhost:8893', open: 'blank' }
]

export const GROUP_ORDER: AppGroup[] = ['协同办公', '业务流程', '数据与管理', '外部系统']
