package com.siper.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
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
            onLookup = {},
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
            onLookup = {},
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
            onPermissionDenied = {},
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
@Composable
private fun ScreenReview(dark: Boolean, page: Int) {
    SiperTheme(dark) {
        SystemBarIcons(!dark,!dark)
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                if(page!=10) Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=10.dp)) {
                    SiperBrand()
                }
                Box(Modifier.weight(1f)) {
                    when(page) {
                        0 -> AnalysisScreen(previewState,{}, {}, {}, {}, {}, {}, emptyList(),previewPadding)
                        1,5 -> ScanPage(page==5,previewPadding)
                        2 -> MessageResultScreen(previewMessage,{}, {_,_->},previewPadding)
                        3 -> CallAnalysisScreen(listOf(previewCall),{}, {}, {},false,{},previewPadding)
                        4 -> RecordingDialog(android.net.Uri.EMPTY,{}, {})
                        6 -> CallDialog(previewCall,{}, {_,_->})
                        7 -> ContactsContent(previewState.copy(contacts=previewContacts),{_,_,_->},{},{},false,Modifier.fillMaxSize())
                        8 -> HistoryScreen(listOf(previewMessage),listOf(previewCall),{}, {},previewPadding)
                        9 -> ProfileScreen(previewState.copy(phone="••••1234"),{}, {}, {}, {}, {},previewPadding)
                        10 -> TrustedNumbersScreen(previewState,{_,_->},{},{},{})
                        11 -> AppearanceDialog({}, {})
                        12 -> ProtectionCard({})
                        13 -> {
                            var count by remember { mutableIntStateOf(0) }
                            LaunchedEffect(Unit) {
                                while(true) {
                                    kotlinx.coroutines.delay(800)
                                    count=(count+1)%4
                                }
                            }
                            Column(Modifier.fillMaxWidth(),horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally) {
                                ShieldLayers(count>0,count>1,count>2)
                                androidx.compose.material3.Text("İzin animasyonu · Önizleme $count/3")
                            }
                        }
                    }
                }
                OrganicBottomNavigation(when(page){7->3;8->2;in 9..12->4;else->1}) {}
            }
        }
    }
}

@Composable
private fun LightReview0() = ScreenReview(false,0)

@Composable
private fun LightReview1() = ScreenReview(false,1)

@Composable
private fun LightReview2() = ScreenReview(false,2)

@Composable
private fun LightReview3() = ScreenReview(false,3)

@Composable
private fun LightReview4() = ScreenReview(false,4)

@Composable
private fun LightReview5() = ScreenReview(false,5)

@Composable
private fun LightReview6() = ScreenReview(false,6)

@Composable
private fun LightReview7() = ScreenReview(false,7)

@Composable
private fun LightReview8() = ScreenReview(false,8)

@Composable
private fun LightReview9() = ScreenReview(false,9)

@Composable
private fun LightReview10() = ScreenReview(false,10)

@Composable
private fun LightReview11() = ScreenReview(false,11)

@Composable
private fun LightReview12() = ScreenReview(false,12)

@Composable
private fun DarkReview0() = ScreenReview(true,0)

@Composable
private fun DarkReview1() = ScreenReview(true,1)

@Composable
private fun DarkReview2() = ScreenReview(true,2)

@Composable
private fun DarkReview3() = ScreenReview(true,3)

@Composable
private fun DarkReview4() = ScreenReview(true,4)

@Composable
private fun DarkReview5() = ScreenReview(true,5)

@Composable
private fun DarkReview6() = ScreenReview(true,6)

@Composable
private fun DarkReview7() = ScreenReview(true,7)

@Composable
private fun DarkReview8() = ScreenReview(true,8)

@Composable
private fun DarkReview9() = ScreenReview(true,9)

@Composable
private fun DarkReview10() = ScreenReview(true,10)

@Composable
private fun DarkReview11() = ScreenReview(true,11)

@Composable
private fun DarkReview12() = ScreenReview(true,12)
@Composable private fun LightReview13() = ScreenReview(false,13)
@Composable private fun DarkReview13() = ScreenReview(true,13)
