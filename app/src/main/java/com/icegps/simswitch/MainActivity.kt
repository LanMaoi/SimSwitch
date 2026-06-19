package com.icegps.simswitch

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView
    private val REQ_SHIZUKU = 1000

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                toast("Shizuku 授权成功")
            } else {
                toast("Shizuku 授权被拒绝")
            }
            refreshStatus()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.tv_status)

        findViewById<Button>(R.id.btn_overlay).setOnClickListener {
            requestOverlayPermission()
        }
        findViewById<Button>(R.id.btn_shizuku).setOnClickListener {
            requestShizuku()
        }
        findViewById<Button>(R.id.btn_start).setOnClickListener {
            startFloatService()
        }
        findViewById<Button>(R.id.btn_query).setOnClickListener {
            queryInfo()
        }

        Shizuku.addRequestPermissionResultListener(permissionListener)
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(permissionListener)
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        } else {
            toast("悬浮窗权限已授予")
        }
    }

    private fun requestShizuku() {
        if (!Shizuku.pingBinder()) {
            toast("Shizuku 未运行，请先启动 Shizuku")
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            toast("已授权")
        } else {
            Shizuku.requestPermission(REQ_SHIZUKU)
        }
    }

    private fun startFloatService() {
        if (!Settings.canDrawOverlays(this)) {
            toast("请先授予悬浮窗权限")
            return
        }
        if (!ShizukuExecutor.isReady()) {
            toast("请先授予 Shizuku 权限")
            return
        }
        val intent = Intent(this, FloatWindowService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        toast("悬浮窗已启动")
    }

    private fun queryInfo() {
        if (!ShizukuExecutor.isReady()) {
            toast("Shizuku 未就绪")
            return
        }
        val sb = StringBuilder()
        sb.append("=== 卡槽映射 ===\n")
        sb.append(NetworkController.getSimInfo()).append("\n\n")
        sb.append("=== 当前数据subId ===\n")
        sb.append(NetworkController.getCurrentDataSubId()).append("\n\n")
        sb.append("=== WiFi状态(1开0关) ===\n")
        sb.append(NetworkController.getWifiState())
        statusText.text = sb.toString()
    }

    private fun refreshStatus() {
        val overlay = if (Settings.canDrawOverlays(this)) "✓" else "✗"
        val shizuku = if (ShizukuExecutor.isReady()) "✓" else "✗"
        statusText.text = "悬浮窗权限: $overlay\nShizuku权限: $shizuku\n\n" +
                "点击「查询信息」确认subId后，\n如需修改请在 NetworkController 中调整"
    }

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}