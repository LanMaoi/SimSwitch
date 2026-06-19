package com.icegps.simswitch

/**
 * @author zzj
 * @date 2026/6/19
 */
object TrafficStatsHelper {

    data class TrafficStats(
        val totalRxBytes: Long,   // 总接收字节
        val totalTxBytes: Long,   // 总发送字节
        val speedBps: Long        // 当前速度 bytes/s
    )

    private var lastRxBytes = 0L
    private var lastTxBytes = 0L
    private var lastTimestamp = 0L

    fun getCurrentStats(): TrafficStats {
//        val currentRx = TrafficStats.getTotalRxBytes()
//        val currentTx = TrafficStats.getTotalTxBytes()
        val currentRx = 0L
        val currentTx = 0L
        val currentTime = System.currentTimeMillis()

        val speedBps = if (lastTimestamp > 0) {
            val timeDiff = (currentTime - lastTimestamp) / 1000.0
            val bytesDiff = (currentRx - lastRxBytes) + (currentTx - lastTxBytes)
            if (timeDiff > 0) (bytesDiff / timeDiff).toLong() else 0L
        } else 0L

        lastRxBytes = currentRx
        lastTxBytes = currentTx
        lastTimestamp = currentTime

        return TrafficStats(currentRx, currentTx, speedBps)
    }

    // 格式化速度显示
    fun formatSpeed(bps: Long): String {
        return when {
            bps >= 1024 * 1024 -> String.format("%.1fM/s", bps / (1024.0 * 1024.0))
            bps >= 1024 -> String.format("%.0fK/s", bps / 1024.0)
            else -> "${bps}B/s"
        }
    }

    // 格式化总流量显示
    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024 * 1024 -> String.format("%.2fGB", bytes / (1024.0 * 1024 * 1024))
            bytes >= 1024 * 1024 -> String.format("%.1fMB", bytes / (1024.0 * 1024))
            bytes >= 1024 -> String.format("%.0fKB", bytes / 1024.0)
            else -> "${bytes}B"
        }
    }

}