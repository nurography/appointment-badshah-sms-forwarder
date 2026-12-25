package com.appointmentbadshah.smsforwarder.parser

object OtpParser {

    enum class MatchSource {
        WORD_SPELLED,
        NUMERIC
    }

    data class ParseResult(
        val otp: String,
        val source: MatchSource
    )

    private val IVAC_KEYWORDS = listOf(
        "ivac",
        "ivacbd",
        "indian visa",
        "appointment.ivacbd",
        "webfile",
        "high commission of india"
    )

    private val WORD_TO_DIGIT = mapOf(
        "zero" to '0',
        "oh" to '0',
        "one" to '1',
        "two" to '2',
        "three" to '3',
        "four" to '4',
        "five" to '5',
        "six" to '6',
        "seven" to '7',
        "eight" to '8',
        "nine" to '9'
    )

    // Splits on whitespace, commas, hyphens, dashes, periods, colons, slashes, and common delimiters
    private val TOKEN_SPLIT_REGEX = Regex("""[\s,\-–—.:;!?/()\[\]{}"'`]+""")

    private val SIX_DIGIT_REGEX = Regex("""\b\d{6}\b""")
    private val FOUR_TO_SIX_DIGIT_REGEX = Regex("""\b\d{4,6}\b""")

    /**
     * Checks whether the SMS sender or body contains any IVAC-related keyword (case-insensitive).
     */
    fun isIvacMessage(sender: String, body: String): Boolean {
        val normalizedSender = sender.lowercase()
        val normalizedBody = body.lowercase()
        return IVAC_KEYWORDS.any { keyword ->
            normalizedSender.contains(keyword) || normalizedBody.contains(keyword)
        }
    }

    /**
     * Applies the optional strict IVAC filter and extracts the OTP from the SMS body.
     * Returns null if filtered out or if no valid OTP is found.
     */
    fun parseSms(sender: String, body: String, strictFilter: Boolean): ParseResult? {
        if (strictFilter && !isIvacMessage(sender, body)) {
            return null
        }
        return extractOtpWithSource(body)
    }

    /**
     * Extracts the numeric OTP string from an SMS body, prioritizing word-spelled OTPs
     * before falling back to standard numeric OTP extraction.
     */
    fun extractOtp(body: String): String? {
        return extractOtpWithSource(body)?.otp
    }

    /**
     * Extracts an OTP along with whether it came from word-spelled or numeric matching.
     */
    fun extractOtpWithSource(body: String): ParseResult? {
        if (body.isBlank()) return null

        extractWordSpelledOtp(body)?.let { wordOtp ->
            return ParseResult(otp = wordOtp, source = MatchSource.WORD_SPELLED)
        }

        extractNumericOtp(body)?.let { numericOtp ->
            return ParseResult(otp = numericOtp, source = MatchSource.NUMERIC)
        }

        return null
    }

    /**
     * Finds consecutive English number words (4 to 6 digits, prioritizing 6 digits)
     * and converts them into a clean numeric string.
     */
    fun extractWordSpelledOtp(body: String): String? {
        val rawTokens = body.split(TOKEN_SPLIT_REGEX).filter { it.isNotEmpty() }
        if (rawTokens.isEmpty()) return null

        val candidateRuns = mutableListOf<String>()
        val currentRun = StringBuilder()

        fun flushRun() {
            if (currentRun.length in 4..6) {
                candidateRuns.add(currentRun.toString())
            }
            currentRun.setLength(0)
        }

        for (rawToken in rawTokens) {
            val cleaned = rawToken.trim { !it.isLetterOrDigit() }.lowercase()
            val digit = WORD_TO_DIGIT[cleaned]
            if (digit != null) {
                currentRun.append(digit)
            } else {
                flushRun()
            }
        }
        flushRun()

        if (candidateRuns.isEmpty()) return null

        // Prioritize 6-digit sequences first, then 5-digit, then 4-digit
        return candidateRuns.firstOrNull { it.length == 6 }
            ?: candidateRuns.firstOrNull { it.length == 5 }
            ?: candidateRuns.firstOrNull { it.length == 4 }
    }

    /**
     * Falls back to standard numeric OTP extraction: 6-digit standalone numbers first,
     * then any 4 to 6 digit standalone number.
     */
    fun extractNumericOtp(body: String): String? {
        SIX_DIGIT_REGEX.find(body)?.let { return it.value }
        FOUR_TO_SIX_DIGIT_REGEX.find(body)?.let { return it.value }
        return null
    }
}
