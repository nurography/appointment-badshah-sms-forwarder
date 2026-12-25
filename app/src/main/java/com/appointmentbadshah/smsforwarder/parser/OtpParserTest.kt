package com.appointmentbadshah.smsforwarder.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpParserTest {

    @Test
    fun extractsUnderscoreSeparatedIvacWordSpelledOtps() {
        val body1 = "(IVACBD) For security, type the following sequence when prompted Three_Four_Zero_Nine_One_Eight ."
        val body2 = "(IVACBD) For security, type the following sequence when prompted One_Zero_Nine_Zero_Five_Eight ."

        val result1 = OtpParser.parseSms("IVACBD", body1, strictFilter = true)
        val result2 = OtpParser.parseSms("IVACBD", body2, strictFilter = true)

        assertNotNull(result1)
        assertEquals("340918", result1?.otp)
        assertEquals(OtpParser.MatchSource.WORD_SPELLED, result1?.source)

        assertNotNull(result2)
        assertEquals("109058", result2?.otp)
        assertEquals(OtpParser.MatchSource.WORD_SPELLED, result2?.source)
    }

    @Test
    fun extractsPlainNumericIvacOtp() {
        val body = "(IVACBD) For security, type the following sequence when prompted 340918"
        val result = OtpParser.parseSms("IVACBD", body, strictFilter = true)

        assertNotNull(result)
        assertEquals("340918", result?.otp)
        assertEquals(OtpParser.MatchSource.NUMERIC, result?.source)
    }

    @Test
    fun extractsSeparatedAndGroupedNumericOtps() {
        assertEquals("123456", OtpParser.extractOtp("Your IVAC code is 1-2-3-4-5-6"))
        assertEquals("123456", OtpParser.extractOtp("Verification sequence: 123-456"))
        assertEquals("123456", OtpParser.extractOtp("Code: 123 456"))
        assertEquals("123456", OtpParser.extractOtp("Code: 12-34-56"))
        assertEquals("123456", OtpParser.extractOtp("Code: 1_2_3_4_5_6"))
    }

    @Test
    fun extractsPlainOtpWithoutKeywordsWhenStrictFilterIsOff() {
        val result = OtpParser.parseSms(
            sender = "WhatsApp: Friend",
            body = "123456",
            strictFilter = false
        )

        assertNotNull(result)
        assertEquals("123456", result?.otp)
    }

    @Test
    fun ignoresDatesTimesAndPhoneNumbers() {
        val body = "Call 01712-345678 on 25-12-2026 at 19:09. Ref +8801712345678. IVAC code: 592814"
        assertEquals("592814", OtpParser.extractOtp(body))

        val noOtpBody = "Meeting on 25-12-2026 at 19:09. Call 01712-345678."
        assertNull(OtpParser.extractOtp(noOtpBody))
    }

    @Test
    fun mapsOhToZeroAndCommaOrHyphenWordOtps() {
        assertEquals("019428", OtpParser.extractOtp("IVACBD OTP: Oh One Nine Four Two Eight"))
        assertEquals("059218", OtpParser.extractOtp("Indian Visa Code: zero-five-nine-two-one-eight."))
        assertEquals("123456", OtpParser.extractOtp("Your IVAC OTP is One, Two, Three, Four, Five, Six."))
    }

    @Test
    fun strictFilterBlocksNonIvacMessages() {
        assertNull(
            OtpParser.parseSms(
                sender = "bKash",
                body = "Your bKash verification code is 482910.",
                strictFilter = true
            )
        )
        assertFalse(OtpParser.isIvacMessage("+8801812345678", "Send me 5000 taka please"))
        assertTrue(OtpParser.isIvacMessage("WhatsApp", "(IVACBD) sequence One_Zero_Nine_Zero_Five_Eight"))
    }
}
