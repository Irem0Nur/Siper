package com.siper.app.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.siper.app.data.LinkResult
import com.siper.app.data.StoredCall
import com.siper.app.data.StoredMessage
import com.siper.app.ui.theme.RiskHigh
import com.siper.app.ui.theme.RiskLow
import com.siper.app.ui.theme.riskColor
import com.siper.app.ui.theme.riskLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: UiState,
    messages: List<StoredMessage>,
    calls: List<StoredCall>,
    onTestSms: (String) -> Unit,
    onScanInbox: () -> Unit,
    onPermissionDenied: (String) -> Unit,
    onOpenMessage: (Long?) -> Unit,
    onContacts: () -> Unit,
    onTrustedNumbers: () -> Unit,
    onRecordingPicked: (Uri?) -> Unit,
    onSendRecording: (callerNumber: String) -> Unit,
    onCancelRecording: () -> Unit,
    onOpenCall: (Long?) -> Unit,
    onTrustNumber: (phone: String, label: String) -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    onDismissMessages: () -> Unit,
) {
    var testText by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val readSms = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) onScanInbox() else onPermissionDenied("SMS okuma")
    }
    val openMessage = messages.firstOrNull { it.id == state.openMessageId }
    val openCall = calls.firstOrNull { it.id == state.openCallId }
    val pickRecording = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), onRecordingPicked)

    SiperScaffold("Siper", state, onDismissMessages, onSettings = onSettings) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Merhaba ${state.subscriberName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            item { ProtectionCard() }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Bir mesajı kontrol et", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Şüphelendiğiniz bir mesajı yapıştırın ya da telefondaki mesajları taratın.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            value = testText,
                            onValueChange = { testText = it },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onTestSms(testText); testText = "" },
                                enabled = !state.loading && testText.isNotBlank(),
                            ) { Text("Kontrol et") }
                            OutlinedButton(
                                onClick = {
                                    if (granted(context, Manifest.permission.READ_SMS)) onScanInbox()
                                    else readSms.launch(Manifest.permission.READ_SMS)
                                },
                                enabled = !state.loading,
                            ) { Text("Telefondaki mesajları tara") }
                        }
                        Text(
                            "Gelen kutunuzdaki son 30 mesaj kontrol edilir; daha önce taranan mesajlar atlanır.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            item {
                // US-08: Android does not let apps hear calls, so the user records the
                // call with the phone's recorder and sends the recording here.
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Bir görüşme kaydını kontrol et", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Şüpheli bir aramayı telefonunuzun arama kaydı özelliğiyle kaydedin. Kaydı buradan seçin " +
                                "ya da kayıt uygulamasında Paylaş → Siper deyin. Konuşma metne çevrilir ve bilinen " +
                                "dolandırıcılık senaryolarıyla karşılaştırılır.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = { pickRecording.launch("audio/*") }, enabled = !state.loading) {
                            Text("Kayıt seç")
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onContacts) { Text("Güvenilir kişiler (${state.contacts.size})") }
                    OutlinedButton(onClick = onTrustedNumbers) { Text("Güvenilir numaralar") }
                }
            }
            item { TextButton(onClick = onLogout) { Text("Çıkış yap") } }
            item {
                Text("Kontrol edilen aramalar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }
            if (calls.isEmpty()) {
                item {
                    Text(
                        "Henüz arama yok. Rehberinizde kayıtlı olmayan numaralardan gelen aramalar kontrol edilip burada listelenir.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            items(calls.take(5), key = { "call-${it.id}" }) { call -> CallCard(call, onClick = { onOpenCall(call.id) }) }
            item {
                Text("Kontrol edilen mesajlar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }
            if (messages.isEmpty()) {
                item {
                    Text(
                        "Henüz mesaj yok. Gelen SMS'ler otomatik olarak kontrol edilip burada listelenir.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            items(messages, key = { it.id }) { message ->
                MessageCard(message, onClick = { onOpenMessage(message.id) })
            }
        }
    }

    if (openMessage != null) {
        MessageDialog(openMessage, onDismiss = { onOpenMessage(null) }, onTrust = onTrustNumber)
    }
    if (openCall != null) {
        CallDialog(openCall, onDismiss = { onOpenCall(null) }, onTrust = onTrustNumber)
    }
    if (state.pendingRecording != null) {
        RecordingDialog(onSend = onSendRecording, onCancel = onCancelRecording)
    }
}

/** Asks who made the recorded call before the recording is sent (US-08). */
@Composable
private fun RecordingDialog(onSend: (String) -> Unit, onCancel: () -> Unit) {
    var number by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Görüşme kaydını kontrol et") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Sizi arayan numarayı biliyorsanız yazın; şikayet kayıtları da kontrol edilir. Bilmiyorsanız boş bırakın.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Arayan numara (isteğe bağlı)") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSend(number) }) { Text("Gönder") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Vazgeç") } },
    )
}

