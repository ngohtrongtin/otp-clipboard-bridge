package com.otpbridge

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Dự phòng ghi clipboard khi module chạy nền trên một số ROM/OEM.
 * Chỉ cần bật dịch vụ này nếu toast báo đã có mã nhưng clipboard không đổi.
 */
class OtpAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Không dùng sự kiện; service chỉ cung cấp một context "đặc quyền" để ghi clipboard.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun copyToClipboard(text: String) {
        ClipboardWriter.write(this, text)
    }

    companion object {
        @Volatile
        var instance: OtpAccessibilityService? = null
            private set
    }
}
