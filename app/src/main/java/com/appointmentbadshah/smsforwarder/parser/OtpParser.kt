package com.appointmentbadshah.smsforwarder.parser

object OtpParser {

    enum class MatchSource {
        WORD_SPELLED,
        NUMERIC,
        SEPARATED_NUMERIC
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

    private val GENERIC_OTP_KEYWORDS = listOf(
        "otp",
        "code",
        "pin",
        "verify",
        "verification",
        "sequence",
        "security",
        "passcode",
        "password",
        "prompted"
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

    // Splits on any non-alphanumeric symbol (underscore, hyphen, comma, dot, space, etc.)
    private val TOKEN_SPLIT_REGEX = Regex("""[^a-zA-Z0-9]+""")

    // Patterns stripped before numeric extraction to prevent false OTP matches
    private val ISO_DATE_REGEX = Regex("""\b(?:19|20)\d{2}[-/]\d{1,2}[-/]\d{1,2}\b""")
    private val FULL_YEAR_DATE_REGEX = Regex("""\b(?:0?[1-9]|[12]\d|3[01])[-/](?:0?[1-9]|1[0-2])[-/](?:19|20)\d{2}\b""")
    private val SLASH_DATE_REGEX = Regex("""\b(?:0?[1-9]|[12]\d|3[01])/(?:0?[1-9]|1[0-2])/\d{2}\b""")
    private val TIME_REGEX = Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b""")
    private val PHONE_GROUPED_REGEX = Regex("""(?:\+?\d{1,3}[\s-]?)?\b\d{4,5}[\s-]\d{6}\b""")
    private val LONG_NUMBER_REGEX = Regex("""(?<!\d)\+?\d{7,15}(?!\d)""")

    // Numeric OTP patterns ordered by highest reliability first
    private val SIX_DIGIT_REGEX = Regex("""(?<!\d)\d{6}(?!\d)""")
    private val SEPARATED_SIX_SINGLE_REGEX = Regex("""(?<!\d)\d(?:[\-\s_.]\d){5}(?!\d)""")
    private val SEPARATED_THREE_THREE_REGEX = Regex("""(?<!\d)\d{3}[\-\s_]\d{3}(?!\d)""")
    private val SEPARATED_TWO_TWO_TWO_REGEX = Regex("""(?<!\d)\d{2}[\-\s_]\d{2}[\-\s_]\d{2}(?!\d)""")
    private val FOUR_TO_FIVE_DIGIT_REGEX = Regex("""(?<!\d)\d{4,5}(?!\d)""")
    private val SEPARATED_FOUR_SINGLE_REGEX = Regex("""(?<!\d)\d(?:[\-\s_.]\d){3}(?!\d)""")
    private val SEPARATED_TWO_TWO_REGEX = Regex("""(?<!\d)\d{2}[\-\s_]\d{2}(?!\d)""")

    /**
     * Checks whether the sender or body contains any IVAC-related keyword (case-insensitive).
     */
    fun isIvacMessage(sender: String, body: String): Boolean {
        val normalizedSender = sender.lowercase()
        val normalizedBody = body.lowercase()
        return IVAC_KEYWORDS.any { keyword ->
            normalizedSender.contains(keyword) || normalizedBody.contains(keyword)
        }
    }

    /**
     * Checks whether the sender or body contains generic OTP/security terminology.
     */
    fun hasOtpKeyword(sender: String, body: String): Boolean {
        val combined = "${sender.lowercase()} ${body.lowercase()}"
        return IVAC_KEYWORDS.any { combined.contains(it) } ||
            GENERIC_OTP_KEYWORDS.any { combined.contains(it) }
    }

    /**
     * Applies the optional strict IVAC filter and extracts the OTP from the message body.
     * Returns null if filtered out or if no valid OTP is found.
     */
    fun parseSms(sender: String, body: String, strictFilter: Boolean): ParseResult? {
        if (strictFilter && !isIvacMessage(sender, body)) {
            return null
        }
        return extractOtpWithSource(body)
    }

    /**
     * Extracts the numeric OTP string from a message body.
     */
    fun extractOtp(body: String): String? {
        return extractOtpWithSource(body)?.otp
    }

    /**
     * Extracts an OTP using strict accuracy priority:
     * 1. Word-spelled OTPs (e.g., One_Zero_Nine_Zero_Five_Eight)
     * 2. Plain 6-digit numeric OTPs (e.g., 340918)
     * 3. Separated/grouped 6-digit OTPs (e.g., 1-2-3-4-5-6, 123-456, 12-34-56)
     * 4. Plain or separated 4-5 digit OTPs
     */
    fun extractOtpWithSource(body: String): ParseResult? {
        if (body.isBlank()) return null

        extractWordSpelledOtp(body)?.let { wordOtp ->
            return ParseResult(otp = wordOtp, source = MatchSource.WORD_SPELLED)
        }

        val sanitized = sanitizeForNumericExtraction(body)

        SIX_DIGIT_REGEX.find(sanitized)?.let { match ->
            return ParseResult(otp = match.value, source = MatchSource.NUMERIC)
        }

        extractSeparatedSixDigitOtp(sanitized)?.let { separatedOtp ->
            return ParseResult(otp = separatedOtp, source = MatchSource.SEPARATED_NUMERIC)
        }

        FOUR_TO_FIVE_DIGIT_REGEX.find(sanitized)?.let { match ->
            return ParseResult(otp = match.value, source = MatchSource.NUMERIC)
        }

        extractSeparatedFourDigitOtp(sanitized)?.let { separatedShortOtp ->
            return ParseResult(otp = separatedShortOtp, source = MatchSource.SEPARATED_NUMERIC)
        }

        return null
    }

    /**
     * Finds consecutive English number words (4 to 6 digits, prioritizing 6 digits)
     * separated by any symbol or whitespace and converts them into a numeric string.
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
            val cleaned = rawToken.lowercase()
            val digit = WORD_TO_DIGIT[cleaned]
            if (digit != null) {
                currentRun.append(digit)
            } else {
                flushRun()
            }
        }
        flushRun()

        if (candidateRuns.isEmpty()) return null

        return candidateRuns.firstOrNull { it.length == 6 }
            ?: candidateRuns.firstOrNull { it.length == 5 }
            ?: candidateRuns.firstOrNull { it.length == 4 }
    }

    /**
     * Extracts plain or separated numeric OTPs after removing dates, times, and phone numbers.
     */
    fun extractNumericOtp(body: String): String? {
        val sanitized = sanitizeForNumericExtraction(body)
        return SIX_DIGIT_REGEX.find(sanitized)?.value
            ?: extractSeparatedSixDigitOtp(sanitized)
            ?: FOUR_TO_FIVE_DIGIT_REGEX.find(sanitized)?.value
            ?: extractSeparatedFourDigitOtp(sanitized)
    }

    private fun sanitizeForNumericExtraction(body: String): String {
        return body
            .replace(ISO_DATE_REGEX, " ")
            .replace(FULL_YEAR_DATE_REGEX, " ")
            .replace(SLASH_DATE_REGEX, " ")
            .replace(TIME_REGEX, " ")
            .replace(PHONE_GROUPED_REGEX, " ")
            .replace(LONG_NUMBER_REGEX, " ")
    }

    private fun extractSeparatedSixDigitOtp(sanitized: String): String? {
        val match = SEPARATED_SIX_SINGLE_REGEX.find(sanitized)
            ?: SEPARATED_THREE_THREE_REGEX.find(sanitized)
            ?: SEPARATED_TWO_TWO_TWO_REGEX.find(sanitized)
        return match?.value?.filter { it.isDigit() }
    }

    private fun extractSeparatedFourDigitOtp(sanitized: String): String? {
        val match = SEPARATED_FOUR_SINGLE_REGEX.find(sanitized)
            ?: SEPARATED_TWO_TWO_REGEX.find(sanitized)
        return match?.value?.filter { it.isDigit() }
    }
}
