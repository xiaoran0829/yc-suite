<!--
  X6 画布组件（M2 · 六类型）。

  ## 职责边界（重要）
  **本组件不是真相源**：`nodes` prop 是唯一模型，画布只是渲染 + 交互采集。
  - 拖入节点 → `emit('drop', type, x, y)`，由父组件写入模型
  - 连线 → 先在 `validateConnection` 里做即时校验（拒则 X6 根本不建边），
    通过后 `emit('connect', {from,to})` 由父组件写回 `next`/`branches`
  - 拖动 → `node:moved` 只 `emit('move')`，父组件更新坐标 → watch 回流
  - 删除 → `emit('remove')`
  这样「撤销重做」只需对模型快照做栈，不依赖 X6 自身的 history（后者覆盖不到属性修改）。

  ## X6 只在设计器 chunk
  本组件仅被 `FlowDefDesigner.vue` 静态引用，而后者是路由级懒加载 → `@antv/x6`
  与画布一起落进 `FlowDefDesigner-*.js`，不进首屏入口包。
-->
<template>
  <div class="fc-wrap">
    <div ref="containerRef" class="fc-canvas" @dragover.prevent @drop="onDrop"></div>
    <div class="fc-tools">
      <el-tooltip content="缩小" placement="left">
        <el-button size="small" circle @click="zoom(-0.1)">－</el-button>
      </el-tooltip>
      <span class="fc-zoom">{{ Math.round(zoomLevel * 100) }}%</span>
      <el-tooltip content="放大" placement="left">
        <el-button size="small" circle @click="zoom(0.1)">＋</el-button>
      </el-tooltip>
      <el-tooltip content="适应画布" placement="left">
        <el-button size="small" circle @click="fit">⤢</el-button>
      </el-tooltip>
      <el-tooltip content="切换网格" placement="left">
        <el-button size="small" circle :type="gridOn ? 'primary' : ''" @click="toggleGrid">▦</el-button>
      </el-tooltip>
    </div>
    <div v-if="!nodes.length" class="fc-empty">从左侧拖入节点开始绘制</div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Graph } from '@antv/x6'
import {
  nodeMeta,
  nodeSubtitle,
  successors,
  type WfNode,
  type WfNodeType
} from '@/utils/wfGraph'
import { checkConnect } from '@/utils/wfValidate'

const props = defineProps<{
  nodes: WfNode[]
  selectedKey: string
  selectedEdge?: { from: string; to: string } | null
}>()

const emit = defineEmits<{
  (e: 'drop', type: WfNodeType, x: number, y: number): void
  (e: 'connect', payload: { from: string; to: string }): void
  (e: 'move', payload: { key: string; x: number; y: number }): void
  (e: 'remove', key: string): void
  (e: 'select', key: string): void
  (e: 'selectEdge', edge: { from: string; to: string } | null): void
  (e: 'reject', message: string): void
  (e: 'zoomed', level: number): void
}>()

const containerRef = ref<HTMLElement>()
const zoomLevel = ref(1)
const gridOn = ref(true)

const W = 172
const H = 54

let graph: Graph | null = null
/** 拖动中抑制 sync，避免把节点“拽回去” */
let dragging = false

/** 节点模型 → X6 节点配置（含端口：出右/入左） */
function nodeToCell(n: WfNode, isSelected: boolean) {
  const meta = nodeMeta(n.type)
  const ports = {
    groups: {
      in: {
        position: 'left',
        attrs: {
          circle: {
            r: 4,
            magnet: 'passive',
            stroke: meta.border,
            strokeWidth: 1.5,
            fill: '#fff'
          }
        }
      },
      out: {
        position: 'right',
        attrs: {
          circle: {
            r: 4,
            magnet: true,
            stroke: meta.border,
            strokeWidth: 1.5,
            fill: '#fff'
          }
        }
      }
    },
    items: [
      ...(n.type === 'start' ? [] : [{ id: 'in', group: 'in' }]),
      ...(n.type === 'end' ? [] : [{ id: 'out', group: 'out' }])
    ]
  }
  const sub = nodeSubtitle(n)
  return {
    id: n.key,
    shape: 'rect',
    x: n.x ?? 80,
    y: n.y ?? 60,
    width: W,
    height: H,
    ports,
    data: { type: n.type },
    attrs: {
      body: {
        rx: 9,
        ry: 9,
        fill: meta.bg,
        stroke: isSelected ? '#1d5fd0' : meta.border,
        strokeWidth: isSelected ? 2.2 : 1.4,
        // 选中态加一点阴影感（X6 用 filter 更重，这里用 stroke 即可）
        cursor: 'move'
      },
      label: {
        text: `${n.name || meta.label}\n${sub}`,
        fill: meta.color,
        fontSize: 12,
        fontWeight: 600,
        textWrap: { width: -18, height: -8, ellipsis: true },
        textAnchor: 'middle',
        textVerticalAnchor: 'middle'
      }
    }
  }
}

