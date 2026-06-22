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

    private const val CODE_GET_DEFAULT = 32
    private const val CODE_SET_DEFAULT = 33
    private const val CODE_GET_ACTIVE = 46
    private const val CODE_GET_SLOT = 5

    private var dynGetDefault = -1
    private var dynSetDefault = -1
    private var dynGetActive = -1
    private var dynGetSlot = -1

    private fun readCode(name: String): Int = try {
        val stub = Class.forName("com.android.internal.telephony.ISub\$Stub")
        val f = stub.getDeclaredField("TRANSACTION_$name")
        f.isAccessible = true
        f.getInt(null)
    } catch (e: Throwable) {
        Log.w(TAG, "readCode($name) fail", e)
        -1
    }

    private fun ensureCodes() {
        if (dynGetDefault < 0) dynGetDefault = readCode("getDefaultDataSubId")
        if (dynSetDefault < 0) dynSetDefault = readCode("setDefaultDataSubId")
        if (dynGetActive < 0) dynGetActive = readCode("getActiveDataSubscriptionId")
        if (dynGetSlot < 0) dynGetSlot = readCode("getActiveSubscriptionInfoForSimSlotIndex")
    }

    private fun codeGetDefault() = dynGetDefault.takeIf { it > 0 } ?: CODE_GET_DEFAULT
    private fun codeSetDefault() = dynSetDefault.takeIf { it > 0 } ?: CODE_SET_DEFAULT
    private fun codeGetActive() = dynGetActive.takeIf { it > 0 } ?: CODE_GET_ACTIVE
    private fun codeGetSlot() = dynGetSlot.takeIf { it > 0 } ?: CODE_GET_SLOT

    private fun getWrappedBinder(): IBinder? {
        val raw = SystemServiceHelper.getSystemService("isub") ?: return null
        return ShizukuBinderWrapper(raw)
    }

    private inline fun transact(
        code: Int,
        crossinline writeData: Parcel.() -> Unit
    ): Parcel? {
        val binder = getWrappedBinder() ?: return null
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

    fun getDefaultDataSubId(): Int {
        ensureCodes()
        val reply = transact(codeGetDefault()) {} ?: return -1
        return try {
            reply.readInt()
        } finally {
            reply.recycle()
        }
    }

    fun getActiveDataSubId(): Int {
        ensureCodes()
        val reply = transact(codeGetActive()) {} ?: return -1
        return try {
            reply.readInt()
        } finally {
            reply.recycle()
        }
    }

    fun setDefaultDataSubId(subId: Int): Boolean {
        ensureCodes()
        val reply = transact(codeSetDefault()) {
            writeInt(subId)
        } ?: return false
        reply.recycle()
        Log.i(TAG, "setDefaultDataSubId($subId) OK")
        return true
    }

    fun getSubIdBySlot(slotIndex: Int): Int {
        ensureCodes()
        val pkg = "com.icegps.simswitch"
        var reply = transact(codeGetSlot()) {
            writeInt(slotIndex)
            writeString(pkg)
            writeString(null)
        }
        if (reply == null) {
            reply = transact(codeGetSlot()) {
                writeInt(slotIndex)
                writeString(pkg)
            }
        }
        if (reply == null) return -1
        return try {
            if (reply.readInt() == 0) return -1
            // SubscriptionInfo 是公开类，CREATOR 不受限制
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

}