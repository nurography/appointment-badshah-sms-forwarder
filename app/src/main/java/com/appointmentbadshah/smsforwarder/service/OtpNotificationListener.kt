package com.appointmentbadshah.smsforwarder.service

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.appointmentbadshah.smsforwarder.data.PrefsManager
import com.appointmentbadshah.smsforwarder.network.OtpForwarder
import com.appointmentbadshah.smsforwarder.parser.OtpParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OtpNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return

        val appContext = applicationContext
        val packageName = sbn.packageName ?: return

        // Never inspect our own foreground service notification or core system UI
        if (packageName == appContext.packageName || packageName in IGNORED_PACKAGES) {
            return
        }

        val notification = sbn.notification ?: return
        val flags = notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_GROUP_SUMMARY) != 0
        ) {
            return
        }

        val prefsManager = PrefsManager(appContext)
        if (!prefsManager.isListening || !prefsManager.catchNotifications) {
            return
        }

        val extras = notification.extras ?: return
        val extracted = extractNotificationContent(extras)
        if (extracted.body.isBlank()) {
            return
        }

        val sourceCategory = classifyPackage(packageName)
        val senderLabel = buildSenderLabel(sourceCategory, extracted.title, packageName)
        val strictFilter = prefsManager.strictIvacFilter

        val parseResult = OtpParser.parseSms(
            sender = senderLabel,
            body = extracted.body,
            strictFilter = strictFilter
        ) ?: return

        // When Strict IVAC Filter is OFF:
        // - Priority messaging apps (SMS, WhatsApp, Mail, Chat) allow plain OTPs with no keywords
        // - Other non-messaging apps require an OTP keyword or a 6-digit code to avoid false triggers
        if (!strictFilter && sourceCategory == SourceCategory.OTHER) {
            val isSixDigit = parseResult.otp.length == 6
            val hasKeyword = OtpParser.hasOtpKeyword(senderLabel, extracted.body)
            if (!isSixDigit && !hasKeyword) {
                return
            }
        }

        val receivedAt = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        Log.d(
            TAG,
            "Notification OTP matched (${parseResult.source}) from $senderLabel [pkg=$packageName]"
        )

        listenerScope.launch {
            try {
                val result = OtpForwarder.forwardOtp(
                    prefsManager = prefsManager,
                    otp = parseResult.otp,
                    sender = senderLabel,
                    receivedAt = receivedAt,
                    isTest = false
                )
                Log.d(
                    TAG,
                    "Notification forward finished: success=${result.success}, skipped=${result.skippedDuplicate}, detail=${result.detail}"
                )
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error while forwarding notification OTP", e)
            }
        }
    }

    private data class NotificationContent(
        val title: String,
        val body: String
    )

    /**
     * Extracts the newest message text first (important for stacked WhatsApp/Mail chats)
     * and falls back to BigText, TextLines, and standard Text.
     */
    private fun extractNotificationContent(extras: Bundle): NotificationContent {
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()

        // 1. MessagingStyle latest message (WhatsApp, Google Messages, Telegram, etc.)
        val latestMessagingText = extractLatestMessagingStyleText(extras)
        if (!latestMessagingText.isNullOrBlank()) {
            return NotificationContent(title = title, body = latestMessagingText)
        }

        // 2. InboxStyle lines (take the newest line first)
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
        if (!textLines.isNullOrEmpty()) {
            val newestLine = textLines.lastOrNull()?.toString()?.trim().orEmpty()
            if (newestLine.isNotBlank()) {
                return NotificationContent(title = title, body = newestLine)
            }
        }

        // 3. Standard BigText / Text fallback
        val combinedBody = buildList {
            if (bigText.isNotBlank()) add(bigText)
            if (normalText.isNotBlank() && normalText != bigText) add(normalText)
            if (subText.isNotBlank()) add(subText)
        }.joinToString(" ")

        return NotificationContent(title = title, body = combinedBody)
    }

    private fun extractLatestMessagingStyleText(extras: Bundle): String? {
        return try {
            val rawMessages = extras.get(Notification.EXTRA_MESSAGES) as? Array<*> ?: return null
            for (index in rawMessages.indices.reversed()) {
                val bundle = rawMessages[index] as? Bundle ?: continue
                val msgText = bundle.getCharSequence("text")?.toString()?.trim()
                if (!msgText.isNullOrBlank()) {
                    return msgText
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private enum class SourceCategory(val prefix: String) {
        SMS("SMS"),
        WHATSAPP("WhatsApp"),
        MAIL("Mail"),
        CHAT("Chat"),
        OTHER("Notif")
    }

    private fun classifyPackage(pkg: String): SourceCategory {
        val lower = pkg.lowercase()
        return when {
            lower in WHATSAPP_PACKAGES -> SourceCategory.WHATSAPP
            lower in SMS_PACKAGES || lower.contains("mms") || lower.contains("messaging") -> SourceCategory.SMS
            lower in MAIL_PACKAGES || lower.contains("mail") -> SourceCategory.MAIL
            lower in CHAT_PACKAGES -> SourceCategory.CHAT
            else -> SourceCategory.OTHER
        }
    }

    private fun buildSenderLabel(category: SourceCategory, title: String, pkg: String): String {
        val cleanTitle = title.ifBlank { pkg.substringAfterLast('.') }
        return "${category.prefix}: $cleanTitle".take(42)
    }

    companion object {
        private const val TAG = "OtpNotificationListener"
        private val listenerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val IGNORED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.providers.downloads",
            "com.android.vending",
            "com.google.android.gms"
        )

        private val WHATSAPP_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b"
        )

        private val SMS_PACKAGES = setOf(
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.android.mms",
            "com.oneplus.mms",
            "com.miui.mms",
            "com.sonyericsson.conversations",
            "com.truecaller"
        )

        private val MAIL_PACKAGES = setOf(
            "com.google.android.gm",
            "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail",
            "ch.protonmail.android",
            "com.samsung.android.email.provider",
            "com.fsck.k9",
            "me.bluemail.mail"
        )

        private val CHAT_PACKAGES = setOf(
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "com.facebook.orca",
            "com.viber.voip",
            "org.thoughtcrime.securesms"
        )
    }
}
