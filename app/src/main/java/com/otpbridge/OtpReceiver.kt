package com.otpbridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Nhận broadcast từ hook chạy trong process app khác (khi ghi clipboard trực tiếp thất bại).
 */
class OtpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != OtpBus.ACTION_OTP) return
        val code = intent.getStringExtra(OtpBus.EXTRA_CODE)?.trim().orEmpty()
        if (code.isEmpty()) return
        val source = intent.getStringExtra(OtpBus.EXTRA_SOURCE).orEmpty()
        OtpBus.publish(
            context,
            code,
            source.ifEmpty { "broadcast" },
            allowBroadcast = false
        )
    }
}
