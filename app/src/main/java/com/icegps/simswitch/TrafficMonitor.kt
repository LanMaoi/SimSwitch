package com.icegps.simswitch

import android.net.TrafficStats

/**
 * 流量监控，使用 TrafficStats（无需特殊权限）
 * 统计的是移动数据流量（getMobileRx/TxBytes）
 *
 * @author zzj
 * @date 2026/6/19
 */
object TrafficMonitor {

    private var lastMobileBytes = 0L
    private var lastTimeMs = 0L

    // 累积流量基准（本次会话起点）
    private var sessionStartBytes = 0L

    fun init() {
        val now = currentMobileBytes()
        lastMobileBytes = now
        sessionStartBytes = now
        lastTimeMs = System.currentTimeMillis()
    }

    private fun currentMobileBytes(): Long {
        val rx = TrafficStats.getMobileRxBytes()
        val tx = TrafficStats.getMobileTxBytes()
        if (rx == TrafficStats.UNSUPPORTED.toLong() ||
            tx == TrafficStats.UNSUPPORTED.toLong()
        ) return 0L
        return rx + tx
    }

    /** 返回实时速率字符串，如 "128 KB/s" */
    fun getRealtimeSpeed(): String {
        val now = currentMobileBytes()
        val nowTime = System.currentTimeMillis()
        val deltaBytes = now - lastMobileBytes
        val deltaTime = (nowTime - lastTimeMs).coerceAtLeast(1)
        val bytesPerSec = deltaBytes * 1000 / deltaTime

        lastMobileBytes = now
        lastTimeMs = nowTime
        return formatSpeed(bytesPerSec)
    }

    /** 本次会话累积流量 */
    fun getSessionTotal(): String {
        val total = currentMobileBytes() - sessionStartBytes
        return formatBytes(total.coerceAtLeast(0))
    }

    private fun formatSpeed(bps: Long): String = when {
        bps >= 1024 * 1024 -> "%.1fMB/s".format(bps / 1024f / 1024f)
        bps >= 1024 -> "%.0fKB/s".format(bps / 1024f)
        else -> "${bps}B/s"
    }

    private fun formatBytes(b: Long): String = when {
        b >= 1024L * 1024 * 1024 -> "%.2fGB".format(b / 1024f / 1024f / 1024f)
        b >= 1024 * 1024 -> "%.1fMB".format(b / 1024f / 1024f)
        b >= 1024 -> "%.0fKB".format(b / 1024f)
        else -> "${b}B"
    }

}