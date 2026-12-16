<!--
  M2 流程设计器（X6 画布版）。

  ## 与 P1 的差异
  P1 是「线性节点列表 + 拖拽排序」；M2 换成 X6 画布，支持六类型
  `start|approve|countersign|condition|cc|end`、分支、会签、抄送、撤销重做。

  ## 真相源与不变量
  1. `nodes`（含 `next`/`condition.branches`）是唯一真相源；`edges` 由 `deriveEdges()` 派生。
     画布连线只写模型，不直接持有语义。
  2. `start.key==='start'`、`end.key==='end'`（后端 BFS 硬编码锚点，不可改不可删）。
  3. 保存前必过 `validateGraph()`（R8–R19 同后端序 + F 组结构规则）；不通过**不发请求**。
  4. v1 双写：纯线性 approve → `v1Compat:'full'`；含 countersign/condition/cc → 降级
     （`countersign→approve`，`condition`/`cc` 不入 v1）并标 `v1Compat:'degraded'`。
     v1 为空（零审批节点）时本地拦截（后端 400「节点配置至少包含一个节点」）。

  ## X6 不进首屏
  本文件由路由 `() => import()` 懒加载，`@antv/x6` 只被此链引用 → 落 `FlowDefDesigner-*.js`。
-->
<template>
  <div class="page wf-tokens">
    <div class="hd">
      <div class="hd-left">
        <el-button link @click="goBack">← 返回列表</el-button>
        <span class="hd-title">{{ isCreate && !saved ? '新建流程定义' : `编辑：${form.name || form.defKey}` }}</span>
        <el-tag v-if="cur" :type="statusTag(cur.status)" size="small">{{ statusText(cur.status) }}</el-tag>
        <el-tag v-if="cur" type="info" size="small">v{{ cur.version }}</el-tag>
        <el-tag v-if="usingMock" type="warning" effect="plain" size="small">MOCK</el-tag>
        <el-tag v-if="dirty" type="danger" effect="plain" size="small">未保存</el-tag>
      </div>
      <div class="hd-right">
        <el-button-group>
          <el-tooltip content="撤销 (Ctrl+Z)" placement="bottom">
            <el-button :disabled="!canUndo" @click="undo">↶ 撤销</el-button>
          </el-tooltip>
          <el-tooltip content="重做 (Ctrl+Shift+Z)" placement="bottom">
            <el-button :disabled="!canRedo" @click="redo">↷ 重做</el-button>
          </el-tooltip>
        </el-button-group>
        <el-button :disabled="!saved" @click="openVersions">版本</el-button>
        <el-button @click="settingsVisible = true">流程设置</el-button>
        <el-button @click="diagVisible = true">高级诊断</el-button>
        <el-button :loading="validating" @click="onValidate">校验</el-button>
        <PermissionGate code="wf:def:edit"><el-button type="primary" plain :loading="saving" @click="onSaveDraft">保存草稿</el-button></PermissionGate>
        <PermissionGate code="wf:def:publish"><el-button type="primary" :loading="publishing" @click="onPublish">发布</el-button></PermissionGate>
      </div>
    </div>

    <el-alert
      v-if="loadError"
      type="error"
      :closable="false"
      show-icon
      class="v1-alert load-error"
      title="无法加载该定义：存在未知节点类型（已拒绝加载，未做降级）"
    >
      <template #default>
        <span class="v1-alert-sub">{{ loadError }}</span>
        <div class="load-error-actions">
          <el-button size="small" @click="goBack">返回列表</el-button>
          <el-button size="small" type="primary" plain @click="startBlank">放弃并新建</el-button>
        </div>
      </template>
    </el-alert>

    

    <div class="grid">
      <!-- 左：基础信息 + 节点面板 -->
      <div class="col-left">


        <el-card shadow="never" class="box">
          <template #header>
            <div class="box-hd">
              <span class="box-title">节点（拖入画布）</span>
              <el-button link type="primary" @click="onAutoLayout">整理布局</el-button>
            </div>
          </template>
          <div class="palette">
            <div
              v-for="t in paletteTypes"
              :key="t"
              class="p-item"
              :class="{ disabled: isSingletonUsed(t) }"
              :draggable="!isSingletonUsed(t)"
              :style="{ borderColor: meta(t).border, background: meta(t).bg }"
              @dragstart="onPaletteDragStart($event, t)"
              @click="onPaletteClick(t)"
            >
              <span class="p-badge" :style="{ background: meta(t).color }">{{ meta(t).short }}</span>
              <span class="p-name" :style="{ color: meta(t).color }">{{ meta(t).label }}</span>
              <span v-if="isSingletonUsed(t)" class="p-used">已用</span>
            </div>
          </div>
          <div class="palette-tip">拖拽到画布任意位置；或点击追加到末尾</div>
        </el-card>


      </div>

      <!-- 中：画布 -->
      <div class="col-center">
        <div v-if="isEmptyGraph" class="canvas-guide">
          <p>流程里还没有审批节点</p>
          <el-button type="primary" size="small" @click="addFirstApprove">添加第一个审批节点</el-button>
        </div>
        <FlowCanvas
          ref="canvasRef"
          :nodes="nodes"
          :selected-key="selectedKey"
          :selected-edge="selectedEdge"
          @drop="onDropNode"
          @connect="onConnect"
          @move="onMoveNode"
          @remove="onRemoveNode"
          @select="onSelectNode"
          @select-edge="onSelectEdge"
          @reject="onReject"
        />
      </div>

      <!-- 右：属性 + 校验 -->
      <div class="col-right">
        <el-card shadow="never" class="box">
          <template #header>
            <div class="box-hd">
              <span class="box-title">节点属性</span>
              <el-tag v-if="selectedNode" size="small" effect="plain" :style="{ color: meta(selectedNode.type).color, borderColor: meta(selectedNode.type).border }">
                {{ selectedNode.type }}
              </el-tag>
            </div>
          </template>

          <template v-if="selectedNode">
            <el-form label-width="76px" label-position="left" size="small">
              <el-form-item label="节点名称">
                <el-input
                  v-model="selectedNode.name"
                  maxlength="100"
                  show-word-limit
                  @focus="beginEdit"
                  @change="endEdit"
                  @blur="endEdit"
                />
              </el-form-item>

              <el-form-item v-if="selectedNode.type === 'start'" label="说明">
                <span class="hint">流程入口：无处理人、无入边，必须有且仅有 1 个</span>
              </el-form-item>

              <el-form-item v-if="selectedNode.type === 'end'" label="说明">
                <span class="hint">流程出口：无出边、无 next，必须有且仅有 1 个</span>
              </el-form-item>

              <template v-if="hasAssignee(selectedNode.type)">
                <el-form-item label="处理人类型">
                  <el-select v-model="assigneeTypeOf" style="width: 100%" @change="onAssigneeTypeChange">
                    <el-option v-for="t in assigneeOptions" :key="t" :label="ASSIGNEE_TYPE_LABEL[t]" :value="t" />
                  </el-select>
                  <span v-if="isPendingAssigneeType(assigneeTypeOf)" class="hint warn">
                    {{ ASSIGNEE_TYPE_LABEL[assigneeTypeOf] }} 本期未生效（仅保留历史数据，待 M3 接入引擎），请改用其他类型
                  </span>
                </el-form-item>
                <el-form-item label="处理人">
                  <template v-if="assigneeNeedsValue(assigneeTypeOf)">
                    <el-button size="small" @click="openPicker">
                      {{ selectedNode.assignee?.value != null ? assigneeLabel(selectedNode) : '选择处理人' }}
                    </el-button>
                    <el-button v-if="selectedNode.assignee?.value != null" link type="danger" @click="clearAssignee">清除</el-button>
                  </template>
                  <span v-else class="hint">{{ ASSIGNEE_TYPE_LABEL[assigneeTypeOf] }}（无需指定具体人）</span>
                </el-form-item>
                <el-form-item v-if="selectedNode.type === 'cc' && !selectedNode.assignee" label="提示">
                  <span class="hint warn">建议配置抄送人（后端允许为空，业务上通常要有人）</span>
                </el-form-item>
              </template>

              <!-- 会签 -->
              <template v-if="selectedNode.type === 'countersign'">
                <el-form-item label="会签模式">
                  <el-radio-group v-model="countersignMode">
                    <el-radio-button v-for="m in countersignModes" :key="m" :value="m">
                      {{ COUNTERSIGN_MODE_LABEL[m] }}
                    </el-radio-button>
                  </el-radio-group>
                </el-form-item>
                <el-form-item label="通过比例">
                  <el-input-number
                    :key="`ratio-${selectedNode.key}-${selectedNode.countersign?.mode === 'ratio' ? 'on' : 'off'}`"
                    v-model="countersignRatio"
                    :min="0"
                    :max="1"
                    :step="0.01"
                    :precision="2"
                    :disabled="selectedNode.countersign?.mode !== 'ratio'"
                    aria-disabled="false"
                    size="small"
                  />
                  <span class="hint">区间 (0,1]，1 = 全票</span>
                </el-form-item>
              </template>

              <!-- 条件分支 -->
              <template v-if="selectedNode.type === 'condition'">
                <el-form-item label="分支">
                  <div class="branch-list">
                    <div v-for="(b, i) in selectedNode.condition?.branches ?? []" :key="i" class="branch-row">
                      <div class="branch-line">
                        <span class="branch-idx">{{ i + 1 }}</span>
                        <el-input
                          v-model="b.expr"
                          size="small"
                          placeholder="表达式，如 amount > 10000"
                          @focus="beginEdit"
                          @change="endEdit"
                          @blur="endEdit"
                        />
                      </div>
                      <div class="branch-line">
                        <el-select
                          v-model="b.target"
                          size="small"
                          placeholder="目标节点"
                          style="flex: 1"
                          @change="onBranchTargetChange"
                        >
                          <el-option
                            v-for="o in branchTargetOptions(i)"
                            :key="o.key"
                            :label="o.name || o.key"
                            :value="o.key"
                          />
                        </el-select>
                        <el-button link type="danger" size="small" @click="removeBranch(i)">删</el-button>
                      </div>
                    </div>
                    <el-button size="small" plain @click="addBranch">+ 添加分支</el-button>
                    <div class="default-row">
                      <span class="default-label">默认分支</span>
                      <el-select
                        :model-value="selectedNode.condition?.default ?? ''"
                        size="small"
                        placeholder="未设置"
                        style="flex: 1"
                        @change="setDefault"
                      >
                        <el-option
                          v-for="o in nodes.filter((x) => x.key !== selectedNode?.key)"
                          :key="o.key"
                          :label="o.name || o.key"
                          :value="o.key"
                        />
                      </el-select>
                    </div>
                    <div class="default-hint">
                      expr 不成立时都走默认分支（必填，否则后端报「必须配置 default 分支」）
                    </div>
                  </div>
                </el-form-item>
              </template>
            </el-form>
          </template>
          <el-empty v-else :image-size="54" description="选中画布节点进行配置" />
        </el-card>

        <el-card shadow="never" class="box">
          <template #header>
            <div class="box-hd">
              <span class="box-title">校验</span>
              <el-tag v-if="issueErrors" type="danger" size="small">{{ issueErrors }} 项</el-tag>
              <el-tag v-else-if="issues.length" type="warning" size="small">{{ issues.length }} 条提示</el-tag>
              <el-tag v-else type="success" size="small">通过</el-tag>
            </div>
          </template>
          <div v-if="!issues.length" class="ok-hint">当前图满足 R8–R19 与结构规则</div>
          <ul v-else class="issue-list">
            <li
              v-for="(it, i) in issues"
              :key="i"
              :class="{ warn: it.severity === 'warn' }"
              @click="focusIssue(it)"
            >
              <span class="issue-rule">{{ it.rule }}</span>
              <span class="issue-msg">{{ issueText(it) }}</span>
            </li>
          </ul>
        </el-card>
      </div>
    </div>

    <!-- 选人弹窗 -->
    <AppDialog v-model="pickerVisible" title="选择处理人" size="sm">
      <el-input v-model="pickerKeyword" size="small" placeholder="按姓名/账号/角色名搜索" clearable @input="loadPickerOptions" />
      <el-table
        :data="pickerType === 'user' ? pickerUsers : pickerRoles"
        border
        size="small"
        height="260"
        highlight-current-row
        class="picker-table"
        @row-click="(row: WfUserOption | WfRoleOption) => (pickerSelected = row.id)"
      >
        <el-table-column v-if="pickerType === 'user'" prop="nickname" label="姓名" width="110" />
        <el-table-column v-if="pickerType === 'user'" prop="username" label="账号" width="110" />
        <el-table-column v-if="pickerType === 'user'" prop="deptName" label="部门" />
        <el-table-column v-else prop="name" label="角色" />
      </el-table>
      <template #footer>
        <span class="picker-sel">已选：{{ pickerSelectedLabel }}</span>
        <el-button @click="pickerVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmPicker">确定</el-button>
      </template>
    </AppDialog>

    <!-- 校验结果（手动点「校验」触发，走后端 /validate） -->
    <AppDialog v-model="validateVisible" title="后端校验结果" size="sm" :show-footer="false">
      <el-result
        :icon="validateResult?.valid ? 'success' : 'warning'"
        :title="validateResult?.valid ? '校验通过' : '校验未通过'"
      >
        <template #sub-title>
          <ul v-if="validateResult && !validateResult.valid" class="err-list">
            <li v-for="(e, i) in validateResult.errors" :key="i">{{ prettyError(e) }}</li>
          </ul>
          <span v-else>服务端校验通过</span>
        </template>
      </el-result>
    </AppDialog>

    <!-- 流程设置：基础信息放抽屉里，左侧只留节点工具 -->
    <el-drawer v-model="settingsVisible" title="流程设置" size="390px">
      <el-form label-position="top" size="small">
        <el-form-item label="定义键" required>
          <el-input v-model="form.defKey" :disabled="!isCreate || saved" placeholder="如 contract_approve" />
        </el-form-item>
        <el-form-item label="业务类型" required>
          <el-select v-model="form.bizType" style="width: 100%">
            <el-option v-for="b in bizTypes" :key="b.value" :label="b.label" :value="b.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="定义名称" required>
          <el-input v-model="form.name" maxlength="100" show-word-limit placeholder="如 合同审批流程" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
    </el-drawer>

    <!-- 高级诊断：内部图结构与兼容信息，不放在主界面 -->
    <el-drawer v-model="diagVisible" title="高级诊断" size="560px">
      <el-alert
        v-if="v1Compat === 'degraded'"
        type="warning"
        :closable="false"
        show-icon
        title="该流程含条件/会签/抄送，v1 兼容视图已降级；实际执行以 v2 为准"
        :description="`v1 仅保留 ${v1ApproveCount} 个审批节点（会签按审批投影）；被排除：${v1SkippedText}`"
      />
      <el-radio-group v-model="previewTab" size="small" style="margin-bottom: 8px">
        <el-radio-button value="graph">graph_json</el-radio-button>
        <el-radio-button value="node">node_json(v1)</el-radio-button>
      </el-radio-group>
      <pre class="json">{{ previewTab === 'graph' ? graphJsonPreview : nodeJsonPreview }}</pre>
    </el-drawer>

    <!-- 版本抽屉 -->
    <el-drawer v-model="versionVisible" title="版本记录" size="520px">
      <el-table :data="versions" border size="small" v-loading="versionLoading">
        <el-table-column label="版本" width="80" align="center">
          <template #default="{ row }">v{{ row.version }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="publishTime" label="发布时间" min-width="140">
          <template #default="{ row }">{{ row.publishTime || '-' }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!versionLoading && !versions.length" description="暂无版本记录（尚未发布）" />
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import '@/styles/tokens.css'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import AppDialog from '@/components/pro/AppDialog.vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useFeedback } from '@/composables/useFeedback'
import FlowCanvas from './components/FlowCanvas.vue'
import {
  BIZ_TYPE_OPTIONS,
  WF_USING_MOCK,
  createDef,
  getDef,
  listDefVersions,
  publishDef,
  updateDef,
  validateDef,
  wfRoleOptions,
  wfUserOptions,
  type WfDef,
  type WfDefVersion,
  type WfRoleOption,
  type WfUserOption,
  type WfValidateResult
} from '@/api/wf'
import {
  ASSIGNEE_TYPE_LABEL,
  COUNTERSIGN_MODE_LABEL,
  END_KEY,
  START_KEY,
  WF_ASSIGNEE_TYPES,
  WF_ASSIGNEE_TYPES_PENDING,
  WF_ASSIGNEE_TYPES_UI,
  WF_COUNTERSIGN_MODES,
  WF_NODE_TYPES,
  assigneeNeedsValue,
  autoLayout,
  buildV1Projection,
  deriveEdges,
  genNodeKey,
  graphFromDefContent,
  nodeMeta,
  unknownTypeMessage,
  newTypedNode,
  toGraphV2,
  type WfAssigneeType,
  type WfCounterSignMode,
  type WfNode,
  type WfNodeType
} from '@/utils/wfGraph'
import { validateGraph, type WfIssue } from '@/utils/wfValidate'