/** A checked call with its reasons; a recorded call also shows its transcript (US-07, US-08, US-11). */
@Composable
private fun CallDialog(call: StoredCall, onDismiss: () -> Unit, onTrust: (String, String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = riskColor(call.riskLevel), shape = CircleShape) {
                    Text(
                        riskLabel(call.riskLevel),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("Risk puanı ${call.riskScore}", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Arayan: ${call.number.ifBlank { "bilinmiyor" }}", style = MaterialTheme.typography.labelLarge)
                if (call.isRecording) {
                    val length = call.durationSeconds?.let { "${it.toInt() / 60} dk ${it.toInt() % 60} sn" } ?: "?"
                    val took = call.processingSeconds?.let { " · metne çevirme ${it.toInt()} sn" } ?: ""
                    Text("Kayıt: $length$took", style = MaterialTheme.typography.bodySmall)
                    if (call.scenarios.isNotEmpty()) {
                        Text(
                            "Benzeyen senaryo: " + call.scenarios.joinToString(", "),
                            color = RiskHigh,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDivider()
                    Text("Konuşmanın metni", style = MaterialTheme.typography.labelLarge)
                    Text(call.transcript.orEmpty().ifBlank { "(Anlaşılır bir konuşma bulunamadı.)" }, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                call.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                if (looksLikePhone(call.number)) TrustNumberRow(call.number, onTrust)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
    )
}

/** "Trust this number" with a short name, shown in message and call details (US-04). */
@Composable
private fun TrustNumberRow(number: String, onTrust: (String, String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    if (!open) {
        TextButton(onClick = { open = true }) { Text("Bu numaraya güven") }
        return
    }
    HorizontalDivider()
    OutlinedTextField(
        value = label,
        onValueChange = { label = it },
        label = { Text("Kimin numarası?") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    TextButton(onClick = { onTrust(number, label) }, enabled = label.isNotBlank()) { Text("Güvenilir numaralara ekle") }
}

private fun looksLikePhone(text: String) = text.count(Char::isDigit) >= 10 && text.none(Char::isLetter)

/** Shows which permissions Siper still needs and lets the user grant them. */
@Composable
private fun ProtectionCard() {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }
    val role = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh++ }

    // The statuses are read again whenever `refresh` changes (screen resumed or a request returned).
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    val smsOk = remember(refresh) { granted(context, Manifest.permission.RECEIVE_SMS) }
    val notificationsOk = remember(refresh) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val callAvailable = remember { roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true }
    val callOk = remember(refresh) { callAvailable && roleManager!!.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) }
    val allOk = smsOk && notificationsOk && callOk

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (allOk) RiskLow.copy(alpha = 0.12f) else RiskHigh.copy(alpha = 0.08f)
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (allOk) "Koruma açık" else "Koruma tam değil",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            StatusRow("SMS kontrolü", smsOk)
            StatusRow("Uyarı bildirimleri", notificationsOk)
            StatusRow(if (callAvailable) "Arama kontrolü" else "Arama kontrolü (bu cihazda yok)", callOk)
            if (!smsOk || !notificationsOk) {
                OutlinedButton(onClick = {
                    val wanted = mutableListOf(Manifest.permission.RECEIVE_SMS)
                    if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
                    permissions.launch(wanted.toTypedArray())
                }) { Text("SMS ve bildirim izni ver") }
            }
            if (callAvailable && !callOk) {
                OutlinedButton(onClick = {
                    role.launch(roleManager!!.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                }) { Text("Siper'i arama kontrol uygulaması yap") }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = if (ok) "açık" else "kapalı",
            tint = if (ok) RiskLow else RiskHigh,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

private fun granted(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private val dateFormat = SimpleDateFormat("d MMM HH:mm", Locale("tr"))

@Composable
private fun MessageCard(message: StoredMessage, onClick: () -> Unit) {
    val color = riskColor(message.riskLevel)
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (message.isWarning) color.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RiskBadge(message)
                Spacer(Modifier.width(8.dp))
                Text(
                    message.sender,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(dateFormat.format(Date(message.receivedAt)), style = MaterialTheme.typography.labelSmall)
            }
            Text(message.content, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            if (message.isWarning) {
                Text(
                    message.reasons.firstOrNull().orEmpty(),
                    color = color,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** One checked incoming call (US-07). */
@Composable
private fun CallCard(call: StoredCall, onClick: () -> Unit) {
    val color = riskColor(call.riskLevel)
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (call.isWarning) color.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface
        ),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = color, shape = CircleShape) {
                    Text(
                        riskLabel(call.riskLevel),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    (if (call.isRecording) "🎙 Kayıt · " else "📞 ") + call.number.ifBlank { if (call.isRecording) "arayan bilinmiyor" else "Gizli numara" },
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(dateFormat.format(Date(call.receivedAt)), style = MaterialTheme.typography.labelSmall)
            }
            Text(
                call.reasons.joinToString(" "),
                color = if (call.isWarning) color else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RiskBadge(message: StoredMessage) {
    // Adverts are not dangerous but are not "safe-looking" personal messages either.
    val color = if (message.isAdvert) AdvertColor else riskColor(message.riskLevel)
    val label = if (message.isAdvert) "Reklam" else riskLabel(message.riskLevel)
    Surface(color = color, shape = CircleShape) {
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

private val AdvertColor = Color(0xFF5C6B8A)

/** Message details with every reason; links ask for confirmation before they open (US-06). */
@Composable
private fun MessageDialog(message: StoredMessage, onDismiss: () -> Unit, onTrust: (String, String) -> Unit) {
    val context = LocalContext.current
    var pendingLink by remember { mutableStateOf<LinkResult?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RiskBadge(message)
                Spacer(Modifier.width(8.dp))
                Text("Risk puanı ${message.riskScore}", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Gönderen: ${message.sender}", style = MaterialTheme.typography.labelLarge)
                Text(message.content, style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
                message.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                if (message.links.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Bağlantılar", style = MaterialTheme.typography.labelLarge)
                    message.links.forEach { link ->
                        Text(
                            link.url,
                            color = if (link.isDangerous) RiskHigh else MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.clickable { pendingLink = link },
                        )
                    }
                }
                if (looksLikePhone(message.sender)) TrustNumberRow(message.sender, onTrust)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
    )

    pendingLink?.let { link ->
        AlertDialog(
            onDismissRequest = { pendingLink = null },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = if (link.isDangerous) RiskHigh else Color.Gray) },
            title = { Text(if (link.isDangerous) "Bu bağlantı tehlikeli olabilir" else "Bağlantıyı açmak üzeresiniz") },
            text = {
                Text(
                    "${link.host}\n\n${link.reason}" +
                        if (link.isDangerous) "\n\nBu sayfaya şifre, kart veya kimlik bilgisi girmeyin." else ""
                )
            },
            confirmButton = { TextButton(onClick = { pendingLink = null }) { Text("Açma") } },
            dismissButton = {
                TextButton(onClick = {
                    pendingLink = null
                    openUrl(context, link.url)
                }) { Text("Yine de aç") }
            },
        )
    }
}

private fun openUrl(context: Context, url: String) {
    val withScheme = if (url.startsWith("http://") || url.startsWith("https://")) url else "http://$url"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(withScheme)))
    } catch (e: ActivityNotFoundException) {
        // No browser installed; nothing to open.
    }
}
