package com.otpbridge

import android.Manifest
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
        data class Sample(val label: String, val source: String, val text: String)
        val samples = listOf(
            Sample("Gmail", "com.google.android.gm", "TikTok\nYour TikTok verification code is 739204. Do not share it."),
            Sample("Zalo", "com.zing.zalo", "Mã xác thực Zalo: 482 913"),
            Sample("SMS", "sms", "[Google] G-482913 is your Google verification code."),
            Sample("Telegram", "org.telegram.messenger", "Telegram\nLogin code: 12345. Do not give this code to anyone."),
            Sample("WhatsApp", "com.whatsapp", "Your WhatsApp code is 123-456. Don't share this code."),
            Sample("Tin thường", "com.google.android.gm", "Đơn hàng 123456 đã giao thành công, tổng 1.299.000đ"),
            Sample("Chat thường", "org.telegram.messenger", "Mai đi cà phê lúc 19:30 nhé, số 123456"),
            Sample("Mã tham chiếu", "com.google.android.gm", "OTP request complete\nReference number: 123456")
        )

        val report = StringBuilder("Kết quả test parser:\n")
        var positive: String? = null

        for (sample in samples) {
            val code = OtpParser.extract(sample.text, sample.source)
            report.append("• ").append(sample.label).append(": ").append(code ?: "bỏ qua").append('\n')
            if (code != null && positive == null) positive = code
        }

        findViewById<TextView>(R.id.status).text = report.toString()

        if (positive != null) {
            val copied = ClipboardWriter.write(this, positive)
            if (copied && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                Toast.makeText(this, "Đã copy mã kiểm thử", Toast.LENGTH_SHORT).show()
            } else if (!copied) {
                Toast.makeText(this, "Không ghi được clipboard", Toast.LENGTH_LONG).show()
            }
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
