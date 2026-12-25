package com.appointmentbadshah.smsforwarder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.appointmentbadshah.smsforwarder.data.PrefsManager
import com.appointmentbadshah.smsforwarder.network.OtpForwarder
import com.appointmentbadshah.smsforwarder.parser.OtpParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            return
        }

        val appContext = context.applicationContext
        val prefsManager = PrefsManager(appContext)
        if (!prefsManager.isListening) {
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) {
            return
        }

        // Merge multipart SMS segments grouped by sender address
        val groupedBodies = LinkedHashMap<String, StringBuilder>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress
                ?.takeIf { it.isNotBlank() }
                ?: sms.originatingAddress?.takeIf { it.isNotBlank() }
                ?: "Unknown"
            val bodyPart = sms.displayMessageBody ?: sms.messageBody ?: ""
            groupedBodies.getOrPut(sender) { StringBuilder() }.append(bodyPart)
        }

        val strictFilter = prefsManager.strictIvacFilter
        val matchedOtps = mutableListOf<Pair<String, String>>()

        for ((sender, bodyBuilder) in groupedBodies) {
            val fullBody = bodyBuilder.toString()
            val parseResult = OtpParser.parseSms(
                sender = sender,
                body = fullBody,
                strictFilter = strictFilter
            )
            if (parseResult != null) {
                matchedOtps.add(sender to parseResult.otp)
                Log.d(
                    TAG,
                    "Matched OTP (${parseResult.source}) from sender=$sender"
                )
            }
        }

        if (matchedOtps.isEmpty()) {
            return
        }

        val receivedAt = System.currentTimeMillis()
        val pendingResult = goAsync()

        receiverScope.launch {
            try {
                for ((sender, otp) in matchedOtps) {
                    val result = OtpForwarder.forwardOtp(
                        prefsManager = prefsManager,
                        otp = otp,
                        sender = sender,
                        receivedAt = receivedAt,
                        isTest = false
                    )
                    Log.d(
                        TAG,
                        "Forward finished: success=${result.success}, status=${result.httpStatus}, detail=${result.detail}"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error while forwarding SMS OTP", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsReceiver"
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
