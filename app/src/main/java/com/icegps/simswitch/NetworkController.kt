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

    // ★ 改为配置「卡槽号」而非 subId
    // 卡槽0 = SIM1(内地), 卡槽1 = SIM2(香港)
    var innerSlot = 0   // 内地卡所在卡槽
    var outerSlot = 1   // 香港卡所在卡槽

    /** 切到"外"：关WiFi + 香港卡(卡槽outerSlot) */
    fun switchToOuter(): Boolean {
        if (!ShizukuExecutor.isReady()) return false
        val subId = SubSwitcher.getSubIdBySlot(outerSlot)
        if (subId < 0) {
            Log.e(TAG, "外: 卡槽$outerSlot 无有效subId")
            return false
        }
        ShizukuExecutor.exec("svc wifi disable")
        val ok = SubSwitcher.setDefaultDataSubId(subId)
        Log.i(TAG, "切到外: wifi off, slot=$outerSlot subId=$subId ok=$ok")
        return ok
    }

    /** 切到"内"：开WiFi + 内地卡(卡槽innerSlot) */
    fun switchToInner(): Boolean {
        if (!ShizukuExecutor.isReady()) return false
        val subId = SubSwitcher.getSubIdBySlot(innerSlot)
        if (subId < 0) {
            Log.e(TAG, "内: 卡槽$innerSlot 无有效subId")
            return false
        }
        ShizukuExecutor.exec("svc wifi enable")
        val ok = SubSwitcher.setDefaultDataSubId(subId)
        Log.i(TAG, "切到内: wifi on, slot=$innerSlot subId=$subId ok=$ok")
        return ok
    }

    fun getCurrentDataSubId(): Int = SubSwitcher.getDefaultDataSubId()
    fun getActiveDataSubId(): Int = SubSwitcher.getActiveDataSubId()
    fun getWifiState(): String =
        ShizukuExecutor.exec("settings get global wifi_on").trim()

    /** 调试：显示卡槽-subId映射 */
    fun dumpSlotMapping(): String {
        val s0 = SubSwitcher.getSubIdBySlot(0)
        val s1 = SubSwitcher.getSubIdBySlot(1)
        return "卡槽0 -> subId=$s0\n卡槽1 -> subId=$s1"
    }
}