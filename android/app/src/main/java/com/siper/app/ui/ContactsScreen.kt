package com.siper.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.siper.app.ui.theme.OrganicEditorialCard
import com.siper.app.ui.theme.siperColors
import com.siper.app.ui.theme.OrganicEditorialSpacing
import com.siper.app.ui.theme.OrganicEditorialEnter
import com.siper.app.ui.theme.OrganicPrimaryButton
import com.siper.app.ui.theme.OrganicSecondaryButton
import com.siper.app.ui.theme.OrganicTextField
import com.siper.app.ui.theme.SiperCircleNetwork

@Composable
fun ContactsScreen(
    state: UiState,
    onAdd: (name: String, phone: String, relationship: String) -> Unit,
    onDelete: (TrustedContact) -> Unit,
    onComplete: () -> Unit,
    onBack: (() -> Unit)?,
    onDismissMessages: () -> Unit,
    onRetry: () -> Unit = {},
) {
    SiperScaffold("Güvenilir kişiler", state, onDismissMessages, onBack = onBack) { padding ->
        ContactsContent(
            onRetry = onRetry,
            state = state,
            onAdd = onAdd,
            onDelete = onDelete,
            onComplete = onComplete,
            showCompleteButton = !state.setupComplete,
            modifier = Modifier.fillMaxSize().padding(padding),
        )
    }
}

@Composable
fun ContactsContent(
    state: UiState,
    onAdd: (name: String, phone: String, relationship: String) -> Unit,
    onDelete: (TrustedContact) -> Unit,
    onComplete: () -> Unit,
    showCompleteButton: Boolean,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var relationship by rememberSaveable { mutableStateOf(TrustedContact.RELATIONSHIPS.first()) }
    var menuOpen by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TrustedContact?>(null) }
    deleting?.let { person ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Kişiyi kaldır") },
            text = { Text("${person.name} artık güvenlik uyarılarını almayacak.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                deleting = null
                onDelete(person)
            }) { Text("Kaldır") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { deleting = null }) { Text("Vazgeç") } }
        )
    }
    val full = state.contacts.size >= 3

    Column(
        modifier = modifier
            .padding(horizontal = OrganicEditorialSpacing.xl)
            .imePadding().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
    ) {
        Studio("Siper Çemberi",6,state.contacts.map { it.name })
        if (state.contactsStatus != ListStatus.READY) {
            ListNotice(state.contactsStatus, onRetry)
            return@Column
        }
        Text("Güvenilen kişiler (${state.contacts.size}/3)",fontWeight=FontWeight.Bold)
        state.contacts.forEach { contact ->
            OrganicEditorialEnter(visible = true) {
                OrganicEditorialCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = siperColors.background,
                ) {
                    Row(
                        modifier = Modifier.padding(OrganicEditorialSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(
                            modifier = Modifier.weight(1f).padding(start = OrganicEditorialSpacing.md),
                        ) {
                            Text(contact.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${contact.relationship} · ••• ••• ${contact.phoneNumber.takeLast(4)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { deleting = contact },
                            enabled = !state.loading,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "${contact.name} kişisini sil",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        if (!full) {
            Text(
                text = "Yeni kişi ekle",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            OrganicTextField(
                value = name,
                onValueChange = { name = it },
                label = "Ad soyad",
                modifier = Modifier.fillMaxWidth(),
            )
            OrganicTextField(
                value = phone,
                onValueChange = { phone = it },
                label = "Telefon numarası",
                placeholder = "05xx xxx xx xx",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
            Box {
                OrganicSecondaryButton(
                    text = "Yakınlık: $relationship",
                    onClick = { menuOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    TrustedContact.RELATIONSHIPS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                relationship = option
                                menuOpen = false
                            },
                        )
                    }
                }
            }
            OrganicPrimaryButton(
                text = "Kişiyi ekle",
                onClick = {
                    onAdd(name, phone, relationship)
                    name = ""
                    phone = ""
                },
                enabled = !state.loading && name.isNotBlank() && phone.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (showCompleteButton) {
            OrganicPrimaryButton(
                text = "Kurulumu tamamla",
                onClick = onComplete,
                enabled = !state.loading && state.contacts.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.contacts.isEmpty()) {
                Text(
                    text = "Kurulumu tamamlamak için en az bir kişi eklemelisiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