const fb = useFeedback()


const route = useRoute()
const router = useRouter()
const usingMock = WF_USING_MOCK
const bizTypes = BIZ_TYPE_OPTIONS
const paletteTypes = WF_NODE_TYPES
const assigneeTypes = WF_ASSIGNEE_TYPES_UI
const countersignModes = WF_COUNTERSIGN_MODES

const meta = (t: WfNodeType | string) => nodeMeta(t)

// ---------------------------------------------------------------- 状态

const isCreate = computed(() => route.name === 'WfDefCreate')
const saved = ref(false)
const cur = ref<WfDef | null>(null)
/** 已保存内容快照：撤销回保存点后「未保存」会自动消失 */
const savedFingerprint = ref('')
const dirty = computed(() => fingerprint() !== savedFingerprint.value)
const settingsVisible = ref(false)
const diagVisible = ref(false)

const form = reactive({ defKey: '', bizType: 'contract', name: '', remark: '' })
const nodes = ref<WfNode[]>([])
/** 载入被拒原因（未知节点类型 ⇒ 拒绝加载，禁降级 approve —— CEO 硬规则①） */
const loadError = ref('')
const selectedKey = ref('')
const canvasRef = ref<InstanceType<typeof FlowCanvas> | null>(null)
/** 选中的连线（删除键可断线；画布连线是可重编的） */
const selectedEdge = ref<{ from: string; to: string } | null>(null)
const previewTab = ref<'graph' | 'node'>('graph')

