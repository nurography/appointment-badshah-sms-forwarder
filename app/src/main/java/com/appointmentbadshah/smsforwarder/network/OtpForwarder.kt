package com.appointmentbadshah.smsforwarder.network

import com.appointmentbadshah.smsforwarder.data.ForwardLogEntry
import com.appointmentbadshah.smsforwarder.data.PrefsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object OtpForwarder {

    private const val RETRY_DELAY_MS = 1_500L
    private const val MAX_ATTEMPTS = 2
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false) // Handled explicitly with 1.5s retry policy
            .build()
    }

    data class ForwardResult(
        val success: Boolean,
        val httpStatus: Int?,
        val detail: String,
        val attempts: Int
    )

    /**
     * Sends the extracted OTP payload via HTTPS POST with 1 automatic retry after 1.5 seconds,
     * and persists the outcome into PrefsManager's recent activity log.
     */
    suspend fun forwardOtp(
        prefsManager: PrefsManager,
        otp: String,
        sender: String,
        receivedAt: Long = System.currentTimeMillis(),
        isTest: Boolean = false
    ): ForwardResult = withContext(Dispatchers.IO) {
        val targetUrl = prefsManager.serverUrl.trim()
        val clientKey = prefsManager.clientKey.trim().uppercase()

        if (clientKey.isBlank()) {
            val detail = "Missing Client Key"
            prefsManager.addLog(
                ForwardLogEntry(
                    otp = otp,
                    sender = sender,
                    timestampMillis = receivedAt,
                    httpStatus = null,
                    success = false,
                    statusDetail = detail,
                    isTest = isTest
                )
            )
            return@withContext ForwardResult(
                success = false,
                httpStatus = null,
                detail = detail,
                attempts = 0
            )
        }

        if (!targetUrl.startsWith("https://") && !targetUrl.startsWith("http://")) {
            val detail = "Invalid Server URL"
            prefsManager.addLog(
                ForwardLogEntry(
                    otp = otp,
                    sender = sender,
                    timestampMillis = receivedAt,
                    httpStatus = null,
                    success = false,
                    statusDetail = detail,
                    isTest = isTest
                )
            )
            return@withContext ForwardResult(
                success = false,
                httpStatus = null,
                detail = detail,
                attempts = 0
            )
        }

        val payloadJson = JSONObject().apply {
            put("clientKey", clientKey)
            put("otp", otp)
            put("sender", sender)
            put("receivedAt", receivedAt)
        }.toString()

        var lastResult = ForwardResult(
            success = false,
            httpStatus = null,
            detail = "Network Error",
            attempts = 0
        )

        for (attempt in 1..MAX_ATTEMPTS) {
            lastResult = executeSinglePost(targetUrl, payloadJson, attempt)
            if (lastResult.success) {
                break
            }
            if (attempt < MAX_ATTEMPTS) {
                delay(RETRY_DELAY_MS)
            }
        }

        val finalDetail = if (lastResult.attempts > 1) {
            "${lastResult.detail} (retry)"
        } else {
            lastResult.detail
        }

        prefsManager.addLog(
            ForwardLogEntry(
                otp = otp,
                sender = sender,
                timestampMillis = receivedAt,
                httpStatus = lastResult.httpStatus,
                success = lastResult.success,
                statusDetail = finalDetail,
                isTest = isTest
            )
        )

        lastResult.copy(detail = finalDetail)
    }

    private fun executeSinglePost(
        url: String,
        payloadJson: String,
        attempt: Int
    ): ForwardResult {
        return try {
            val requestBody = payloadJson.toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                val code = response.code
                if (response.isSuccessful) {
                    ForwardResult(
                        success = true,
                        httpStatus = code,
                        detail = "HTTP $code OK",
                        attempts = attempt
                    )
                } else {
                    ForwardResult(
                        success = false,
                        httpStatus = code,
                        detail = "HTTP $code",
                        attempts = attempt
                    )
                }
            }
        } catch (e: IOException) {
            val message = e.javaClass.simpleName
            ForwardResult(
                success = false,
                httpStatus = null,
                detail = message,
                attempts = attempt
            )
        } catch (e: Exception) {
            val message = e.message?.take(32)?.ifBlank { "Error" } ?: "Error"
            ForwardResult(
                success = false,
                httpStatus = null,
                detail = message,
                attempts = attempt
            )
        }
    }
}
