package com.icegps.simswitch

import android.util.Log

/**
 * 网络控制：WiFi开关 + 默认数据SIM切换 (MIUI / Fold4 适配版)
 *
 * 经实测 MIUI 上：
 *   - cmd phone 无 set-default-data-subid，改用 settings global multi_sim_data_call
 *   - subId 当前实测: 内地(SIM1)=3, 香港(SIM2)=1
 *   - subId 可能随重启/重插卡变化，建议偶尔用 MainActivity 重新查询确认
 */
object NetworkController {

    private const val TAG = "NetworkController"

    // ⚠️ 实测值：SIM1内地=3, SIM2香港=1（你的设备实测，subId可能随重启变化）
    var simInnerSubId = 3   // 内地卡
    var simOuterSubId = 1   // 香港卡

    /** 切到"外"：关WiFi + 香港卡数据 */
    fun switchToOuter(): Boolean {
        if (!ShizukuExecutor.isReady()) return false
        ShizukuExecutor.exec("svc wifi disable")
        val ok = SubSwitcher.setDefaultDataSubId(simOuterSubId)
        Log.i(TAG, "切到外: wifi off, data=$simOuterSubId, ok=$ok")
        return ok
    }

    /** 切到"内"：开WiFi + 内地卡数据 */
    fun switchToInner(): Boolean {
        if (!ShizukuExecutor.isReady()) return false
        ShizukuExecutor.exec("svc wifi enable")
        val ok = SubSwitcher.setDefaultDataSubId(simInnerSubId)
        Log.i(TAG, "切到内: wifi on, data=$simInnerSubId, ok=$ok")
        return ok
    }

    fun getCurrentDataSubId(): Int = SubSwitcher.getDefaultDataSubId()
    fun getActiveDataSubId(): Int = SubSwitcher.getActiveDataSubId()
    fun getWifiState(): String =
        ShizukuExecutor.exec("settings get global wifi_on").trim()
}