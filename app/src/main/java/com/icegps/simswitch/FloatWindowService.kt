package com.icegps.simswitch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlin.math.abs

/**
 * @author zzj
 * @date 2026/6/19
 */
class FloatWindowService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var rootView: LinearLayout
    private lateinit var modeText: TextView
    private lateinit var speedText: TextView
    private lateinit var totalText: TextView
    private lateinit var params: WindowManager.LayoutParams

    private var isOuter = false
    private val handler = Handler(Looper.getMainLooper())

    private var isDragging = false

    private val updateRunnable = object : Runnable {
        override fun run() {
            if (!isDragging) {
                speedText.text = TrafficMonitor.getRealtimeSpeed()
                totalText.text = TrafficMonitor.getSessionTotal()
            }
            handler.postDelayed(this, 1500)
        }
    }

    companion object {
        private const val CHANNEL_ID = "sim_switch_float"
        private const val NOTIFICATION_ID = 1001
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        TrafficMonitor.init()
        showFloatWindow()
        handler.post(updateRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "内外切换服务",
                NotificationManager.IMPORTANCE_MIN
            )
            nm.createNotificationChannel(channel)
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("内外切换运行中")
            .setContentText("点击悬浮窗切换网络")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID, notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun showFloatWindow() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        rootView = LayoutInflater.from(this)
            .inflate(R.layout.float_window, null) as LinearLayout

        modeText = rootView.findViewById(R.id.tv_mode)
        speedText = rootView.findViewById(R.id.tv_speed)
        totalText = rootView.findViewById(R.id.tv_total)

        updateUI()

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 300
        }

        setupTouch()
        windowManager.addView(rootView, params)
    }

    private fun setupTouch() {
        rootView.setOnTouchListener(object : View.OnTouchListener {
            var initialX = 0
            var initialY = 0
            var touchX = 0f
            var touchY = 0f
            var moved = false

            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        isDragging = false
                        initialX = params.x
                        initialY = params.y
                        touchX = e.rawX
                        touchY = e.rawY
                        moved = false
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - touchX).toInt()
                        val dy = (e.rawY - touchY).toInt()
                        if (abs(dx) > 10 || abs(dy) > 10) {
                            moved = true
                            isDragging = true
                            params.x = initialX + dx
                            params.y = initialY + dy
                            windowManager.updateViewLayout(rootView, params)
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        isDragging = false
                        if (!moved) toggleMode()
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun toggleMode() {
        isOuter = !isOuter
        modeText.text = if (isOuter) "外…" else "内…"

        Thread {
            val ok = if (isOuter) NetworkController.switchToOuter()
            else NetworkController.switchToInner()
            handler.post {
                if (!ok) {
                    isOuter = !isOuter
                    modeText.text = "X"
                } else {
                    TrafficMonitor.init()
                    updateUI()
                }
            }
        }.start()
    }

    private fun updateUI() {
        if (isOuter) {
            modeText.text = "外"
            rootView.setBackgroundResource(R.drawable.float_bg_outer)
        } else {
            modeText.text = "内"
            rootView.setBackgroundResource(R.drawable.float_bg_inner)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(updateRunnable)
        if (::rootView.isInitialized) {
            try {
                windowManager.removeView(rootView)
            } catch (_: Exception) {
            }
        }
    }

}