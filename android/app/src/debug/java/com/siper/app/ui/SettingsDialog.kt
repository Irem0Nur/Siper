package com.siper.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.siper.app.data.LocalStore

@Composable
internal fun SettingsDialog(
    page: SettingsPage,
    navigate: (SettingsPage) -> Unit,
    current: String,
    onSave: (String) -> Unit,
    onThemeChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    when (page) {
        SettingsPage.APPEARANCE -> AppearanceDialog(onThemeChange, onDismiss)
        SettingsPage.MENU -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Ayarlar") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    TextButton({ navigate(SettingsPage.APPEARANCE) }) { Text("Görünüm") }
                    TextButton({ navigate(SettingsPage.DEVELOPER) }) { Text("Geliştirici Ayarları") }
                }
            },
            confirmButton = { TextButton(onDismiss) { Text("Kapat") } },
        )
        SettingsPage.DEVELOPER -> {
            var url by rememberSaveable(current) { mutableStateOf(current) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Geliştirici Ayarları") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("Sunucu adresi") },
                            supportingText = { Text("Emülatör varsayılanı: ${LocalStore.DEFAULT_SERVER}") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    TextButton({
                        if (url != current) onSave(url)
                        onDismiss()
                    }) { Text("Kaydet") }
                },
                dismissButton = { TextButton(onDismiss) { Text("Kapat") } },
            )
        }
    }
}
