package com.icegps.simswitch

import android.util.Log
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess

/**
 * @author zzj
 * @date 2026/6/19
 */
object ShizukuCommandService {

    private const val TAG = "ShizukuCmd"

    // 检查Shizuku是否可用
    fun isAvailable(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                    Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    // 执行shell命令，返回是否成功
    private fun exec(command: String): Boolean {
        if (!isAvailable()) {
            Log.e(TAG, "Shizuku不可用")
            return false
        }
        return try {
            val process: ShizukuRemoteProcess = Shizuku.newProcess(
                arrayOf("sh", "-c", command),
                null,
                null
            )
            val exitCode = process.waitFor()
            val output = process.inputStream.bufferedReader().readText()
            val error = process.errorStream.bufferedReader().readText()
            Log.d(TAG, "CMD: $command | Exit: $exitCode | Out: $output | Err: $error")
            exitCode == 0
        } catch (e: Exception) {
            Log.e(TAG, "执行命令失败: $command", e)
            false
        }
    }

    // 执行命令并返回输出内容
    private fun execWithOutput(command: String): String? {
        if (!isAvailable()) return null
        return try {
            val process: ShizukuRemoteProcess = Shizuku.newProcess(
                arrayOf("sh", "-c", command),
                null,
                null
            )
            process.waitFor()
            process.inputStream.bufferedReader().readText().trim()
        } catch (e: Exception) {
            Log.e(TAG, "执行命令失败: $command", e)
            null
        }
    }

    // ==================== WiFi 控制 ====================

    fun enableWifi(): Boolean {
        Log.d(TAG, "开启WiFi")
        return exec("svc wifi enable")
    }

    fun disableWifi(): Boolean {
        Log.d(TAG, "关闭WiFi")
        return exec("svc wifi disable")
    }

    // ==================== SIM卡切换 ====================

    fun setDefaultDataSim(subId: Int): Boolean {
        if (subId == -1) {
            Log.e(TAG, "SubId无效，请先在主界面查看SIM卡信息")
            return false
        }
        Log.d(TAG, "切换默认数据SIM到SubId: $subId")
        // 方法1：通过cmd phone命令（Android 11+推荐）
        val result1 = exec("cmd phone set-default-data-subid $subId")
        if (result1) return true

        // 方法2：通过settings命令（备用）
        val result2 = exec("settings put global multi_sim_data_call $subId")
        return result2
    }

    // 获取当前默认数据SIM的SubId
    fun getCurrentDataSubId(): String? {
        return execWithOutput("cmd phone get-default-data-subid")
            ?: execWithOutput("settings get global multi_sim_data_call")
    }

    // 获取所有SIM卡信息
    fun getSimSlotMapping(): String? {
        return execWithOutput("cmd phone get-sim-slot-mapping")
    }

    // ==================== 网络状态查询 ====================

    fun isWifiEnabled(): Boolean {
        val result = execWithOutput("cmd wifi status") ?: return false
        return result.contains("Wifi is enabled", ignoreCase = true) ||
                result.contains("enabled", ignoreCase = true)
    }

}