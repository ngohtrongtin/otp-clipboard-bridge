package com.otpbridge

/**
 * Trích mã OTP từ nội dung thông báo / tin nhắn.
 *
 * Điểm khác biệt so với bản cũ:
 *  - Quét TOÀN BỘ nội dung (mọi dòng), không chỉ dòng có từ khóa.
 *  - Chấm điểm từng mã theo ngữ cảnh: từ khóa OTP, tên dịch vụ, định dạng mã,
 *    và trừ điểm mạnh khi gần các từ như đơn hàng/giá/khuyến mãi/giao dịch…
 *  - Chỉ trả về mã khi điểm vượt ngưỡng, nên tin nhắn thường không bị copy nhầm.
 */
object OtpParser {

    private data class Candidate(
        val code: String,
        val index: Int,
        val lineIndex: Int,
        val line: String,
        val fromGrouped: Boolean
    )

    private data class ScoredCandidate(
        val candidate: Candidate,
        val score: Int,
        val strongContext: Boolean
    )

    /** Mã liền: 123456, G-482913, A1B2C3… */
    private val contiguousRegex =
        Regex("(?<![\\p{L}\\p{N}])([A-Za-z0-9]{4,10})(?![\\p{L}\\p{N}])")

    /** Mã tách 3 nhóm: 48-29-13, 482 913 220. */
    private val grouped3Regex =
        Regex("(?<!\\d)(\\d{2,4})[ -](\\d{2,4})[ -](\\d{2,4})(?!\\d)")

    /** Mã tách 2 nhóm: 482 913, 12-34-56. */
    private val grouped2Regex =
        Regex("(?<!\\d)(\\d{2,4})[ -](\\d{2,4})(?!\\d)")

    // Từ khóa rất mạnh: gần như chắc chắn là OTP.
    private val strongKeywordRegex = Regex(
        "(?iu)(" +
            "otp|one[\\s-]?time(?:\\s*(?:password|passcode|code|pin|number))?|" +
            "verification(?:\\s*(?:code|pin|number))?|verify\\s*code|" +
            "security\\s*code|authentication\\s*code|confirmation\\s*code|" +
            "login\\s*code|sign[\\s-]?in\\s*code|access\\s*code|passcode|" +
            "\\bpin\\b|2fa|two[\\s-]?factor|" +
            "(?:whatsapp|telegram|google|facebook|instagram|tiktok|zalo|apple|microsoft|" +
            "shopee|lazada|grab|binance|coinbase|twitter)\\s*(?:code|otp|pin|verification)|" +
            "do\\s*not\\s*share|don'?t\\s*share|never\\s*share|" +
            "không\\s*chia\\s*sẻ|khong\\s*chia\\s*se|" +
            "mã\\s*(?:otp|xác\\s*(?:thực|minh|nhận)|xac\\s*(?:thuc|minh|nhan)|" +
            "đăng\\s*nhập|dang\\s*nhap|kích\\s*hoạt|kich\\s*hoat|bảo\\s*mật|bao\\s*mat|" +
            "một\\s*lần|mot\\s*lan)|" +
            "ma\\s*(?:otp|xac\\s*(?:thuc|minh|nhan)|dang\\s*nhap|kich\\s*hoat|bao\\s*mat)|" +
            "xác\\s*thực|xac\\s*thuc|xác\\s*minh|xac\\s*minh|mật\\s*mã|mat\\s*khau|" +
            "验证码|認証|رمز|كود" +
        ")"
    )

    // Từ khóa trung bình: có thể là OTP nhưng cũng có thể là tin thường.
    private val mediumKeywordRegex = Regex(
        "(?iu)(\\bcode\\b|\\bmã\\b|\\bma\\b|verify|verification|" +
            "xác\\s*nhận|xac\\s*nhan|confirm|kích\\s*hoạt|kich\\s*hoat|" +
            "đăng\\s*nhập|dang\\s*nhap|login|sign[\\s-]?in|security|" +
            "bảo\\s*mật|bao\\s*mat|reset|khôi\\s*phục|khoi\\s*phuc|" +
            "password|mật\\s*khẩu|mat\\s*khau|tài\\s*khoản|tai\\s*khoan|" +
            "activate|authentication|authenticate)"
    )

