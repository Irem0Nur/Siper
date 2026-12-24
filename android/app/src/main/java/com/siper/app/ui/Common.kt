package com.siper.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.siper.app.ui.theme.OrganicBackground
import com.siper.app.ui.theme.siperColors
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import com.siper.app.ui.theme.RegistrationBackground

/** Shared screen frame: top bar, loading bar and snackbar for errors and info. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiperScaffold(
    title: String,
    state: UiState,
    onDismissMessages: () -> Unit,
    onBack: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    showTopBar: Boolean = true,
    registrationBackground: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    SystemBarIcons(darkStatus = !siperColors.dark, darkNavigation = !siperColors.dark)
    val snackbar = remember { SnackbarHostState() }
    val message = state.error ?: state.info
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onDismissMessages()
        }
    }
    Scaffold(
        topBar = {
            if (showTopBar) {
                TopAppBar(
                    title = {
                        if (title == "Siper") {
                            SiperBrand()
                        } else {
                            Text(title)
                        }
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri") }
                        }
                    },
                    actions = {
                        if (onSettings != null) {
                            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Ayarlar") }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = siperColors.background,
                        titleContentColor = siperColors.text,
                        navigationIconContentColor = siperColors.text,
                        actionIconContentColor = siperColors.text,
                    ),
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = siperColors.background,
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            if (registrationBackground) {
                RegistrationBackground()
            } else {
                OrganicBackground()
            }
            content(padding)
            if (state.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(padding))
            }

            state.busyText?.let { BusyMessage(it, Modifier.align(Alignment.BottomCenter)) }
        }
    }
}

@Composable
internal fun BusyMessage(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.inverseSurface,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.padding(16.dp).fillMaxWidth(),
    ) {
        Text(text, color = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.padding(16.dp))
    }
}

@Composable
fun SiperBrand(modifier: Modifier = Modifier) {
    Box(modifier.padding(vertical = 2.dp)) {
        SiperSignature(108.dp, horizontal = true, ink = siperColors.text)
    }
}

internal enum class SettingsPage { MENU, APPEARANCE, DEVELOPER }

@Composable
internal fun AppearanceDialog(onThemeChange: (Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Görünüm") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ThemeCards(onThemeChange)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
    )
}

@Composable
internal fun ListNotice(status: ListStatus, retry: () -> Unit) {
    if (status == ListStatus.LOADING) {
        Text("Liste yükleniyor…")
    } else if (status == ListStatus.FAILED) {
        Text("Liste yüklenemedi.")
        TextButton(onClick = retry) { Text("Yeniden dene") }
    }
}