function fingerprint() {
  return JSON.stringify({
    defKey: String(form.defKey ?? '').trim(),
    bizType: form.bizType,
    name: String(form.name ?? '').trim(),
    remark: String(form.remark ?? '').trim(),
    nodes: nodes.value
  })
}

/** 新建时只给开始/结束两个锚点，空画布引导用户加第一个审批节点 */
function blankDesignerNodes(): WfNode[] {
  const s0 = newTypedNode('start')
  const e0 = newTypedNode('end')
  s0.next = e0.key
  return autoLayout([s0, e0], { x0: 80, y0: 60 })
}

const isEmptyGraph = computed(
  () => !nodes.value.some((n) => n.type === 'approve' || n.type === 'countersign' || n.type === 'condition' || n.type === 'cc')
)

function addFirstApprove() {
  onDropNode('approve', 300, 160)
}

/** 文案里的内部节点 key 换成节点名称（给普通管理员看） */
function prettyError(message: string) {
  let out = message
  for (const n of nodes.value) {
    if (n.name) out = out.split(`[${n.key}]`).join(`[${n.name}]`)
  }
  return out
}
function issueText(it: WfIssue) {
  return prettyError(it.message)
}

const saving = ref(false)
const publishing = ref(false)
const validating = ref(false)

/** 上次保存的 v1 兼容结论（前端本地状态，后端不返回该字段） */
const lastSaveV1Compat = ref<'full' | 'degraded' | null>(null)

