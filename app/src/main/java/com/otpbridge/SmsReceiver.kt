package com.otpbridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

/**
 * Fallback: bắt SMS OTP trực tiếp bằng permission của module.
 * Đây là đường dự phòng khi không muốn/không thể bật hook cho app Tin nhắn.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        val body = messages.joinToString(" ") { it.displayMessageBody.orEmpty() }.trim()
        if (body.isEmpty()) return

        val code = OtpParser.extract(body) ?: return
        OtpBus.publish(context, code, "sms", allowBridge = false)
    }
}
