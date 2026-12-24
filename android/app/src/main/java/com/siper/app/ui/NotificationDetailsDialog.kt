package com.siper.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.siper.app.data.NotificationDetails

@Composable
fun NotificationDetailsDialog(
    detail: NotificationDetails?,
    error: String?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Güvenlik uyarısı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    error != null -> Text(error)
                    detail == null -> CircularProgressIndicator()
                    else -> {
                        Text("Yüksek risk • ${detail.riskScore}/100", color = MaterialTheme.colorScheme.error)
                        Text("${detail.subscriberName} yüksek riskli bir arama aldı.")
                        Text("Arayan: ${detail.callerNumber ?: "Bilinmeyen numara"}")
                        if (detail.scenarios.isNotEmpty()) {
                            Text("Eşleşen senaryolar:")
                            detail.scenarios.forEach { Text("• $it") }
                        }
                        Text("Güvendiğiniz kişiyi doğrudan arayarak kontrol edin.")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        },
        dismissButton = {
            if (error != null) TextButton(onClick = onRetry) { Text("Tekrar dene") }
        },
    )
}
