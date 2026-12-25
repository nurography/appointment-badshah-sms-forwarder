package com.appointmentbadshah.smsforwarder

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.appointmentbadshah.smsforwarder.data.ForwardLogEntry
import com.appointmentbadshah.smsforwarder.data.PrefsManager
import com.appointmentbadshah.smsforwarder.network.OtpForwarder
import com.appointmentbadshah.smsforwarder.service.ForwarderService
import com.appointmentbadshah.smsforwarder.service.OtpNotificationListener
import com.appointmentbadshah.smsforwarder.ui.theme.AppointmentBadshahTheme
import com.appointmentbadshah.smsforwarder.ui.theme.ObsidianPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var prefsManager: PrefsManager
    private val resumeSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefsManager = PrefsManager(applicationContext)

        setContent {
            AppointmentBadshahTheme {
                ForwarderDashboardScreen(
                    context = this,
                    prefsManager = prefsManager,
                    resumeTick = resumeSignal.intValue,
                    onOpenBatterySettings = { requestIgnoreBatteryOptimizations() },
                    onOpenNotificationAccessSettings = { openNotificationAccessSettings() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        prefsManager.syncFlows()
        resumeSignal.intValue += 1
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        val packageUri = Uri.parse("package:$packageName")
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
        val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        try {
            startActivity(directIntent)
        } catch (_: Exception) {
            try {
                startActivity(fallbackIntent)
            } catch (_: Exception) {
                // Device does not expose battery optimization settings screen
            }
        }
    }

    private fun openNotificationAccessSettings() {
        val directIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        try {
            startActivity(directIntent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
                // Device does not expose notification listener settings screen
            }
        }
    }
}

private fun requiredRuntimePermissions(): Array<String> {
    val permissions = mutableListOf(
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.READ_SMS
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        permissions.add(Manifest.permission.POST_NOTIFICATIONS)
    }
    return permissions.toTypedArray()
}

private fun hasSmsPermissions(context: Context): Boolean {
    val receiveGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECEIVE_SMS
    ) == PackageManager.PERMISSION_GRANTED
    val readGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_SMS
    ) == PackageManager.PERMISSION_GRANTED
    return receiveGranted && readGranted
}

private fun hasNotificationPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    val expected = ComponentName(context, OtpNotificationListener::class.java).flattenToString()
    return flat.split(':').any { entry ->
        entry.equals(expected, ignoreCase = true) ||
            entry.contains(context.packageName, ignoreCase = true)
    }
}

private fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        ?: return false
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}

