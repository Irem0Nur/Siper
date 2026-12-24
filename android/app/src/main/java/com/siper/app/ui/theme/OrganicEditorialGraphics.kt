package com.siper.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import com.siper.app.R

@Composable
fun SiperMark(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    progress: Float = 1f,
) {
    Image(
        painterResource(siperColors.outer), "Siper",
        modifier.size(size), alpha = progress,
    )
}

@Composable
fun RegistrationBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    Image(
        painter = painterResource(R.drawable.siper_logo_reference),
        contentDescription = "Siper",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Siper marka sembolü" },
    )
}

@Composable
fun SiperOpeningAnimation(
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(if (reduceMotion) 1f else 0.35f) }

    LaunchedEffect(reduceMotion) {
        if (!reduceMotion) {
            progress.snapTo(0.35f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200),
            )
        }

    }

    SiperMark(
        modifier = modifier,
        size = 96.dp,
        progress = progress.value,
    )
}

@Composable
fun RegistrationHeroGraphic(
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    if (reduceMotion) {
        RegistrationHeroCanvas(modifier)
    } else {
        AnimatedRegistrationHero(modifier)
    }
}

@Composable
private fun AnimatedRegistrationHero(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "registrationHero")
    val breath by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "registrationBreath",
    )
    val morph by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "registrationMorph",
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000),
            repeatMode = RepeatMode.Restart,
        ),
        label = "registrationOrbit",
    )
    val signal by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800),
            repeatMode = RepeatMode.Restart,
        ),
        label = "registrationSignal",
    )

    RegistrationHeroCanvas(
        modifier = modifier,
        breath = breath,
        morph = morph,
        orbit = orbit,
        signal = signal,
    )
}

@Composable
private fun RegistrationHeroCanvas(
    modifier: Modifier,
    breath: Float = 1f,
    morph: Float = 0f,
    orbit: Float = 0f,
    signal: Float = 0f,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(360.dp)
            .semantics { contentDescription = "Siper koruma görseli" },
    ) {
        Image(
            painter = painterResource(R.drawable.registration_photo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w * 0.50f, h * 0.55f)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        RegistrationColors.Lilac.copy(alpha = 0.12f),
                        RegistrationColors.Purple.copy(alpha = 0.42f),
                        RegistrationColors.Orange.copy(alpha = 0.18f),
                    ),
                ),
                topLeft = Offset(w * 0.10f, h * 0.24f),
                size = Size(w * 0.80f, h * 0.19f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.10f),
            )
            drawCircle(
                color = RegistrationColors.Yellow.copy(alpha = 0.82f),
                radius = 7.dp.toPx(),
                center = Offset(
                    center.x + cos(orbit * Math.PI.toFloat() * 2f) * w * 0.34f,
                    center.y + sin(orbit * Math.PI.toFloat() * 2f) * h * 0.18f,
                ),
            )
            val signalRadius = w * (0.42f + signal * 0.10f)
            drawCircle(
                color = RegistrationColors.Orange.copy(alpha = 0.26f * (1f - signal)),
                radius = signalRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
fun RegistrationOpeningGraphic(
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(if (reduceMotion) 1f else 0.35f) }
    LaunchedEffect(reduceMotion) {
        if (!reduceMotion) {
            progress.snapTo(0.35f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2000),
            )
        }
    }

    val p = progress.value
    val lilaAlpha = ((p - 0.30f) / 0.30f).coerceIn(0f, 1f)
    val bordoAlpha = ((p - 0.60f) / 0.30f).coerceIn(0f, 1f)
    val ringAlpha = ((p - 0.82f) / 0.18f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .size(340.dp)
            .semantics { contentDescription = "Siper açılış logosu" },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.opening_sphere),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(280.dp)
                .clip(CircleShape),
        )
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        RegistrationColors.Lilac.copy(alpha = 0.48f * lilaAlpha),
                        RegistrationColors.Lilac.copy(alpha = 0f),
                    ),
                    center = center,
                    radius = w * 0.42f,
                ),
                radius = w * 0.42f,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        RegistrationColors.Burgundy.copy(alpha = 0.52f * bordoAlpha),
                        RegistrationColors.Burgundy.copy(alpha = 0f),
                    ),
                    center = center,
                    radius = w * 0.34f,
                ),
                radius = w * 0.34f,
                center = center,
            )
            drawCircle(
                color = RegistrationColors.Burgundy.copy(alpha = 0.80f),
                radius = w * 0.046f,
                center = Offset(w * 0.50f, h * 0.48f),
            )
            drawRoundRect(
                color = RegistrationColors.Burgundy.copy(alpha = 0.86f),
                topLeft = Offset(w * 0.42f, h * 0.52f),
                size = Size(w * 0.16f, h * 0.15f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f),
            )
            drawCircle(
                color = RegistrationColors.Purple.copy(alpha = ringAlpha * 0.34f),
                radius = w * 0.39f,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawCircle(
                color = RegistrationColors.Lilac.copy(alpha = ringAlpha * 0.28f),
                radius = w * 0.45f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

@Composable
fun RegistrationBackground(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.sand_texture),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(
                color = RegistrationColors.Lilac.copy(alpha = 0.30f),
                radius = w * 0.70f,
                center = Offset(w * 1.02f, h * 0.10f),
            )
            drawCircle(
                color = RegistrationColors.Sage.copy(alpha = 0.22f),
                radius = w * 0.58f,
                center = Offset(w * -0.10f, h * 0.78f),
            )
            drawCircle(
                color = RegistrationColors.Purple.copy(alpha = 0.10f),
                radius = w * 0.42f,
                center = Offset(w * 0.50f, h * 0.48f),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    }
}

@Composable
fun ProtectionSymbol(
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
) {
    Image(painterResource(R.drawable.protect_shield), null, modifier.size(size))
}

@Composable
fun OrganicScanningGraphic(
    active: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
) {
    val reduceMotion = rememberReduceMotion()
    if (active && !reduceMotion) {
        ActiveOrganicScanningGraphic(modifier, size)
    } else {
        OrganicScanningCanvas(modifier, size, active = active)
    }
}

@Composable
private fun ActiveOrganicScanningGraphic(
    modifier: Modifier,
    size: Dp,
) {
    val transition = rememberInfiniteTransition(label = "organicScan")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Restart,
        ),
        label = "scanWave",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scanPulse",
    )
    OrganicScanningCanvas(modifier, size, active = true, wave = wave, pulse = pulse)
}