    // Từ khóa làm GIẢM điểm: rất dễ là mã đơn hàng / giá / khuyến mãi / giao dịch.
    private val negativeRegex = Regex(
        "(?iu)(order|đơn\\s*hàng|don\\s*hang|tracking|vận\\s*đơn|van\\s*don|" +
            "coupon|voucher|discount|promo|exclusive|offer|deal|sale|" +
            "giảm\\s*giá|giam\\s*gia|khuyến\\s*mãi|khuyen\\s*mai|" +
            "ưu\\s*đãi|uu\\s*dai|quà\\s*tặng|qua\\s*tang|" +
            "price|giá|\\bvnd\\b|₫|\\busd\\b|\\$|%|" +
            "số\\s*dư|so\\s*du|balance|số\\s*tài\\s*khoản|so\\s*tai\\s*khoan|" +
            "account\\s*(?:number|no)|hợp\\s*đồng|hop\\s*dong|" +
            "hóa\\s*đơn|hoa\\s*don|invoice|receipt|biên\\s*lai|bien\\s*lai|" +
            "ticket|booking|reservation|mã\\s*vé|ma\\s*ve|đặt\\s*chỗ|dat\\s*cho|" +
            "mã\\s*(?:đơn|vận|giảm|khuyến|dự\\s*thầu|bưu)|" +
            "ma\\s*(?:don|van|giam|khuyen|du|buu)|" +
            "bưu\\s*phẩm|buu\\s*pham|package|parcel|shipment|delivery|" +
            "giao\\s*hàng|giao\\s*hang|pickup|nhận\\s*hàng|nhan\\s*hang|" +
            "reference(?:\\s*(?:number|no|id))?|\\bref\\b|" +
            "case\\s*(?:number|no|id)|request\\s*(?:number|no|id)|" +
            "transaction(?:\\s*(?:id|number|no))?|giao\\s*dịch|giao\\s*dich|" +
            "points|điểm|diem|reward|phần\\s*thưởng|phan\\s*thuong|" +
            "subscribe|unsubscribe|newsletter)"
    )

    private val noiseRegex = Regex(
        "(?i)(https?://|www\\.|\\b[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}\\b|" +
            "\\+\\d{1,3}[\\s.-]?\\d{2,}|\\b0\\d{9,10}\\b|" +
            "\\b\\d{2,3}[\\s.-]\\d{3}[\\s.-]\\d{3,4}\\b)"
    )

    private val providerRegex = Regex(
        "(?iu)(google|facebook|tiktok|zalo|whatsapp|telegram|instagram|apple|microsoft|" +
            "shopee|lazada|grab|binance|coinbase|twitter|bank|" +
            "ngân\\s*hàng|ngan\\s*hang|vietcombank|techcombank|mbbank|bidv|" +
            "vietinbank|tpbank|sacombank|vpbank|acb)"
    )

    fun extract(raw: String, sourcePackage: String? = null): String? {
        if (raw.isBlank()) return null

        val text = normalizeDigits(raw).take(6000)
        if (text.isBlank()) return null

        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val compact = text.trim().length <= 24
        val candidates = ArrayList<Candidate>()

        for ((lineIndex, line) in lines.withIndex()) {
            fun consider(code: String, index: Int, fromGrouped: Boolean) {
                if (!isPlausible(code)) return
                candidates.add(Candidate(code, index, lineIndex, line, fromGrouped))
            }

            // Mã liền.
            contiguousRegex.findAll(line).forEach { match ->
                consider(match.groupValues[1], match.range.first, false)
            }

            // Chỉ lấy nhóm 2 phần khi không có mẫu 3 phần để tránh ứng viên chồng lấn.
            val grouped3 = grouped3Regex.findAll(line).toList()
            if (grouped3.isNotEmpty()) {
                grouped3.forEach { match ->
                    consider(
                        match.groupValues[1] + match.groupValues[2] + match.groupValues[3],
                        match.range.first,
                        true
                    )
                }
            } else {
                grouped2Regex.findAll(line).forEach { match ->
                    consider(
                        match.groupValues[1] + match.groupValues[2],
                        match.range.first,
                        true
                    )
                }
            }
        }

        if (candidates.isEmpty()) return null

        // Chỉ ghép tín hiệu giữa các dòng khi toàn notification có đúng một mã khác nhau.
        // Khi có nhiều mã, mỗi mã phải tự có ngữ cảnh đủ rõ trên dòng của nó.
        val allowAdjacentContext = candidates.map { it.code }.distinct().size == 1
        val scored = candidates.map { candidate ->
            val radius = 80
            val localStart = (candidate.index - radius).coerceAtLeast(0)
            val localEnd = (candidate.index + candidate.code.length + radius).coerceAtMost(candidate.line.length)
            val localContext = candidate.line.substring(localStart, localEnd)
            val nearbyContext = if (allowAdjacentContext) {
                val before = lines.getOrNull(candidate.lineIndex - 1).orEmpty().takeLast(radius)
                val after = lines.getOrNull(candidate.lineIndex + 1).orEmpty().take(radius)
                "$before\n$localContext\n$after"
            } else {
                localContext
            }

            val lineStrong = strongKeywordRegex.containsMatchIn(localContext)
            val lineMedium = mediumKeywordRegex.containsMatchIn(localContext)
            val nearbyStrong = !lineStrong && allowAdjacentContext &&
                strongKeywordRegex.containsMatchIn(nearbyContext)
            val nearbyMedium = !lineStrong && !lineMedium && allowAdjacentContext &&
                mediumKeywordRegex.containsMatchIn(nearbyContext)
            val value = score(
                candidate = candidate,
                lineStrong = lineStrong,
                lineMedium = lineMedium,
                nearbyStrong = nearbyStrong,
                nearbyMedium = nearbyMedium,
                lineNegative = negativeRegex.containsMatchIn(localContext),
                lineNoise = noiseRegex.containsMatchIn(localContext),
                providerLocal = providerRegex.containsMatchIn(localContext),
                providerNearby = allowAdjacentContext && providerRegex.containsMatchIn(nearbyContext),
                compact = compact
            )
            ScoredCandidate(candidate, value, lineStrong || nearbyStrong)
        }

        val best = scored.maxByOrNull { it.score } ?: return null
        val threshold = thresholdFor(sourcePackage, best.strongContext)
        if (best.score < threshold) return null

        // Do not guess when two different values have nearly the same confidence.
        val ambiguous = scored.any {
            it.candidate.code != best.candidate.code &&
                it.score >= threshold && best.score - it.score < 8
        }
        return if (ambiguous) null else best.candidate.code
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
        return true
    }

