const { contextBridge, ipcRenderer } = require('electron')

// 只暴露必要能力给页面，别把整个 ipcRenderer 抛出去（安全要求）
contextBridge.exposeInMainWorld('ycDesktop', {
  // 桌面端特有：打印当前页面（合同/单据打印用）
  print: () => ipcRenderer.invoke('yc:print'),
  getVersion: () => ipcRenderer.invoke('yc:version')
})
