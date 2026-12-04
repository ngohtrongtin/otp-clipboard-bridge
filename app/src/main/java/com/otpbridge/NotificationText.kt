package com.otpbridge

import android.app.Notification
import android.os.Bundle

/**
 * Gom TẤT CẢ nội dung text có thể có trong một Notification:
 *  - title / text / bigText / subText / summary / info / conversation title
 *  - InboxStyle (EXTRA_TEXT_LINES)
 *  - MessagingStyle (toàn bộ tin nhắn trong hội thoại)
 *  - historic messages (các tin trước đó)
 *  - wearable pages (một số app như Gmail đẩy nội dung dài vào đây)
 *  - quét toàn bộ extras còn lại, kể cả khóa riêng của từng app
 */
object NotificationText {

    private const val EXTRA_HISTORIC_MESSAGES = "android.messages.historic"
    private const val MAX_PART_LENGTH = 4000
    private const val MAX_PARTS = 150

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
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { add(parts, it) }
        extras.getCharSequenceArray(Notification.EXTRA_REMOTE_INPUT_HISTORY)?.forEach { add(parts, it) }

        // 2) Quét toàn bộ extras (kể cả khóa lạ do app tự đặt).
        for (key in extras.keySet()) {
            val lower = key.lowercase()
            if (lower.contains("bitmap") || lower.contains("icon") ||
                lower.contains("intent") || lower.contains("action")
            ) {
                continue
            }
            runCatching { addDeep(parts, extras.get(key), 0) }
        }

        // 3) MessagingStyle: toàn bộ tin nhắn trong hội thoại.
        addMessageBundles(parts, extras.getParcelableArray(Notification.EXTRA_MESSAGES))

        // 4) Historic messages (Android 9+).
        addMessageBundles(parts, extras.getParcelableArray(EXTRA_HISTORIC_MESSAGES))

        // 5) Wearable pages: Gmail có thể đặt nội dung email ở đây.
        runCatching {
            Notification.WearableExtender(notification).pages.forEach { page ->
                val pageExtras = page.extras ?: return@forEach
                add(parts, pageExtras.getCharSequence(Notification.EXTRA_TITLE))
                add(parts, pageExtras.getCharSequence(Notification.EXTRA_TEXT))
                add(parts, pageExtras.getCharSequence(Notification.EXTRA_BIG_TEXT))
                pageExtras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { add(parts, it) }
            }
        }

        return if (parts.isEmpty()) null else parts.joinToString("\n")
    }

    /**
     * Dùng API public Notification.MessagingStyle.Message.getMessagesFromBundleArray()
     * thay cho extractMessagingStyleFromNotification() (hàm hidden, không compile được).
     * Bundle tin nhắn nằm trong EXTRA_MESSAGES / EXTRA_HISTORIC_MESSAGES.
     */
    private fun addMessageBundles(
        parts: LinkedHashSet<String>,
        bundles: Array<out android.os.Parcelable>?
    ) {
        if (bundles == null || bundles.isEmpty()) return
        runCatching {
            Notification.MessagingStyle.Message.getMessagesFromBundleArray(bundles).forEach { message ->
                add(parts, message.text)
                add(parts, message.sender?.toString())
            }
        }.onFailure {
            // Fallback: đọc trực tiếp key "text"/"sender" nếu cấu trúc Bundle khác phiên bản.
            bundles.forEach { item ->
                if (item is Bundle) {
                    add(parts, item.getCharSequence("text"))
                    add(parts, item.getCharSequence("sender"))
                }
            }
        }
    }

    private fun addDeep(parts: LinkedHashSet<String>, value: Any?, depth: Int) {
        if (value == null || depth > 4 || parts.size >= MAX_PARTS) return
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
        parts.add(text)
    }
}
