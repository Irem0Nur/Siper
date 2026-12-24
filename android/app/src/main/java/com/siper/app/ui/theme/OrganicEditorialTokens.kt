package com.siper.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object OrganicEditorialColors {
    val PearlCream = Color(0xFFF7F4ED)
    val ForestGreen = Color(0xFF283E35)
    val Sage = Color(0xFFC1D29A)
    val Lilac = Color(0xFFD9C8ED)
    val Honey = Color(0xFFE9BB55)
    val Burgundy = Color(0xFF501B36)
    val Purple = Color(0xFF9676C7)
    val SunYellow = Color(0xFFFFCA45)

    val SoftSand = Color(0xFFEAE3D7)
    val MutedForest = Color(0xFF4E625A)
    val SoftOutline = Color(0xFFB8C0BB)
}

object RegistrationColors {
    val Cream = Color(0xFFF7E8DD)
    val Lilac = Color(0xFFC5A0EF)
    val Purple = Color(0xFF9661D6)
    val Burgundy = Color(0xFF420F2B)
    val Orange = Color(0xFFE95D18)
    val Yellow = Color(0xFFFFD34E)
    val Sage = Color(0xFFB9D78D)
}

object OrganicEditorialSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
}

object OrganicEditorialRadii {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val pill = 999.dp
}

object OrganicEditorialElevation {
    val none = 0.dp
    val subtle = 2.dp
    val raised = 6.dp
}

object OrganicEditorialShapeTokens {
    val button = RoundedCornerShape(OrganicEditorialRadii.lg)
    val textField = RoundedCornerShape(OrganicEditorialRadii.md)
    val card = RoundedCornerShape(
        topStart = OrganicEditorialRadii.xl,
        topEnd = OrganicEditorialRadii.sm,
        bottomEnd = OrganicEditorialRadii.xl,
        bottomStart = OrganicEditorialRadii.sm,
    )
    val editorialPanel = RoundedCornerShape(
        topStart = OrganicEditorialRadii.xl,
        topEnd = OrganicEditorialRadii.xl,
        bottomEnd = OrganicEditorialRadii.sm,
        bottomStart = OrganicEditorialRadii.sm,
    )
    val pill = RoundedCornerShape(OrganicEditorialRadii.pill)
}
