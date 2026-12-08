package com.siper.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.siper.app.data.PhoneNumbers

/** US-01, step 1: phone number (and name for a new subscription). */
@Composable
fun PhoneScreen(
    state: UiState,
    onSubmit: (phone: String, name: String) -> Unit,
    onSettings: () -> Unit,
    onDismissMessages: () -> Unit,
) {
    var phone by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    SiperScaffold("Siper", state, onDismissMessages, onSettings = onSettings) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Dolandırıcılığa karşı kalkanınız", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Siper, gelen SMS'leri ve aramaları kontrol eder; şüpheli bir durum olduğunda sizi ve " +
                    "güvendiğiniz yakınlarınızı uyarır.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Cep telefonu numaranız") },
                placeholder = { Text("05xx xxx xx xx") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Adınız soyadınız") },
                supportingText = { Text("Yeni abonelik için gerekli; daha önce abone olduysanız boş bırakabilirsiniz.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onSubmit(phone, name) },
                enabled = !state.loading && phone.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Doğrulama kodu gönder") }
        }
    }
}

/** US-01, step 2: the SMS verification code. */
@Composable
fun CodeScreen(
    state: UiState,
    onVerify: (String) -> Unit,
    onBack: () -> Unit,
    onDismissMessages: () -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    SiperScaffold("Doğrulama", state, onDismissMessages, onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "${PhoneNumbers.pretty(state.phone)} numarasına gönderilen 6 haneli kodu girin.",
                style = MaterialTheme.typography.bodyLarge,
            )
            state.devCode?.let { devCode ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))) {
                    Text(
                        "Geliştirme modu: SMS gönderilmedi. Kod: $devCode",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.filter(Char::isDigit).take(6) },
                label = { Text("Doğrulama kodu") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onVerify(code) },
                enabled = !state.loading && code.length == 6,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Abone ol") }
            TextButton(onClick = onBack) { Text("Numarayı değiştir") }
        }
    }
}
