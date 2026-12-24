package com.siper.app.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset

object OrganicEditorialMotion {
    const val FastMillis = 180
    const val MediumMillis = 280
    const val SlowMillis = 440

    val colorSpec: FiniteAnimationSpec<Color> =
        tween(durationMillis = 450)

    val scaleSpec: FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.86f, stiffness = 520f)

    val enterSpec: FiniteAnimationSpec<Float> =
        tween(durationMillis = 300)

    val slideSpec: FiniteAnimationSpec<IntOffset> =
        tween(durationMillis = 300)

    val pressSpec: FiniteAnimationSpec<Float> =
        tween(durationMillis = 120)

    val riskSpec: FiniteAnimationSpec<Float> =
        tween(durationMillis = 450)
}

@Composable
fun rememberOrganicEditorialColor(target: Color): Color =
    animateColorAsState(
        targetValue = target,
        animationSpec = OrganicEditorialMotion.colorSpec,
        label = "organicEditorialColor",
    ).value

@Composable
fun rememberOrganicEditorialScale(target: Float): Float =
    animateFloatAsState(
        targetValue = target,
        animationSpec = OrganicEditorialMotion.scaleSpec,
        label = "organicEditorialScale",
    ).value

@Composable
fun OrganicEditorialEnter(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(OrganicEditorialMotion.enterSpec) +
            slideInVertically(OrganicEditorialMotion.slideSpec) { it / 12 },
        exit = fadeOut(OrganicEditorialMotion.enterSpec) +
            slideOutVertically(OrganicEditorialMotion.slideSpec) { it / 12 },
        content = content,
    )
}
