package com.icegps.simswitch

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.*
import android.view.*
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import kotlinx.coroutines.*

/**
 * @author zzj
 * @date 2026/6/19
 */
class FloatWindowService : LifecycleService() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatView: TextView
    private lateinit var layoutParams: WindowManager.LayoutParams

    // false = 内网模式(WiFi+SIM1), true = 外网模式(SIM2)
    private var isOuterMode = false

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var trafficJob: Job? = null

    private val channelId = "simswitch_channel"
    private val notificationId = 1001

    companion object {
        // SIM卡SubId，首次运行后从SIM信息页面获取并在此配置
        // 默认值：slot0=SIM1(内地), slot1=SIM2(香港)
        var SIM1_SUB_ID = -1  // 将在服务启动时自动检测
        var SIM2_SUB_ID = -1  // 将在服务启动时自动检测
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        autoDetectSimIds()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        startForeground(notificationId, buildNotification())
        showFloatWindow()
        startTrafficMonitor()
        return START_STICKY
    }

    // 自动检测SIM卡SubId
    private fun autoDetectSimIds() {
        try {
            val subscriptionManager = getSystemService(android.telephony.SubscriptionManager::class.java)
            val subs = subscriptionManager.activeSubscriptionInfoList
            subs?.forEach { info ->
                when (info.simSlotIndex) {
                    0 -> SIM1_SUB_ID = info.subscriptionId  // 卡槽1 = 内地SIM
                    1 -> SIM2_SUB_ID = info.subscriptionId  // 卡槽2 = 香港SIM
                }
            }
        } catch (e: Exception) {
            // 权限不足时使用默认值，后续通过MainActivity手动查看
        }
    }

    // ==================== 悬浮窗 ====================

    private fun showFloatWindow() {
        floatView = TextView(this).apply {
            text = "内"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(20, 12, 20, 12)
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xCC1A1A2E.toInt())
        }

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 300
        }

        floatView.setOnTouchListener(FloatTouchListener())
        windowManager.addView(floatView, layoutParams)
    }

    // 悬浮窗触摸监听（区分点击和拖动）
    inner class FloatTouchListener : View.OnTouchListener {
        private var downRawX = 0f
        private var downRawY = 0f
        private var downX = 0
        private var downY = 0
        private val dragThreshold = 10f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downX = layoutParams.x
                    downY = layoutParams.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    layoutParams.x = (downX + dx).toInt()
                    layoutParams.y = (downY + dy).toInt()
                    windowManager.updateViewLayout(floatView, layoutParams)
                }
                MotionEvent.ACTION_UP -> {
                    val dx = Math.abs(event.rawX - downRawX)
                    val dy = Math.abs(event.rawY - downRawY)
                    // 移动距离小于阈值视为点击
                    if (dx < dragThreshold && dy < dragThreshold) {
                        toggleMode()
                    }
                }
            }
            return true
        }
    }

    // ==================== 模式切换 ====================

    private fun toggleMode() {
        isOuterMode = !isOuterMode
        vibrate()

        if (isOuterMode) {
            // 切换到外网模式：关WiFi + 切SIM2
            updateFloatView("切换中", 0xCCFF8C00.toInt())
            serviceScope.launch {
                val success = withContext(Dispatchers.IO) {
                    ShizukuCommandService.disableWifi() &&
                            ShizukuCommandService.setDefaultDataSim(SIM2_SUB_ID)
                }
                if (success) {
                    updateFloatView("外", 0xCCE94560.toInt())
                    updateNotification("外网模式 - SIM2(香港)")
                } else {
                    isOuterMode = false
                    updateFloatView("失败", 0xCCFF0000.toInt())
                    delay(1500)
                    updateFloatView("内", 0xCC1A1A2E.toInt())
                }
            }
        } else {
            // 切换到内网模式：开WiFi + 切SIM1
            updateFloatView("切换中", 0xCCFF8C00.toInt())
            serviceScope.launch {
                val success = withContext(Dispatchers.IO) {
                    ShizukuCommandService.enableWifi() &&
                            ShizukuCommandService.setDefaultDataSim(SIM1_SUB_ID)
                }
                if (success) {
                    updateFloatView("内", 0xCC1A1A2E.toInt())
                    updateNotification("内网模式 - WiFi+SIM1(内地)")
                } else {
                    isOuterMode = true
                    updateFloatView("失败", 0xCCFF0000.toInt())
                    delay(1500)
                    updateFloatView("外", 0xCCE94560.toInt())
                }
            }
        }
    }

    private fun updateFloatView(text: String, bgColor: Int) {
        floatView.text = text
        floatView.setBackgroundColor(bgColor)
    }

    // ==================== 流量监控 ====================

    private fun startTrafficMonitor() {
        trafficJob = serviceScope.launch {
            while (isActive) {
                delay(2000)  // 每2秒更新一次
                val stats = TrafficStatsHelper.getCurrentStats()
                updateFloatWithTraffic(stats)
            }
        }
    }

    private fun updateFloatWithTraffic(stats: TrafficStatsHelper.TrafficStats) {
        val modeText = if (isOuterMode) "外" else "内"
        val speedText = TrafficStatsHelper.formatSpeed(stats.speedBps)
        // 显示：内↑1.2M 或 外↓800K
        val displayText = "$modeText\n$speedText"
        floatView.text = displayText
        floatView.textSize = 11f
        floatView.gravity = Gravity.CENTER
    }

    // ==================== 震动反馈 ====================

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    // ==================== 通知 ====================

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            channelId,
            "SimSwitch 悬浮窗",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "保持悬浮窗服务运行"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("SimSwitch 运行中")
            .setContentText(if (isOuterMode) "外网模式 - SIM2" else "内网模式 - WiFi+SIM1")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("SimSwitch 运行中")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setOngoing(true)
            .setSilent(true)
            .build()
        manager.notify(notificationId, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        trafficJob?.cancel()
        serviceScope.cancel()
        if (::floatView.isInitialized) {
            try {
                windowManager.removeView(floatView)
            } catch (e: Exception) {
                // ignore
            }
        }
    }

}