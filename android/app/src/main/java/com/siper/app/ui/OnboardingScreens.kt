package com.siper.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import com.siper.app.R
import com.siper.app.data.PhoneNumbers
import com.siper.app.ui.theme.siperColors
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

@Composable
fun PhoneScreen(
    state: UiState,
    onSubmit: (phone: String, name: String) -> Unit,
    onSettings: () -> Unit,
    onDismissMessages: () -> Unit,
) {
    var phone by rememberSaveable { mutableStateOf(PhoneNumbers.pretty(state.phone)) }
    var name by rememberSaveable { mutableStateOf(state.name) }
    val valid = PhoneNumbers.isTurkishMobile(PhoneNumbers.normalize(phone))
    RegistrationPage(state, onDismissMessages, onSettings = onSettings) {
        GlassField(
            label = "Cep telefonu numaranız", hint = "+90 5__",
            value = phone, onChange = { phone = it }, phone = true,
        )
        Spacer(Modifier.height(14.dp))
        GlassField(
            label = "Adınız soyadınız", hint = "(Mevcut üyeler boş bırakabilir)",
            value = name, onChange = { name = it },
        )
        Spacer(Modifier.height(24.dp))
        RegistrationButton("Doğrulama kodu gönder", valid && !state.loading) { onSubmit(phone, name) }
    }
}

@Composable
fun CodeScreen(
    state: UiState,
    onVerify: (String) -> Unit,
    onBack: () -> Unit,
    onDismissMessages: () -> Unit,
    onResend: () -> Unit,
) {
    var code by rememberSaveable(state.phone) { mutableStateOf("") }
    val enabled = !state.loading && code.length == 6
    RegistrationPage(state, onDismissMessages, onBack = onBack) {
        state.devCode?.let {
            Text(
                "Geliştirme modu • SMS gönderilmedi. Kod $it",
                color = siperColors.text, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        CodeDigitRow(code, { code = it.filter(Char::isDigit).take(6) }) {
            if (enabled) onVerify(code)
        }
        Spacer(Modifier.height(38.dp))
        RegistrationButton("Doğrula", enabled) { onVerify(code) }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            @Composable
            fun Link(label: String, action: () -> Unit) {
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp).clickable(
                        enabled = !state.loading, role = Role.Button, onClick = action,
                    ).padding(4.dp), contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = siperColors.text, fontSize = 16.sp, textAlign = TextAlign.Center,
                        textDecoration = TextDecoration.Underline)
                }
            }
            Link("Kodu tekrar gönder") {
                code = ""
                onResend()
            }
            Link("Numarayı değiştir", onBack)
        }
    }
}

@Composable
private fun RegistrationPage(
    state: UiState,
    onDismissMessages: () -> Unit,
    onSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    fields: @Composable ColumnScope.() -> Unit,
) {
    val sms = onBack != null
    SystemBarIcons(darkStatus = sms && !siperColors.dark, darkNavigation = !siperColors.dark)
    val snackbar = remember { SnackbarHostState() }
    val message = state.error ?: state.info
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onDismissMessages()
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(siperColors.background)) {
        val width = maxWidth.coerceAtMost(560.dp)
        val pageHeight = maxHeight.coerceIn(width * 1.82f, width * 2.22f)
        val side = width * .052f
        val titleSize = (width.value * if (sms) .101f else .124f).sp
        Box(
            Modifier.align(Alignment.TopCenter).width(width).fillMaxHeight().imePadding()
                .verticalScroll(rememberScrollState()).heightIn(min = pageHeight),
            contentAlignment = Alignment.TopCenter,
        ) {
            RegistrationArt(sms, pageHeight, Modifier.matchParentSize())
            Row(
                Modifier.width(width).statusBarsPadding().displayCutoutPadding()
                    .padding(start = if (sms) 10.dp else side, end = 10.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = siperColors.text)
                    }
                    Spacer(Modifier.width(10.dp))
                    SiperSignature(width * .20f)
                } else if (onSettings != null) {
                    SiperSignature(width * .37f, horizontal = true)
                    Spacer(Modifier.weight(1f))
                    SettingsAction(onSettings)
                }
            }
            Column(
                Modifier.width(width).padding(horizontal = side)
                    .padding(top = pageHeight * if (sms) .51f else .46f, bottom = 18.dp)
                    .navigationBarsPadding(),
            ) {
                Text(
                    if (sms) "Telefonunu doğrula." else "Güvenle başla.",
                    fontFamily = EditorialSerif, color = siperColors.text, fontSize = titleSize,
                    letterSpacing = (-.8).sp, lineHeight = titleSize * 1.12f,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(if (sms) 12.dp else 6.dp))
                Text(
                    if (sms) "Telefonuna gönderilen 6 haneli kodu gir." else "Telefon numaranla Siper’e katıl.",
                    color = siperColors.text, fontSize = (width.value * .046f).coerceIn(16f, 22f).sp,
                    lineHeight = 25.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 3.dp),
                )
                Spacer(Modifier.height(if (sms) 34.dp else 26.dp))
                fields()
            }
        }
        if (state.loading) {
            LinearProgressIndicator(Modifier.statusBarsPadding().fillMaxWidth(), color = siperColors.text)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).imePadding().navigationBarsPadding())
    }
}