// ---------------------------------------------------------------- 历史栈（撤销重做）

const MAX_HISTORY = 60
const past = ref<WfNode[][]>([])
const future = ref<WfNode[][]>([])
const canUndo = computed(() => past.value.length > 0)
const canRedo = computed(() => future.value.length > 0)

function clone(nodesIn: WfNode[]): WfNode[] {
  return JSON.parse(JSON.stringify(nodesIn)) as WfNode[]
}

function pushHistory(before: WfNode[]) {
  past.value.push(before)
  if (past.value.length > MAX_HISTORY) past.value.shift()
  future.value.length = 0
}

/** 一次原子操作：先抓快照，再改模型 */
function commit(fn: () => void) {
  const before = clone(nodes.value)
  fn()
  if (JSON.stringify(before) === JSON.stringify(nodes.value)) return
  pushHistory(before)
}

/** 属性面板编辑：focus 抓快照、change/blur 落历史（一次编辑一条，避免逐字符刷栈） */
let editSnapshot: WfNode[] | null = null
function beginEdit() {
  if (!editSnapshot) editSnapshot = clone(nodes.value)
}
function endEdit() {
  if (!editSnapshot) return
  const before = editSnapshot
  editSnapshot = null
  if (JSON.stringify(before) === JSON.stringify(nodes.value)) return
  pushHistory(before)
}

function undo() {
  if (!past.value.length) return
  const prev = past.value.pop() as WfNode[]
  future.value.push(clone(nodes.value))
  nodes.value = prev
  syncSelection()
}

function redo() {
  if (!future.value.length) return
  const next = future.value.pop() as WfNode[]
  past.value.push(clone(nodes.value))
  nodes.value = next
  syncSelection()
}

function syncSelection() {
  if (!nodes.value.some((n) => n.key === selectedKey.value)) selectedKey.value = ''
}

function onKeydown(e: KeyboardEvent) {
  const t = e.target as HTMLElement | null
  const tag = (t?.tagName || '').toLowerCase()
  const inInput = tag === 'input' || tag === 'textarea' || !!t?.isContentEditable
  const ctrl = e.ctrlKey || e.metaKey
  const k = e.key.toLowerCase()
  // 保存：在输入框里也生效（输入框自己的撤销/重做在下面会被放行）
  if (ctrl && k === 's') {
    e.preventDefault()
    void saveDraft()
    return
  }
  if (e.key === 'Escape') {
    if (!inInput) {
      selectedKey.value = ''
      selectedEdge.value = null
    }
    return
  }
  if (inInput) return
  if (ctrl && k === '0') {
    e.preventDefault()
    canvasRef.value?.fit()
    return
  }

  // Delete / Backspace：优先断选中连线，否则删选中节点
  if (e.key === 'Delete' || e.key === 'Backspace') {
    if (selectedEdge.value) {
      e.preventDefault()
      removeLink(selectedEdge.value.from, selectedEdge.value.to)
      return
    }
    if (!selectedKey.value) return
    e.preventDefault()
    onRemoveNode(selectedKey.value)
    return
  }

  if (!ctrl) return
  if (k === 'z' && !e.shiftKey) {
    e.preventDefault()
    undo()
  } else if ((k === 'z' && e.shiftKey) || k === 'y') {
    e.preventDefault()
    redo()
  }
}

// ---------------------------------------------------------------- 计算

const selectedNode = computed<WfNode | undefined>(() => nodes.value.find((n) => n.key === selectedKey.value))

const v1Projection = computed(() => buildV1Projection(nodes.value))
const v1Compat = computed(() => (lastSaveV1Compat.value === 'degraded' ? 'degraded' : v1Projection.value.v1Compat))
const v1ApproveCount = computed(() => v1Projection.value.nodeJson.length)
const v1SkippedText = computed(() => v1Projection.value.v1Skipped.join('、') || '无')
const v1CompatHint = computed(() =>
  v1Compat.value === 'full'
    ? '纯线性审批流：v1(node_json) 与 v2(graph_json) 完整双写'
    : '含条件/会签/抄送：v1 降级为审批投影，实际执行以 v2 为准'
)

const graphJsonPreview = computed(() => JSON.stringify(toGraphV2(nodes.value), null, 2))
const nodeJsonPreview = computed(() => JSON.stringify(v1Projection.value.nodeJson, null, 2))

const issues = computed<WfIssue[]>(() => validateGraph(nodes.value))
const issueErrors = computed(() => issues.value.filter((i) => i.severity === 'error').length)

// ---------------------------------------------------------------- 画布交互

function isSingletonUsed(t: WfNodeType) {
  return (t === 'start' || t === 'end') && nodes.value.some((n) => n.type === t)
}

function onPaletteDragStart(e: DragEvent, t: WfNodeType) {
  e.dataTransfer?.setData('application/x-wf-node', t)
  if (e.dataTransfer) e.dataTransfer.effectAllowed = 'copy'
}

