package com.icegps.simswitch

import android.util.Log

/**
 * 网络控制：WiFi开关 + 默认数据SIM切换
 *
 * 命令说明（已在 adb shell 验证可用）：
 *   svc wifi enable / disable           —— 开关WiFi
 *   svc data enable / disable           —— 开关移动数据
 *   cmd phone set-default-data-subid N  —— 设置默认数据SIM (subId)
 *   cmd phone get-default-data-subid    —— 查询当前默认数据subId
 *
 * 注意: subId 不一定等于卡槽号(0/1)，需先查询映射。
 * 小米 Fold4 双卡通常: 卡槽0 -> subId 1, 卡槽1 -> subId 2
 * 实际值请用 MainActivity 的"查询subId"按钮确认后填入。
 *
 * @author zzj
 * @date 2026/6/19
 */
object NetworkController {

    private const val TAG = "NetworkController"

    // 默认值，可在设置里修改。SIM1=内地, SIM2=香港
    var simInnerSubId = 1   // 内地卡 subId
    var simOuterSubId = 2   // 香港卡 subId

    /** 切换到"外"：关WiFi + 用SIM2(香港)数据 */
    fun switchToOuter(): Boolean {
        if (!ShizukuExecutor.isReady()) return false
        ShizukuExecutor.exec("svc wifi disable")
        ShizukuExecutor.exec("svc data enable")
        ShizukuExecutor.exec("cmd phone set-default-data-subid $simOuterSubId")
        Log.i(TAG, "切换到外: WiFi off, dataSub=$simOuterSubId")
        return true
    }

    /** 切换到"内"：开WiFi + 用SIM1(内地)数据 */
    fun switchToInner(): Boolean {
        if (!ShizukuExecutor.isReady()) return false
        ShizukuExecutor.exec("svc wifi enable")
        ShizukuExecutor.exec("cmd phone set-default-data-subid $simInnerSubId")
        Log.i(TAG, "切换到内: WiFi on, dataSub=$simInnerSubId")
        return true
    }

    /** 查询当前默认数据subId */
    fun getCurrentDataSubId(): String {
        return ShizukuExecutor.exec("cmd phone get-default-data-subid").trim()
    }

    /** 查询卡槽-subId映射，辅助配置 */
    fun getSimInfo(): String {
        return ShizukuExecutor.exec("cmd phone get-sim-slot-mapping").trim()
    }

    /** 查询WiFi当前状态 */
    fun getWifiState(): String {
        return ShizukuExecutor.exec("settings get global wifi_on").trim()
    }
}