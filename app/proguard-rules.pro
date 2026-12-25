# Keep app entry points, receiver, and foreground service
-keep class com.appointmentbadshah.smsforwarder.MainActivity { *; }
-keep class com.appointmentbadshah.smsforwarder.receiver.SmsReceiver { *; }
-keep class com.appointmentbadshah.smsforwarder.service.ForwarderService { *; }

# Keep data models used for log serialization
-keep class com.appointmentbadshah.smsforwarder.data.ForwardLogEntry { *; }

# OkHttp / Okio optional platform dependencies (prevents R8 missing-class errors)
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Retain line numbers for cleaner crash stack traces
-keepattributes SourceFile,LineNumberTable
