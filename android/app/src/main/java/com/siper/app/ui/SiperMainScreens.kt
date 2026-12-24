package com.siper.app.ui

import android.Manifest
import androidx.compose.ui.res.painterResource
import com.siper.app.R
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.unit.sp
import com.siper.app.data.PhoneNumbers
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.siper.app.data.LinkResult
import com.siper.app.data.StoredCall
import com.siper.app.data.StoredMessage
import com.siper.app.ui.theme.OrganicEditorialCard
import com.siper.app.ui.theme.siperColors
import com.siper.app.ui.theme.OrganicEditorialEnter
import com.siper.app.ui.theme.OrganicEditorialSpacing
import com.siper.app.ui.theme.OrganicPrimaryButton
import com.siper.app.ui.theme.OrganicRiskGauge
import com.siper.app.ui.theme.OrganicRiskLabel
import com.siper.app.ui.theme.OrganicScanningGraphic
import com.siper.app.ui.theme.OrganicSecondaryButton
import com.siper.app.ui.theme.OrganicTextField
import com.siper.app.ui.theme.RiskHigh
import com.siper.app.ui.theme.SiperMark
import com.siper.app.ui.theme.riskLabel
import com.siper.app.ui.theme.riskPalette

@Composable
fun AnalysisScreen(
    state: UiState,
    onTestSms: (String) -> Unit,
    onPickRecording: () -> Unit,
    onScanInbox: () -> Unit,
    onPermissionDenied: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCallAnalysis: () -> Unit,
    calls: List<StoredCall>,
    padding: PaddingValues,
) {
    var testText by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val readSms = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) onScanInbox() else onPermissionDenied("SMS okuma")
    }

    var submitted by rememberSaveable { mutableStateOf(false) }
    if (submitted && state.loading) {
        ScanPage(false,padding)
        return
    }
    Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Studio("Mesaj\nanalizi.",0)
        Text("Kontrol edilecek mesaj",fontWeight=FontWeight.Bold)
        OutlinedTextField(testText,{testText=it},Modifier.fillMaxWidth(),minLines=3,
            placeholder={Text("Mesaj metnini yapıştırın")},shape=MaterialTheme.shapes.large)
        OrganicPrimaryButton(text="Mesajı kontrol et",enabled=testText.isNotBlank()&&!state.loading,
            onClick={submitted=true;onTestSms(testText)},modifier=Modifier.fillMaxWidth())
        OrganicSecondaryButton(text="Taranan mesajlarım",onClick=onOpenHistory,modifier=Modifier.fillMaxWidth())
        OrganicSecondaryButton(text="Gelen kutusunu tara",enabled=!state.loading,onClick={
            submitted=true
            if(granted(context,Manifest.permission.READ_SMS)) onScanInbox() else readSms.launch(Manifest.permission.READ_SMS)
        },modifier=Modifier.fillMaxWidth())
        TextButton(onClick=onOpenCallAnalysis,modifier=Modifier.fillMaxWidth()){Text("Arama ve ses kaydı analizi")}
    }
}