function onPaletteClick(t: WfNodeType) {
  const last = nodes.value[nodes.value.length - 1]
  onDropNode(t, (last?.x ?? 80) + 60, (last?.y ?? 60) + 110)
}

/** 拖入/追加节点 */
function onDropNode(t: WfNodeType, x: number, y: number) {
  if (isSingletonUsed(t)) {
    ElMessage.warning(`${meta(t).label}节点已存在，只能有 1 个`)
    return
  }
  const wasEmpty = isEmptyGraph.value
  commit(() => {
    const n = newTypedNode(t)
    // 快速串链：选中节点无出边则直连；已接到 end 则“插到 end 前”
    // 条件节点没有 next（走 branches/default），不能参与串链
    // 未选中任何节点时以「链尾」为锚点（否则点追加会产出孤立节点 → R17 不可达）
    let sel = nodes.value.find((x) => x.key === selectedKey.value)
    if (!sel && t !== 'start' && t !== 'end' && t !== 'condition') {
      sel = nodes.value.find((x) => x.type !== 'end' && x.next === END_KEY)
    }
    if (sel && sel.type !== 'end' && sel.type !== 'condition' && t !== 'start' && t !== 'end') {
      if (!sel.next) sel.next = n.key
      else if (sel.next === END_KEY && t !== 'condition') {
        n.next = END_KEY
        sel.next = n.key
      }
    }
    // 新节点若无出边，兜底接到 end（condition 禁 next）
    if (t !== 'start' && t !== 'end' && t !== 'condition' && !n.next) {
      n.next = END_KEY
    }
    nodes.value.push({ ...n, x, y })
    if (wasEmpty) {
      // 空图加第一个节点：顺手整理成一行并适配画布，避免节点被裁在视口外
      nodes.value = autoLayout(
        nodes.value.map((n2) => ({ ...n2, x: undefined, y: undefined })),
        { x0: 80, y0: 60 }
      )
    }
    selectedKey.value = n.key
    // 新节点若落在可视区外，平移过去（否则用户看不到刚加的东西）
    void nextTick(() => {
      if (wasEmpty) void canvasRef.value?.fit()
      else canvasRef.value?.centerOn(n.key)
    })
  })
}

/** 连线：写回 next / condition.branches */
function onConnect({ from, to }: { from: string; to: string }) {
  const src = nodes.value.find((n) => n.key === from)
  if (!src) return
  commit(() => {
    if (src.type === 'condition') {
      const cond = src.condition ?? { branches: [], default: '' }
      if (!cond.branches.some((b) => b.target === to)) {
        cond.branches = [...cond.branches, { expr: '', target: to }]
      }
      src.condition = cond
    } else {
      src.next = to
    }
    selectedKey.value = from
  })
}

function onSelectNode(key: string) {
  selectedKey.value = key
  if (key) selectedEdge.value = null
}

function onSelectEdge(edge: { from: string; to: string } | null) {
  selectedEdge.value = edge
  if (edge) selectedKey.value = ''
}

/** 断开一条连线：写回模型（condition 走 branches/default，其余走 next） */
function removeLink(from: string, to: string) {
  commit(() => {
    const src = nodes.value.find((n) => n.key === from)
    if (!src) return
    if (src.type === 'condition' && src.condition) {
      src.condition.branches = src.condition.branches.filter((b) => b.target !== to)
      if (src.condition.default === to) src.condition.default = ''
    } else if (src.next === to) {
      src.next = null
    }
    selectedEdge.value = null
  })
}

function onMoveNode({ key, x, y }: { key: string; x: number; y: number }) {
  const n = nodes.value.find((x2) => x2.key === key)
  if (!n) return
  const before = clone(nodes.value)
  n.x = x
  n.y = y
  pushHistory(before)
}

function onRemoveNode(key: string) {
  if (key === START_KEY || key === END_KEY) {
    ElMessage.warning('开始/结束节点不可删除')
    return
  }
  commit(() => {
    nodes.value = nodes.value.filter((n) => n.key !== key)
    // 清理所有引用，避免悬空 next/branch
    for (const n of nodes.value) {
      if (n.next === key) n.next = null
      if (n.type === 'condition' && n.condition) {
        n.condition.branches = n.condition.branches.filter((b) => b.target !== key)
        if (n.condition.default === key) n.condition.default = ''
      }
    }
    if (selectedKey.value === key) selectedKey.value = ''
  })
}

function onReject(message: string) {
  ElMessage.warning(message)
}

function onAutoLayout() {
  commit(() => {
    nodes.value = autoLayout(
      nodes.value.map((n) => ({ ...n, x: undefined, y: undefined })),
      { x0: 80, y0: 60 }
    )
  })
  // 重排后整体收缩到视口，否则图上左侧/下方会被裁掉
  void nextTick(() => canvasRef.value?.fit())
}

function focusIssue(it: WfIssue) {
  if (it.nodeKey) {
    selectedKey.value = it.nodeKey
    selectedEdge.value = null
    const n = nodes.value.find((x) => x.key === it.nodeKey)
    void nextTick(() => canvasRef.value?.centerOn(it.nodeKey as string))
    ElMessage.info(`${it.rule} · ${n?.name || it.nodeKey}`)
  } else if (it.edge) {
    selectedKey.value = it.edge.from
    selectedEdge.value = { from: it.edge.from, to: it.edge.to }
    const n = nodes.value.find((x) => x.key === it.edge?.from)
    const m = nodes.value.find((x) => x.key === it.edge?.to)
    void nextTick(() => canvasRef.value?.centerOn(it.edge!.from))
    ElMessage.info(`${it.rule} · ${n?.name || it.edge.from} → ${m?.name || it.edge.to}`)
  } else {
    ElMessage.info(`${it.rule} · ${it.message}`)
  }
}

// ---------------------------------------------------------------- 属性面板

function hasAssignee(t: string) {
  return t === 'approve' || t === 'countersign' || t === 'cc'
}

const assigneeTypeOf = computed<WfAssigneeType>({
  get: () => selectedNode.value?.assignee?.type ?? 'user',
  set: (t: WfAssigneeType) => {
    const n = selectedNode.value
    if (!n) return
    const before = editSnapshot ?? clone(nodes.value)
    n.assignee = { type: t, value: assigneeNeedsValue(t) ? (n.assignee?.value ?? null) : null }
    editSnapshot = null
    pushHistory(before)
  }
})

