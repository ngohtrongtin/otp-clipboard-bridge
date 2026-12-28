package com.otpbridge

import android.app.Notification
import android.os.Bundle

/**
 * Gom TẤT CẢ nội dung text có thể có trong một Notification:
 *  - title / text / bigText / subText / summary / info / conversation title
 *  - InboxStyle (EXTRA_TEXT_LINES)
 *  - MessagingStyle (chỉ tin nhắn mới nhất trong notification hiện tại)
 *  - wearable pages (một số app như Gmail đẩy nội dung dài vào đây)
 *  - quét toàn bộ extras còn lại, kể cả khóa riêng của từng app
 */
object NotificationText {

    private const val MAX_PART_LENGTH = 4000
    private const val MAX_PARTS = 150
    private const val MAX_TOTAL_LENGTH = 6000

    fun extract(notification: Notification): String? {
        val parts = LinkedHashSet<String>()
        val extras = notification.extras ?: return null

        // 1) Các khóa chuẩn.
        add(parts, extras.getCharSequence(Notification.EXTRA_TITLE))
        add(parts, extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
        add(parts, extras.getCharSequence(Notification.EXTRA_TEXT))
        add(parts, extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        add(parts, extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        add(parts, extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
        add(parts, extras.getCharSequence(Notification.EXTRA_INFO_TEXT))
        add(parts, extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE))
        add(parts, notification.tickerText)
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull()?.let { add(parts, it) }

        // 2) Quét toàn bộ extras (kể cả khóa lạ do app tự đặt).
        for (key in extras.keySet()) {
            val lower = key.lowercase()
            if (lower.contains("bitmap") || lower.contains("icon") ||
                lower.contains("intent") || lower.contains("action") ||
                lower.contains("messages") || lower.contains("remote_input_history") ||
                key.equals(Notification.EXTRA_TEXT_LINES, ignoreCase = true)
            ) {
                continue
            }
            runCatching { addDeep(parts, extras.get(key), 0) }
        }

        // Chỉ đọc tin nhắn mới nhất của notification, tránh copy lại OTP cũ trong thread.
        addLatestMessage(parts, extras.getParcelableArray(Notification.EXTRA_MESSAGES))

        // Wearable pages: Gmail có thể đặt nội dung email ở đây.
        runCatching {
            Notification.WearableExtender(notification).pages.forEach { page ->
                val pageExtras = page.extras ?: return@forEach
                add(parts, pageExtras.getCharSequence(Notification.EXTRA_TITLE))
                add(parts, pageExtras.getCharSequence(Notification.EXTRA_TEXT))
                add(parts, pageExtras.getCharSequence(Notification.EXTRA_BIG_TEXT))
                pageExtras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull()?.let { add(parts, it) }
            }
        }

        return if (parts.isEmpty()) null else parts.joinToString("\n")
    }

    /**
     * Dùng API public Notification.MessagingStyle.Message.getMessagesFromBundleArray()
     * thay cho extractMessagingStyleFromNotification() (hàm hidden, không compile được).
     * Bundle tin nhắn nằm trong EXTRA_MESSAGES.
     */
    private fun addLatestMessage(
        parts: LinkedHashSet<String>,
        bundles: Array<out android.os.Parcelable>?
    ) {
        if (bundles == null || bundles.isEmpty()) return
        runCatching {
            val latest = Notification.MessagingStyle.Message
                .getMessagesFromBundleArray(bundles)
                .maxByOrNull { it.timestamp }
                ?: return
            add(parts, latest.text)
            add(parts, latest.sender?.toString())
        }
    }

    private fun addDeep(parts: LinkedHashSet<String>, value: Any?, depth: Int) {
        if (value == null || depth > 4 || parts.size >= MAX_PARTS ||
            parts.sumOf { it.length } >= MAX_TOTAL_LENGTH
        ) return
        when (value) {
            is CharSequence -> add(parts, value)
            is Array<*> -> value.forEach { addDeep(parts, it, depth + 1) }
            is Bundle -> value.keySet().forEach { key ->
                if (!key.contains("bitmap", ignoreCase = true)) {
                    runCatching { addDeep(parts, value.get(key), depth + 1) }
                }
            }
            is Iterable<*> -> value.forEach { addDeep(parts, it, depth + 1) }
            is Number, is Boolean -> Unit
        }
    }

    private fun add(parts: LinkedHashSet<String>, value: CharSequence?) {
        if (value == null || parts.size >= MAX_PARTS) return
        val text = value.toString().trim()
        if (text.isEmpty() || text.length > MAX_PART_LENGTH) return
        if (text.none { it.isLetterOrDigit() }) return
        if (text in parts) return

        val remaining = MAX_TOTAL_LENGTH - parts.sumOf { it.length }
        if (remaining <= 0) return
        parts.add(if (text.length <= remaining) text else text.take(remaining))
    }
}
