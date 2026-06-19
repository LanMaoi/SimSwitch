package com.icegps.simswitch

import android.os.IBinder
import android.util.Log
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/**
 * @author zzj
 * @date 2026/6/19
 */
object SubSwitcher {

    private const val TAG = "SubSwitcher"

    private fun getISub(): Any? {
        val raw: IBinder = SystemServiceHelper.getSystemService("isub") ?: return null
        val binder = ShizukuBinderWrapper(raw)
        val stub = Class.forName("com.android.internal.telephony.ISub\$Stub")
        return stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
    }

    /** 设置默认数据卡 */
    fun setDefaultDataSubId(subId: Int): Boolean {
        return try {
            val iSub = getISub() ?: return false
            val iSubClass = Class.forName("com.android.internal.telephony.ISub")
            val m = iSubClass.getMethod("setDefaultDataSubId", Int::class.javaPrimitiveType)
            m.invoke(iSub, subId)
            Log.i(TAG, "setDefaultDataSubId($subId) OK")
            true
        } catch (e: Throwable) {
            Log.e(TAG, "setDefaultDataSubId fail", e)
            false
        }
    }

    /** 读取当前默认数据卡 subId */
    fun getDefaultDataSubId(): Int {
        return try {
            val iSub = getISub() ?: return -1
            val m = Class.forName("com.android.internal.telephony.ISub")
                .getMethod("getDefaultDataSubId")
            (m.invoke(iSub) as? Int) ?: -1
        } catch (e: Throwable) {
            Log.e(TAG, "getDefaultDataSubId fail", e); -1
        }
    }

    /** 读取当前实际活跃数据卡 subId */
    fun getActiveDataSubId(): Int {
        return try {
            val iSub = getISub() ?: return -1
            val m = Class.forName("com.android.internal.telephony.ISub")
                .getMethod("getActiveDataSubscriptionId")
            (m.invoke(iSub) as? Int) ?: -1
        } catch (e: Throwable) {
            Log.e(TAG, "getActiveDataSubId fail", e); -1
        }
    }
}