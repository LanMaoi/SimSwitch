package com.icegps.simswitch

import android.util.Log

/**
 * @author zzj
 * @date 2026/6/19
 */
object NetworkController {

    private const val TAG = "NetworkController"

    // 卡槽0 = SIM1(内地), 卡槽1 = SIM2(香港)
    var innerSlot = 0 // 内地卡所在卡槽
    var outerSlot = 1 // 香港卡所在卡槽

    /** 切到 "外"：关 WiFi + 香港卡(卡槽 outerSlot) */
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

    /** 切到 "内"：开 WiFi + 内地卡(卡槽 innerSlot) */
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

    /** 调试：显示卡槽 - subId 映射 */
    fun dumpSlotMapping(): String {
        val s0 = SubSwitcher.getSubIdBySlot(0)
        val s1 = SubSwitcher.getSubIdBySlot(1)
        return "卡槽0 -> subId=$s0\n卡槽1 -> subId=$s1"
    }

}