/** 边的展示（condition 出边带分支表达式/默认标记） */
function edgeLabel(from: WfNode | undefined, to: string): string {
  if (!from || from.type !== 'condition') return ''
  const cond = from.condition
  if (!cond) return ''
  if (cond.default === to) return '默认'
  const idx = (cond.branches ?? []).findIndex((b) => b.target === to)
  if (idx < 0) return ''
  const expr = (cond.branches ?? [])[idx]?.expr?.trim()
  return expr || `分支${idx + 1}`
}

function edgeAttrs(from: WfNode | undefined, to: string) {
  const isBranch = from?.type === 'condition'
  const isDefault = isBranch && from?.condition?.default === to
  return {
    attrs: {
      line: {
        stroke: isBranch ? '#d9a33a' : '#9aa8bd',
        strokeWidth: 1.6,
        strokeDasharray: isDefault ? '6 4' : '',
        targetMarker: { name: 'classic', size: 7 }
      }
    },
    labels: isBranch
      ? [
          {
            attrs: {
              label: {
                text: edgeLabel(from, to),
                fontSize: 11,
                fill: isDefault ? '#b06a00' : '#7a5a12',
                textWrap: { width: 120, height: 20, ellipsis: true }
              },
              body: { fill: '#fff8e8', stroke: '#f0c480', rx: 3, ry: 3 }
            },
            position: { distance: isDefault ? 0.68 : 0.34 }
          }
        ]
      : []
  }
}

/** 模型 → 画布（增量同步：增/删/改，不整图重建，保住交互手感） */
function sync() {
  if (!graph) return
  const model = props.nodes
  const byKey = new Map(model.map((n) => [n.key, n]))
  const wantedNodeIds = new Set(byKey.keys())

  // 删掉模型里没有的节点与边
  for (const cell of graph.getCells()) {
    const id = cell.id
    if (id.includes('->')) {
      const [from, to] = id.split('->')
      const src = byKey.get(from)
      if (!src || !successors(src).includes(to)) cell.remove()
    } else if (!wantedNodeIds.has(id)) {
      cell.remove()
    }
  }

  // 节点：增/改
  for (const n of model) {
    const selected = n.key === props.selectedKey
    const cell = graph.getCellById(n.key)
    if (!cell || !cell.isNode()) {
      graph.addNode(nodeToCell(n, selected))
    } else {
      const meta = nodeMeta(n.type)
      cell.setAttrByPath('body/fill', meta.bg)
      cell.setAttrByPath('body/stroke', selected ? '#1d5fd0' : meta.border)
      cell.setAttrByPath('body/strokeWidth', selected ? 2.2 : 1.4)
      cell.setAttrByPath('label/fill', meta.color)
      cell.setAttrByPath('label/text', `${n.name || meta.label}\n${nodeSubtitle(n)}`)
      if (!dragging) cell.setPosition(n.x ?? 80, n.y ?? 60)
    }
  }

  // 边：按 next/branches 派生
  const wanted = new Set<string>()
  for (const n of model) {
    for (const to of successors(n)) {
      const id = `${n.key}->${to}`
      wanted.add(id)
      const existCell = graph.getCellById(id)
      const selEdge = props.selectedEdge
      const edgeSelected = !!selEdge && selEdge.from === n.key && selEdge.to === to
      if (existCell && existCell.isEdge()) {
        const spec = edgeAttrs(n, to)
        existCell.setLabels((spec.labels ?? []) as never)
        const line = spec.attrs.line as Record<string, unknown>
        for (const [k, v] of Object.entries(line)) existCell.setAttrByPath(`line/${k}`, v as never)
        existCell.setAttrByPath('line/stroke', edgeSelected ? '#1d5fd0' : (line.stroke as string))
        existCell.setAttrByPath('line/strokeWidth', edgeSelected ? 2.6 : 1.6)
      } else {
        graph.addEdge({
          id,
          source: { cell: n.key, port: 'out' },
          target: { cell: to, port: 'in' },
          zIndex: 0,
          ...edgeAttrs(n, to)
        })
      }
    }
  }
  // 兜底：模型派生的边集合之外的边（例如刚被拒的瞬时边）删掉
  for (const cell of graph.getCells()) {
    if (cell.isEdge() && !wanted.has(cell.id)) cell.remove()
  }
}

function onDrop(e: DragEvent) {
  const type = e.dataTransfer?.getData('application/x-wf-node') as WfNodeType | undefined
  if (!type || !graph) return
  const p = graph.clientToLocal(e.clientX, e.clientY)
  // 拖到画布边缘时不能产出负坐标（负坐标会让节点落在不可见区域）
  emit(
    'drop',
    type,
    Math.max(0, Math.round(p.x - W / 2)),
    Math.max(0, Math.round(p.y - H / 2))
  )
}

