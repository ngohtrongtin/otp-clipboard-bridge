package com.otpbridge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast

/**
 * Điều phối: ghi clipboard + (nếu cần) broadcast sang process module.
 * Không tham chiếu trực tiếp class Xposed ở đây để code này dùng được cả
 * trong process của module lẫn process bị hook.
 */
object OtpBus {
    const val ACTION_OTP = "com.otpbridge.ACTION_OTP"
    const val EXTRA_CODE = "code"
    const val EXTRA_SOURCE = "source"
    private const val TAG = "OtpBridge"

    @Volatile
    private var lastCode: String? = null

    @Volatile
    private var lastAt: Long = 0L

    fun publish(
        context: Context?,
        code: String,
        source: String,
        allowBroadcast: Boolean = true
    ) {
        if (context == null) return
        val normalized = code.trim()
        if (normalized.isEmpty()) return

        val now = System.currentTimeMillis()
        synchronized(this) {
            if (normalized == lastCode && now - lastAt < 30_000) return
            lastCode = normalized
            lastAt = now
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            deliver(context, normalized, source, allowBroadcast)
        } else {
            Handler(Looper.getMainLooper()).post {
                deliver(context, normalized, source, allowBroadcast)
            }
        }
    }

    private fun deliver(context: Context, code: String, source: String, allowBroadcast: Boolean) {
        val copied = ClipboardWriter.write(context, code)
        OtpAccessibilityService.instance?.copyToClipboard(code)
        Toast.makeText(context, "OTP: $code", Toast.LENGTH_SHORT).show()
        log("code=$code source=$source copied=$copied")

        // Chỉ broadcast khi ghi clipboard trực tiếp thất bại.
        if (copied || !allowBroadcast) return

        runCatching {
            val intent = Intent(ACTION_OTP).apply {
                component = ComponentName("com.otpbridge", "com.otpbridge.OtpReceiver")
                putExtra(EXTRA_CODE, code)
                putExtra(EXTRA_SOURCE, source)
                addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            }
            context.sendBroadcast(intent)
        }.onFailure { log("sendBroadcast lỗi: ${it.message}") }
    }

    private fun log(msg: String) {
        Log.i(TAG, msg)
        // Gọi Xposed log qua reflection để không crash khi chạy trong module.
        runCatching {
            val cls = Class.forName("de.robv.android.xposed.XposedBridge")
            cls.getMethod("log", String::class.java).invoke(null, "OtpBridge: $msg")
        }
    }
}
