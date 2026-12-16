const { app, BrowserWindow, shell, ipcMain } = require('electron')
const path = require('node:path')
const fs = require('node:fs')

// 桌面端复用 PC 端页面：开发环境连本地 vite，正式环境指向打包好的静态站点
const DEV_URL = 'http://127.0.0.1:5173'
const isDev = !app.isPackaged
// 打包后静态资源由 PC 端构建产物拷入 desktop/frontend-dist（见 README）
const DIST_INDEX = path.join(__dirname, '..', 'frontend-dist', 'index.html')

// —— 桌面端能力（IPC handler；preload 只暴露白名单）——
ipcMain.handle('yc:version', () => app.getVersion())
ipcMain.handle('yc:print', async (event) => {
  const win = BrowserWindow.fromWebContents(event.sender)
  if (!win) return { success: false, reason: 'no-window' }
  return new Promise((resolve) => {
    win.webContents.print({ silent: false, printBackground: true }, (success, reason) => {
      resolve({ success, reason: reason || '' })
    })
  })
})

function createWindow() {
  const win = new BrowserWindow({
    width: 1280,
    height: 800,
    title: '慧淞信息技术一体化企业管理系统 V1.0',
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  })

  if (isDev) {
    win.loadURL(DEV_URL)
    win.webContents.openDevTools({ mode: 'detach' })
  } else {
    if (fs.existsSync(DIST_INDEX)) {
      win.loadFile(DIST_INDEX)
    } else {
      // 缺构建产物时给出可读错误，而不是白屏
      win.loadURL('data:text/html;charset=utf-8,' + encodeURIComponent(
        '<h2>缺少前端构建产物</h2><p>请在 code/frontend 执行构建，并把 dist 拷到 desktop/frontend-dist（见 desktop/README.md）。</p>'
      ))
    }
  }

  // 外链一律用系统浏览器打开，别在客户端里跳
  win.webContents.setWindowOpenHandler(({ url }) => {
    shell.openExternal(url)
    return { action: 'deny' }
  })
}

app.whenReady().then(() => {
  createWindow()
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) {
      createWindow()
    }
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit()
  }
})
