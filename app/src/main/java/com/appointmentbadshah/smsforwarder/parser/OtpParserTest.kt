package com.appointmentbadshah.smsforwarder.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpParserTest {

    @Test
    fun extractsCommaSeparatedWordSpelledSixDigitOtp() {
        val body = "Your IVAC OTP is One, Two, Three, Four, Five, Six. Do not share."
        val result = OtpParser.extractOtpWithSource(body)

        assertNotNull(result)
        assertEquals("123456", result?.otp)
        assertEquals(OtpParser.MatchSource.WORD_SPELLED, result?.source)
    }

    @Test
    fun extractsHyphenSeparatedLowercaseWordSpelledOtp() {
        val body = "Indian Visa Verification Code: zero-five-nine-two-one-eight."
        val result = OtpParser.extractOtpWithSource(body)

        assertNotNull(result)
        assertEquals("059218", result?.otp)
        assertEquals(OtpParser.MatchSource.WORD_SPELLED, result?.source)
    }

    @Test
    fun mapsOhToZeroInWordSpelledOtp() {
        val body = "IVACBD OTP: Oh One Nine Four Two Eight"
        assertEquals("019428", OtpParser.extractOtp(body))
    }

    @Test
    fun prioritizesSixDigitWordSequenceOverFourDigitWordSequence() {
        val body = "Valid for one two three four minutes. Your OTP is Nine. Eight. Seven. Six. Five. Four."
        assertEquals("987654", OtpParser.extractOtp(body))
    }

    @Test
    fun extractsFourDigitWordSpelledOtpWhenNoSixDigitExists() {
        val body = "Your Webfile login pin is Three, Seven, Zero, Nine."
        assertEquals("3709", OtpParser.extractOtp(body))
    }

    @Test
    fun fallsBackToSixDigitNumericOtp() {
        val body = "Your appointment.ivacbd verification code is 849201 for slot 2026."
        val result = OtpParser.extractOtpWithSource(body)

        assertNotNull(result)
        assertEquals("849201", result?.otp)
        assertEquals(OtpParser.MatchSource.NUMERIC, result?.source)
    }

    @Test
    fun fallsBackToFourDigitNumericOtpWhenNoSixDigitExists() {
        val body = "High Commission of India verification PIN: 7391"
        val result = OtpParser.extractOtpWithSource(body)

        assertNotNull(result)
        assertEquals("7391", result?.otp)
        assertEquals(OtpParser.MatchSource.NUMERIC, result?.source)
    }

    @Test
    fun strictFilterAllowsIvacKeywordsInSenderOrBody() {
        assertTrue(OtpParser.isIvacMessage("IVACBD", "Your code is 112233"))
        assertTrue(OtpParser.isIvacMessage("+8801700000000", "Indian Visa OTP: 445566"))
        assertTrue(OtpParser.isIvacMessage("INFO", "Check appointment.ivacbd portal with 998877"))
        assertTrue(OtpParser.isIvacMessage("NOTIFY", "Webfile confirmation: One Two Three Four Five Six"))
        assertTrue(OtpParser.isIvacMessage("HCI", "High Commission of India OTP 654321"))
    }

    @Test
    fun strictFilterBlocksBankBkashNagadAndPersonalMessages() {
        assertNull(
            OtpParser.parseSms(
                sender = "bKash",
                body = "Your bKash verification code is 482910. Never share it.",
                strictFilter = true
            )
        )
        assertNull(
            OtpParser.parseSms(
                sender = "Nagad",
                body = "Nagad OTP: 551290",
                strictFilter = true
            )
        )
        assertNull(
            OtpParser.parseSms(
                sender = "CityBank",
                body = "Use OTP 774120 to confirm your card transaction.",
                strictFilter = true
            )
        )
        assertFalse(OtpParser.isIvacMessage("+8801812345678", "Send me 5000 taka please"))
    }

    @Test
    fun nonStrictModeExtractsOtpFromAnySender() {
        val result = OtpParser.parseSms(
            sender = "+8801711000000",
            body = "Test OTP: One, Four, Seven, Two, Five, Eight",
            strictFilter = false
        )

        assertNotNull(result)
        assertEquals("147258", result?.otp)
    }
}