function isPendingAssigneeType(t: string) {
  return (WF_ASSIGNEE_TYPES_PENDING as readonly string[]).includes(t)
}

/** 下拉选项：本期 4 类 + 当前节点已存在的待生效类型（superior/form 仅用于回显旧数据） */
const assigneeOptions = computed<WfAssigneeType[]>(() => {
  const cur = selectedNode.value?.assignee?.type
  const list: WfAssigneeType[] = [...WF_ASSIGNEE_TYPES_UI]
  if (cur && (WF_ASSIGNEE_TYPES as readonly string[]).includes(cur) && !list.includes(cur)) list.push(cur)
  return list
})

function onAssigneeTypeChange() {
  // 由上面的 setter 处理；这里只兜底刷新
  void nextTick()
}

function clearAssignee() {
  const n = selectedNode.value
  if (!n) return
  commit(() => {
    n.assignee = null
  })
}

const countersignMode = computed<WfCounterSignMode>({
  get: () => selectedNode.value?.countersign?.mode ?? 'all',
  set: (v: WfCounterSignMode) => {
    const n = selectedNode.value
    if (!n || n.type !== 'countersign' || n.countersign?.mode === v) return
    commit(() => {
      if (!n.countersign) n.countersign = { mode: v, ratio: null }
      n.countersign.mode = v
      // A05 序列化稳定：非 ratio 模式 ratio 恒为 null，避免存盘漂移
      if (v !== 'ratio') n.countersign.ratio = null
    })
  }
})

const countersignRatio = computed<number | null>({
  get: () => selectedNode.value?.countersign?.ratio ?? null,
  set: (v: number | null) => {
    const n = selectedNode.value
    if (!n || n.type !== 'countersign') return
    const next = typeof v === 'number' ? v : null
    if ((n.countersign?.ratio ?? null) === next) return
    commit(() => {
      if (!n.countersign) n.countersign = { mode: 'ratio', ratio: null }
      n.countersign.ratio = next
      if (next !== null) n.countersign.mode = 'ratio'
    })
  }
})

function addBranch() {
  const n = selectedNode.value
  if (!n || n.type !== 'condition') return
  commit(() => {
    if (!n.condition) n.condition = { branches: [], default: '' }
    n.condition.branches = [...n.condition.branches, { expr: '', target: '' }]
  })
}

function removeBranch(i: number) {
  const n = selectedNode.value
  if (!n || n.type !== 'condition' || !n.condition) return
  commit(() => {
    const removed = n.condition as { branches: Array<{ expr: string; target: string }>; default: string }
    const target = removed.branches[i]?.target
    removed.branches.splice(i, 1)
    if (target && removed.default === target) removed.default = ''
  })
}

function onBranchTargetChange() {
  const n = selectedNode.value
  if (!n || n.type !== 'condition') return
  endEdit()
}

function setDefault(target: string) {
  const n = selectedNode.value
  if (!n || n.type !== 'condition' || !n.condition) return
  commit(() => {
    const cond = n.condition as { branches: Array<{ expr: string; target: string }>; default: string }
    cond.default = target
  })
}

/** 分支目标候选：排除自身、已作为其它分支目标的节点 */
function branchTargetOptions(currentIdx: number) {
  const n = selectedNode.value
  if (!n) return []
  const used = new Set(
    (n.condition?.branches ?? [])
      .map((b, i) => (i === currentIdx ? '' : b.target))
      .filter(Boolean) as string[]
  )
  return nodes.value.filter((o) => o.key !== n.key && !used.has(o.key))
}

function targetName(key?: string) {
  if (!key) return ''
  return nodes.value.find((n) => n.key === key)?.name || key
}

// ---------------------------------------------------------------- 选人

const pickerVisible = ref(false)
const pickerType = ref<'user' | 'role'>('user')
const pickerKeyword = ref('')
const pickerUsers = ref<WfUserOption[]>([])
const pickerRoles = ref<WfRoleOption[]>([])
const pickerSelected = ref<number | null>(null)

const pickerSelectedLabel = computed(() => {
  if (pickerSelected.value == null) return '未选择'
  return pickerType.value === 'user'
    ? pickerUsers.value.find((u) => u.id === pickerSelected.value)?.nickname || `#${pickerSelected.value}`
    : pickerRoles.value.find((r) => r.id === pickerSelected.value)?.name || `#${pickerSelected.value}`
})

async function loadPickerUsers(kw?: string) {
  pickerUsers.value = await wfUserOptions(kw)
}
async function loadPickerRoles(kw?: string) {
  pickerRoles.value = await wfRoleOptions(kw)
}
async function loadPickerOptions() {
  try {
    if (pickerType.value === 'user') await loadPickerUsers(pickerKeyword.value)
    else await loadPickerRoles(pickerKeyword.value)
  } catch {
    pickerUsers.value = []
    pickerRoles.value = []
  }
}

function assigneeLabel(n: WfNode) {
  if (!n.assignee || n.assignee.value == null) return '未配置'
  if (n.assignee.type === 'user') {
    return pickerUsers.value.find((u) => u.id === n.assignee?.value)?.nickname || `用户#${n.assignee.value}`
  }
  if (n.assignee.type === 'role') {
    return pickerRoles.value.find((r) => r.id === n.assignee?.value)?.name || `角色#${n.assignee.value}`
  }
  return `${ASSIGNEE_TYPE_LABEL[n.assignee.type]}#${n.assignee.value}`
}

function openPicker() {
  const n = selectedNode.value
  if (!n) return
  pickerType.value = n.assignee?.type === 'role' ? 'role' : 'user'
  pickerSelected.value = n.assignee?.value ?? null
  pickerKeyword.value = ''
  pickerVisible.value = true
  void loadPickerOptions()
}

function confirmPicker() {
  const n = selectedNode.value
  if (!n) return
  if (pickerSelected.value == null) {
    ElMessage.warning('请先选择处理人')
    return
  }
  commit(() => {
    n.assignee = { type: pickerType.value, value: pickerSelected.value }
  })
  pickerVisible.value = false
}

// ---------------------------------------------------------------- 保存