@Composable
private fun OrganicScanningCanvas(
    modifier: Modifier,
    size: Dp,
    active: Boolean,
    wave: Float = 0f,
    pulse: Float = 1f,
) {
    val colors = siperColors
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)

        drawPath(
            organicProtectionPath(w, h, 0.34f, wave),
            colors.metal.copy(alpha = 0.22f),
        )
        drawPath(
            organicProtectionPath(w, h, 0.47f, 1f - wave),
            colors.glass.copy(alpha = 0.30f),
        )
        drawPath(
            organicProtectionPath(w, h, 0.58f, wave),
            colors.text,
        )

        if (active) {
            val scanY = h * (0.18f + wave * 0.64f)
            drawLine(
                color = colors.accent,
                start = Offset(w * 0.22f, scanY),
                end = Offset(w * 0.78f, scanY),
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = colors.accent.copy(alpha = 0.28f),
                radius = w * (0.24f + wave * 0.16f) * pulse,
                center = Offset(w / 2f, scanY),
            )
        } else {
            drawCircle(
                color = colors.accent,
                radius = w * 0.035f,
                center = center,
            )
        }
    }
}

@Composable
fun OrganicRiskGauge(
    level: String,
    riskScore: Int,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
) {
    val colors = siperColors
    val target = if (level.uppercase() == "UNKNOWN") {
        0.5f
    } else {
        riskScore.coerceIn(0, 100) / 100f
    }
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = OrganicEditorialMotion.riskSpec,
        label = "riskGaugeProgress",
    )
    val palette = riskPalette(level)
    val accent = rememberOrganicEditorialColor(palette.accent)
    val container = rememberOrganicEditorialColor(palette.container)

    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val radius = w * 0.34f
        val stroke = 14.dp.toPx()

        drawCircle(color = container, radius = radius, center = center)
        drawArc(
            color = accent,
            startAngle = 215f,
            sweepAngle = 270f * progress,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawCircle(
            color = colors.background,
            radius = radius - stroke,
            center = center,
        )
    }
}

@Composable
fun OrganicBackground(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(siperColors.background))
}