@Composable
private fun ForwarderDashboardScreen(
    context: Context,
    prefsManager: PrefsManager,
    resumeTick: Int,
    onOpenBatterySettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val isListening by PrefsManager.listeningFlow.collectAsState()
    val recentLogs by PrefsManager.logsFlow.collectAsState()

    var serverUrl by remember { mutableStateOf(prefsManager.serverUrl) }
    var clientKey by remember { mutableStateOf(prefsManager.clientKey) }
    var isKeyHidden by remember { mutableStateOf(prefsManager.clientKey.isNotBlank()) }
    var strictFilter by remember { mutableStateOf(prefsManager.strictIvacFilter) }
    var catchNotifications by remember { mutableStateOf(prefsManager.catchNotifications) }
    var maskOtps by remember { mutableStateOf(prefsManager.maskLogs) }

    // Manual / Demo OTP states (Default = OFF)
    var manualOtpEnabled by remember { mutableStateOf(false) }
    var manualOtpInput by remember { mutableStateOf("") }
    var isSendingTest by remember { mutableStateOf(false) }

    var pendingStartAfterPermission by remember { mutableStateOf(false) }
    var permissionRefreshTick by remember { mutableIntStateOf(0) }

    val smsGranted = remember(resumeTick, permissionRefreshTick) { hasSmsPermissions(context) }
    val notificationsGranted = remember(resumeTick, permissionRefreshTick) {
        hasNotificationPermission(context)
    }
    val notifAccessGranted = remember(resumeTick, permissionRefreshTick) {
        isNotificationListenerEnabled(context)
    }
    val batteryIgnored = remember(resumeTick, permissionRefreshTick) {
        isBatteryOptimizationIgnored(context)
    }

    fun dismissFocusAndAutoSave() {
        val cleanedUrl = serverUrl.trim()
        val cleanedKey = clientKey.trim().uppercase()
        if (cleanedUrl.isNotBlank()) {
            serverUrl = cleanedUrl
            prefsManager.serverUrl = cleanedUrl
        }
        clientKey = cleanedKey
        prefsManager.clientKey = cleanedKey
        if (cleanedKey.isNotBlank()) {
            isKeyHidden = true
        }
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun startForwarderNow() {
        dismissFocusAndAutoSave()
        val cleanedKey = clientKey.trim().uppercase()
        if (cleanedKey.isBlank()) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Enter your Client Key before starting.")
            }
            return
        }
        prefsManager.serverUrl = serverUrl.trim()
        prefsManager.clientKey = cleanedKey
        prefsManager.strictIvacFilter = strictFilter
        prefsManager.catchNotifications = catchNotifications
        ForwarderService.start(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionRefreshTick += 1
        val nowHasSms = hasSmsPermissions(context)
        if (nowHasSms && pendingStartAfterPermission) {
            pendingStartAfterPermission = false
            startForwarderNow()
        } else if (!nowHasSms) {
            pendingStartAfterPermission = false
            coroutineScope.launch {
                snackbarHostState.showSnackbar("SMS permissions are required to listen for IVAC OTPs.")
            }
        }
    }

    Scaffold(
        containerColor = ObsidianPalette.Background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {
                        dismissFocusAndAutoSave()
                    })
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeaderSection(isListening = isListening)

            MasterControlCard(
                isListening = isListening,
                manualOtpEnabled = manualOtpEnabled,
                manualOtpInput = manualOtpInput,
                isSendingTest = isSendingTest,
                onToggleListening = {
                    if (isListening) {
                        dismissFocusAndAutoSave()
                        ForwarderService.stop(context)
                    } else {
                        if (hasSmsPermissions(context) && hasNotificationPermission(context)) {
                            startForwarderNow()
                        } else {
                            pendingStartAfterPermission = true
                            permissionLauncher.launch(requiredRuntimePermissions())
                        }
                    }
                },
                onManualOtpEnabledChange = { enabled ->
                    manualOtpEnabled = enabled
                    if (!enabled) {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                },
                onManualOtpInputChange = { updated ->
                    manualOtpInput = updated.filter { it.isDigit() }.take(6)
                },
                onOtpDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                onSendOtp = {
                    if (isSendingTest) return@MasterControlCard
                    dismissFocusAndAutoSave()

                    val cleanedKey = clientKey.trim().uppercase()
                    if (cleanedKey.isBlank()) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Enter a Client Key first.")
                        }
                        return@MasterControlCard
                    }

                    val typedOtp = manualOtpInput.trim()
                    val useCustomOtp = manualOtpEnabled && typedOtp.isNotEmpty()
                    val otpToSend = if (useCustomOtp) typedOtp else "123456"
                    val senderLabel = if (useCustomOtp) "MANUAL-OTP" else "IVAC-TEST"

                    prefsManager.serverUrl = serverUrl.trim()
                    prefsManager.clientKey = cleanedKey
                    isSendingTest = true

                    coroutineScope.launch {
                        val result = OtpForwarder.forwardOtp(
                            prefsManager = prefsManager,
                            otp = otpToSend,
                            sender = senderLabel,
                            receivedAt = System.currentTimeMillis(),
                            isTest = !useCustomOtp,
                            bypassDuplicateGuard = true
                        )
                        isSendingTest = false
                        val feedback = if (result.success) {
                            if (useCustomOtp) {
                                "Manual OTP $otpToSend sent (${result.detail})"
                            } else {
                                "Demo OTP 123456 sent (${result.detail})"
                            }
                        } else {
                            "Send failed: ${result.detail}"
                        }
                        snackbarHostState.showSnackbar(feedback)
                    }
                }
            )

            ConfigurationCard(
                serverUrl = serverUrl,
                clientKey = clientKey,
                isKeyHidden = isKeyHidden,
                strictFilter = strictFilter,
                catchNotifications = catchNotifications,
                onServerUrlChange = { updated ->
                    serverUrl = updated
                    prefsManager.serverUrl = updated
                },
                onSaveUrl = {
                    val cleanedUrl = serverUrl.trim()
                    serverUrl = cleanedUrl
                    prefsManager.serverUrl = cleanedUrl
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Server URL saved")
                    }
                },
                onClientKeyChange = { updated ->
                    val uppercased = updated.uppercase()
                    clientKey = uppercased
                    prefsManager.clientKey = uppercased
                },
                onKeyFocusChanged = { focused ->
                    if (focused) {
                        isKeyHidden = false
                    } else {
                        val cleanedKey = clientKey.trim().uppercase()
                        clientKey = cleanedKey
                        prefsManager.clientKey = cleanedKey
                        if (cleanedKey.isNotBlank()) {
                            isKeyHidden = true
                        }
                    }
                },
                onSaveKey = {
                    val cleanedKey = clientKey.trim().uppercase()
                    clientKey = cleanedKey
                    prefsManager.clientKey = cleanedKey
                    if (cleanedKey.isNotBlank()) {
                        isKeyHidden = true
                    }
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Client Key saved")
                    }
                },
                onStrictFilterChange = { enabled ->
                    strictFilter = enabled
                    prefsManager.strictIvacFilter = enabled
                    if (isListening) {
                        ForwarderService.start(context)
                    }
                },
                onCatchNotificationsChange = { enabled ->
                    catchNotifications = enabled
                    prefsManager.catchNotifications = enabled
                    if (enabled && !isNotificationListenerEnabled(context)) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Enable Notification Access below for WhatsApp / Mail OTPs.")
                        }
                    }
                }
            )

            SystemReadinessCard(
                smsGranted = smsGranted,
                notificationsGranted = notificationsGranted,
                notifAccessGranted = notifAccessGranted,
                batteryIgnored = batteryIgnored,
                onRequestPermissions = {
                    pendingStartAfterPermission = false
                    permissionLauncher.launch(requiredRuntimePermissions())
                },
                onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                onOpenBatterySettings = onOpenBatterySettings
            )

            RecentLogsCard(
                logs = recentLogs,
                maskOtps = maskOtps,
                onToggleMask = {
                    val nextValue = !maskOtps
                    maskOtps = nextValue
                    prefsManager.maskLogs = nextValue
                },
                onClearLogs = { prefsManager.clearLogs() }
            )

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun HeaderSection(isListening: Boolean) {
    val badgeColor by animateColorAsState(
        targetValue = if (isListening) ObsidianPalette.EmeraldNeon else ObsidianPalette.TextMuted,
        label = "statusBadgeColor"
    )
    val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 0.25f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = ObsidianPalette.SkyNeon,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Appointment Badshah",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ObsidianPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "IVAC SMS & Notification OTP Forwarder",
                style = MaterialTheme.typography.labelMedium,
                color = ObsidianPalette.CyanNeon
            )
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = badgeColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isListening) "LIVE" else "IDLE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor
                )
            }
        }
    }
}

