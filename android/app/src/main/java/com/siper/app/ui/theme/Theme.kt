package com.siper.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Navy = Color(0xFF0E2A47)
val Amber = Color(0xFFE0A526)
val RiskHigh = Color(0xFFB3261E)
val RiskMedium = Color(0xFFC77700)
val RiskLow = Color(0xFF2E7D32)
val RiskUnknown = Color(0xFF6B7280)

private val colors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    secondary = Amber,
    onSecondary = Navy,
    error = RiskHigh,
    background = Color(0xFFF6F7F9),
    surface = Color.White,
)

fun riskColor(level: String): Color = when (level) {
    "HIGH" -> RiskHigh
    "MEDIUM" -> RiskMedium
    "LOW" -> RiskLow
    else -> RiskUnknown
}

fun riskLabel(level: String): String = when (level) {
    "HIGH" -> "Yüksek risk"
    "MEDIUM" -> "Orta risk"
    "LOW" -> "Güvenli görünüyor"
    else -> "Kontrol edilemedi"
}

@Composable
fun SiperTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
