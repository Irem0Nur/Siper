package com.siper.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.siper.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.siper.app.data.StoredCall
import com.siper.app.data.StoredMessage
import com.siper.app.data.TrustedContact
import com.siper.app.ui.theme.OrganicBackground
import com.siper.app.ui.theme.siperColors
import com.siper.app.ui.theme.OrganicEditorialEnter
import com.siper.app.ui.theme.OrganicEditorialMotion
import com.siper.app.ui.theme.OrganicEditorialShapeTokens
import com.siper.app.ui.theme.OrganicEditorialSpacing

private enum class MainTab(
    val label: String,
    val icon: ImageVector,
) {
    PROTECTION("Koruma", Icons.Filled.Home),
    ANALYSIS("Analiz", Icons.Filled.Search),
    HISTORY("Geçmiş", Icons.Filled.DateRange),
    CIRCLE("Çevrem", Icons.Filled.AccountCircle),
    PROFILE("Profil", Icons.Filled.Person),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiperMainShell(
    state: UiState,
    messages: List<StoredMessage>,
    calls: List<StoredCall>,
    onTestSms: (String) -> Unit,
    onScanInbox: () -> Unit,
    onPermissionDenied: (String) -> Unit,
    onOpenMessage: (Long?) -> Unit,
    onOpenContacts: () -> Unit,
    onTrustedNumbers: () -> Unit,
    onRecordingPicked: (Uri?) -> Unit,
    onOpenCall: (Long?) -> Unit,
    onLookup: (String) -> Unit,
    onTrustNumber: (String, String) -> Unit,
    onSettings: () -> Unit,
    onLogout: () -> Unit,
    onAddContact: (String, String, String) -> Unit,
    onDeleteContact: (TrustedContact) -> Unit,
    onDismissMessages: () -> Unit,
    onRetryContacts: () -> Unit = {},
    onDeveloperSettings: () -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(MainTab.PROTECTION.ordinal) }
    var showCallAnalysis by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val message = state.error ?: state.info
    val openMessage = messages.firstOrNull { it.id == state.openMessageId }
    val home = selectedTab == MainTab.PROTECTION.ordinal && !showCallAnalysis && openMessage == null

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), onRecordingPicked)
    val pickRecording = { picker.launch("audio/*") }
    BackHandler(enabled = showCallAnalysis || openMessage != null) {
        if (openMessage != null) onOpenMessage(null) else showCallAnalysis = false
    }
    if (!home) SystemBarIcons(darkStatus = !siperColors.dark, darkNavigation = !siperColors.dark)
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onDismissMessages()
        }
    }

    Scaffold(
        topBar = {
            if (!home) Column {
                TopAppBar(
                    title = { SiperBrand() },
                    navigationIcon = {
                        IconButton(onClick = {
                            when {
                                openMessage != null -> onOpenMessage(null)
                                showCallAnalysis -> showCallAnalysis = false
                                else -> selectedTab = MainTab.PROTECTION.ordinal
                            }
                        }) { Text("←",fontSize=26.sp,modifier=Modifier.semantics { contentDescription = "Geri" }) }
                    },
                    actions = {
                        IconButton(onClick = onSettings) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Ayarlar",
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = siperColors.background,
                        titleContentColor = siperColors.text,
                        actionIconContentColor = siperColors.text,
                    ),
                )
                if (state.loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        bottomBar = {
            if (home) {
                HomeNavigation { selectedTab = it }
            } else OrganicBottomNavigation(
                selectedTab = selectedTab,
                onSelected = { index ->
                    selectedTab = index
                    showCallAnalysis = false
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = siperColors.background,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (!home) OrganicBackground()
            when {
                state.busyText != null && openMessage == null && state.openCallId == null -> ScanPage(true,padding)
                openMessage != null -> {
                    key(openMessage.id) {
                        OrganicEditorialEnter(visible = true) {
                            MessageResultScreen(
                                message = openMessage,
                                onClose = { onOpenMessage(null) },
                                onTrustNumber = onTrustNumber,
                                padding = padding,
                            )
                        }
                    }
                }
                showCallAnalysis -> {
                    key("call-analysis") {
                        OrganicEditorialEnter(visible = true) {
                            CallAnalysisScreen(
                                calls = calls,
                                onBack = { showCallAnalysis = false },
                                onOpenCall = onOpenCall,
                                onPickRecording = pickRecording,
                                loading = state.loading,
                                onLookup = onLookup,
                                padding = padding,
                            )
                        }
                    }
                }
                else -> {
                    key(selectedTab) {
                        OrganicEditorialEnter(visible = true) {
                            when (MainTab.entries[selectedTab]) {
                                MainTab.PROTECTION -> HomeScreen(
                                    state = state,
                                    messages = messages,
                                    calls = calls,
                                    onOpenAnalysis = { selectedTab = MainTab.ANALYSIS.ordinal },
                                    onOpenHistory = { selectedTab = MainTab.HISTORY.ordinal },
                                    onOpenCallAnalysis = { showCallAnalysis = true },
                                    onOpenCircle = { selectedTab = MainTab.CIRCLE.ordinal },
                                    onSettings = onSettings,
                                    onPermissionDenied = onPermissionDenied,
                                    onOpenMessage = onOpenMessage,
                                    onOpenCall = onOpenCall,
                                    padding = padding,
                                )
                                MainTab.ANALYSIS -> AnalysisScreen(
                                    state = state,
                                    onTestSms = onTestSms,
                                    onPickRecording = pickRecording,
                                    onScanInbox = onScanInbox,
                                    onPermissionDenied = onPermissionDenied,
                                    onOpenHistory = { selectedTab = MainTab.HISTORY.ordinal },
                                    onOpenCallAnalysis = { showCallAnalysis = true },
                                    calls = calls,
                                    padding = padding,
                                )
                                MainTab.HISTORY -> HistoryScreen(
                                    messages = messages,
                                    calls = calls,
                                    onOpenMessage = onOpenMessage,
                                    onOpenCall = onOpenCall,
                                    padding = padding,
                                )
                                MainTab.CIRCLE -> ContactsContent(
                                    onRetry = onRetryContacts,
                                    state = state,
                                    onAdd = onAddContact,
                                    onDelete = onDeleteContact,
                                    onComplete = {},
                                    showCompleteButton = false,
                                    modifier = Modifier.fillMaxWidth().padding(padding),
                                )
                                MainTab.PROFILE -> ProfileScreen(
                                    state = state,
                                    onOpenContacts = onOpenContacts,
                                    onTrustedNumbers = onTrustedNumbers,
                                    onPermissionDenied = onPermissionDenied,
                                    onSettings = onSettings,
                                    onLogout = onLogout,
                                    onDeveloperSettings = onDeveloperSettings,
                                    padding = padding,
                                )
                            }
                        }
                    }
                }
            }
            state.busyText?.let {
                BusyMessage(it, Modifier.align(Alignment.BottomCenter).padding(bottom = padding.calculateBottomPadding()))
            }
            if (home && state.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().statusBarsPadding(), color = siperColors.accent)
            }
        }
    }
}

@Composable
private fun HomeNavigation(onSelected: (Int) -> Unit) {
    val top = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    Row(
        Modifier.fillMaxWidth().clip(top).background(siperColors.metal)
            .padding(top = 1.dp).clip(top).background(siperColors.background)
            .navigationBarsPadding().selectableGroup(),
    ) {
        MainTab.entries.forEach { tab ->
            val selected = tab == MainTab.PROTECTION
            val tint = if (selected) siperColors.navigationAccent else siperColors.muted
            val icon = when (tab) {
                MainTab.PROTECTION -> R.drawable.line_home
                MainTab.ANALYSIS -> R.drawable.line_search
                MainTab.HISTORY -> R.drawable.line_clock
                MainTab.CIRCLE -> R.drawable.line_people
                MainTab.PROFILE -> R.drawable.line_person
            }
            BoxWithConstraints(
                Modifier.weight(1f).heightIn(min = 62.dp)
                    .selectable(selected, role = Role.Tab) { onSelected(tab.ordinal) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Keep the five destinations visible even at large system font scales.
                val size = with(LocalDensity.current) { (maxWidth / 3.8f).toSp().value.coerceAtMost(13f).sp }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(painterResource(icon), null, Modifier.size(25.dp), tint = tint)
                    Text(tab.label, color = tint, fontWeight = if (selected) FontWeight.Bold else null,
                        fontSize = size, lineHeight = size * 1.38f,
                        letterSpacing = 0.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
internal fun OrganicBottomNavigation(
    selectedTab: Int,
    onSelected: (Int) -> Unit,
) {
    Surface(
        color = siperColors.background,
        shape = OrganicEditorialShapeTokens.editorialPanel,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = OrganicEditorialSpacing.sm,
                    vertical = OrganicEditorialSpacing.sm,
                ),
        ) {
            MainTab.entries.forEachIndexed { index, tab ->
                val selected = selectedTab == index
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.04f else 1f,
                    animationSpec = OrganicEditorialMotion.pressSpec,
                    label = "bottomNavScale",
                )
                val color by animateColorAsState(
                    targetValue = if (selected) {
                        siperColors.navigationAccent
                    } else {
                        siperColors.muted
                    },
                    animationSpec = OrganicEditorialMotion.colorSpec,
                    label = "bottomNavColor",
                )
                Surface(
                    onClick = { onSelected(index) },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = OrganicEditorialSpacing.xs)
                        .graphicsLayer(scaleX = scale, scaleY = scale),
                    shape = OrganicEditorialShapeTokens.pill,
                    color = if (selected) {
                        siperColors.accent.copy(alpha = 0.22f)
                    } else {
                        siperColors.background
                    },
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = OrganicEditorialSpacing.sm),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = color,
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                        )
                    }
                }
            }
        }
    }
}