@Composable
private fun RegistrationArt(sms: Boolean, pageHeight: Dp, modifier: Modifier) {
    val art = ImageBitmap.imageResource(if (sms) R.drawable.art_sms else R.drawable.art_join)
    val colors = siperColors
    val finish = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.25f) })
    Canvas(modifier) {
        // Preserve faces and the phone's proportions. Only extend the empty sky and sand.
        val width = size.width.roundToInt()
        val sky = if (sms) art.height / 20 else 0
        val horizon = art.height / 2
        val scale = if (sms) size.width / art.width else
            (pageHeight.toPx() / art.height).coerceIn(size.width / art.width, size.width * 1.10f / art.width)
        val artWidth = (art.width * scale).roundToInt()
        val skyHeight = if (sms) (pageHeight.toPx() * .51f - (horizon - sky) * scale).roundToInt() else 0
        val seam = skyHeight + ((horizon - sky) * scale).roundToInt()
        fun band(from: Int, to: Int, top: Int, bottom: Int) {
            drawImage(
                art, colorFilter = finish, srcOffset = IntOffset(0, from), srcSize = IntSize(art.width, to - from),
                dstOffset = IntOffset((width - artWidth) / 2, top), dstSize = IntSize(artWidth, bottom - top),
            )
        }
        if (sms) band(0, sky, 0, skyHeight)
        band(sky, horizon, skyHeight, seam)
        val end = if (sms) .51f else .46f
        drawRect(Brush.verticalGradient(
            0f to (if (sms) colors.background else Color.Black.copy(alpha = .36f)),
            .18f to Color.Transparent, end - .12f to Color.Transparent, end to colors.background,
            endY = pageHeight.toPx(),
        ))
    }
}

@Composable
internal fun SettingsAction(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Outlined.Settings, "Ayarlar", Modifier.size(30.dp), tint = Color.White)
    }
}

@Composable
private fun RegistrationButton(label: String, enabled: Boolean, action: () -> Unit) {
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(17.dp)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape)
            .background(siperColors.accent.copy(alpha = if (enabled) 1f else .94f))
            .clickable(enabled = enabled, role = Role.Button) {
                focus.clearFocus()
                action()
            }.padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 21.sp, lineHeight = 26.sp, color = siperColors.background,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Modifier.glassInput(active: Boolean): Modifier {
    val shape = RoundedCornerShape(16.dp)
    return shadow(4.dp, shape, spotColor = siperColors.metal)
        .background(Brush.verticalGradient(listOf(siperColors.surface, siperColors.background)), shape)
        .border(if (active) 2.dp else 1.5.dp, if (active) siperColors.accent else siperColors.metal, shape)
}

@Composable
private fun GlassField(
    label: String,
    hint: String,
    value: String,
    onChange: (String) -> Unit,
    phone: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    Text(label, color = siperColors.text, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 9.dp, bottom = 5.dp).clearAndSetSemantics {})
    BasicTextField(
        value, onChange, singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (phone) KeyboardType.Phone else KeyboardType.Text,
            imeAction = if (phone) ImeAction.Next else ImeAction.Done,
        ),
        textStyle = TextStyle(color = siperColors.text, fontSize = 20.sp),
        cursorBrush = SolidColor(siperColors.text),
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).glassInput(focused)
                .padding(horizontal = 18.dp, vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(hint, color = siperColors.muted, fontSize = if (phone) 21.sp else 16.sp)
                }
                inner()
            }
        },
    )
}

@Composable
private fun CodeDigitRow(code: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    BasicTextField(
        code, onChange, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "6 haneli SMS doğrulama kodu" },
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                inner()
                Row(Modifier.fillMaxWidth().clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(6) { index ->
                        val active = code.length == index
                        Box(
                            Modifier.weight(1f).heightIn(min = 66.dp).glassInput(active),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(code.getOrNull(index)?.toString() ?: if (active) "│" else "",
                                fontSize = 26.sp, lineHeight = 32.sp, color = siperColors.text)
                        }
                    }
                }
            }
        },
    )
}
