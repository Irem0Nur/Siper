package com.siper.app.ui

import android.app.Activity
import android.os.SystemClock
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.MotionDurationScale
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import com.siper.app.R
import com.siper.app.ui.theme.siperColors
import android.util.Log
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput

internal val EditorialSerif = FontFamily(Font(R.font.dm_serif_display))

internal val LocalLaunching = compositionLocalOf { false }

@Composable
internal fun SystemBarIcons(darkStatus: Boolean, darkNavigation: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    val statusIcons = if (LocalLaunching.current) !siperColors.dark else darkStatus
    DisposableEffect(window, statusIcons, darkNavigation) {
        val bars = WindowCompat.getInsetsController(window, view)
        val status = bars.isAppearanceLightStatusBars
        val navigation = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = statusIcons
        bars.isAppearanceLightNavigationBars = darkNavigation
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = navigation
        }
    }
}

// Read the mark, lettering and orange dot directly from the transparent Katman artwork.
@Composable
internal fun SiperSignature(
    width: Dp,
    horizontal: Boolean = false,
    ink: Color = if (horizontal) Color.White else siperColors.text,
) {
    val logo = ImageBitmap.imageResource(R.drawable.siper_logo_reference)
    val wordWidth = if (horizontal) width * .57f else width
    Row(
        Modifier.width(width).clearAndSetSemantics { contentDescription = "Siper" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (horizontal) {
            Box(Modifier.width(width * .39f).aspectRatio(428f / 360)) {
                Image(
                    BitmapPainter(logo, IntOffset(164, 126), IntSize(428, 360)), null,
                    Modifier.matchParentSize(),
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                        .18f, .36f, .06f, 0f, 126f,
                        .18f, .36f, .06f, 0f, 130f,
                        .18f, .36f, .06f, 0f, 134f,
                        0f, 0f, 0f, 1f, 0f,
                    ))),
                )
                Image(
                    BitmapPainter(logo, IntOffset(326, 369), IntSize(104, 107)), null,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = width * .009f)
                        .width(width * .095f).aspectRatio(104f / 107),
                    colorFilter = ColorFilter.tint(Color(0xFFE9A03D)),
                )
            }
            Spacer(Modifier.width(width * .04f))
        }
        Box(Modifier.width(wordWidth).aspectRatio(477f / 177)) {
            Image(
                BitmapPainter(logo, IntOffset(147, 494), IntSize(477, 177)), null,
                Modifier.matchParentSize(),
                colorFilter = ColorFilter.tint(ink),
            )
            Image(
                BitmapPainter(logo, IntOffset(568, 584), IntSize(56, 87)), null,
                Modifier.align(Alignment.BottomEnd).fillMaxWidth(56f / 477).fillMaxHeight(87f / 177),
                colorFilter = ColorFilter.tint(Color(0xFFDA952E)),
            )
        }
    }
}

private const val LaunchDuration = 1200

@Composable
internal fun SiperLaunch(onReveal: () -> Unit, onFinished: () -> Unit) {
    var elapsed by remember { mutableFloatStateOf(0f) }
    val reveal by rememberUpdatedState(onReveal)
    val finish by rememberUpdatedState(onFinished)
    val debug = LocalContext.current.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
    val dark = siperColors.dark
    LaunchedEffect(Unit) {
        // Start on the first frame, after cold-start composition and resource decoding.
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        val first = withFrameNanos { it }
        val start = SystemClock.elapsedRealtime()
        var frames = 0
        // A delayed display frame should not hold the overlay past the final fade.
        withTimeoutOrNull((LaunchDuration * scale).toLong()) {
            while (elapsed < LaunchDuration) {
                elapsed = (withFrameNanos { it } - first) / 1_000_000f / scale
                if (elapsed >= 1050) reveal()
                frames++
            }
        }
        reveal()
        finish()
        if (debug) {
            val duration = SystemClock.elapsedRealtime() - start
            Log.d("SiperLaunch", "dark=$dark duration=${duration}ms frames=$frames")
        }
    }
    Box(Modifier.fillMaxSize()
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.ModulateAlpha
            alpha = 1f - elapsed.reveal(1050, 150)
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent().changes.forEach { it.consume() }
            }
        }
    ) {
        LaunchArtwork { elapsed }
    }
}

private fun Float.reveal(start: Int, duration: Int): Float =
    FastOutSlowInEasing.transform(((this - start) / duration).coerceIn(0f, 1f))

@Composable
internal fun LaunchArtwork(elapsed: () -> Float) {
    val colors = siperColors
    if (!LocalLaunching.current) SystemBarIcons(darkStatus = !colors.dark, darkNavigation = !colors.dark)
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        val unit = minOf(maxWidth, maxHeight * .56f, 540.dp)
        val floor = maxHeight * .645f + unit * .057f
        Image(painterResource(colors.studio), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        if (colors.dark) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                .61f to Color.Transparent, .78f to colors.background.copy(alpha = .64f),
            )))
        }
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = floor - unit * .74f)
                .size(unit, unit * .74f),
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Soft pool of amber light where the sphere meets the studio floor.
            Box(Modifier.size(unit * .52f).graphicsLayer {
                translationY = size.height * .5f
                scaleY = .15f
                alpha = elapsed().reveal(0, 200)
            }.background(Brush.radialGradient(listOf(
                Color(0xEDFFBE47), Color(0x778C4A07), Color.Transparent,
            ))))
            @Composable
            fun Layer(image: Int, width: Float, height: Float, lift: Float, start: Int, duration: Int) {
                Image(
                    painterResource(image), null,
                    Modifier.padding(bottom = unit * lift).size(unit * width, unit * height)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            val shown = elapsed().reveal(start, duration)
                            alpha = if (image == colors.inner) .83f * shown else shown
                            translationY = -size.height * .18f * (1f - shown)
                            scaleX = .92f + .08f * shown
                            scaleY = scaleX
                        },
                    contentScale = ContentScale.FillBounds,
                )
            }
            Layer(colors.outer, .90f, .70f, .025f, 450, 350)
            Layer(colors.inner, .615f, .51f, .015f, 200, 250)
            Image(
                painterResource(R.drawable.glass_amber), null,
                Modifier.size(unit * .32f).graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    val shown = elapsed().reveal(0, 200)
                    alpha = shown
                    scaleX = .86f + .14f * shown
                    scaleY = scaleX
                },
            )
        }
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = floor + unit * .023f)
                .graphicsLayer { alpha = elapsed().reveal(800, 250) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SiperSignature(unit * .65f)
            Text(
                "Birlikte daha güvendeyiz.",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                fontSize = (unit.value * .064f).coerceIn(16f, 27f).sp,
                fontWeight = FontWeight.Medium, color = colors.text,
                textAlign = TextAlign.Center,
            )
        }
    }
}