function statusText(status?: number) {
  return ({ 0: '草稿', 1: '启用', 2: '停用' } as Record<number, string>)[status ?? -1] ?? '未知'
}
function statusTag(status?: number): 'info' | 'success' | 'warning' {
  return (({ 0: 'info', 1: 'success', 2: 'warning' } as Record<number, 'info' | 'success' | 'warning'>)[
    status ?? -1
  ] ?? 'info')
}

/** R1–R3：基础信息本地校验（与后端同序同文案） */
function validateBase(): string[] {
  const errs: string[] = []
  // 一律先兜底成字符串再 trim：空/空格/undefined/null 都不许抛 TypeError（N-03）
  const key = String(form.defKey ?? '').trim()
  if (!key) errs.push('流程标识不能为空')
  else if (isCreate.value && !saved.value && !/^[A-Za-z][A-Za-z0-9_]{1,63}$/.test(key))
    errs.push('流程标识须字母开头，仅允许字母/数字/下划线，长度 2-64')
  const name = String(form.name ?? '').trim()
  if (!name) errs.push('流程名称不能为空')
  else if (name.length > 100) errs.push('流程名称不能超过 100 字')
  // remark 选填：只兜底、不加必填提示
  if (String(form.remark ?? '').length > 255) errs.push('备注不能超过 255 字')
  return errs
}

/** 保存前统一拦截：基础信息 + 图校验 + v1 非空。**不通过不发请求。** */
function precheck(): { ok: boolean; errors: WfIssue[] } {
  const baseErrs = validateBase()
  const graphErrs = issues.value.filter((i) => i.severity === 'error')
  if (baseErrs.length || graphErrs.length || !v1Projection.value.nodeJson.length) {
    const errors: WfIssue[] = [
      ...baseErrs.map((m) => ({ rule: 'R1-R3', message: m, severity: 'error' as const })),
      ...graphErrs
    ]
    if (!v1Projection.value.nodeJson.length && !graphErrs.some((e) => e.rule === 'F6')) {
      errors.push({
        rule: 'F6',
        message: '请至少添加一个审批节点后再保存',
        severity: 'error'
      })
    }
    return { ok: false, errors }
  }
  return { ok: true, errors: [] }
}

function payload() {
  const proj = v1Projection.value
  return {
    defKey: String(form.defKey ?? '').trim(),
    bizType: form.bizType,
    name: String(form.name ?? '').trim(),
    nodeJson: JSON.stringify(proj.nodeJson),
    graphJson: JSON.stringify(toGraphV2(nodes.value)),
    remark: String(form.remark ?? '').trim() || null
  }
}

async function saveDraft(silent = false): Promise<boolean> {
  if (loadError.value) {
    ElMessage.error('该定义存在未知节点类型，已拒绝加载，不能保存')
    return false
  }
  const pre = precheck()
  if (!pre.ok) {
    const first = pre.errors[0]
    if (first?.nodeKey) selectedKey.value = first.nodeKey
    ElMessage.error(`本地校验未通过（${pre.errors.length} 项）：${first?.message ?? ''}`)
    return false
  }
  saving.value = true
  try {
    const p = payload()
    const wasCreate = isCreate.value && !saved.value
    const res = wasCreate ? await createDef(p) : await updateDef(p.defKey, p)
    cur.value = res
    saved.value = true
    savedFingerprint.value = fingerprint()
    lastSaveV1Compat.value = v1Projection.value.v1Compat
    if (!silent) ElMessage.success('已保存草稿')
    return true
  } catch (e) {
    ElMessage.error((e as Error).message || '保存失败')
    return false
  } finally {
    saving.value = false
  }
}

function onSaveDraft() {
  void saveDraft()
}

const validateVisible = ref(false)
const validateResult = ref<WfValidateResult | null>(null)

async function onValidate() {
  if (!(await saveDraft(true))) return
  validating.value = true
  try {
    validateResult.value = await validateDef(form.defKey)
    validateVisible.value = true
  } finally {
    validating.value = false
  }
}

async function onPublish() {
  if (!(await saveDraft(true))) return
  publishing.value = true
  try {
    const check = await validateDef(form.defKey)
    if (!check.valid) {
      validateResult.value = check
      validateVisible.value = true
      return
    }
    await fb.confirm('发布流程', '发布后版本号 +1，只对新发起的实例生效，进行中的实例仍走旧版本。', '发布')
    cur.value = await publishDef(form.defKey)
    ElMessage.success(`已发布 v${cur.value.version}`)
  } catch (e) {
    if (e !== 'cancel') ElMessage.error((e as Error).message || '发布失败')
  } finally {
    publishing.value = false
  }
}

// ---------------------------------------------------------------- 版本

const versionVisible = ref(false)
const versionLoading = ref(false)
const versions = ref<WfDefVersion[]>([])
async function openVersions() {
  versionVisible.value = true
  versionLoading.value = true
  try {
    versions.value = await listDefVersions(form.defKey)
  } finally {
    versionLoading.value = false
  }
}

// ---------------------------------------------------------------- 生命周期

async function loadDef(defKey: string) {
  const d = await getDef(defKey)
  cur.value = d
  saved.value = true
  form.defKey = d.defKey
  form.bizType = d.bizType
  form.name = d.name
  form.remark = d.remark ?? ''
  const g = graphFromDefContent(d)
  if (g.unknownTypes.length) {
    // 硬规则①：拒绝加载 + 显式报错，绝不把未知 type 兜成 approve
    loadError.value = unknownTypeMessage(g.unknownTypes)
    nodes.value = []
    selectedKey.value = ''
    ElMessage.error(loadError.value)
    await Promise.all([loadPickerUsers(), loadPickerRoles()])
    return
  }
  loadError.value = ''
  nodes.value = g.nodes
  // 载入时对齐服务端 edges 与 next/branches（漂移只告警，不静默改）
  const serverEdges = (() => {
    try {
      const raw = d.graphJson ? (JSON.parse(d.graphJson) as { edges?: Array<{ from: string; to: string }> }) : null
      return Array.isArray(raw?.edges) ? raw?.edges ?? [] : []
    } catch {
      return []
    }
  })()
  const derived = deriveEdges(g.nodes)
  const sig = (es: Array<{ from: string; to: string }>) => es.map((e) => `${e.from}->${e.to}`).sort().join('|')
  if (serverEdges.length && sig(serverEdges) !== sig(derived)) {
    ElMessage.warning('该定义的 edges 与 next/分支不一致，已按 next/分支重建（edges 为派生视图）')
  }
  lastSaveV1Compat.value = buildV1Projection(g.nodes).v1Compat
  selectedKey.value = g.nodes[0]?.key ?? ''
  savedFingerprint.value = fingerprint()
  await nextTick()
  canvasRef.value?.fit()
}