@Composable
fun HistoryScreen(
    messages: List<StoredMessage>,
    calls: List<StoredCall>,
    onOpenMessage: (Long?) -> Unit,
    onOpenCall: (Long?) -> Unit,
    padding: PaddingValues,
) {
    var selectedFilter by rememberSaveable { mutableStateOf("Tümü") }
    val entries = remember(messages,calls,selectedFilter) {
        (messages.filter { selectedFilter!="Arama" }.map { Triple(it.receivedAt,it,null) } +
            calls.filter { selectedFilter!="SMS" }.map { Triple(it.receivedAt,null,it) })
            .sortedByDescending { it.first }
    }
    val dateFormat = remember { java.text.SimpleDateFormat("dd MMMM yyyy", java.util.Locale.forLanguageTag("tr-TR")) }
    LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(18.dp)) {
        item { Studio("Geçmiş",7) }
        item { HistoryFilterTabs(selectedFilter){selectedFilter=it} }
        if(entries.isEmpty()) item { EmptyHistoryCard("Henüz kayıt yok.") }
        entries.groupBy { dateFormat.format(java.util.Date(it.first)) }
            .forEach { (date,day) ->
            item { Text(date,style=MaterialTheme.typography.titleMedium,modifier=Modifier.padding(top=12.dp)) }
            items(day.size) { index ->
                val (time,sms,call)=day[index]
                val level=sms?.riskLevel ?: call!!.riskLevel
                Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(24.dp).fillMaxHeight(),contentAlignment=Alignment.Center) {
                        Box(Modifier.fillMaxHeight().width(4.dp).background(steel))
                        Text("●",color=signal(level),fontSize=24.sp)
                    }
                    Frost(Modifier.padding(vertical=6.dp).clickable(role=Role.Button) {
                        if(sms!=null) onOpenMessage(sms.id) else onOpenCall(call!!.id)
                    }) {
                        Text(android.text.format.DateFormat.format("HH:mm",time).toString(),color=siperColors.muted)
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Icon(painterResource(if(sms!=null) R.drawable.line_message else R.drawable.line_call),null,
                                Modifier.size(28.dp),tint=siperColors.text)
                            Spacer(Modifier.width(10.dp))
                            Text(if(sms!=null) "SMS" else if(call?.isRecording==true) "Kayıt" else "Arama",
                                Modifier.weight(1f),fontWeight=FontWeight.Bold)
                            OrganicRiskLabel(level)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageResultScreen(
    message: StoredMessage,
    onClose: () -> Unit,
    onTrustNumber: (String, String) -> Unit,
    padding: PaddingValues,
) {
    val context = LocalContext.current
    var pendingLink by remember { mutableStateOf<LinkResult?>(null) }
    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Studio("Analiz sonucu",2)
        Verdict(message.riskLevel,message.riskScore,message.reasons)
        Frost {
            Text("Güvenlik önerisi",style=MaterialTheme.typography.titleMedium)
            Text(securityRecommendation(message.riskLevel),style=MaterialTheme.typography.bodyLarge)
        }
        Frost {
            Text(message.sender,fontWeight=FontWeight.Bold)
            Text(message.content)
            if(looksLikePhone(message.sender)) TrustNumberRow(message.sender,onTrustNumber)
        }
        message.links.forEach { link -> LinkResultCard(link=link,onClick={pendingLink=link}) }
        OrganicSecondaryButton(text="Sonucu kapat",onClick=onClose,modifier=Modifier.fillMaxWidth())
    }
    pendingLink?.let { link ->
        AlertDialog(
            onDismissRequest = { pendingLink = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (link.isDangerous) RiskHigh else Color.Gray,
                )
            },
            title = {
                Text(if (link.isDangerous) "Bu bağlantı tehlikeli olabilir" else "Bağlantıyı açmak üzeresiniz")
            },
            text = {
                Text(
                    "${link.host}\n\n${link.reason}" +
                        if (link.isDangerous) "\n\nBu sayfaya şifre, kart veya kimlik bilgisi girmeyin." else ""
                )
            },
            confirmButton = {
                TextButton(onClick = { pendingLink = null }) { Text("Açma") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingLink = null
                    openUrl(context, link.url)
                }) { Text("Yine de aç") }
            },
        )
    }
}

