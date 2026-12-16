# X6 可行性 spike · 结论（P1）

- **执行**：`feishu-tmp-wf-fe`｜**日期**：2026-10-07｜**分支**：`wt/wf-fe`（spike 独立目录，**不并入应用构建**）
- **对象**：AntV X6 `2.19.2`（Vue3 3.5.43 + Vite 5.4.21）
- **目录**：`frontend/spike/x6-feasibility/`（自带 `package.json`，与主应用 `frontend/` 依赖完全隔离）

## 1. 结论（先行）

**可行 → P2 采用 AntV X6**（备选 `vue-flow` 保留）。功能/构建/销毁均达标；唯一需处理的是**体积**，按路由级懒加载即可（设计器页才加载）。

## 2. 验证项与结果

| 项 | 方法 | 结果 |
| --- | --- | --- |
| 安装 | `pnpm install` | ✅ `@antv/x6@2.19.2`，38 个依赖包 |
| 构建 | `vite build` | ✅ 926 modules，1.19s，0 阻塞告警 |
| 基本画布 | 3 节点 + 2 连线渲染 | ✅ 正常（见 `evidence/流程设计器-P1-前端-截图/spike-x6-画布.png`） |
| 交互 | grid / panning / ctrl 滚轮缩放 / orth 路由 / 圆角连接器 | ✅ 正常 |
| 销毁 | `graph.dispose()` | ✅ `.x6-graph` 1→0、`svg` 1→0，无残留、无报错 |
| 控制台 | 页面加载 + 销毁全程 | ✅ 无 JS 报错（仅 favicon 404，与应用无关） |

## 3. 体积（关键数据）

| 口径 | 值 |
| --- | --- |
| X6 包（磁盘） | `7.8M`（含 es/lib/dist/sourcemap） |
| 最小画布产物（含 Vue 运行时） | `453.59 kB` raw / **`131.88 kB` gzip** |
| 对照：仅 Vue 运行时基线 | `62.44 kB` raw / `24.85 kB` gzip |
| **X6 净增量（差量）** | **≈ `391 kB` raw / ≈ `107 kB` gzip** |
| node_modules 实占 | `55M` |

> 说明：`vuedraggable`（P1 用）≈ 12KB gzip；X6 ≈107KB gzip，是 P1 方案的 ~9 倍，故 P1 **不引入 X6** 的决定成立；P2 画布引入时须**路由级懒加载**（设计器 chunk）以避免拖累首屏。

## 4. 复现

```bash
cd frontend/spike/x6-feasibility
pnpm install              # 首次
pnpm build                # 产出 dist/（含 X6）
SPIKE_BASELINE=1 pnpm build   # 产出 dist-baseline/（仅 Vue，用于差量对比）
pnpm preview              # http://127.0.0.1:5199/  → 控制台 window.__spike
```

## 5. 风险与建议

1. **体积**：必须懒加载；不建议进首屏/主包。
2. **样式**：X6 需引入自带样式（`@antv/x6/dist/x6.css` 或按需），P2 落地方案里补。
3. **备选 `vue-flow`**：体积更小（~30KB gzip 量级）、Vue 原生、API 更简洁，但连线/插件生态弱于 X6；若 P2 只需线性+简单分支，可再评估。
4. **选型不阻塞**：本 spike 不改主应用 `package.json`，P1 交付物不依赖 X6。
