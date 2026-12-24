package com.siper.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.siper.app.data.LinkResult
import com.siper.app.data.StoredCall
import com.siper.app.data.StoredMessage
import com.siper.app.data.TrustedContact
import com.siper.app.ui.theme.SiperTheme

private val previewPadding = PaddingValues(0.dp)

private val previewMessage = StoredMessage(
    id = 1,
    sender = "Kargo bildirimi",
    content = "Kargonuz teslim edilemedi. Adresinizi güncellemek için bağlantıya dokunun.",
    receivedAt = 1_735_000_000_000,
    riskLevel = "HIGH",
    riskScore = 92,
    reasons = listOf(
        "Tehlikeli bağlantı tespit edildi.",
        "Acil ödeme veya adres güncelleme isteği var.",
    ),
    links = listOf(
        LinkResult(
            url = "https://kargo-ornek.invalid/odeme",
            host = "kargo-ornek.invalid",
            verdict = "PHISHING",
            reason = "Bu adres güvenilir kaynak listesinde bulunmadı.",
        )
    ),
    category = "FRAUD",
)

private val previewCall = StoredCall(
    id = 2,
    number = "+90 5•• ••• •• 01",
    receivedAt = 1_735_000_000_000,
    riskLevel = "HIGH",
    riskScore = 88,
    reasons = listOf("4 dolandırıcılık şikayeti", "Numara taklit ediliyor olabilir."),
)

private val previewContacts = listOf(
    TrustedContact(1, "Örnek Kişi 1", "+90 5•• ••• •• 02", "Anne"),
    TrustedContact(2, "Örnek Kişi 2", "+90 5•• ••• •• 03", "Baba"),
)

private val previewState = UiState(
    screen = Screen.HOME,
    subscriberName = "Örnek Kullanıcı",
    setupComplete = true,
    serverUrl = "http://10.0.2.2:8000",
)

@Preview(name = "Siper • 200 ms", widthDp = 360, heightDp = 800)
@Composable
private fun SiperStage200() {
    SiperTheme(dark = false) { LaunchArtwork { 200f } }
}

@Preview(name = "Siper • 450 ms", widthDp = 360, heightDp = 800)
@Composable
private fun SiperStage450() {
    SiperTheme(dark = false) { LaunchArtwork { 450f } }
}

@Preview(name = "Siper • 800 ms", widthDp = 360, heightDp = 800)
@Composable
private fun SiperStage800() {
    SiperTheme(dark = false) { LaunchArtwork { 800f } }
}

@Preview(name = "Siper • 1050 ms", widthDp = 360, heightDp = 800)
@Composable
private fun SiperStage1050() {
    SiperTheme(dark = false) { LaunchArtwork { 1050f } }
}

@Preview(name = "Zirh • 200 ms", widthDp = 360, heightDp = 800)
@Composable
private fun ZirhStage200() {
    SiperTheme(dark = true) { LaunchArtwork { 200f } }
}

@Preview(name = "Zirh • 450 ms", widthDp = 360, heightDp = 800)
@Composable
private fun ZirhStage450() {
    SiperTheme(dark = true) { LaunchArtwork { 450f } }
}

@Preview(name = "Zirh • 800 ms", widthDp = 360, heightDp = 800)
@Composable
private fun ZirhStage800() {
    SiperTheme(dark = true) { LaunchArtwork { 800f } }
}

@Preview(name = "Zirh • 1050 ms", widthDp = 360, heightDp = 800)
@Composable
private fun ZirhStage1050() {
    SiperTheme(dark = true) { LaunchArtwork { 1050f } }
}

