# 桌面端（Electron 壳）· T04

复用 PC 端（`code/frontend` Vue3 构建产物）作为渲染层；本目录只做壳与桌面能力。

## 一、目录约定

```
desktop/
  src/main.js        主进程（窗口、IPC：yc:print / yc:version）
  src/preload.js     预加载（仅暴露 print / getVersion 白名单）
  frontend-dist/     ← PC 端构建产物拷贝处（打包时随 asar 一起进包；不入 git）
  release/           electron-builder 输出（NSIS 安装包）
```

## 二、构建步骤（在打包机执行）

```bash
# 1) 构建 PC 端
cd ../frontend && pnpm install && pnpm build        # 产出 ../frontend/dist

# 2) 拷贝到桌面端约定目录（Windows: xcopy /e /i /y）
rm -rf frontend-dist && cp -r ../frontend/dist frontend-dist

# 3) 打包（Windows 出 NSIS；需在 Windows 打包机）
pnpm install && pnpm dist
# 产物：release/慧淞信息技术一体化企业管理系统 V1.0-<version>-setup.exe
```

> Linux 上可先 `pnpm pack:dir` 做**免安装目录包**做冒烟（不出 NSIS）。
> **安装包构建/打包机准备 = 生产环境变更类 → 动前先报 产品负责人 批准**（运维执行面）。

## 三、能力与口径

- **外链**：一律 `shell.openExternal`，不在壳内跳转。
- **打印**：页面调 `window.ycDesktop.print()` → 主进程 `webContents.print()`（合同/单据打印）。
- **版本**：`window.ycDesktop.getVersion()` → `app.getVersion()`。
- **缺产物**：非开发态若 `frontend-dist/index.html` 不存在，给出可读提示页（不白屏）。
- **签名**：**暂缓**（无证书）；先出未签名 NSIS 供内测。

## 四、待办（本次未做）

- [ ] 应用图标 `build/icon.ico`（当前 `win.icon` 已移除，避免缺文件导致打包失败；图标到位后再配）。
- [ ] 代码签名证书（对外/采购事项，先报）。
- [ ] 自动更新（electron-updater）——V1.1 视需要。
