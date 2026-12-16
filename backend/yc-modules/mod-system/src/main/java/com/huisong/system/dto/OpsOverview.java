package com.huisong.system.dto;

import java.io.Serializable;

/**
 * 运维台·健康总览（只读快照）。
 *
 * 纯展示用 DTO，不含任何写操作；字段取自 JVM 运行时 + 日志尾部。
 *
 * @author 技术主管
 * @since 2026-10-07
 */
public class OpsOverview implements Serializable {

    private static final long serialVersionUID = 1L;

    /** JVM 已运行毫秒 */
    private long uptimeMillis;

    /** 人类可读的运行时长，如 1天2小时3分4秒 */
    private String uptimeText;

    /** 进程启动时间（本地时间字符串） */
    private String startTime;

    /** 堆已用（MB） */
    private long heapUsedMb;

    /** 堆上限（MB），未限制时为 -1 */
    private long heapMaxMb;

    /** 当前存活线程数 */
    private int threadCount;

    /** 历史峰值线程数 */
    private int peakThreadCount;

    /** 可用处理器核数 */
    private int availableProcessors;

    /** Java 运行时版本 */
    private String javaVersion;

    /** 读取的日志文件路径 */
    // ---------- 主机资源（第 44 轮加）----------
    /** 磁盘总量 GB */
    private double diskTotalGb;
    /** 磁盘已用 GB */
    private double diskUsedGb;
    /** 磁盘使用率 % */
    private double diskUsedPct;
    /** 内存总量 MB（来自 /proc/meminfo） */
    private long memTotalMb;
    /** 内存已用 MB */
    private long memUsedMb;
    /** 内存使用率 % */
    private double memUsedPct;
    /** 1 分钟平均负载 */
    private double loadAverage;

    private String logPath;

    /** 日志尾部内容；读不到时为提示字符串（不抛异常） */
    private String logTail;

    public long getUptimeMillis() {
        return uptimeMillis;
    }

    public void setUptimeMillis(long uptimeMillis) {
        this.uptimeMillis = uptimeMillis;
    }

    public String getUptimeText() {
        return uptimeText;
    }

    public void setUptimeText(String uptimeText) {
        this.uptimeText = uptimeText;
    }

    public String getStartTime() {
        return startTime;
    }

    public void setStartTime(String startTime) {
        this.startTime = startTime;
    }

    public long getHeapUsedMb() {
        return heapUsedMb;
    }

    public void setHeapUsedMb(long heapUsedMb) {
        this.heapUsedMb = heapUsedMb;
    }

    public long getHeapMaxMb() {
        return heapMaxMb;
    }

    public void setHeapMaxMb(long heapMaxMb) {
        this.heapMaxMb = heapMaxMb;
    }

    public int getThreadCount() {
        return threadCount;
    }

    public void setThreadCount(int threadCount) {
        this.threadCount = threadCount;
    }

    public int getPeakThreadCount() {
        return peakThreadCount;
    }

    public void setPeakThreadCount(int peakThreadCount) {
        this.peakThreadCount = peakThreadCount;
    }

    public int getAvailableProcessors() {
        return availableProcessors;
    }

    public void setAvailableProcessors(int availableProcessors) {
        this.availableProcessors = availableProcessors;
    }

    public String getJavaVersion() {
        return javaVersion;
    }

    public void setJavaVersion(String javaVersion) {
        this.javaVersion = javaVersion;
    }

    public String getLogPath() {
        return logPath;
    }

    public void setLogPath(String logPath) {
        this.logPath = logPath;
    }

    public String getLogTail() {
        return logTail;
    }

    public void setLogTail(String logTail) {
        this.logTail = logTail;
    }

    public double getDiskTotalGb() { return diskTotalGb; }
    public void setDiskTotalGb(double diskTotalGb) { this.diskTotalGb = diskTotalGb; }
    public double getDiskUsedGb() { return diskUsedGb; }
    public void setDiskUsedGb(double diskUsedGb) { this.diskUsedGb = diskUsedGb; }
    public double getDiskUsedPct() { return diskUsedPct; }
    public void setDiskUsedPct(double diskUsedPct) { this.diskUsedPct = diskUsedPct; }
    public long getMemTotalMb() { return memTotalMb; }
    public void setMemTotalMb(long memTotalMb) { this.memTotalMb = memTotalMb; }
    public long getMemUsedMb() { return memUsedMb; }
    public void setMemUsedMb(long memUsedMb) { this.memUsedMb = memUsedMb; }
    public double getMemUsedPct() { return memUsedPct; }
    public void setMemUsedPct(double memUsedPct) { this.memUsedPct = memUsedPct; }
    public double getLoadAverage() { return loadAverage; }
    public void setLoadAverage(double loadAverage) { this.loadAverage = loadAverage; }
}
