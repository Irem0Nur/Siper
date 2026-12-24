package com.siper.app.ui

import android.Manifest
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

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(
            start = OrganicEditorialSpacing.xl,
            end = OrganicEditorialSpacing.xl,
            top = OrganicEditorialSpacing.xxl,
            bottom = OrganicEditorialSpacing.xxxl,
        ),
        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm)) {
                Text(
                    text = "Mesaj analizi",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Bir mesajı kontrol edin veya gelen kutunuzdaki son sonuçları tarayın.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            OrganicEditorialCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = siperColors.background,
            ) {
                Column(
                    modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
                ) {
                    Text(
                        text = "Mesaj analizi",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OrganicTextField(
                        value = testText,
                        onValueChange = { testText = it },
                        label = "Şüpheli mesaj",
                        placeholder = "Mesaj metnini buraya yapıştırın",
                        supportingText = "Metin mevcut Siper API sözleşmesiyle analiz edilir.",
                        singleLine = false,
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OrganicPrimaryButton(
                        text = "Mesajı kontrol et",
                        onClick = {
                            onTestSms(testText)
                            testText = ""
                        },
                        enabled = !state.loading && testText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OrganicScanningGraphic(
                        active = state.loading,
                        modifier = Modifier.fillMaxWidth(),
                        size = 150.dp,
                    )
                    OrganicSecondaryButton(
                        text = "Telefondaki mesajları tara",
                        onClick = {
                            if (granted(context, Manifest.permission.READ_SMS)) {
                                onScanInbox()
                            } else {
                                readSms.launch(Manifest.permission.READ_SMS)
                            }
                        },
                        enabled = !state.loading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Gelen kutunuzdaki son 30 mesaj kontrol edilir; daha önce taranan mesajlar atlanır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            OrganicEditorialCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = siperColors.accent.copy(alpha = 0.16f),
            ) {
                Column(
                    modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.md),
                ) {
                    Text(
                        text = "Arama analizi",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (calls.isEmpty()) {
                            "Henüz cihazda kayıtlı arama kontrol sonucu yok."
                        } else {
                            "${calls.size} arama kontrol sonucu kayıtlı."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OrganicSecondaryButton(
                        text = "Arama sonuçlarını gör",
                        onClick = onOpenCallAnalysis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        item {
            OrganicSecondaryButton(
                text = "Kontrol edilen mesaj geçmişi",
                onClick = onOpenHistory,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OrganicEditorialCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = siperColors.glass.copy(alpha = 0.24f),
            ) {
                Column(
                    modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
                ) {
                    Text(
                        text = "Ses analizi",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Görüşme kaydını seçin veya kayıt uygulamasından Siper ile paylaşın. Gönderdiğiniz kayıt metne çevrilip dolandırıcılık senaryolarıyla karşılaştırılır.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OrganicSecondaryButton(
                        text = "Kayıt seç",
                        onClick = onPickRecording,
                        enabled = !state.loading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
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
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(
            start = OrganicEditorialSpacing.xl,
            end = OrganicEditorialSpacing.xl,
            top = OrganicEditorialSpacing.xxl,
            bottom = OrganicEditorialSpacing.xxxl,
        ),
        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm)) {
                Text(
                    text = "Geçmiş",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Cihazda kayıtlı SMS ve arama kontrol sonuçları.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            HistoryFilterTabs(
                selected = selectedFilter,
                onSelected = { selectedFilter = it },
            )
        }
        if (selectedFilter != "Arama") {
        item {
            Text(
                text = "Kontrol edilen mesajlar",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (messages.isEmpty()) {
            item {
                EmptyHistoryCard("Henüz kontrol edilen mesaj yok.")
            }
        }
        items(messages, key = { "history-message-${it.id}" }) { message ->
            MessageCard(message, onClick = { onOpenMessage(message.id) })
        }
        }
        if (selectedFilter != "SMS") {
        item {
            Text(
                text = "Kontrol edilen aramalar",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (calls.isEmpty()) {
            item {
                EmptyHistoryCard("Henüz kontrol edilen arama yok.")
            }
        }
        items(calls, key = { "history-call-${it.id}" }) { call ->
            CallCard(call) { onOpenCall(call.id) }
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
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    val palette = riskPalette(message.riskLevel)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = OrganicEditorialSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Sonuç ekranını kapat",
                )
            }
            Text(
                text = "Mesaj analizi sonucu",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        OrganicEditorialEnter(visible = true) {
            Column(
                modifier = Modifier.padding(horizontal = OrganicEditorialSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
            ) {
                OrganicRiskGauge(
                    level = message.riskLevel,
                    riskScore = message.riskScore,
                    modifier = Modifier.fillMaxWidth(),
                    size = 210.dp,
                )
                OrganicRiskLabel(message.riskLevel)
                if (message.riskLevel.uppercase() != "UNKNOWN") {
                    Text(
                        text = "Risk puanı ${message.riskScore}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (siperColors.dark) siperColors.text else palette.onContainer,
                    )
                }
                Text(
                    text = "Gönderen: ${message.sender}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (looksLikePhone(message.sender)) TrustNumberRow(message.sender, onTrustNumber)
            }
        }

        OrganicEditorialEnter(visible = true) {
            Column(
                modifier = Modifier.padding(
                    start = OrganicEditorialSpacing.xl,
                    end = OrganicEditorialSpacing.xl,
                    top = OrganicEditorialSpacing.xxl,
                    bottom = OrganicEditorialSpacing.xxxl,
                ),
                verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
            ) {
                OrganicEditorialCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = siperColors.background,
                ) {
                    Column(
                        modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
                    ) {
                        Text(
                            text = "Kontrol edilen mesaj",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                OrganicEditorialCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(),
                    containerColor = palette.container,
                ) {
                    Column(
                        modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.md),
                    ) {
                        Text(
                            text = "Backend analizi",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onContainer,
                        )
                        if (message.reasons.isEmpty()) {
                            Text(
                                text = "Bu sonuç için açıklama verilmedi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onContainer,
                            )
                        } else {
                            message.reasons.forEach { reason ->
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.onContainer,
                                )
                            }
                        }
                        OrganicSecondaryButton(
                            text = if (detailsExpanded) "Detayları gizle" else "Güvenlik önerilerini göster",
                            onClick = { detailsExpanded = !detailsExpanded },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (detailsExpanded) {
                            HorizontalDivider()
                            Text(
                                text = securityRecommendation(message.riskLevel),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onContainer,
                            )
                        }
                    }
                }

                if (message.links.isNotEmpty()) {
                    Text(
                        text = "Bağlantılar",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    message.links.forEach { link ->
                        LinkResultCard(
                            link = link,
                            onClick = { pendingLink = link },
                        )
                    }
                }

                OrganicPrimaryButton(
                    text = "Sonucu kapat",
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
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
                color = if (dangerous) RiskHigh else MaterialTheme.colorScheme.primary,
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
    padding: PaddingValues,
) {
    val latest = calls.firstOrNull()
    val palette = riskPalette(latest?.riskLevel.orEmpty())

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(
            start = OrganicEditorialSpacing.xl,
            end = OrganicEditorialSpacing.xl,
            top = OrganicEditorialSpacing.lg,
            bottom = OrganicEditorialSpacing.xxxl,
        ),
        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Arama analizi ekranını kapat",
                    )
                }
                Text(
                    text = "Arama analizi",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        item {
            OrganicSecondaryButton(
                text = "Görüşme kaydı seç",
                onClick = onPickRecording,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (latest == null) {
            item {
                EmptyHistoryCard("Henüz arama kontrol sonucu yok.")
            }
        } else {
            item {
                OrganicEditorialEnter(visible = true) {
                    OrganicEditorialCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = palette.container,
                    ) {
                        Column(
                            modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
                        ) {
                            OrganicRiskGauge(
                                level = latest.riskLevel,
                                riskScore = latest.riskScore,
                                modifier = Modifier.fillMaxWidth(),
                                size = 190.dp,
                            )
                            OrganicRiskLabel(latest.riskLevel)
                            Text(
                                text = latest.number.ifBlank { "Gizli numara" },
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.onContainer,
                            )
                            if (latest.riskLevel.uppercase() != "UNKNOWN") {
                                Text(
                                    text = "Risk puanı ${latest.riskScore}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.onContainer,
                                )
                            }
                            Text(
                                text = riskLabel(latest.riskLevel),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.onContainer,
                            )
                            TextButton(onClick = { onOpenCall(latest.id) }) {
                                Text("Arama ayrıntıları", color = palette.onContainer)
                            }
                        }
                    }
                }
            }
            item {
                OrganicEditorialCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = siperColors.background,
                ) {
                    Column(
                        modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
                    ) {
                        Text(
                            text = "Şikayet / kontrol nedeni",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (latest.reasons.isEmpty()) {
                            Text(
                                text = "Bu arama için açıklama verilmedi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            latest.reasons.forEach { reason ->
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    text = "Önceki arama sonuçları",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(calls.drop(1), key = { "call-analysis-${it.id}" }) { call ->
                CallCard(call) { onOpenCall(call.id) }
            }
        }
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
    onTrustedNumbers: () -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    padding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(
            start = OrganicEditorialSpacing.xl,
            end = OrganicEditorialSpacing.xl,
            top = OrganicEditorialSpacing.xxl,
            bottom = OrganicEditorialSpacing.xxxl,
        ),
        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
    ) {
        item {
            Text(
                text = "Profil",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        item {
            OrganicEditorialCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = siperColors.metal.copy(alpha = 0.22f),
            ) {
                Row(
                    modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SiperMark(size = 96.dp)
                    Column(
                        modifier = Modifier.padding(start = OrganicEditorialSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
                    ) {
                        Text(
                            text = state.subscriberName.ifBlank { "Siper kullanıcı" },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${state.contacts.size} güvenilir kişi",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

        }
        item {
            OrganicPrimaryButton(
                text = "Güvenilir kişileri yönet",
                onClick = onOpenContacts,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OrganicSecondaryButton(
                text = "Güvenilir numaralar",
                onClick = onTrustedNumbers,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OrganicSecondaryButton(
                text = "Ayarlar",
                onClick = onSettings,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OrganicSecondaryButton(
                text = "Çıkış yap",
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
            )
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