@Composable
fun SiperCircleNetwork(
    names: List<String>,
    modifier: Modifier = Modifier,
) {
    val colors = siperColors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(420.dp)
            .semantics { contentDescription = "Siper Çemberi kişi ağı" },
    ) {
        val width = maxWidth
        val positions = circlePositions(names.size)

        Canvas(
            Modifier
                .fillMaxSize()
                .semantics(mergeDescendants = true) {},
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            positions.forEach { position ->
                drawLine(
                    color = colors.text.copy(alpha = 0.24f),
                    start = Offset(cx, cy),
                    end = Offset(size.width * position.first, size.height * position.second),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(92.dp),
            contentAlignment = Alignment.Center,
        ) {
            SiperMark(size = 92.dp)
        }

        names.forEachIndexed { index, name ->
            val position = positions[index]
            val nodeWidth = 96.dp
            val nodeHeight = 48.dp
            val x = width * position.first - nodeWidth / 2f
            val y = maxHeight * position.second - nodeHeight / 2f
            OrganicEditorialEnter(visible = true) {
                Surface(
                    modifier = Modifier
                        .offset(x = x, y = y)
                        .size(nodeWidth, nodeHeight)
                        .semantics { contentDescription = "$name güvenilen kişi" },
                    shape = OrganicEditorialShapeTokens.pill,
                    color = colors.surface,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = name,
                            maxLines = 1,
                            color = colors.text,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }
}

private fun organicMarkPath(width: Float, height: Float, inset: Float, shift: Float): Path =
    organicPath(width, height, inset, shift)

private fun organicProtectionPath(width: Float, height: Float, inset: Float, phase: Float): Path =
    organicPath(width, height, inset, phase * 0.11f)

private fun registrationProtectionPath(
    width: Float,
    height: Float,
    inset: Float,
    phase: Float,
): Path {
    val left = width * inset
    val right = width * (1f - inset)
    val top = height * inset
    val bottom = height * (1f - inset)
    val shift = phase * height * 0.035f
    return Path().apply {
        moveTo(width * 0.50f, top - shift)
        cubicTo(
            right - width * 0.08f,
            top + height * 0.02f,
            right + shift,
            height * 0.43f,
            right,
            height * 0.56f,
        )
        cubicTo(
            right - width * 0.03f,
            bottom - height * 0.08f,
            width * 0.62f,
            bottom + shift,
            width * 0.46f,
            bottom,
        )
        cubicTo(
            left + width * 0.10f,
            bottom - height * 0.04f,
            left - shift,
            height * 0.66f,
            left,
            height * 0.50f,
        )
        cubicTo(
            left + width * 0.03f,
            top + height * 0.12f,
            width * 0.34f,
            top - shift,
            width * 0.50f,
            top - shift,
        )
        close()
    }
}

private fun organicPath(width: Float, height: Float, inset: Float, shift: Float): Path =
    Path().apply {
        val left = width * inset
        val right = width * (1f - inset)
        val top = height * inset
        val bottom = height * (1f - inset)
        val cx = width / 2f
        val cy = height / 2f
        moveTo(cx, top + shift * height)
        cubicTo(
            right - width * 0.06f,
            top - shift * height,
            right + shift * width,
            cy - height * 0.10f,
            right,
            cy,
        )
        cubicTo(
            right - shift * width,
            bottom - height * 0.10f,
            right - width * 0.10f,
            bottom + shift * height,
            cx,
            bottom,
        )
        cubicTo(
            left + width * 0.10f,
            bottom - shift * height,
            left - shift * width,
            cy + height * 0.10f,
            left,
            cy,
        )
        cubicTo(
            left + shift * width,
            top + height * 0.10f,
            left + width * 0.06f,
            top - shift * height,
            cx,
            top + shift * height,
        )
        close()
    }

private fun organicBackgroundPath(width: Float, height: Float, yRatio: Float): Path =
    Path().apply {
        val y = height * yRatio
        moveTo(0f, y)
        cubicTo(width * 0.20f, y - height * 0.12f, width * 0.38f, y + height * 0.10f, width * 0.58f, y)
        cubicTo(width * 0.76f, y - height * 0.10f, width * 0.90f, y + height * 0.08f, width, y - height * 0.03f)
        lineTo(width, y + height * 0.24f)
        cubicTo(width * 0.82f, y + height * 0.18f, width * 0.64f, y + height * 0.30f, width * 0.44f, y + height * 0.20f)
        cubicTo(width * 0.22f, y + height * 0.11f, width * 0.10f, y + height * 0.28f, 0f, y + height * 0.18f)
        close()
    }

private fun registrationWavePath(width: Float, height: Float): Path =
    Path().apply {
        val base = height * 0.60f
        moveTo(0f, base)
        cubicTo(
            width * 0.18f,
            base - height * 0.18f,
            width * 0.34f,
            base + height * 0.12f,
            width * 0.54f,
            base - height * 0.02f,
        )
        cubicTo(
            width * 0.74f,
            base - height * 0.16f,
            width * 0.90f,
            base + height * 0.10f,
            width,
            base - height * 0.05f,
        )
        lineTo(width, height)
        lineTo(0f, height)
        close()
    }

private fun circlePositions(count: Int): List<Pair<Float, Float>> = when (count) {
    1 -> listOf(0.50f to 0.16f)
    2 -> listOf(0.18f to 0.68f, 0.82f to 0.68f)
    3 -> listOf(0.18f to 0.34f, 0.82f to 0.34f, 0.50f to 0.82f)
    else -> emptyList()
}