function zoom(delta: number) {
  if (!graph) return
  const next = Math.min(2, Math.max(0.4, graph.zoom() + delta))
  graph.zoomTo(next)
  zoomLevel.value = next
  emit('zoomed', next)
}

function fit() {
  if (!graph) return
  graph.zoomToFit({ padding: 24, maxScale: 1.2 })
  zoomLevel.value = graph.zoom()
  emit('zoomed', zoomLevel.value)
}

function toggleGrid() {
  gridOn.value = !gridOn.value
  if (!graph) return
  if (gridOn.value) graph.showGrid()
  else graph.hideGrid()
}

onMounted(() => {
  if (!containerRef.value) return
  graph = new Graph({
    container: containerRef.value,
    autoResize: true,
    background: { color: '#fbfcfe' },
    grid: { visible: true, size: 10, type: 'dot', args: { color: '#dde3ec', thickness: 1 } },
    panning: { enabled: true, eventTypes: ['rightMouseDown', 'mouseWheel'] },
    mousewheel: { enabled: true, modifiers: ['ctrl', 'meta'], minScale: 0.4, maxScale: 2 },
    interacting: { nodeMovable: true, edgeMovable: false, arrowheadMovable: false },
    connecting: {
      snap: { radius: 26 },
      allowBlank: false,
      allowLoop: false,
      allowMulti: false,
      allowNode: true,
      allowEdge: false,
      allowPort: false,
      highlight: true,
      anchor: 'center',
      connectionPoint: 'boundary',
      router: { name: 'manhattan', args: { padding: 14 } },
      connector: { name: 'rounded', args: { radius: 6 } },
      createEdge() {
        return (this as unknown as Graph).createEdge({
          attrs: { line: { stroke: '#9aa8bd', strokeWidth: 1.6, targetMarker: { name: 'classic', size: 7 } } },
          zIndex: 0
        })
      },
      validateConnection({ sourceCell, targetCell, sourcePort }) {
        if (!sourceCell || !targetCell) return false
        if (sourcePort && sourcePort !== 'out') return false
        if (sourceCell.id === targetCell.id) {
          emit('reject', `不允许自环：${sourceCell.id}→${targetCell.id}`)
          return false
        }
        const reason = checkConnect(props.nodes, sourceCell.id, targetCell.id, 'branch')
        if (reason) {
          emit('reject', reason)
          return false
        }
        return true
      }
    }
  })

  graph.on('node:click', ({ node }) => emit('select', node.id))
  graph.on('blank:click', () => {
    emit('select', '')
    emit('selectEdge', null)
  })
  graph.on('edge:click', ({ edge }) => {
    const [from, to] = edge.id.split('->')
    emit('selectEdge', { from, to })
    emit('select', '')
  })
  graph.on('node:move', () => {
    dragging = true
  })
  graph.on('node:moved', ({ node }) => {
    dragging = false
    emit('move', { key: node.id, x: Math.round(node.getPosition().x), y: Math.round(node.getPosition().y) })
  })
  graph.on('edge:connected', ({ edge, isNew }) => {
    if (!isNew) return
    const source = edge.getSourceCellId()
    const target = edge.getTargetCellId()
    if (source && target) emit('connect', { from: source, to: target })
  })

  sync()
  graph.zoomToFit({ padding: 30, maxScale: 1 })
  zoomLevel.value = graph.zoom()
})

watch(() => props.nodes, () => sync(), { deep: true })
watch(
  () => props.selectedKey,
  () => sync()
)
watch(
  () => props.selectedEdge,
  () => sync()
)

onBeforeUnmount(() => {
  graph?.dispose()
  graph = null
})

defineExpose({
  zoom,
  fit,
  toggleGrid,
  centerContent: fit,
  /** 把某节点居中显示（新拖入/新追加后避免落出可视区） */
  centerOn(key: string) {
    if (!graph) return
    const cell = graph.getCellById(key)
    if (!cell) return
    graph.centerCell(cell)
  }
})
</script>

<style scoped>
.fc-wrap {
  position: relative;
  width: 100%;
  height: 100%;
  min-height: 480px;
  border: 1px solid var(--wf-border, #e4e7ed);
  border-radius: 8px;
  overflow: hidden;
  background: #fbfcfe;
}
.fc-canvas {
  width: 100%;
  height: 100%;
}
.fc-tools {
  position: absolute;
  right: 10px;
  bottom: 10px;
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 6px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  box-shadow: 0 2px 8px rgba(16, 24, 40, 0.06);
}
.fc-zoom {
  min-width: 38px;
  text-align: center;
  font-size: 12px;
  color: #606266;
}
.fc-empty {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #a8b0bd;
  font-size: 13px;
  pointer-events: none;
}
</style>
