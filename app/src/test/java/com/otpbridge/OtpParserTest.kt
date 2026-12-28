package com.otpbridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpParserTest {
    @Test
    fun extractsSixDigitGmailCode() {
        assertEquals(
            "739204",
            OtpParser.extract(
                "TikTok verification code is 739204. Do not share it.",
                "com.google.android.gm"
            )
        )
    }

    @Test
    fun extractsGroupedCodeWhenOtpContextIsOnAdjacentLine() {
        assertEquals(
            "482913",
            OtpParser.extract("Verification code\n482 913", "com.google.android.gm")
        )
    }

    @Test
    fun rejectsReferenceNumberEvenWhenOtpTextIsNearby() {
        assertNull(
            OtpParser.extract(
                "OTP request complete\nReference number: 123456",
                "com.google.android.gm"
            )
        )
    }

    @Test
    fun rejectsCommerceOrderNumber() {
        assertNull(
            OtpParser.extract(
                "Đơn hàng 123456 đã giao thành công, tổng 1.299.000đ",
                "com.google.android.gm"
            )
        )
    }

    @Test
    fun rejectsBareCodeFromChatSource() {
        assertNull(OtpParser.extract("123456", "org.telegram.messenger"))
    }

    @Test
    fun rejectsAmbiguousMultipleCodes() {
        assertNull(
            OtpParser.extract(
                "Your verification codes are 123456 and 654321",
                "com.google.android.gm"
            )
        )
    }

    @Test
    fun normalizesUnicodeDigits() {
        assertEquals("123456", OtpParser.extract("رمز التحقق: １２３４５６", "sms"))
    }

    @Test
    fun extractsZaloGroupedCodeWithVietnameseKeyword() {
        assertEquals("482913", OtpParser.extract("Mã xác thực Zalo: 482 913", "com.zing.zalo"))
    }
}