function goBack() {
  router.push({ name: 'WfDefList' })
}

/**
 * 载入被拒时的出口：就地切到「新建空白定义」（不必退出重进）。
 * 同路由组件会复用实例，所以这里既重置本地状态，也把 URL 换成 create。
 */
function startBlank() {
  loadError.value = ''
  cur.value = null
  saved.value = false
  past.value = []
  future.value = []
  form.defKey = ''
  form.bizType = 'contract'
  form.name = ''
  form.remark = ''
  nodes.value = blankDesignerNodes()
  selectedKey.value = ''
  lastSaveV1Compat.value = buildV1Projection(nodes.value).v1Compat
  savedFingerprint.value = fingerprint()
  void router.push({ name: 'WfDefCreate' })
}

onMounted(async () => {
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('beforeunload', onBeforeUnload)
  if (isCreate.value) {
    nodes.value = blankDesignerNodes()
    selectedKey.value = ''
    lastSaveV1Compat.value = buildV1Projection(nodes.value).v1Compat
    savedFingerprint.value = fingerprint()
    await nextTick()
    canvasRef.value?.fit()
  } else {
    await loadDef(String(route.params.defKey || ''))
  }
})

function onBeforeUnload(e: BeforeUnloadEvent) {
  if (!dirty.value) return
  e.preventDefault()
  e.returnValue = ''
}

onBeforeRouteLeave(async () => {
  if (!dirty.value) return true
  try {
    await fb.confirm('有未保存的修改', '离开后当前修改不会保留，确定离开？', '离开')
    return true
  } catch {
    return false
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('beforeunload', onBeforeUnload)
})

// 图变了就清掉上次保存的降级标记（让其回落到实时投影）
watch(
  () => nodes.value,
  () => {
    lastSaveV1Compat.value = null
  },
  { deep: true }
)
</script>

<style scoped>
.page {
  background: #fff;
  padding: 16px;
  display: flex;
  flex-direction: column;
  height: calc(100vh - 84px);
  box-sizing: border-box;
}
.hd {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 10px;
}
.hd-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.hd-title {
  font-weight: 600;
  color: #303133;
}
.hd-right {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.v1-alert {
  margin-bottom: 10px;
}
.v1-alert-sub {
  font-size: 12px;
  color: #8a5a00;
}
.load-error :deep(.el-alert__description) {
  color: #b42318;
}
.load-error-actions {
  margin-top: 6px;
}
.grid {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 240px minmax(480px, 1fr) 340px;
  gap: 12px;
}
.col-left,
.col-right {
  min-height: 0;
  overflow: auto;
}
.col-center {
  min-height: 0;
  display: flex;
  position: relative;
}
.canvas-guide {
  position: absolute;
  top: 16px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 2;
  background: #fff;
  border: 1px solid var(--line, #e7ecf4);
  box-shadow: 0 6px 20px rgba(16, 24, 40, 0.1);
  border-radius: 10px;
  padding: 12px 18px;
  text-align: center;
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: center;
}
.canvas-guide p {
  margin: 0;
  font-size: 13px;
  color: var(--muted, #5b6b82);
}
.box {
  margin-bottom: 12px;
}
.box-hd {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}
.box-title {
  font-weight: 600;
}
.palette {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.p-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 8px;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  cursor: grab;
  user-select: none;
  transition: transform 0.15s, box-shadow 0.15s;
}
.p-item:hover {
  transform: translateY(-1px);
  box-shadow: 0 3px 10px rgba(16, 24, 40, 0.08);
}
.p-item.disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.p-badge {
  width: 20px;
  height: 20px;
  border-radius: 5px;
  color: #fff;
  font-size: 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
}
.p-name {
  font-size: 12px;
  font-weight: 600;
}
.p-used {
  margin-left: auto;
  font-size: 10px;
  color: #a8b0bd;
}
.palette-tip {
  margin-top: 8px;
  font-size: 12px;
  color: #a8b0bd;
}
.json {
  margin: 0;
  max-height: 260px;
  overflow: auto;
  background: #f7f8fa;
  border-radius: 6px;
  padding: 8px;
  font-size: 11px;
  line-height: 1.55;
  color: #43536b;
}
.hint {
  font-size: 12px;
  color: #909399;
}
.hint.warn {
  color: #b06a00;
}
.branch-list {
  width: 100%;
}
.branch-row {
  border: 1px solid #eef1f5;
  border-radius: 6px;
  padding: 6px;
  margin-bottom: 6px;
  background: #fbfcfe;
}
.branch-line {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 4px;
}
.branch-line:last-child {
  margin-bottom: 0;
}
.branch-idx {
  width: 16px;
  text-align: center;
  font-size: 11px;
  color: #909399;
}
.default-hint {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
}
.default-row {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 8px;
}
.default-label {
  font-size: 12px;
  color: #606266;
  flex: none;
}
.issue-list {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 260px;
  overflow: auto;
}
.issue-list li {
  display: flex;
  gap: 6px;
  padding: 6px 4px;
  border-bottom: 1px dashed #f0f2f5;
  cursor: pointer;
  font-size: 12px;
  line-height: 1.5;
}
.issue-list li:hover {
  background: #f7f9fc;
}
.issue-list li.warn .issue-msg {
  color: #b06a00;
}
.issue-rule {
  flex: none;
  font-family: monospace;
  color: #b42318;
  font-weight: 600;
}
.issue-msg {
  color: #43536b;
  word-break: break-all;
}
.ok-hint {
  font-size: 12px;
  color: #1f8f4e;
}
.picker-table {
  margin-top: 8px;
}
.picker-sel {
  float: left;
  color: #606266;
  font-size: 13px;
  line-height: 32px;
}
.err-list {
  margin: 0;
  padding-left: 18px;
  color: #b42318;
  text-align: left;
}
</style>
