package com.otpbridge

/**
 * Trích mã OTP từ nội dung thông báo / tin nhắn.
 *
 * Chiến lược:
 *  - Ưu tiên các dòng có từ khóa OTP.
 *  - Hỗ trợ mã liền (123456) và mã có khoảng trắng/gạch (123 456, 123-456).
 *  - Lọc link, số điện thoại, mã toàn số giống nhau, mã tăng/giảm dần.
 *  - Ưu tiên mã 6 số.
 */
object OtpParser {

    private val codeRegex = Regex("(?<![A-Za-z0-9])([A-Za-z0-9]{4,12})(?![A-Za-z0-9])")

    /** Mã bị tách nhóm, ví dụ "123 456" hoặc "12-34-56". */
    private val spacedCodeRegex = Regex("(?<!\\d)(\\d{2,4})[ -](\\d{2,4})(?!\\d)")

    /** Mã tách 3 nhóm, ví dụ "48-29-13" hoặc "482 913 22". */
    private val spacedCode3Regex =
        Regex("(?<!\\d)(\\d{2,4})[ -](\\d{2,4})[ -](\\d{2,4})(?!\\d)")

    // (?iu) = CASE_INSENSITIVE + UNICODE_CASE, để "MÃ XÁC THỰC" khớp "mã xác thực".
    private val keywordRegex = Regex(
        "(?iu)(otp|one.?time|\\bcode\\b|mã|ma\\s*xac|xác\\s*thực|verification|verify|" +
            "\\bpin\\b|passcode|mật\\s*mã|验证码|認証|رمز|كود)"
    )

    private val noiseRegex = Regex(
        "(https?://|www\\.|@|\\+84|\\+\\d{1,3}[\\s.-]?\\d{2,}|\\b\\d{2,3}[\\s.-]\\d{3}[\\s.-]\\d{3,4}\\b)",
        RegexOption.IGNORE_CASE
    )

    /** Số kiểu 1.299.000 hoặc 1,299,000 (giá tiền) — không phải OTP. */
    private val thousandsRegex = Regex("\\d{1,3}(?:[.,]\\d{3})+")

    fun extract(raw: String): String? {
        if (raw.isBlank() || raw.length > 4000) return null

        val text = normalizeDigits(raw)
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        // Dòng có từ khóa được xét trước; nếu không có thì xét tất cả.
        val keywordLines = lines.filter { keywordRegex.containsMatchIn(it) }
        val pools = if (keywordLines.isNotEmpty()) keywordLines else lines

        val candidates = LinkedHashSet<String>()
        for (line in pools) {
            val hasKeyword = keywordRegex.containsMatchIn(line)
            if (!hasKeyword && (noiseRegex.containsMatchIn(line) || thousandsRegex.containsMatchIn(line))) {
                continue
            }

            // Mã liền: 123456
            codeRegex.findAll(line).forEach { match ->
                val candidate = match.groupValues[1]
                // Mã 4 số thuần lẫn trong câu dài mà không có từ khóa dễ là năm/giá/số trang.
                val weakFourDigit = candidate.length == 4 &&
                    candidate.all { it.isDigit() } &&
                    !hasKeyword && line.length > 12
                if (!weakFourDigit && isPlausible(candidate)) candidates.add(candidate)
            }

            // Mã tách nhóm: 123 456 -> 123456 (chỉ xét ở dòng có từ khóa để đỡ nhầm)
            if (hasKeyword) {
                spacedCode3Regex.findAll(line).forEach { match ->
                    val candidate = match.groupValues[1] + match.groupValues[2] + match.groupValues[3]
                    if (isPlausible(candidate)) candidates.add(candidate)
                }
                spacedCodeRegex.findAll(line).forEach { match ->
                    val candidate = match.groupValues[1] + match.groupValues[2]
                    if (isPlausible(candidate)) candidates.add(candidate)
                }
            }
        }

        if (candidates.isEmpty()) return null
        return candidates.maxWithOrNull(compareBy<String> { score(it, text) })
    }

    /** Chuyển số Unicode (Ả Rập, Devanagari, fullwidth...) về 0-9. */
    private fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val digit = Character.digit(ch, 10)
            if (digit >= 0) sb.append(digit) else sb.append(ch)
        }
        return sb.toString()
    }

    private fun isPlausible(code: String): Boolean {
        if (code.length !in 4..8) return false
        if (code.none { it.isDigit() }) return false
        if (code.all { it == code[0] }) return false
        if (isSequentialDigits(code)) return false
        return true
    }

    private fun isSequentialDigits(value: String): Boolean {
        if (value.length < 4 || value.any { !it.isDigit() }) return false
        val digits = value.map { it - '0' }
        return digits.zipWithNext().all { (a, b) -> kotlin.math.abs(b - a) == 1 }
    }

    private fun score(code: String, fullText: String): Int {
        var value = when (code.length) {
            6 -> 30
            in 4..8 -> 10
            else -> 0
        }
        if (code.all { it.isDigit() }) value += 10

        // Cộng điểm nếu từ khóa OTP nằm gần mã (ưu tiên mã đứng cạnh "code/mã/OTP").
        val index = fullText.indexOf(code)
        if (index >= 0) {
            val start = (index - 40).coerceAtLeast(0)
            val end = (index + code.length + 40).coerceAtMost(fullText.length)
            if (keywordRegex.containsMatchIn(fullText.substring(start, end))) value += 40
        } else if (keywordRegex.containsMatchIn(fullText)) {
            value += 5
        }
        return value
    }
}