    private fun isSequentialDigits(value: String): Boolean {
        if (value.length < 4 || value.any { !it.isDigit() }) return false
        val digits = value.map { it - '0' }
        return digits.zipWithNext().all { (a, b) -> kotlin.math.abs(b - a) == 1 }
    }

    private fun score(
        candidate: Candidate,
        lineStrong: Boolean,
        lineMedium: Boolean,
        nearbyStrong: Boolean,
        nearbyMedium: Boolean,
        lineNegative: Boolean,
        lineNoise: Boolean,
        providerLocal: Boolean,
        providerNearby: Boolean,
        compact: Boolean
    ): Int {
        val code = candidate.code
        var value = when {
            code.length == 6 && code.all { it.isDigit() } -> 34
            code.length == 6 -> 32
            code.length == 7 || code.length == 8 -> 24
            code.length == 5 -> 22
            code.length == 4 && code.all { it.isDigit() } -> 12
            else -> 14
        }

        if (code.any { it.isLetter() } && code.any { it.isDigit() }) value += 6
        if (candidate.fromGrouped) value += 4

        if (code.all { it.isDigit() }) {
            // Dãy tăng/giảm liên tiếp: chỉ chấp nhận khi có từ khóa OTP mạnh.
            if (isSequentialDigits(code) && !lineStrong) value -= 35
            // 1900..2099: gần như chắc chắn là năm nếu không có từ khóa mạnh.
            if (code.length == 4 && code.toInt() in 1900..2099 && !lineStrong) value -= 30
        }

        if (lineStrong) {
            value += 60
        } else if (lineMedium) {
            value += 18
        } else if (nearbyStrong) {
            value += 15
        } else if (nearbyMedium) {
            value += 14
        }

        if (lineNegative) value -= 40
        if (lineNoise) value -= 30
        if (providerLocal) {
            value += 10
        } else if (providerNearby) {
            value += 6
        }

        // Mã 4 số: chấp nhận nếu có từ khóa OTP/code; nếu hoàn toàn không có thì trừ mạnh.
        if (code.length == 4 && code.all { it.isDigit() } && !lineStrong) {
            if (lineMedium || nearbyMedium) {
                value += 16
            } else {
                value -= 25
            }
        }

        // Tin rất ngắn, gần như chỉ có mỗi mã.
        if (compact) value += if (lineStrong) 5 else 12

        return value
    }

    private fun thresholdFor(sourcePackage: String?, strongContext: Boolean): Int {
        val pkg = sourcePackage.orEmpty()
        return when {
            // Chat cá nhân: chỉ nhận khi có tín hiệu OTP rõ ràng.
            pkg.contains("telegram") || pkg.contains("whatsapp") || pkg == "com.zing.zalo" ->
                if (strongContext) 45 else 60
            // Gmail thường chỉ có tiêu đề + snippet ngắn.
            pkg == "com.google.android.gm" -> 42
            // SMS / app tin nhắn hệ thống: ưu tiên bắt được mã.
            pkg == "sms" || pkg.contains("messaging") || pkg == "com.android.mms" -> 35
            else -> 42
        }
    }
}
