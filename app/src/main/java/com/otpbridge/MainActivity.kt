package com.otpbridge

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : android.app.Activity() {

    private val reqSms = 1001

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.btnSms).setOnClickListener { requestSmsPermission() }
        findViewById<Button>(R.id.btnAccessibility).setOnClickListener { openAccessibilitySettings() }
        findViewById<Button>(R.id.btnTest).setOnClickListener { runSelfTest() }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun requestSmsPermission() {
        if (hasSmsPermission()) {
            Toast.makeText(this, "Đã có quyền đọc SMS", Toast.LENGTH_SHORT).show()
            return
        }
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECEIVE_SMS), reqSms)
    }

    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun runSelfTest() {
        val sample = "Your verification code is 482913. Do not share it."
        val code = OtpParser.extract(sample)
        if (code == null) {
            Toast.makeText(this, "Parser không trích được mã mẫu", Toast.LENGTH_LONG).show()
            return
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("otp-bridge-test", code))
        Toast.makeText(this, "Đã copy mã test: $code", Toast.LENGTH_SHORT).show()
        refreshStatus()
    }

    private fun refreshStatus() {
        val sms = if (hasSmsPermission()) "OK" else "CHƯA CẤP"
        val status = buildString {
            appendLine("Trạng thái")
            appendLine("- Quyền RECEIVE_SMS: $sms")
            appendLine("- Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine()
            appendLine("Bật module trong LSPosed và tick scope:")
            appendLine("• com.google.android.gm (Gmail)")
            appendLine("• com.zing.zalo (Zalo)")
            appendLine("• com.google.android.apps.messaging (Tin nhắn Google)")
            appendLine()
            appendLine("Sau khi thay đổi scope, force-stop app đích rồi mở lại.")
        }
        findViewById<TextView>(R.id.status).text = status
    }
}
