package com.otpbridge

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast

/**
 * Điều phối: ghi clipboard + (nếu cần) relay sang process module.
 * Không tham chiếu trực tiếp class Xposed ở đây để code này dùng được cả
 * trong process của module lẫn process bị hook.
 */
object OtpBus {
    const val EXTRA_CODE = "code"
    const val EXTRA_SOURCE = "source"
    const val EXTRA_ACCEPTED = "accepted"
    const val PROVIDER_AUTHORITY = "com.otpbridge.bridge"
    const val PROVIDER_METHOD_PUBLISH = "publish_otp"
    private const val TAG = "OtpBridge"
    private const val MODULE_PACKAGE = "com.otpbridge"

    @Volatile
    private var lastCode: String? = null

    @Volatile
    private var lastAt: Long = 0L

    fun publish(
        context: Context?,
        code: String,
        source: String,
        allowBridge: Boolean = true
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
            deliver(context, normalized, source, allowBridge)
        } else {
            Handler(Looper.getMainLooper()).post {
                deliver(context, normalized, source, allowBridge)
            }
        }
    }

    private fun deliver(context: Context, code: String, source: String, allowBridge: Boolean) {
        val directCopied = ClipboardWriter.write(context, code)
        val accessibilityCopied = if (directCopied) {
            false
        } else {
            OtpAccessibilityService.instance?.copyToClipboard(code) == true
        }
        val copied = directCopied || accessibilityCopied

        if (copied && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, "Đã copy mã OTP", Toast.LENGTH_SHORT).show()
        }

        if (copied) {
            log("otp_copied source=$source")
            return
        }

        if (!allowBridge || context.packageName == MODULE_PACKAGE) {
            log("otp_copy_failed source=$source")
            return
        }

        val accepted = runCatching {
            val response = context.contentResolver.call(
                Uri.parse("content://$PROVIDER_AUTHORITY"),
                PROVIDER_METHOD_PUBLISH,
                null,
                Bundle().apply {
                    putString(EXTRA_CODE, code)
                    putString(EXTRA_SOURCE, source)
                }
            )
            response?.getBoolean(EXTRA_ACCEPTED) == true
        }.getOrDefault(false)
        log(if (accepted) "otp_relayed source=$source" else "otp_relay_failed source=$source")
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
