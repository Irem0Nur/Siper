package com.siper.app.ui

import androidx.compose.runtime.Composable

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun SettingsDialog(
    page: SettingsPage,
    navigate: (SettingsPage) -> Unit,
    current: String,
    onSave: (String) -> Unit,
    onThemeChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) = AppearanceDialog(onThemeChange, onDismiss)
