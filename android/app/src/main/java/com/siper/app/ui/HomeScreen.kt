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
import androidx.compose.foundation.Image
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.siper.app.data.LinkResult
import com.siper.app.data.StoredCall
import com.siper.app.data.StoredMessage
import com.siper.app.R
import com.siper.app.ui.theme.OrganicEditorialCard
import com.siper.app.ui.theme.siperColors
import com.siper.app.ui.theme.OrganicEditorialShapeTokens
import com.siper.app.ui.theme.OrganicEditorialSpacing
import com.siper.app.ui.theme.OrganicRiskLabel
import com.siper.app.ui.theme.OrganicSecondaryButton
import com.siper.app.ui.theme.ProtectionSymbol
import com.siper.app.ui.theme.RiskHigh
import com.siper.app.ui.theme.RiskLow
import com.siper.app.ui.theme.riskLabel
import com.siper.app.ui.theme.riskPalette
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextDecoration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: UiState,
    messages: List<StoredMessage>,
    calls: List<StoredCall>,
    onOpenAnalysis: () -> Unit,
    onOpenCallAnalysis: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCircle: () -> Unit,
    onPermissionDenied: (String) -> Unit,
    onOpenMessage: (Long?) -> Unit,
    onOpenCall: (Long?) -> Unit,
    padding: PaddingValues,
    onSettings: () -> Unit,
) {
    var details by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = details) { details = false }
    if (!details) {
        ProtectionHome(padding, onSettings, onOpenAnalysis, onOpenCallAnalysis, onOpenCircle) {
            details = true
        }
        return
    }

    SystemBarIcons(darkStatus = !siperColors.dark, darkNavigation = !siperColors.dark)
    val warningMessages = messages.filter { it.isWarning }.take(3)
    val warningCalls = calls.filter { it.isWarning }.take(3)
    val riskCount = messages.count { it.isWarning } + calls.count { it.isWarning }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(siperColors.background).statusBarsPadding()
            .padding(bottom = padding.calculateBottomPadding()).padding(horizontal = 16.dp),
        contentPadding = PaddingValues(
            start = 0.dp,
            end = 0.dp,
            top = 0.dp,
            bottom = OrganicEditorialSpacing.xxxl,
        ),
        verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { details = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Ana ekrana dön")
                }
                Text("Koruma durumu", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onOpenHistory) { Text("Geçmiş") }
            }
            if (state.subscriberName.isNotBlank()) {
                Text("Merhaba ${state.subscriberName}", style = MaterialTheme.typography.titleMedium)
            }
        }
        item { ProtectionCard(onPermissionDenied = onPermissionDenied) }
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
                        text = "Kontrol özeti",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
                    ) {
                        StatCell(
                            value = messages.size.toString(),
                            label = "SMS",
                            modifier = Modifier.weight(1f),
                        )
                        StatCell(
                            value = calls.size.toString(),
                            label = "Arama",
                            modifier = Modifier.weight(1f),
                        )
                        StatCell(
                            value = riskCount.toString(),
                            label = "Risk",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = "İstatistikler cihazda kayıtlı gerçek kontrol sonuçlarından oluşur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "Son risk uyarıları",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Gerçek sonuçlar",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (warningMessages.isEmpty() && warningCalls.isEmpty()) {
            item {
                OrganicEditorialCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = siperColors.background,
                ) {
                    Text(
                        text = "Henüz riskli kontrol sonucu yok. Yeni SMS veya arama kontrolü sonucunda uyarılar burada görünür.",
                        modifier = Modifier.padding(OrganicEditorialSpacing.xl),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(warningMessages, key = { "warning-message-${it.id}" }) { message ->
            MessageCard(message, onClick = { onOpenMessage(message.id) })
        }
        items(warningCalls.take(3), key = { "warning-call-${it.id}" }) { call ->
            CallCard(call) { onOpenCall(call.id) }
        }
    }

}

/** Asks who made the recorded call before the recording is sent (US-08). */
@Composable
internal fun RecordingDialog(uri: Uri, onSend: (String) -> Unit, onCancel: () -> Unit) {
    var number by rememberSaveable(uri) { mutableStateOf("") }
    var consent by rememberSaveable(uri) { mutableStateOf(false) }
    val resolver = LocalContext.current.contentResolver
    var file by remember(uri) { mutableStateOf("Ses kaydı") }
    androidx.compose.runtime.LaunchedEffect(uri) {
        file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { resolver.query(uri,arrayOf("_display_name","_size"),null,null,null)?.use {
                if(it.moveToFirst()) it.getString(0) + if(it.isNull(1)) "" else " · ${it.getLong(1)/1024} KB" else null
            } }.getOrNull() ?: "Ses kaydı"
        }
    }
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = siperColors.background,
        title = { Text("Ses kaydı analizi",fontFamily=EditorialSerif) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Studio("",4)
                Text(file,fontWeight=FontWeight.Bold)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(consent,{consent=it})
                    Text("Kaydı analiz için göndermeyi onaylıyorum.")
                }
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
        confirmButton = { TextButton(enabled = consent, onClick = { onSend(number) }) { Text("Gönder") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Vazgeç") } },
    )
}

/** A checked call with its reasons; a recorded call also shows its transcript (US-07, US-08, US-11). */
@Composable
internal fun CallDialog(call: StoredCall, onDismiss: () -> Unit, onTrust: (String, String) -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest=onDismiss,
        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize(),color=siperColors.background) {
            Column(Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                TextButton(onClick=onDismiss) { Text("←  Geri") }
                Studio("Arama ayrıntıları",5)
                Verdict(call.riskLevel,call.riskScore,call.reasons)
                Text(android.text.format.DateFormat.format("dd MMM yyyy HH:mm",call.receivedAt).toString())
                Text("Arayan: ${call.number.ifBlank { "bilinmiyor" }}", style = MaterialTheme.typography.labelLarge)
                if (call.isRecording) {
                    val length = call.durationSeconds?.let { "${it.toInt() / 60} dk ${it.toInt() % 60} sn" } ?: "?"
                    val took = call.processingSeconds?.let { " · metne çevirme ${it.toInt()} sn" } ?: ""
                    Text("Kayıt: $length$took", style = MaterialTheme.typography.bodySmall)
                    if (call.scenarios.isNotEmpty()) {
                        Text(
                            "Benzeyen senaryo: " + call.scenarios.joinToString(", "),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    HorizontalDivider()
                    Text("Konuşmanın metni", style = MaterialTheme.typography.labelLarge)
                    Text(call.transcript.orEmpty().ifBlank { "(Anlaşılır bir konuşma bulunamadı.)" }, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
                if (looksLikePhone(call.number)) TrustNumberRow(call.number, onTrust)
                OrganicSecondaryButton(text="Kapat",onClick=onDismiss,modifier=Modifier.fillMaxWidth())
            }
        }
    }
}

/** "Trust this number" with a short name, shown in message and call details (US-04). */
@Composable
internal fun TrustNumberRow(number: String, onTrust: (String, String) -> Unit) {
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

internal fun looksLikePhone(text: String) = text.count(Char::isDigit) >= 10 && text.none(Char::isLetter)

@Composable
private fun ProtectionHome(
    padding: PaddingValues,
    onSettings: () -> Unit,
    onMessage: () -> Unit,
    onCall: () -> Unit,
    onCircle: () -> Unit,
    onDetails: () -> Unit,
) {
    SystemBarIcons(darkStatus = false, darkNavigation = !siperColors.dark)
    val colors = siperColors
    BoxWithConstraints(
        Modifier.fillMaxSize().background(colors.background).padding(bottom = padding.calculateBottomPadding()),
        contentAlignment = Alignment.TopCenter,
    ) {
        val width = maxWidth.coerceAtMost(560.dp)
        val margin = width * .052f
        val photoHeight = width * 1.25f
        val headerSize = (width.value * .123f).sp
        val stacked = LocalDensity.current.fontScale > 1.45f
        Box(Modifier.width(width).verticalScroll(rememberScrollState())) {
            Image(
                painterResource(colors.hero), null,
                Modifier.fillMaxWidth().height(photoHeight).drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = .49f), .28f to Color.Transparent,
                        .74f to Color.Transparent, .88f to colors.background, 1f to colors.background,
                    ))
                },
                contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
            )
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding()
                    .padding(top = 10.dp, start = width * .064f, end = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SiperSignature(width * .36f, horizontal = true)
                Spacer(Modifier.weight(1f))
                SettingsAction(onSettings)
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = margin)
                    .padding(top = width * 1.045f, bottom = 12.dp),
            ) {
                Text(
                    "Birlikte daha\ngüvendeyiz.",
                    fontFamily = EditorialSerif, fontSize = headerSize, lineHeight = headerSize * .91f,
                    color = colors.text, letterSpacing = (-.6).sp,
                    modifier = Modifier.padding(start = 4.dp).semantics { heading() },
                )
                Spacer(Modifier.height(width * .055f))
                if (stacked) {
                    GlassActionButton("Mesaj analizi", R.drawable.line_message, onMessage, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    GlassActionButton("Arama analizi", R.drawable.line_call, onCall, Modifier.fillMaxWidth())
                } else {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(width * .032f)) {
                        GlassActionButton("Mesaj\nanalizi", R.drawable.line_message, onMessage, Modifier.weight(1f))
                        GlassActionButton("Arama\nanalizi", R.drawable.line_call, onCall, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(width * .034f))
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                        .background(colors.surface.copy(alpha = .55f))
                        .border(1.dp, colors.metal, shape)
                        .clickable(role = Role.Button, onClick = onDetails)
                        .padding(start = 18.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Koruma durumunu görüntüle", Modifier.weight(1f), color = colors.text,
                        fontSize = (width.value * .042f).coerceIn(15f, 21f).sp)
                    Icon(painterResource(R.drawable.line_next), null, tint = colors.text)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onCircle).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(painterResource(R.drawable.line_people), null, Modifier.size(28.dp), tint = colors.text)
                    Text("Siper Çemberi", color = colors.text, fontSize = 19.sp, textDecoration = TextDecoration.Underline)
                }
            }
        }
    }
}

@Composable
private fun GlassActionButton(title: String, icon: Int, onClick: () -> Unit, modifier: Modifier) {
    val colors = siperColors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.shadow(4.dp, shape).clip(shape)
            .background(Brush.linearGradient(
                if (colors.dark) listOf(colors.metal, colors.surface, colors.background)
                else listOf(Color.White, colors.glass, colors.surface)
            ))
            .border(1.dp, Brush.linearGradient(listOf(colors.glass, colors.metal, colors.glass)), shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Image(
            painterResource(R.drawable.glass_tile), null,
            Modifier.matchParentSize().graphicsLayer { scaleY = if (icon == R.drawable.line_call) -1f else 1f },
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
            alpha = if (colors.dark) .30f else .11f,
            contentScale = ContentScale.FillBounds,
        )
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Icon(painterResource(icon), null, Modifier.size(32.dp), tint = colors.text)
            Spacer(Modifier.height(5.dp))
            Text(title, fontFamily = EditorialSerif, fontSize = 25.sp, lineHeight = 24.sp, color = colors.text)
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    val animatedValue by animateIntAsState(
        targetValue = value.toIntOrNull() ?: 0,
        animationSpec = tween(durationMillis = 450),
        label = "statCounter",
    )
    OrganicEditorialCard(
        modifier = modifier,
        containerColor = siperColors.surface,
    ) {
        Column(
            modifier = Modifier.padding(OrganicEditorialSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.xs),
        ) {
            Text(
                text = animatedValue.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun ProtectionCard(onPermissionDenied: (String) -> Unit) {
    if (LocalInspectionMode.current) {
        PreviewProtectionCard()
    } else {
        LiveProtectionCard(onPermissionDenied)
    }
}

@Composable
private fun PreviewProtectionCard() {
    OrganicEditorialCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = siperColors.glass.copy(alpha = 0.22f),
    ) {
        Column(
            modifier = Modifier.padding(OrganicEditorialSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
        ) {
            ProtectionSymbol(size = 180.dp)
            Text(
                text = "Koruma durumu",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            StatusRow("SMS kontrolü", false)
            StatusRow("Uyarı bildirimleri", false)
            StatusRow("Arama kontrolü", false)
        }
    }
}

@Composable
private fun LiveProtectionCard(onPermissionDenied: (String) -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        refresh++
        if (result.any { !it.value }) onPermissionDenied("SMS veya bildirim")
    }
    val role = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refresh++
    }

    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    val smsOk = remember(refresh) {
        granted(context, Manifest.permission.RECEIVE_SMS)
    }
    val notificationsOk = remember(refresh) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val callAvailable = remember {
        roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
    }
    val callOk = remember(refresh) {
        callAvailable && roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
    }
    val allOk = smsOk && notificationsOk && callOk

    OrganicEditorialCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (allOk) {
            siperColors.metal.copy(alpha = 0.24f)
        } else {
            siperColors.glass.copy(alpha = 0.22f)
        },
    ) {
        Column(
            modifier = Modifier.padding(OrganicEditorialSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.lg),
        ) {
            ShieldLayers(smsOk,notificationsOk,callOk)
            Text(
                text = if (allOk) "İzinler tamam" else "Eksik izinler var",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = if (allOk) {
                    "İzinler verildi. Tüm riskler tespit edilemeyebilir."
                } else {
                    "Gerekli izinleri tamamladığınızda koruma katmanları aktif olur."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatusRow("SMS kontrolü", smsOk)
            StatusRow("Uyarı bildirimleri", notificationsOk)
            StatusRow(
                label = if (callAvailable) "Arama kontrolü" else "Arama kontrolü (bu cihazda yok)",
                ok = callOk,
            )
            if (!smsOk || !notificationsOk) {
                OrganicSecondaryButton(
                    text = "SMS ve bildirim izni ver",
                    onClick = {
                        val wanted = mutableListOf(Manifest.permission.RECEIVE_SMS)
                        if (Build.VERSION.SDK_INT >= 33) {
                            wanted += Manifest.permission.POST_NOTIFICATIONS
                        }
                        permissions.launch(wanted.toTypedArray())
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (callAvailable && !callOk) {
                OrganicSecondaryButton(
                    text = "Siper'i arama kontrol uygulaması yap",
                    onClick = {
                        role.launch(roleManager!!.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = if (ok) "Açık" else "Kapalı",
            tint = if (ok) RiskLow else RiskHigh,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(OrganicEditorialSpacing.md))
        Text(
            text = label + if (ok) " · Açık" else " · Kapalı",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

internal fun granted(context: Context, permission: String) =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private val dateFormat = SimpleDateFormat("d MMM HH:mm", Locale("tr"))

@Composable
internal fun MessageCard(message: StoredMessage, onClick: () -> Unit) {
    val palette = riskPalette(message.riskLevel)
    OrganicEditorialCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick, role = Role.Button)
            .semantics(mergeDescendants = true) {
                contentDescription = "${riskLabel(message.riskLevel)}, ${message.sender} mesajı"
            },
        containerColor = if (message.isWarning) palette.container else siperColors.background,
    ) {
        Column(
            modifier = Modifier.padding(OrganicEditorialSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RiskBadge(message)
                Spacer(Modifier.width(OrganicEditorialSpacing.sm))
                Text(
                    text = message.sender,
                    color = if (message.isWarning) palette.onContainer else siperColors.text,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dateFormat.format(Date(message.receivedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isWarning) palette.onContainer else siperColors.muted,
                )
            }
            Text(
                text = message.content,
                color = if (message.isWarning) palette.onContainer else siperColors.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (message.isWarning) {
                Text(
                    text = message.reasons.firstOrNull().orEmpty(),
                    color = palette.accent,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
internal fun CallCard(call: StoredCall, onClick: () -> Unit) {
    val palette = riskPalette(call.riskLevel)
    OrganicEditorialCard(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
        containerColor = if (call.isWarning) palette.container else siperColors.background,
    ) {
        Column(
            modifier = Modifier.padding(OrganicEditorialSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OrganicRiskLabel(call.riskLevel)
                Spacer(Modifier.width(OrganicEditorialSpacing.sm))
                Text(
                    text = if (call.isRecording) "Kayıt · ${call.number.ifBlank { "Arayan bilinmiyor" }}"
                    else call.number.ifBlank { "Gizli numara" },
                    color = if (call.isWarning) palette.onContainer else siperColors.text,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dateFormat.format(Date(call.receivedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (call.isWarning) palette.onContainer else siperColors.muted,
                )
            }
            Text(
                text = call.reasons.joinToString(" "),
                color = if (call.isWarning) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun RiskBadge(message: StoredMessage) {
    if (message.isAdvert) {
        Surface(
            shape = OrganicEditorialShapeTokens.pill,
            color = siperColors.surface,
        ) {
            Text(
                text = "Reklam",
                color = siperColors.text,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(
                    horizontal = OrganicEditorialSpacing.md,
                    vertical = OrganicEditorialSpacing.sm,
                ),
            )
        }
    } else {
        OrganicRiskLabel(message.riskLevel)
    }
}

@Composable
internal fun MessageDialog(message: StoredMessage, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var pendingLink by remember { mutableStateOf<LinkResult?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RiskBadge(message)
                Spacer(Modifier.width(OrganicEditorialSpacing.sm))
                Text(
                    text = if (message.riskLevel == "UNKNOWN" || message.riskScore == null) "Risk bilinmiyor" else "Risk puanı ${message.riskScore}",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(OrganicEditorialSpacing.sm)) {
                Text("Gönderen: ${message.sender}", style = MaterialTheme.typography.labelLarge)
                Text(message.content, style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
                message.reasons.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodySmall)
                }
                if (message.links.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Bağlantılar", style = MaterialTheme.typography.labelLarge)
                    message.links.forEach { link ->
                        Text(
                            text = link.url,
                            color = if (link.isDangerous) RiskHigh else MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.clickable { pendingLink = link },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        },
    )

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

private fun openUrl(context: Context, url: String) {
    val withScheme = if (url.startsWith("http://") || url.startsWith("https://")) url else "http://$url"
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(withScheme)))
    } catch (e: ActivityNotFoundException) {
        // No browser installed; nothing to open.
    }
}
