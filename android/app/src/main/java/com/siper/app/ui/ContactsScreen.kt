package com.siper.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.siper.app.data.PhoneNumbers
import com.siper.app.data.TrustedContact

/** US-02: register one to three trusted contacts. */
@Composable
fun ContactsScreen(
    state: UiState,
    onAdd: (name: String, phone: String, relationship: String) -> Unit,
    onDelete: (TrustedContact) -> Unit,
    onComplete: () -> Unit,
    onBack: (() -> Unit)?,
    onDismissMessages: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var relationship by rememberSaveable { mutableStateOf(TrustedContact.RELATIONSHIPS.first()) }
    var menuOpen by remember { mutableStateOf(false) }
    val full = state.contacts.size >= 3

    SiperScaffold("Güvenilir kişiler", state, onDismissMessages, onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Yüksek riskli bir arama aldığınızda bu kişilere haber verilecek. " +
                    "En az 1, en fazla 3 kişi ekleyin.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("${state.contacts.size} / 3 kişi", style = MaterialTheme.typography.labelLarge)

            state.contacts.forEach { contact ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, contentDescription = null)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(contact.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${contact.relationship} · ${PhoneNumbers.pretty(contact.phoneNumber)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(onClick = { onDelete(contact) }, enabled = !state.loading) {
                            Icon(Icons.Filled.Delete, contentDescription = "${contact.name} kişisini sil")
                        }
                    }
                }
            }

            if (!full) {
                Text("Yeni kişi ekle", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, label = { Text("Ad soyad") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it }, label = { Text("Telefon numarası") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Box {
                    OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Yakınlık: $relationship", modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        TrustedContact.RELATIONSHIPS.forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { relationship = option; menuOpen = false })
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        onAdd(name, phone, relationship)
                        name = ""; phone = ""
                    },
                    enabled = !state.loading && name.isNotBlank() && phone.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Kişiyi ekle") }
            }

            if (!state.setupComplete) {
                Button(
                    onClick = onComplete,
                    enabled = !state.loading && state.contacts.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) { Text("Kurulumu tamamla") }
                if (state.contacts.isEmpty()) {
                    Text(
                        "Kurulumu tamamlamak için en az bir kişi eklemelisiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
