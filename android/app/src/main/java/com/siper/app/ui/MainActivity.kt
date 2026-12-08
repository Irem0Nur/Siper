package com.siper.app.ui

import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siper.app.notify.Notifier
import com.siper.app.ui.theme.SiperTheme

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
        viewModel.autoScan()
    }

    override fun onStop() {
        contentResolver.unregisterContentObserver(smsObserver)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openMessageFrom(intent)
        setContent {
            SiperTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                val messages by viewModel.messages.collectAsStateWithLifecycle()
                val calls by viewModel.calls.collectAsStateWithLifecycle()
                var showServer by rememberSaveable { mutableStateOf(false) }

                when (state.screen) {
                    Screen.PHONE -> PhoneScreen(
                        state = state,
                        onSubmit = viewModel::requestCode,
                        onSettings = { showServer = true },
                        onDismissMessages = viewModel::dismissMessages,
                    )
                    Screen.CODE -> {
                        BackHandler { viewModel.backToPhone() }
                        CodeScreen(state, viewModel::verify, viewModel::backToPhone, viewModel::dismissMessages)
                    }
                    Screen.CONTACTS -> {
                        if (state.setupComplete) BackHandler { viewModel.backToHome() }
                        ContactsScreen(
                            state = state,
                            onAdd = viewModel::addContact,
                            onDelete = viewModel::deleteContact,
                            onComplete = viewModel::completeSetup,
                            onBack = if (state.setupComplete) viewModel::backToHome else null,
                            onDismissMessages = viewModel::dismissMessages,
                        )
                    }
                    Screen.HOME -> HomeScreen(
                        state = state,
                        messages = messages,
                        calls = calls,
                        onTestSms = viewModel::testSms,
                        onScanInbox = viewModel::scanInbox,
                        onPermissionDenied = viewModel::permissionDenied,
                        onOpenMessage = viewModel::openMessage,
                        onContacts = viewModel::openContacts,
                        onSettings = { showServer = true },
                        onLogout = viewModel::logout,
                        onDismissMessages = viewModel::dismissMessages,
                    )
                }
                if (showServer) {
                    ServerDialog(state.serverUrl, viewModel::saveServerUrl, onDismiss = { showServer = false })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openMessageFrom(intent)
    }

    /** A tap on a warning notification opens that message. */
    private fun openMessageFrom(intent: Intent?) {
        val id = intent?.getLongExtra(Notifier.EXTRA_MESSAGE_ID, -1L) ?: -1L
        if (id > 0) viewModel.openMessage(id)
    }
}
