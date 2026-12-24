package com.siper.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.siper.app.ui.theme.siperColors

@Composable
internal fun VerificationHint(hint: String?) {
        hint?.let {
            Text(
                "Geliştirme modu • SMS gönderilmedi. Kod $it",
                color = siperColors.text, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
}