@Composable
private fun MasterControlCard(
    isListening: Boolean,
    manualOtpEnabled: Boolean,
    manualOtpInput: String,
    isSendingTest: Boolean,
    onToggleListening: () -> Unit,
    onManualOtpEnabledChange: (Boolean) -> Unit,
    onManualOtpInputChange: (String) -> Unit,
    onOtpDone: () -> Unit,
    onSendOtp: () -> Unit
) {
    val activeAccent = if (isListening) ObsidianPalette.RoseNeon else ObsidianPalette.SkyNeon
    val borderBrush = Brush.horizontalGradient(
        colors = if (isListening) {
            listOf(ObsidianPalette.EmeraldNeon, ObsidianPalette.CyanNeon)
        } else {
            listOf(ObsidianPalette.SkyNeon.copy(alpha = 0.5f), ObsidianPalette.Border)
        }
    )

    val otpFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Automatically open the number pad when the manual OTP toggle is switched ON
    LaunchedEffect(manualOtpEnabled) {
        if (manualOtpEnabled) {
            delay(60)
            try {
                otpFocusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {
                // Ignore if focus node is not yet attached
            }
        }
    }

    val otpFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ObsidianPalette.SkyNeon,
        unfocusedBorderColor = ObsidianPalette.CyanNeon.copy(alpha = 0.65f),
        disabledBorderColor = ObsidianPalette.Border.copy(alpha = 0.55f),
        focusedLabelColor = ObsidianPalette.SkyNeon,
        unfocusedLabelColor = ObsidianPalette.TextSecondary,
        disabledLabelColor = ObsidianPalette.TextMuted,
        focusedTextColor = ObsidianPalette.TextPrimary,
        unfocusedTextColor = ObsidianPalette.TextPrimary,
        disabledTextColor = ObsidianPalette.TextMuted,
        cursorColor = ObsidianPalette.SkyNeon,
        focusedContainerColor = ObsidianPalette.SurfaceElevated,
        unfocusedContainerColor = ObsidianPalette.SurfaceElevated,
        disabledContainerColor = ObsidianPalette.Background.copy(alpha = 0.5f)
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderBrush, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianPalette.Surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Top: START / STOP LISTENING button
            Button(
                onClick = onToggleListening,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeAccent,
                    contentColor = Color(0xFF041019)
                )
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isListening) "STOP LISTENING" else "START LISTENING",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            // 2. Middle: Manual OTP box + ON/OFF toggle (default OFF)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = manualOtpInput,
                    onValueChange = onManualOtpInputChange,
                    enabled = manualOtpEnabled,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(otpFocusRequester),
                    label = {
                        Text(
                            text = if (manualOtpEnabled) "Manual OTP" else "Manual OTP (OFF)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    placeholder = {
                        Text(
                            text = if (manualOtpEnabled) "Enter digits" else "Demo: 123456",
                            color = ObsidianPalette.TextMuted
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = 2.sp
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onOtpDone() }
                    ),
                    colors = otpFieldColors,
                    shape = RoundedCornerShape(10.dp)
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Switch(
                        checked = manualOtpEnabled,
                        onCheckedChange = onManualOtpEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF041019),
                            checkedTrackColor = ObsidianPalette.SkyNeon,
                            uncheckedThumbColor = ObsidianPalette.TextSecondary,
                            uncheckedTrackColor = ObsidianPalette.SurfaceElevated,
                            uncheckedBorderColor = ObsidianPalette.Border
                        )
                    )
                    Text(
                        text = if (manualOtpEnabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (manualOtpEnabled) ObsidianPalette.SkyNeon else ObsidianPalette.TextMuted
                    )
                }
            }

            // 3. Bottom: Send / Demo OTP button
            OutlinedButton(
                onClick = onSendOtp,
                enabled = !isSendingTest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ObsidianPalette.CyanNeon.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = ObsidianPalette.CyanNeon
                )
            ) {
                if (isSendingTest) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ObsidianPalette.CyanNeon
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sending OTP...",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Send / Demo OTP",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigurationCard(
    serverUrl: String,
    clientKey: String,
    isKeyHidden: Boolean,
    strictFilter: Boolean,
    catchNotifications: Boolean,
    onServerUrlChange: (String) -> Unit,
    onSaveUrl: () -> Unit,
    onClientKeyChange: (String) -> Unit,
    onKeyFocusChanged: (Boolean) -> Unit,
    onSaveKey: () -> Unit,
    onStrictFilterChange: (Boolean) -> Unit,
    onCatchNotificationsChange: (Boolean) -> Unit
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ObsidianPalette.SkyNeon,
        unfocusedBorderColor = ObsidianPalette.Border,
        focusedLabelColor = ObsidianPalette.SkyNeon,
        unfocusedLabelColor = ObsidianPalette.TextSecondary,
        focusedTextColor = ObsidianPalette.TextPrimary,
        unfocusedTextColor = ObsidianPalette.TextPrimary,
        cursorColor = ObsidianPalette.SkyNeon,
        focusedContainerColor = ObsidianPalette.SurfaceElevated,
        unfocusedContainerColor = ObsidianPalette.SurfaceElevated
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianPalette.Border, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianPalette.Surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Connection & Filter Settings",
                style = MaterialTheme.typography.titleMedium,
                color = ObsidianPalette.TextPrimary
            )

            // Server API URL + Compact Save button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = onServerUrlChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Server API URL") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onSaveUrl() }
                    ),
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp)
                )

                CompactSaveButton(
                    onClick = onSaveUrl,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            // Client Key (hides with ***** when saved/unfocused, reveals on tap) + Compact Save button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = clientKey,
                    onValueChange = onClientKeyChange,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { focusState ->
                            onKeyFocusChanged(focusState.isFocused)
                        },
                    label = { Text("Client Key (e.g., BD26-9K4M)") },
                    placeholder = {
                        Text(
                            text = "BD26-9K4M",
                            color = ObsidianPalette.TextMuted
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (isKeyHidden && clientKey.isNotBlank()) {
                        PasswordVisualTransformation('*')
                    } else {
                        VisualTransformation.None
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onSaveKey() }
                    ),
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp)
                )

                CompactSaveButton(
                    onClick = onSaveKey,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            HorizontalDivider(color = ObsidianPalette.Border.copy(alpha = 0.7f))

            // Strict IVAC Filter switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Strict IVAC Filter Only",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianPalette.TextPrimary
                    )
                    Text(
                        text = "ON: Only IVAC / Indian Visa / Webfile messages. OFF: Also catches plain OTPs without keywords.",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianPalette.TextSecondary
                    )
                }

                Switch(
                    checked = strictFilter,
                    onCheckedChange = onStrictFilterChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF041019),
                        checkedTrackColor = ObsidianPalette.SkyNeon,
                        uncheckedThumbColor = ObsidianPalette.TextSecondary,
                        uncheckedTrackColor = ObsidianPalette.SurfaceElevated,
                        uncheckedBorderColor = ObsidianPalette.Border
                    )
                )
            }

            HorizontalDivider(color = ObsidianPalette.Border.copy(alpha = 0.5f))

            // Notification Catcher switch (WhatsApp / Mail / All Messaging Apps)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Catch Notifications (WhatsApp / Mail)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianPalette.TextPrimary
                    )
                    Text(
                        text = "Also read OTPs from WhatsApp, Gmail/Mail, and messaging notifications (SMS still stays top priority).",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianPalette.TextSecondary
                    )
                }

                Switch(
                    checked = catchNotifications,
                    onCheckedChange = onCatchNotificationsChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF041019),
                        checkedTrackColor = ObsidianPalette.CyanNeon,
                        uncheckedThumbColor = ObsidianPalette.TextSecondary,
                        uncheckedTrackColor = ObsidianPalette.SurfaceElevated,
                        uncheckedBorderColor = ObsidianPalette.Border
                    )
                )
            }
        }
    }
}

