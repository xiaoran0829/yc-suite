/**
 * X6 可行性 spike（P1）：
 * 1) 能否在 Vite 下正常打包（体积）
 * 2) 基本画布 + 节点 + 连线是否可用
 * 3) 销毁（dispose）是否干净、无报错
 *
 * 结论只看行为，不作为生产代码。
 */
import { Graph } from '@antv/x6'

const container = document.getElementById('app') as HTMLElement

const graph = new Graph({
  container,
  width: 900,
  height: 420,
  grid: true,
  panning: { enabled: true },
  mousewheel: { enabled: true, modifiers: ['ctrl', 'meta'] },
  connecting: {
    router: 'orth',
    connector: { name: 'rounded' },
    anchor: 'center',
    allowBlank: false,
    allowLoop: false
  }
})

const nodeStyle = {
  body: { fill: '#ffffff', stroke: '#2f6bff', strokeWidth: 1, rx: 8, ry: 8 },
  label: { fill: '#16233a', fontSize: 13 }
}

const start = graph.addNode({ x: 60, y: 180, width: 120, height: 44, label: '开始', attrs: nodeStyle })
const approve = graph.addNode({ x: 380, y: 180, width: 140, height: 44, label: '部门负责人审批', attrs: nodeStyle })
const end = graph.addNode({ x: 700, y: 180, width: 120, height: 44, label: '结束', attrs: nodeStyle })

graph.addEdge({ source: start, target: approve, attrs: { line: { stroke: '#2f6bff', targetMarker: { name: 'classic' } } } })
graph.addEdge({ source: approve, target: end, attrs: { line: { stroke: '#2f6bff', targetMarker: { name: 'classic' } } } })

// 供自动化验证脚本调用（远离生产逻辑，仅 spike）
;(window as unknown as Record<string, unknown>).__spike = {
  nodes: () => graph.getNodes().length,
  edges: () => graph.getEdges().length,
  dispose: () => {
    graph.dispose()
    return {
      remainingCanvas: document.querySelectorAll('.x6-graph').length,
      remainingSvg: document.querySelectorAll('svg').length
    }
  }
}
