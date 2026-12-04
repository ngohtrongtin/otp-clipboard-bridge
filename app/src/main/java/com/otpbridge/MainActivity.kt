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

    /**
     * Test cả trường hợp CÓ OTP và KHÔNG phải OTP, để kiểm tra khả năng phân biệt.
     */
    private fun runSelfTest() {
        val samples = listOf(
            "Gmail" to "TikTok\nYour TikTok verification code is 739204. Do not share it.",
            "Zalo" to "Mã xác thực Zalo: 482 913",
            "SMS" to "[Google] G-482913 is your Google verification code.",
            "Telegram" to "Telegram\nLogin code: 12345. Do not give this code to anyone.",
            "WhatsApp" to "Your WhatsApp code is 123-456. Don't share this code.",
            "Tin thường" to "Đơn hàng 123456 đã giao thành công, tổng 1.299.000đ",
            "Chat thường" to "Mai đi cà phê lúc 19:30 nhé, số 123456"
        )

        val report = StringBuilder("Kết quả test parser:\n")
        var positive: String? = null

        for ((label, sample) in samples) {
            val code = OtpParser.extract(sample, "com.google.android.gm")
            report.append("• ").append(label).append(": ").append(code ?: "bỏ qua").append('\n')
            if (code != null && positive == null) positive = code
        }

        findViewById<TextView>(R.id.status).text = report.toString()

        if (positive != null) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("otp-bridge-test", positive))
            Toast.makeText(this, "Đã copy mã test: $positive", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Parser không trích được mã mẫu", Toast.LENGTH_LONG).show()
        }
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
            appendLine("• org.telegram.messenger (Telegram)")
            appendLine("• com.whatsapp (WhatsApp)")
            appendLine()
            appendLine("Sau khi thay đổi scope, force-stop app đích rồi mở lại.")
            appendLine("Nếu Gmail chỉ hiện tiêu đề, bật preview nội dung trong Gmail.")
        }
        findViewById<TextView>(R.id.status).text = status
    }
}
