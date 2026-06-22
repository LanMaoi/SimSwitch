package com.icegps.simswitch

import android.os.IBinder
import android.os.Parcel
import android.util.Log
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/**
 * @author zzj
 * @date 2026/6/19
 */
object SubSwitcher {

    private const val TAG = "SubSwitcher"
    private const val DESCRIPTOR = "com.android.internal.telephony.ISub"

    /** 启动时一次性读取所有 TRANSACTION_ code，之后全部走缓存 */
    private val codes: Map<String, Int> by lazy {
        try {
            val stub = Class.forName("com.android.internal.telephony.ISub\$Stub")
            stub.declaredFields
                .filter { it.name.startsWith("TRANSACTION_") }
                .associate { f ->
                    f.isAccessible = true
                    f.name.removePrefix("TRANSACTION_") to f.getInt(null)
                }
                .also { Log.d(TAG, "Loaded ${it.size} ISub transaction codes") }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to load ISub transaction codes", e)
            emptyMap()
        }
    }

    private fun code(methodName: String): Int =
        codes[methodName] ?: throw IllegalStateException(
            "ISub transaction code not found: $methodName (loaded ${codes.size} codes)"
        )

    private fun getWrappedBinder(): IBinder? {
        val raw = SystemServiceHelper.getSystemService("isub") ?: return null
        return ShizukuBinderWrapper(raw)
    }

    private inline fun transact(
        code: Int,
        crossinline writeData: Parcel.() -> Unit
    ): Parcel? {
        val binder = getWrappedBinder() ?: run {
            Log.e(TAG, "transact: binder is null")
            return null
        }
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            data.writeData()
            binder.transact(code, data, reply, 0)
            reply.readException()
            reply
        } catch (e: Throwable) {
            Log.e(TAG, "transact(code=$code) fail", e)
            reply.recycle()
            null
        } finally {
            data.recycle()
        }
    }

    // ── 公开 API ──────────────────────────────────────

    fun getDefaultDataSubId(): Int {
        val reply = transact(code("getDefaultDataSubId")) {} ?: return -1
        return try {
            reply.readInt()
        } finally {
            reply.recycle()
        }
    }

    fun getActiveDataSubId(): Int {
        val reply = transact(code("getActiveDataSubscriptionId")) {} ?: return -1
        return try {
            reply.readInt()
        } finally {
            reply.recycle()
        }
    }

    fun setDefaultDataSubId(subId: Int): Boolean {
        val reply = transact(code("setDefaultDataSubId")) {
            writeInt(subId)
        } ?: return false
        reply.recycle()
        Log.i(TAG, "setDefaultDataSubId($subId) OK")
        return true
    }

    fun getSubIdBySlot(slotIndex: Int): Int {
        val c = code("getActiveSubscriptionInfoForSimSlotIndex")
        val pkg = "com.icegps.simswitch"

        // 兼容三种参数签名：(int,String,String) / (int,String) / (int)
        val reply =
            transact(c) { writeInt(slotIndex); writeString(pkg); writeString(null) }
                ?: transact(c) { writeInt(slotIndex); writeString(pkg) }
                ?: transact(c) { writeInt(slotIndex) }
                ?: return -1

        return try {
            if (reply.readInt() == 0) return -1
            val subInfoClass = Class.forName("android.telephony.SubscriptionInfo")
            val creator = subInfoClass.getField("CREATOR").get(null)
            val info = creator.javaClass
                .getMethod("createFromParcel", Parcel::class.java)
                .invoke(creator, reply) ?: return -1
            subInfoClass.getMethod("getSubscriptionId").invoke(info) as Int
        } catch (e: Throwable) {
            Log.e(TAG, "getSubIdBySlot parse fail", e)
            -1
        } finally {
            reply.recycle()
        }
    }

    // ── 诊断 ──────────────────────────────────────────

    fun diagnose(): String {
        val required = listOf(
            "getDefaultDataSubId",
            "setDefaultDataSubId",
            "getActiveDataSubscriptionId",
            "getActiveSubscriptionInfoForSimSlotIndex"
        )
        return buildString {
            appendLine("=== SubSwitcher Diagnose ===")
            appendLine("ISub total codes: ${codes.size}")
            required.forEach { name ->
                val c = codes[name]
                appendLine("  $name = ${c ?: "❌ NOT FOUND"}")
            }
        }
    }

}