@Composable
private fun CompactSaveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ObsidianPalette.SkyNeon.copy(alpha = 0.16f),
            contentColor = ObsidianPalette.SkyNeon
        ),
        border = BorderStroke(1.dp, ObsidianPalette.SkyNeon.copy(alpha = 0.55f))
    ) {
        Text(
            text = "Save",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SystemReadinessCard(
    smsGranted: Boolean,
    notificationsGranted: Boolean,
    notifAccessGranted: Boolean,
    batteryIgnored: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
) {
    val allRuntimeReady = smsGranted && notificationsGranted

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianPalette.Border, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianPalette.Surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Permissions & Reliability",
                style = MaterialTheme.typography.titleMedium,
                color = ObsidianPalette.TextPrimary
            )

            // 2x2 grid so every status label stays readable without truncation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusChip(
                    label = if (smsGranted) "SMS Ready" else "SMS Needed",
                    ok = smsGranted,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    label = if (notificationsGranted) "Notify Ready" else "Notify Needed",
                    ok = notificationsGranted,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusChip(
                    label = if (notifAccessGranted) "Notif Access OK" else "Notif Access Off",
                    ok = notifAccessGranted,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    label = if (batteryIgnored) "Unrestricted" else "Battery Opt",
                    ok = batteryIgnored,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!allRuntimeReady) {
                OutlinedButton(
                    onClick = onRequestPermissions,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ObsidianPalette.SkyNeon),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ObsidianPalette.SkyNeon)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Grant SMS & Notification Permissions")
                }
            }

            OutlinedButton(
                onClick = onOpenNotificationAccessSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (notifAccessGranted) ObsidianPalette.EmeraldNeon.copy(alpha = 0.5f)
                    else ObsidianPalette.CyanNeon.copy(alpha = 0.8f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (notifAccessGranted) ObsidianPalette.EmeraldNeon else ObsidianPalette.CyanNeon
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (notifAccessGranted) {
                        "Notification Access Enabled"
                    } else {
                        "Enable Notification Access (WhatsApp / Mail)"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onOpenBatterySettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (batteryIgnored) ObsidianPalette.EmeraldNeon.copy(alpha = 0.5f)
                    else ObsidianPalette.AmberNeon.copy(alpha = 0.8f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (batteryIgnored) ObsidianPalette.EmeraldNeon else ObsidianPalette.AmberNeon
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (batteryIgnored) {
                        "Battery Optimizations Ignored"
                    } else {
                        "Ignore Battery Optimizations"
                    }
                )
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = if (ok) ObsidianPalette.EmeraldNeon else ObsidianPalette.AmberNeon
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentLogsCard(
    logs: List<ForwardLogEntry>,
    maskOtps: Boolean,
    onToggleMask: () -> Unit,
    onClearLogs: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianPalette.Border, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianPalette.Surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Live Forward Log",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianPalette.TextPrimary
                    )
                    Text(
                        text = "Last 5 forwarded OTPs",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianPalette.TextSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleMask) {
                        Icon(
                            imageVector = if (maskOtps) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle OTP visibility",
                            tint = ObsidianPalette.SkyNeon
                        )
                    }
                    if (logs.isNotEmpty()) {
                        IconButton(onClick = onClearLogs) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Clear logs",
                                tint = ObsidianPalette.TextSecondary
                            )
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianPalette.SurfaceElevated)
                        .padding(vertical = 20.dp, horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No forwarded OTPs yet. Tap Send / Demo OTP or wait for an IVAC message.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ObsidianPalette.TextMuted
                    )
                }
            } else {
                logs.forEachIndexed { index, entry ->
                    LogEntryRow(entry = entry, maskOtps = maskOtps)
                    if (index < logs.lastIndex) {
                        HorizontalDivider(color = ObsidianPalette.Border.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LogEntryRow(
    entry: ForwardLogEntry,
    maskOtps: Boolean
) {
    val displayedOtp = if (maskOtps) {
        maskOtpString(entry.otp)
    } else {
        entry.otp
    }
    val statusColor = if (entry.success) ObsidianPalette.EmeraldNeon else ObsidianPalette.RoseNeon
    val formattedTime = remember(entry.timestampMillis) {
        SimpleDateFormat("HH:mm:ss  dd MMM", Locale.getDefault())
            .format(Date(entry.timestampMillis))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayedOtp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = ObsidianPalette.SkyNeon
                )
                if (entry.isTest) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = ObsidianPalette.CyanNeon.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "DEMO",
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianPalette.CyanNeon
                        )
                    }
                }
            }
            Text(
                text = "${entry.sender} • $formattedTime",
                style = MaterialTheme.typography.labelMedium,
                color = ObsidianPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = statusColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
        ) {
            Text(
                text = entry.statusDetail.ifBlank {
                    entry.httpStatus?.let { "HTTP $it" } ?: "Failed"
                },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = statusColor
            )
        }
    }
}

private fun maskOtpString(otp: String): String {
    if (otp.length <= 2) return "*".repeat(otp.length)
    return "*".repeat(otp.length - 2) + otp.takeLast(2)
}