@Composable
private fun LinkResultCard(
    link: LinkResult,
    onClick: () -> Unit,
) {
    val dangerous = link.isDangerous
    OrganicEditorialCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .semantics(mergeDescendants = true) {
                contentDescription = if (dangerous) {
                    "Şüpheli bağlantı, ${link.host}"
                } else {
                    "Bağlantı kontrol sonucu, ${link.host}"
                }
            },
        containerColor = if (dangerous) {
            RiskHigh.copy(alpha = 0.10f)
        } else {
            siperColors.metal.copy(alpha = 0.18f)
        },
    ) {
        Column(
            modifier = Modifier.padding(OrganicEditorialSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
        ) {
            Text(
                text = if (dangerous) "Şüpheli bağlantı" else "Bağlantı kontrol sonucu",
                style = MaterialTheme.typography.titleMedium,
                color = if (dangerous) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            Text(
                text = link.host.ifBlank { link.url },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = link.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Bağlantıyı açmadan önce onay verilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CallAnalysisScreen(
    calls: List<StoredCall>,
    onBack: () -> Unit,
    onOpenCall: (Long?) -> Unit,
    onPickRecording: () -> Unit,
    loading: Boolean,
    onLookup: (String) -> Unit,
    padding: PaddingValues,
) {
    var number by rememberSaveable { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().padding(padding).imePadding(),contentPadding=PaddingValues(horizontal=20.dp,vertical=8.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { Studio("Arama\nanalizi.",3) }
        item {
            OutlinedTextField(number,{number=it},Modifier.fillMaxWidth(),label={Text("Telefon numarası")},
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone),singleLine=true,shape=MaterialTheme.shapes.large)
        }
        item { OrganicPrimaryButton(text="Numarayı kontrol et",onClick={onLookup(number)},
            enabled=!loading && number.isNotBlank(),modifier=Modifier.fillMaxWidth()) }
        item { OrganicSecondaryButton(text="Ses kaydı seç",onClick=onPickRecording,enabled=!loading,modifier=Modifier.fillMaxWidth()) }
        item {Text("Son aramalar",fontWeight=FontWeight.Bold)}
        if(calls.isEmpty()) item {EmptyHistoryCard("Henüz arama yok.")}
        items(calls,key={it.id}) { call -> CallCard(call){onOpenCall(call.id)} }
        item {TextButton(onClick=onBack){Text("Geri")}}
    }
}

private fun securityRecommendation(level: String): String = when (level.uppercase()) {
    "HIGH" -> "Bağlantılara dokunmayın, kişisel veya finansal bilgi vermeyin. Şüpheli gönderenle iletişim kurmayın."
    "MEDIUM" -> "Göndereni ayrı bir kanaldan doğrulayın. Acil veya ödeme talebi varsa dikkatli olun."
    "LOW" -> "Mesaj güvenli görünüyor; yine de kişisel bilgi veya ödeme isteği varsa doğrulama yapın."
    else -> "Sonuç doğrulanamadı. Mesajı tekrar kontrol edin veya gönderenden bağımsız doğrulama yapın."
}

private fun openUrl(context: Context, url: String) {
    val withScheme = if (url.startsWith("http://") || url.startsWith("https://")) url else "http://$url"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(withScheme)))
    } catch (e: ActivityNotFoundException) {
        // No browser installed; nothing to open.
    }
}

@Composable
fun ProfileScreen(
    state: UiState,
    onOpenContacts: () -> Unit,
    onPermissionDenied: (String) -> Unit,
    onTrustedNumbers: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    padding: PaddingValues,
    onDeveloperSettings: () -> Unit = {},
) {
    var permissions by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Profil",fontFamily=EditorialSerif,fontSize=36.sp)
        Studio(state.subscriberName + if(state.phone.isBlank()) "" else "\n••• ••• "+state.phone.takeLast(4),8)
        Frost {
            @Composable fun Option(label:String, icon:Int, action:()->Unit) {
                Row(Modifier.fillMaxWidth().heightIn(min=50.dp).clickable(role=Role.Button,onClick=action),
                    verticalAlignment=Alignment.CenterVertically) {
                    when(icon) {
                        -1 -> Icon(Icons.Filled.Settings,null)
                        -2 -> Icon(Icons.AutoMirrored.Filled.ExitToApp,null)
                        -3 -> Icon(Icons.Filled.Lock,null)
                        else -> Icon(painterResource(icon),null,Modifier.size(24.dp))
                    }
                    Text(label,Modifier.weight(1f).padding(horizontal=12.dp),fontWeight=FontWeight.Medium)
                    Text("›",fontSize=24.sp)
                }
            }
            Option("Güvenlik izinleri",-3){permissions=!permissions}
            if(permissions) ProtectionCard(onPermissionDenied)
            Option("Güvenilen kişiler",R.drawable.line_people,onOpenContacts)
            Option("Güvenilir numaralar",R.drawable.line_call,onTrustedNumbers)
            HorizontalDivider(color=siperColors.metal)
            Option("Görünüm · "+if(siperColors.dark)"ZIRH" else "SİPER",R.drawable.line_home,onSettings)
            if (com.siper.app.BuildConfig.DEBUG) {
                Option("Geliştirici Ayarları", -1, onDeveloperSettings)
            }
            HorizontalDivider(color=siperColors.metal)
            Option("Çıkış yap",-2,onLogout)
        }
    }
}

@Composable
private fun HistoryFilterTabs(
    selected: String,
    onSelected: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
    ) {
        listOf("Tümü", "SMS", "Arama").forEach { label ->
            val active = selected == label
            if (active) {
                OrganicPrimaryButton(
                    text = label,
                    onClick = { onSelected(label) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                OrganicSecondaryButton(
                    text = label,
                    onClick = { onSelected(label) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(text: String) {
    OrganicEditorialCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = siperColors.background,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(OrganicEditorialSpacing.xl),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
