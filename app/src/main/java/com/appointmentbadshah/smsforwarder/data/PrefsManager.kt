package com.appointmentbadshah.smsforwarder.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class ForwardLogEntry(
    val otp: String,
    val sender: String,
    val timestampMillis: Long,
    val httpStatus: Int?,
    val success: Boolean,
    val statusDetail: String,
    val isTest: Boolean = false
)

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    init {
        syncFlows()
    }

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL)?.trim().orEmpty()
            .ifBlank { DEFAULT_SERVER_URL }
        set(value) {
            prefs.edit().putString(KEY_SERVER_URL, value.trim()).apply()
        }

    var clientKey: String
        get() = prefs.getString(KEY_CLIENT_KEY, "").orEmpty()
        set(value) {
            val normalized = value.trim().uppercase()
            prefs.edit().putString(KEY_CLIENT_KEY, normalized).apply()
        }

    var strictIvacFilter: Boolean
        get() = prefs.getBoolean(KEY_STRICT_FILTER, true)
        set(value) {
            prefs.edit().putBoolean(KEY_STRICT_FILTER, value).apply()
        }

    var catchNotifications: Boolean
        get() = prefs.getBoolean(KEY_CATCH_NOTIFICATIONS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_CATCH_NOTIFICATIONS, value).apply()
        }

    var isListening: Boolean
        get() = prefs.getBoolean(KEY_IS_LISTENING, false)
        set(value) {
            prefs.edit().putBoolean(KEY_IS_LISTENING, value).apply()
            _listeningFlow.value = value
        }

    var maskLogs: Boolean
        get() = prefs.getBoolean(KEY_MASK_LOGS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MASK_LOGS, value).apply()
        }

    fun getLogs(): List<ForwardLogEntry> {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        return parseLogsJson(raw)
    }

    fun addLog(entry: ForwardLogEntry) {
        synchronized(logLock) {
            val updated = buildList {
                add(entry)
                addAll(getLogs())
            }.take(MAX_LOG_COUNT)

            val jsonArray = JSONArray()
            updated.forEach { item ->
                val obj = JSONObject().apply {
                    put("otp", item.otp)
                    put("sender", item.sender)
                    put("timestampMillis", item.timestampMillis)
                    if (item.httpStatus != null) {
                        put("httpStatus", item.httpStatus)
                    } else {
                        put("httpStatus", JSONObject.NULL)
                    }
                    put("success", item.success)
                    put("statusDetail", item.statusDetail)
                    put("isTest", item.isTest)
                }
                jsonArray.put(obj)
            }

            prefs.edit().putString(KEY_LOGS, jsonArray.toString()).apply()
            _logsFlow.value = updated
        }
    }

    fun clearLogs() {
        synchronized(logLock) {
            prefs.edit().remove(KEY_LOGS).apply()
            _logsFlow.value = emptyList()
        }
    }

    fun syncFlows() {
        _listeningFlow.value = isListening
        _logsFlow.value = getLogs()
    }

    private fun parseLogsJson(raw: String): List<ForwardLogEntry> {
        return try {
            val array = JSONArray(raw)
            val result = ArrayList<ForwardLogEntry>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val statusCode = if (obj.isNull("httpStatus")) null else obj.optInt("httpStatus")
                result.add(
                    ForwardLogEntry(
                        otp = obj.optString("otp", ""),
                        sender = obj.optString("sender", "Unknown"),
                        timestampMillis = obj.optLong("timestampMillis", 0L),
                        httpStatus = statusCode,
                        success = obj.optBoolean("success", false),
                        statusDetail = obj.optString("statusDetail", ""),
                        isTest = obj.optBoolean("isTest", false)
                    )
                )
            }
            result.take(MAX_LOG_COUNT)
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val DEFAULT_SERVER_URL =
            "https://bappointment-badshah-api.mdfarhadbadshah7.workers.dev/otp/push"

        private const val PREFS_NAME = "appointment_badshah_sms_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_CLIENT_KEY = "client_key"
        private const val KEY_STRICT_FILTER = "strict_ivac_filter"
        private const val KEY_CATCH_NOTIFICATIONS = "catch_notifications"
        private const val KEY_IS_LISTENING = "is_listening"
        private const val KEY_MASK_LOGS = "mask_logs"
        private const val KEY_LOGS = "recent_forward_logs"
        private const val MAX_LOG_COUNT = 5

        private val logLock = Any()

        private val _logsFlow = MutableStateFlow<List<ForwardLogEntry>>(emptyList())
        val logsFlow: StateFlow<List<ForwardLogEntry>> = _logsFlow.asStateFlow()

        private val _listeningFlow = MutableStateFlow(false)
        val listeningFlow: StateFlow<Boolean> = _listeningFlow.asStateFlow()
    }
}
