package com.icegps.simswitch

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.icegps.simswitch.databinding.ActivityMainBinding
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val shizukuPermissionCode = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        checkAllPermissions()
    }

    private fun setupUI() {
        // 启动悬浮窗按钮
        binding.btnStartFloat.setOnClickListener {
            if (checkOverlayPermission()) {
                startFloatService()
            }
        }

        // 停止悬浮窗按钮
        binding.btnStopFloat.setOnClickListener {
            stopService(Intent(this, FloatWindowService::class.java))
            Toast.makeText(this, "悬浮窗已关闭", Toast.LENGTH_SHORT).show()
        }

        // 申请悬浮窗权限按钮
        binding.btnOverlayPerm.setOnClickListener {
            requestOverlayPermission()
        }

        // 申请Shizuku权限按钮
        binding.btnShizukuPerm.setOnClickListener {
            requestShizukuPermission()
        }

        // 检测SIM卡信息按钮
        binding.btnSimInfo.setOnClickListener {
            showSimInfo()
        }
    }

    private fun checkAllPermissions() {
        updatePermissionStatus()
    }

    fun updatePermissionStatus() {
        // 悬浮窗权限状态
        val overlayGranted = Settings.canDrawOverlays(this)
        binding.tvOverlayStatus.text = if (overlayGranted) "✅ 已授权" else "❌ 未授权"

        val shizukuAvailable = try {
            Shizuku.pingBinder()
        } catch (e: Exception) {
            false
        }
        val shizukuGranted = shizukuAvailable && try {
            Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }

        binding.tvShizukuStatus.text = when {
            !shizukuAvailable -> "❌ Shizuku未运行"
            shizukuGranted -> "✅ 已授权"
            else -> "⚠️ 需要授权"
        }

        // 整体状态提示
        if (overlayGranted && shizukuGranted) {
            binding.tvOverallStatus.text = "✅ 所有权限就绪，可以启动悬浮窗"
            binding.btnStartFloat.isEnabled = true
        } else {
            binding.tvOverallStatus.text = "⚠️ 请先完成所有权限授权"
            binding.btnStartFloat.isEnabled = false
        }
    }

    private fun checkOverlayPermission(): Boolean {
        return if (!Settings.canDrawOverlays(this)) {
            requestOverlayPermission()
            false
        } else {
            true
        }
    }

    private fun requestOverlayPermission() {
        AlertDialog.Builder(this)
            .setTitle("需要悬浮窗权限")
            .setMessage("请在接下来的页面中，找到 SimSwitch 并开启「显示在其他应用上层」权限")
            .setPositiveButton("去授权") { _, _ ->
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun requestShizukuPermission() {
        try {
            if (!Shizuku.pingBinder()) {
                Toast.makeText(this, "Shizuku 未运行，请先启动 Shizuku", Toast.LENGTH_LONG).show()
                return
            }
            if (Shizuku.isPreV11()) {
                Toast.makeText(this, "Shizuku 版本过低", Toast.LENGTH_SHORT).show()
                return
            }
            Shizuku.requestPermission(shizukuPermissionCode)
        } catch (e: Exception) {
            Toast.makeText(this, "Shizuku 请求权限失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startFloatService() {
        val intent = Intent(this, FloatWindowService::class.java)
        startForegroundService(intent)
        Toast.makeText(this, "悬浮窗已启动", Toast.LENGTH_SHORT).show()
    }

    private fun showSimInfo() {
        try {
            val subscriptionManager = getSystemService(SubscriptionManager::class.java)
            val subs = subscriptionManager.activeSubscriptionInfoList
            if (subs.isNullOrEmpty()) {
                Toast.makeText(this, "未检测到SIM卡", Toast.LENGTH_SHORT).show()
                return
            }
            val sb = StringBuilder()
            subs.forEach { info ->
                sb.append("SIM槽位: ${info.simSlotIndex + 1}\n")
                sb.append("SubId: ${info.subscriptionId}\n")
                sb.append("运营商: ${info.carrierName}\n")
                sb.append("号码: ${info.number ?: "未知"}\n\n")
            }
            AlertDialog.Builder(this)
                .setTitle("SIM卡信息（记录SubId用于配置）")
                .setMessage(sb.toString())
                .setPositiveButton("确定", null)
                .show()
        } catch (e: Exception) {
            Toast.makeText(this, "读取SIM信息失败: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // Shizuku 权限回调
    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == shizukuPermissionCode) {
                if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Shizuku 权限已授予", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Shizuku 权限被拒绝", Toast.LENGTH_SHORT).show()
                }
                updatePermissionStatus()
            }
        }

    override fun onResume() {
        super.onResume()
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        updatePermissionStatus()
    }

    override fun onPause() {
        super.onPause()
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
    }

}