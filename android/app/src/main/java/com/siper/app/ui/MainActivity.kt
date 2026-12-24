package com.siper.app.ui

import android.animation.ValueAnimator
import android.content.Intent
import android.database.ContentObserver
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siper.app.R
import com.siper.app.notify.Notifier
import com.siper.app.ui.theme.SiperTheme
import com.siper.app.ui.theme.siperColors

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    /** Fires when an SMS is added to the phone's inbox while Siper is open. */
    private val smsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) = viewModel.autoScan()
    }

    override fun onStart() {
        super.onStart()
        try {
            contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, smsObserver)
        } catch (e: SecurityException) {
            // READ_SMS not granted yet; the manual scan asks for it.
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncDevice()
        viewModel.autoScan()
    }

    override fun onStop() {
        contentResolver.unregisterContentObserver(smsObserver)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val appearance = getSharedPreferences("appearance", MODE_PRIVATE)
        val initialDark = appearance.getBoolean("dark", true)
        if (!initialDark) setTheme(R.style.Theme_Siper_Light)
        super.onCreate(savedInstanceState)
        openMessageFrom(intent)
        openNotificationFrom(intent)
        if (savedInstanceState == null) receiveSharedRecording(intent)
        setContent {
            var dark by remember { mutableStateOf(initialDark) }
            SiperTheme(dark) {
                val background = siperColors.background.toArgb()
                LaunchedEffect(background) {
                    window.setBackgroundDrawable(ColorDrawable(background))
                }
                val state by viewModel.state.collectAsStateWithLifecycle()
                val messages by viewModel.messages.collectAsStateWithLifecycle()
                val calls by viewModel.calls.collectAsStateWithLifecycle()
                var settings by rememberSaveable { mutableStateOf<SettingsPage?>(null) }

                var opening by remember {
                    mutableStateOf(
                        savedInstanceState == null && ValueAnimator.areAnimatorsEnabled() &&
                            state.openMessageId == null && state.pendingNotificationId == null &&
                            state.pendingRecording == null
                    )
                }
                val revealScreen = remember { mutableStateOf(!opening) }
                CompositionLocalProvider(LocalLaunching provides opening) {
                    Box {
                        // Compose the destination now, but skip overdraw until the crossfade.
                        Box(Modifier.drawWithContent { if (revealScreen.value) drawContent() }) {
                            when (state.screen) {
                                Screen.PHONE -> PhoneScreen(
                                    state = state,
                                    onSubmit = viewModel::requestCode,
                                    onSettings = { settings = SettingsPage.MENU },
                                    onDismissMessages = viewModel::dismissMessages,
                                )
                                Screen.CODE -> {
                                    BackHandler { viewModel.backToPhone() }
                                    CodeScreen(
                                        state, viewModel::verify, viewModel::backToPhone, viewModel::dismissMessages,
                                        onResend = { viewModel.requestCode(state.phone, state.name) },
                                    )
                                }
                                Screen.CONTACTS -> {
                                    if (state.setupComplete) BackHandler { viewModel.backToHome() }
                                    ContactsScreen(
                                        onRetry = viewModel::loadContacts,
                                        state = state,
                                        onAdd = viewModel::addContact,
                                        onDelete = viewModel::deleteContact,
                                        onComplete = viewModel::completeSetup,
                                        onBack = if (state.setupComplete) viewModel::backToHome else null,
                                        onDismissMessages = viewModel::dismissMessages,
                                    )
                                }
                                Screen.TRUSTED -> {
                                    BackHandler { viewModel.backToHome() }
                                    TrustedNumbersScreen(
                                        onRetry = viewModel::openTrustedNumbers,
                                        state = state,
                                        onAdd = viewModel::addTrustedNumber,
                                        onDelete = viewModel::deleteTrustedNumber,
                                        onBack = viewModel::backToHome,
                                        onDismissMessages = viewModel::dismissMessages,
                                    )
                                }
                                Screen.HOME -> SiperMainShell(
                                    onRetryContacts = viewModel::loadContacts,
                                    state = state,
                                    messages = messages,
                                    calls = calls,
                                    onTestSms = viewModel::testSms,
                                    onScanInbox = viewModel::scanInbox,
                                    onPermissionDenied = viewModel::permissionDenied,
                                    onOpenMessage = viewModel::openMessage,
                                    onOpenContacts = viewModel::openContacts,
                                    onTrustedNumbers = viewModel::openTrustedNumbers,
                                    onRecordingPicked = viewModel::onRecordingPicked,
                                    onOpenCall = viewModel::openCall,
                                    onLookup = viewModel::lookupNumber,
                                    onTrustNumber = viewModel::trustNumber,
                                    onSettings = { settings = SettingsPage.APPEARANCE },
                                    onDeveloperSettings = { settings = SettingsPage.DEVELOPER },
                                    onLogout = viewModel::logout,
                                    onAddContact = viewModel::addContact,
                                    onDeleteContact = viewModel::deleteContact,
                                    onDismissMessages = viewModel::dismissMessages,
                                )
                            }
                        }
                        if (opening) {
                            SiperLaunch(
                                onReveal = { revealScreen.value = true },
                                onFinished = { opening = false },
                            )
                        }
                    }
                }
                if (state.screen == Screen.HOME) {
                    val recording = state.pendingRecording
                    if (recording != null) {
                        RecordingDialog(uri = recording, onSend = viewModel::sendRecording, onCancel = viewModel::cancelRecording)
                    } else {
                        calls.firstOrNull { it.id == state.openCallId }?.let { call ->
                            CallDialog(call, onDismiss = { viewModel.openCall(null) }, onTrust = viewModel::trustNumber)
                        }
                    }
                }
                state.pendingNotificationId?.let { id ->
                    NotificationDetailsDialog(
                        detail = state.notificationDetails,
                        error = state.notificationError,
                        onRetry = { viewModel.openNotificationId(id) },
                        onDismiss = { viewModel.openNotificationId(null) },
                    )
                }
                settings?.let { page ->
                    SettingsDialog(
                        page = page,
                        navigate = { settings = it },
                        current = state.serverUrl,
                        onSave = viewModel::saveServerUrl,
                        onThemeChange = { useDark ->
                            dark = useDark
                            appearance.edit().putBoolean("dark", useDark).apply()
                            // Android draws the system starting window before our process starts.
                            if (Build.VERSION.SDK_INT >= 31) {
                                splashScreen.setSplashScreenTheme(
                                    if (useDark) R.style.Theme_Siper else R.style.Theme_Siper_Light
                                )
                            }
                        },
                        onDismiss = { settings = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openMessageFrom(intent)
        openNotificationFrom(intent)
        receiveSharedRecording(intent)
    }

    /** US-08: a recording shared from the phone's call recorder ("Share → Siper"). */
    private fun receiveSharedRecording(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        viewModel.onRecordingPicked(uri)
    }

    /** A tap on a warning notification opens that message. */
    private fun openMessageFrom(intent: Intent?) {
        val id = intent?.getLongExtra(Notifier.EXTRA_MESSAGE_ID, -1L) ?: -1L
        if (id > 0) viewModel.openMessage(id)
    }

    private fun openNotificationFrom(intent: Intent?) {
        val notificationId = intent?.getStringExtra(Notifier.EXTRA_NOTIFICATION_ID)
        if (!notificationId.isNullOrBlank()) {
            intent?.removeExtra(Notifier.EXTRA_NOTIFICATION_ID)
            viewModel.openNotificationId(notificationId)
        }
    }
}
