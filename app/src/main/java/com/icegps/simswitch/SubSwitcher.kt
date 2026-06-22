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

    fun isMiui(): Boolean {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val get = clazz.getMethod("get", String::class.java, String::class.java)
            val version = get.invoke(null, "ro.miui.ui.version.name", "") as String
            version.isNotEmpty()
        } catch (e: Throwable) {
            false
        }
    }

    /** 设置默认数据卡 */
    fun setDefaultDataSubId(subId: Int): Boolean {
        if (isMiui()) {
            ShizukuExecutor.exec("svc data disable")
            ShizukuExecutor.exec("settings put global multi_sim_data_call $subId")
            Thread.sleep(300)
            ShizukuExecutor.exec("svc data enable")
            return true
        } else {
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

    /**
     * 根据卡槽号(slotIndex: 0或1)获取当前对应的 subId
     * 返回 -1 表示该卡槽无卡或查询失败
     */
    fun getSubIdBySlot(slotIndex: Int): Int {
        return try {
            val iSub = getISub() ?: return -1
            val iSubClass = Class.forName("com.android.internal.telephony.ISub")
            // getActiveSubscriptionInfoForSimSlotIndex(int slotIndex, String callingPackage, String callingFeatureId)
            // 不同版本参数个数可能不同，做兼容
            val info = invokeSubInfoForSlot(iSub, iSubClass, slotIndex) ?: return -1

            // 从 SubscriptionInfo 反射取 getSubscriptionId()
            val subId = info.javaClass.getMethod("getSubscriptionId").invoke(info) as Int
            Log.i(TAG, "slot=$slotIndex -> subId=$subId")
            subId
        } catch (e: Throwable) {
            Log.e(TAG, "getSubIdBySlot($slotIndex) fail", e)
            -1
        }
    }

    /** 兼容不同参数个数的 getActiveSubscriptionInfoForSimSlotIndex */
    private fun invokeSubInfoForSlot(iSub: Any, iSubClass: Class<*>, slotIndex: Int): Any? {
        val pkg = "com.icegps.simswitch"
        // 尝试常见的几种签名
        val candidates = listOf(
            // (int, String, String)
            arrayOf<Class<*>>(Int::class.javaPrimitiveType!!, String::class.java, String::class.java)
                    to arrayOf<Any?>(slotIndex, pkg, null),
            // (int, String)
            arrayOf<Class<*>>(Int::class.javaPrimitiveType!!, String::class.java)
                    to arrayOf<Any?>(slotIndex, pkg),
            // (int)
            arrayOf<Class<*>>(Int::class.javaPrimitiveType!!)
                    to arrayOf<Any?>(slotIndex)
        )
        for ((types, args) in candidates) {
            try {
                val m = iSubClass.getMethod("getActiveSubscriptionInfoForSimSlotIndex", *types)
                return m.invoke(iSub, *args)
            } catch (_: NoSuchMethodException) {
                // 试下一个签名
            } catch (e: Throwable) {
                Log.e(TAG, "invokeSubInfoForSlot error", e)
            }
        }
        return null
    }

}