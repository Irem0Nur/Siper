package com.siper.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.siper.app.data.PhoneNumbers
import com.siper.app.data.TrustedNumber
import com.siper.app.ui.theme.RiskLow

/** US-04: numbers the subscriber trusts. Their SMS and calls are always low risk. */
@Composable
fun TrustedNumbersScreen(
    state: UiState,
    onAdd: (phone: String, label: String) -> Unit,
    onDelete: (TrustedNumber) -> Unit,
    onBack: () -> Unit,
    onDismissMessages: () -> Unit,
    onRetry: () -> Unit = {},
) {
    var phone by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }

    SiperScaffold("Siper", state, onDismissMessages, onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Studio("Güvenilir numaralar",7)
            Text(
                "Bu numaralardan gelen SMS ve aramalar her zaman düşük riskli sayılır; " +
                    "örneğin ailenizin ya da bankanızın numarası. Güvenilir kişileriniz zaten bu listeye dahildir.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (state.numbersStatus != ListStatus.READY) {
                ListNotice(state.numbersStatus, onRetry)
                return@Column
            }
            if (state.trustedNumbers.isEmpty()) {
                Frost { Text("Henüz güvenilir numara eklemediniz.", style = MaterialTheme.typography.bodyLarge) }
            }
            state.trustedNumbers.forEach { number ->
                Frost() {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = RiskLow)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(number.label, fontWeight = FontWeight.SemiBold)
                            Text(PhoneNumbers.pretty(number.phoneNumber), style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onDelete(number) }, enabled = !state.loading) {
                            Icon(Icons.Filled.Delete, contentDescription = "${number.label} numarasını sil")
                        }
                    }
                }
            }

            Frost {
            Text("Numara ekle", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            OutlinedTextField(
                value = phone, onValueChange = { phone = it }, label = { Text("Telefon numarası") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = MaterialTheme.shapes.medium, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = label, onValueChange = { label = it }, label = { Text("Kimin numarası? (ör. Bankam)") },
                shape = MaterialTheme.shapes.medium, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    onAdd(phone, label)
                    phone = ""; label = ""
                },
                enabled = !state.loading && phone.isNotBlank() && label.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Güvenilir numara olarak ekle") }
            }
        }
    }
}
