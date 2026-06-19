package com.icegps.simswitch

import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * 通过 Shizuku 以 shell 权限执行命令
 * 使用 Shizuku.newProcess 隐藏 API
 *
 * @author zzj
 * @date 2026/6/19
 */
object ShizukuExecutor {

    private const val TAG = "ShizukuExecutor"

    /** 检查 Shizuku 是否可用且已授权 */
    fun isReady(): Boolean {
        return try {
            Shizuku.pingBinder() &&
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            Log.e(TAG, "isReady error", e)
            false
        }
    }

    /** 请求 Shizuku 权限 */
    fun requestPermission(requestCode: Int) {
        try {
            Shizuku.requestPermission(requestCode)
        } catch (e: Exception) {
            Log.e(TAG, "requestPermission error", e)
        }
    }

    /**
     * 执行 shell 命令，返回输出文本
     * 通过反射调用 Shizuku.newProcess（隐藏 API）
     */
    @Suppress("PrivateApi")
    fun exec(command: String): String {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true

            val process = method.invoke(
                null,
                arrayOf("sh", "-c", command),
                null,
                null
            ) as Process

            val output = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val error = BufferedReader(InputStreamReader(process.errorStream)).readText()
            process.waitFor()

            Log.d(TAG, "cmd=$command\nout=$output\nerr=$error")
            output.ifBlank { error }
        } catch (e: Exception) {
            Log.e(TAG, "exec error: $command", e)
            "ERROR: ${e.message}"
        }
    }

}