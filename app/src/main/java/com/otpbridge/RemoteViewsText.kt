package com.otpbridge

import java.util.ArrayDeque

/**
 * Đệm text ngắn hạn từ RemoteViews.
 *
 * Vì sao cần: Gmail (và một số app) dựng notification bằng layout RemoteViews,
 * phần nội dung email có thể chỉ được đưa vào RemoteViews mà không nằm trong
 * extras. Ta bắt các lời gọi setTextViewText()/setCharSequence() rồi ghép vào
 * nội dung notification ngay trước khi parse.
 */
object RemoteViewsText {

    private const val WINDOW_MS = 2000L
    private const val MAX_ENTRIES = 40
    private const val MAX_TEXT_LENGTH = 500

    private data class Entry(val at: Long, val text: String)

    private val entries = ArrayDeque<Entry>()

    fun record(value: CharSequence?) {
        val text = value?.toString()?.trim().orEmpty()
        if (text.length !in 1..MAX_TEXT_LENGTH) return
        if (text.none { it.isLetterOrDigit() }) return

        synchronized(this) {
            val now = System.currentTimeMillis()
            entries.addLast(Entry(now, text))
            while (entries.size > MAX_ENTRIES) entries.removeFirst()
            trim(now)
        }
    }

    fun consumeRecent(): String {
        synchronized(this) {
            val now = System.currentTimeMillis()
            trim(now)
            if (entries.isEmpty()) return ""
            val text = entries.map { it.text }.distinct().joinToString("\n").take(2000)
            entries.clear()
            return text
        }
    }

    private fun trim(now: Long) {
        while (true) {
            val oldest = entries.peekFirst() ?: break
            if (now - oldest.at <= WINDOW_MS) break
            entries.removeFirst()
        }
    }
}
