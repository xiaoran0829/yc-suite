import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

// 路由先用静态表打底，M2 接后端菜单后改为动态注册
const routes: RouteRecordRaw[] = [
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue') },
  {
    path: '/',
    component: () => import('@/layout/index.vue'),
    redirect: '/desktop',
    children: [
      { path: 'desktop', name: 'Desktop', component: () => import('@/views/desktop/Desktop.vue') },
      { path: 'wf/todo', name: 'WfTodo', component: () => import('@/views/workflow/TodoList.vue') },
      // 流程设计器（P1）：定义列表 + 线性设计器（新增，不影响既有路由/菜单 id）
      { path: 'wf/defs', name: 'WfDefList', component: () => import('@/views/workflow/FlowDefList.vue') },
      { path: 'wf/defs/create', name: 'WfDefCreate', component: () => import('@/views/workflow/FlowDefDesigner.vue') },
      { path: 'wf/defs/:defKey/design', name: 'WfDefDesigner', component: () => import('@/views/workflow/FlowDefDesigner.vue') },
      { path: 'oa/notice', name: 'OaNotice', component: () => import('@/views/oa/NoticeList.vue') },
      { path: 'oa/apply', name: 'OaApply', component: () => import('@/views/oa/ApplyList.vue') },
      { path: 'ct/contract', name: 'CtContract', component: () => import('@/views/contract/ContractList.vue') },
      { path: 'crm/customer', name: 'CrmCustomer', component: () => import('@/views/crm/CustomerList.vue') },
      { path: 'crm/opportunity', name: 'CrmOpportunity', component: () => import('@/views/crm/OpportunityList.vue') },
      // MES / ERP（演示级骨架：只读列表）
      { path: 'mes/workorder', name: 'MesWorkorder', component: () => import('@/views/mes/WorkorderList.vue') },
      { path: 'erp/material', name: 'ErpMaterial', component: () => import('@/views/erp/MaterialList.vue') },
      { path: 'erp/stock', name: 'ErpStock', component: () => import('@/views/erp/StockList.vue') },
      { path: 'erp/purchase', name: 'ErpPurchase', component: () => import('@/views/erp/PurchaseList.vue') },
      { path: 'erp/sales', name: 'ErpSales', component: () => import('@/views/erp/SalesList.vue') },
      { path: 'erp/report', name: 'ErpReport', component: () => import('@/views/erp/ReportList.vue') },
      { path: 'fin/account', name: 'FinAccount', component: () => import('@/views/fin/AccountList.vue') },
      { path: 'fin/voucher', name: 'FinVoucher', component: () => import('@/views/fin/VoucherList.vue') },
      { path: 'fin/reports', name: 'FinReports', component: () => import('@/views/fin/ReportList.vue') },
      { path: 'oa/meeting', name: 'OaMeeting', component: () => import('@/views/oa/MeetingList.vue') },
      { path: 'oa/attendance', name: 'OaAttendance', component: () => import('@/views/oa/AttendanceList.vue') },
      { path: 'oa/kb', name: 'OaKb', component: () => import('@/views/oa/KbList.vue') },
      { path: 'oa/doc', name: 'OaDoc', component: () => import('@/views/oa/DocList.vue') },
      { path: 'oa/duty', name: 'OaDuty', component: () => import('@/views/oa/DutyList.vue') },
      { path: 'oa/doc/print', name: 'OaDocPrint', component: () => import('@/views/oa/DocPrint.vue') },
      { path: 'oa/supervise', name: 'OaSupervise', component: () => import('@/views/oa/SuperviseList.vue') },
      { path: 'oa/archive', name: 'OaArchive', component: () => import('@/views/oa/ArchiveList.vue') },
      { path: 'oa/asset', name: 'OaAsset', component: () => import('@/views/oa/AssetList.vue') },
      { path: 'oa/vehicle', name: 'OaVehicle', component: () => import('@/views/oa/VehicleList.vue') },
      { path: 'oa/supply', name: 'OaSupply', component: () => import('@/views/oa/SupplyList.vue') },
      { path: 'oa/schedule', name: 'OaSchedule', component: () => import('@/views/oa/ScheduleList.vue') },
      { path: 'oa/forum', name: 'OaForum', component: () => import('@/views/oa/ForumList.vue') },
      // 系统管理
      { path: 'system/user', name: 'SysUser', component: () => import('@/views/system/UserList.vue') },
      { path: 'system/role', name: 'SysRole', component: () => import('@/views/system/RoleList.vue') },
      { path: 'system/dept', name: 'SysDept', component: () => import('@/views/system/DeptList.vue') },
      { path: 'system/menu', name: 'SysMenu', component: () => import('@/views/system/MenuList.vue') },
      { path: 'system/log', name: 'SysLog', component: () => import('@/views/system/LogList.vue') },
      { path: 'system/message', name: 'SysMessage', component: () => import('@/views/system/MessageList.vue') },
      { path: 'system/ops', name: 'SysOps', component: () => import('@/views/system/OpsConsole.vue') },
      { path: 'system/forms', name: 'SysForms', component: () => import('@/views/system/FormList.vue') },
      { path: 'system/forms/design', name: 'SysFormDesign', component: () => import('@/views/system/FormDesigner.vue') },
      { path: 'system/settings', name: 'SysSettings', component: () => import('@/views/system/Settings.vue') },
      { path: 'system/apps', name: 'SysApps', component: () => import('@/views/system/AppStore.vue') },
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 简单登录守卫：无 token 直接去登录页
router.beforeEach((to) => {
  const token = localStorage.getItem('yc_token')
  // 原型预览用：?demo=1 跳过登录（上线前删除）
  if (to.query.demo === '1') return true
  if (!token && to.path !== '/login') {
    return '/login'
  }
  return true
})

export default router
