import { get } from './request'

/**
 * 运维台（只读健康总览）。
 *
 * 对应后端 `com.huisong.system.controller.OpsConsoleController`（/api/v1/ops）。
 * 两个接口全只读，无任何副作用；响应同样走 `request.ts` 的“已拆包”约定。
 */

/** JVM 健康总览 + 应用日志尾部 */
export interface OpsOverview {
  /** JVM 已运行毫秒 */
  uptimeMillis: number
  /** 人类可读运行时长，如 1天2时3分4秒 */
  uptimeText: string
  /** 进程启动时间 */
  startTime: string
  /** 堆已用（MB） */
  heapUsedMb: number
  /** 堆上限（MB），-1 表示未限制 */
  heapMaxMb: number
  /** 当前存活线程数 */
  threadCount: number
  /** 历史峰值线程数 */
  peakThreadCount: number
  /** 可用处理器核数 */
  availableProcessors: number
  /** Java 运行时版本 */
  javaVersion: string
  /** 磁盘总量 GB */
  diskTotalGb: number
  /** 磁盘已用 GB */
  diskUsedGb: number
  /** 磁盘使用率 % */
  diskUsedPct: number
  /** 内存总量 MB */
  memTotalMb: number
  /** 内存已用 MB */
  memUsedMb: number
  /** 内存使用率 % */
  memUsedPct: number
  /** 1 分钟平均负载 */
  loadAverage: number
  /** 读取的日志文件路径 */
  logPath: string
  /** 日志尾部内容；读不到时为提示字符串 */
  logTail: string
}

/** 库统计（只读 COUNT） */
export interface OpsDbStats {
  /** 当前库表数量 */
  tableCount: number
  /** flyway 已应用迁移数 */
  flywayCount: number
  /** 附件行数 */
  attachmentCount: number
}

/** JVM 健康总览 + 日志尾部 50 行 */
export function getOpsOverview() {
  return get<OpsOverview>('/ops/overview')
}

/** 库统计（表 / 迁移 / 附件计数） */
export function getOpsDbStats() {
  return get<OpsDbStats>('/ops/db-stats')
}
