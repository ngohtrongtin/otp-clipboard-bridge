package com.otpbridge

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log

object ClipboardWriter {
    private const val TAG = "OtpBridge"
    private const val LABEL = "otp-bridge"

    fun write(context: Context, text: String): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(LABEL, text))
            true
        }.getOrElse { t ->
            Log.w(TAG, "Ghi clipboard thất bại: ${t.message}")
            false
        }
    }
}