@Preview(name = "Telefon kaydı", showBackground = true, widthDp = 360, heightDp = 800)
@Preview(name = "Kayıt • Büyük yazı", widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
private fun PhoneRegistrationPreview() {
    SiperTheme {
        PhoneScreen(
            state = previewState.copy(screen = Screen.PHONE),
            onSubmit = { _, _ -> },
            onSettings = {},
            onDismissMessages = {},
        )
    }
}

@Preview(name = "Kod doğrulama", showBackground = true, widthDp = 360, heightDp = 800)
@Preview(name = "Kod • Büyük yazı", widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
private fun CodeVerificationPreview() {
    SiperTheme {
        CodeScreen(
            state = previewState.copy(
                screen = Screen.CODE,
                phone = "+90 5•• ••• •• 02",
            ),
            onVerify = {},
            onResend = {},
            onBack = {},
            onDismissMessages = {},
        )
    }
}

@Preview(name = "Ana ekran", showBackground = true, widthDp = 360, heightDp = 800)
@Preview(name = "Ana ekran • Büyük yazı", widthDp = 320, heightDp = 640, fontScale = 1.5f)
@Composable
private fun HomePreview() {
    SiperTheme {
        SiperMainShell(
            state = previewState,
            messages = emptyList(),
            calls = emptyList(),
            onTestSms = {},
            onScanInbox = {},
            onPermissionDenied = {},
            onOpenMessage = {},
            onOpenCall = {},
            onOpenContacts = {},
            onTrustedNumbers = {},
            onSettings = {},
            onLogout = {},
            onRecordingPicked = {},
            onTrustNumber = { _, _ -> },
            onAddContact = { _, _, _ -> },
            onDeleteContact = {},
            onDismissMessages = {},
        )
    }
}

@Preview(name = "Mesaj analizi", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun MessageAnalysisPreview() {
    SiperTheme {
        AnalysisScreen(
            state = previewState,
            onTestSms = {},
            onScanInbox = {},
            onPermissionDenied = {},
            onOpenHistory = {},
            onOpenCallAnalysis = {},
            onPickRecording = {},
            calls = listOf(previewCall),
            padding = previewPadding,
        )
    }
}

@Preview(name = "Risk düşük", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun LowRiskPreview() {
    RiskResultPreview(previewMessage.copy(riskLevel = "LOW", riskScore = 18, reasons = listOf("Mesaj güvenli görünüyor.")))
}

@Preview(name = "Risk orta", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun MediumRiskPreview() {
    RiskResultPreview(previewMessage.copy(riskLevel = "MEDIUM", riskScore = 55, reasons = listOf("Gönderen ayrı bir kanaldan doğrulanmalı.")))
}

@Preview(name = "Risk yüksek", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun HighRiskPreview() {
    RiskResultPreview(previewMessage)
}

@Preview(name = "Risk bilinmeyen", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun UnknownRiskPreview() {
    RiskResultPreview(previewMessage.copy(riskLevel = "UNKNOWN", riskScore = 0, reasons = listOf("Kontrol sonucu alınamadı.")))
}

@Composable
private fun RiskResultPreview(message: StoredMessage) {
    SiperTheme {
        MessageResultScreen(
            message = message,
            onClose = {},
            onTrustNumber = { _, _ -> },
            padding = previewPadding,
        )
    }
}

@Preview(name = "Arama analizi", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun CallAnalysisPreview() {
    SiperTheme {
        CallAnalysisScreen(
            calls = listOf(previewCall),
            onOpenCall = {},
            onPickRecording = {},
            loading = false,
            onBack = {},
            padding = previewPadding,
        )
    }
}

@Preview(name = "Güvenilen kişiler", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun TrustedContactsPreview() {
    SiperTheme {
        ContactsContent(
            state = previewState.copy(contacts = previewContacts),
            onAdd = { _, _, _ -> },
            onDelete = {},
            onComplete = {},
            showCompleteButton = false,
        )
    }
}

@Preview(name = "Geçmiş", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun HistoryPreview() {
    SiperTheme {
        HistoryScreen(
            messages = listOf(previewMessage),
            calls = listOf(previewCall),
            onOpenMessage = {},
            onOpenCall = {},
            padding = previewPadding,
        )
    }
}

@Preview(name = "Profil", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ProfilePreview() {
    SiperTheme {
        ProfileScreen(
            state = previewState.copy(contacts = previewContacts),
            onOpenContacts = {},
            onTrustedNumbers = {},
            onSettings = {},
            onLogout = {},
            padding = previewPadding,
        )
    }
}

@Preview(name = "Yükleme", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun LoadingPreview() {
    SiperTheme {
        AnalysisScreen(
            state = previewState.copy(loading = true),
            onTestSms = {},
            onScanInbox = {},
            onPermissionDenied = {},
            onOpenHistory = {},
            onOpenCallAnalysis = {},
            onPickRecording = {},
            calls = emptyList(),
            padding = previewPadding,
        )
    }
}

@Preview(name = "Boş geçmiş", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun EmptyHistoryPreview() {
    SiperTheme {
        HistoryScreen(
            messages = emptyList(),
            calls = emptyList(),
            onOpenMessage = {},
            onOpenCall = {},
            padding = previewPadding,
        )
    }
}

@Preview(name = "Hata", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun ErrorPreview() {
    SiperTheme {
        PhoneScreen(
            state = previewState.copy(
                screen = Screen.PHONE,
                error = "Sunucuya ulaşılamadı. Adresi kontrol edin.",
            ),
            onSubmit = { _, _ -> },
            onSettings = {},
            onDismissMessages = {},
        )
    }
}

@Preview(
    name = "Küçük ekran - büyük yazı",
    showBackground = true,
    widthDp = 320,
    heightDp = 640,
    fontScale = 1.5f,
)
@Composable
private fun SmallScreenLargeFontPreview() {
    SiperTheme {
        MessageResultScreen(
            message = previewMessage,
            onClose = {},
            onTrustNumber = { _, _ -> },
            padding = previewPadding,
        )
    }
}
