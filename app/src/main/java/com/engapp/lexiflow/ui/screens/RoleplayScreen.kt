package com.engapp.lexiflow.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.RoleplayHistoryEntity
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.domain.PronunciationEvaluator
import com.engapp.lexiflow.domain.RoleplayEngine
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleChevronRow
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.theme.RoseError
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoleplayScreen(
    viewModel: LexiViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.roleplayState.collectAsStateWithLifecycle()
    val speechState by viewModel.speechInputState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val history by viewModel.roleplayHistory.collectAsStateWithLifecycle()
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val toLearnEntries by viewModel.toLearnEntries.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val lc = LexiTheme.colors

    var composer by rememberSaveable { mutableStateOf("") }
    var inspectedMissionWord by remember { mutableStateOf<VocabEntryEntity?>(null) }
    var handledSpeechNonce by remember { mutableLongStateOf(speechState.finalResultNonce) }
    var micDeniedMessage by remember { mutableStateOf<String?>(null) }
    var showCustomDialog by rememberSaveable { mutableStateOf(false) }
    var viewingHistory by remember { mutableStateOf<RoleplayHistoryEntity?>(null) }
    val listState = rememberLazyListState()

    BackHandler(enabled = state.activeScenario != null) {
        inspectedMissionWord = null
        viewModel.resetRoleplay()
    }

    val isDictating = speechState.activeSessionId == "roleplay" && speechState.isListening
    val dictationError = if (speechState.activeSessionId == "roleplay") speechState.errorMessage else null

    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val asrLocale = if (isUsAccent) "en-US" else "en-GB"

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micDeniedMessage = null
            viewModel.startSpeechListening(sessionId = "roleplay", localeTag = asrLocale)
        } else {
            micDeniedMessage = lang.pick(
                "Brak uprawnienia do mikrofonu — nie można włączyć dyktowania głosowego.",
                "Microphone permission is required for voice dictation."
            )
        }
    }

    fun toggleDictation() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micDeniedMessage = null
            if (isDictating) viewModel.stopSpeechListening()
            else viewModel.startSpeechListening(sessionId = "roleplay", localeTag = asrLocale)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(speechState.finalResultNonce, speechState.activeSessionId) {
        if (speechState.activeSessionId == "roleplay" &&
            speechState.finalResultNonce > handledSpeechNonce &&
            speechState.finalHypotheses.isNotEmpty()
        ) {
            handledSpeechNonce = speechState.finalResultNonce
            val best = speechState.finalHypotheses.first()
            composer = PronunciationEvaluator.mergeDictatedText(composer, best)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopVoiceSession()
        }
    }

    LaunchedEffect(state.messages.size, state.isCompleted) {
        if (state.messages.isNotEmpty()) {
            val targetIdx = if (state.isCompleted) state.messages.size else state.messages.lastIndex
            listState.animateScrollToItem(targetIdx)
        }
    }

    val scenario = state.activeScenario

    val isApple = LexiTheme.isApple
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            scenario?.title ?: tr("AI Roleplay", "AI Roleplay"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (scenario != null) {
                            Text(
                                text = "${scenario.roleTitle} • ${tr("Tura", "Turn")} ${state.turnNumber}/${state.maxTurns}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg),
                navigationIcon = {
                    IconButton(onClick = {
                        if (scenario != null) {
                            inspectedMissionWord = null
                            viewModel.resetRoleplay()
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (LexiTheme.isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                actions = {
                    if (scenario != null) {
                        IconButton(onClick = { viewModel.toggleRoleplayAutoSpeak() }) {
                            Icon(
                                if (state.autoSpeakPartner) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = tr("Auto-odczyt odpowiedzi", "Auto-speak replies"),
                                tint = if (state.autoSpeakPartner) lc.accentCyan else lc.textMuted
                            )
                        }
                        if (!state.isCompleted && state.turnNumber > 0) {
                            TextButton(
                                enabled = !state.isSending,
                                onClick = { viewModel.finishRoleplayEarly() }
                            ) {
                                Text(tr("Zakończ", "Finish"), color = if (state.isSending) lc.textMuted else lc.accentGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = tr("Ustawienia AI", "AI Settings"),
                                tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (scenario == null) {
            val visibleScenarios = remember(activeBand) {
                RoleplayEngine.scenariosForBand(activeBand)
            }
            // Lobby: choose 1 of 5 authentic British C1–C2 or 4 B1–B2 scenarios
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val statusTint = if (settings.hasActiveKey()) {
                        if (isApple) AppleSystemColors.blueTint() else BrandCyan
                    } else {
                        if (isApple) AppleSystemColors.orangeTint() else BrandGold
                    }
                    Surface(
                        color = statusTint.copy(alpha = if (lc.isDark) 0.14f else 0.10f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, statusTint.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (settings.hasActiveKey()) tr("Partner AI: ${settings.activeProvider.displayName}", "AI Partner: ${settings.activeProvider.displayName}")
                                    else tr("Tryb offline coach", "Offline Coach Mode"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (settings.hasActiveKey()) lc.accentCyan else lc.accentGold
                                )
                                Text(
                                    text = if (settings.hasActiveKey()) tr("Pełny dialog na żywo + ulepszenia stylu + feedback.", "Full live dialogue + style polish + coach feedback.")
                                    else tr(
                                        "Działa offline ze śledzeniem słów misji! Dodaj klucz AI w Ustawieniach dla dynamicznych odpowiedzi LLM.",
                                        "Works offline with mission tracking! Add an AI key in Settings for dynamic LLM replies."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lc.textSecondary
                                )
                            }
                            if (!settings.hasActiveKey()) {
                                TextButton(onClick = onOpenSettings) { Text(tr("Klucz API", "API Key")) }
                            }
                        }
                    }
                }

                items(visibleScenarios, key = { it.id }) { sc ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.card),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, (if (isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                ) {
                                    Icon(Icons.Default.Forum, contentDescription = null, tint = lc.accentPurple, modifier = Modifier.size(18.dp))
                                    Text(
                                        sc.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    com.engapp.lexiflow.ui.components.CefrBadge(sc.levelBand)
                                    Surface(
                                        color = (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.18f else 0.12f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            sc.registerBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentCyan,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tr("Partner: ${sc.roleTitle}", "Partner: ${sc.roleTitle}"),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.accentViolet,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = sc.setting(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = lc.textSecondary
                            )
                            GradientPillButton(
                                text = tr("Start misji (4 tury) →", "Start 4-Turn Mission →"),
                                onClick = { viewModel.startRoleplaySession(sc) },
                                heightDp = 46
                            )
                        }
                    }
                }

                // Custom Scenario Builder Card
                item {
                    if (isApple) {
                        AppleCard {
                            AppleChevronRow(
                                title = tr("Własna sytuacja", "Custom Scenario"),
                                leadingIcon = Icons.Default.Add,
                                iconTint = AppleSystemColors.blueTint(),
                                onClick = {
                                    viewModel.feedbackEngine.click()
                                    showCustomDialog = true
                                }
                            )
                        }
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = lc.cardTinted),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.5.dp, BrandCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.feedbackEngine.click()
                                    showCustomDialog = true
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = BrandCyan.copy(alpha = 0.2f),
                                    shape = CircleShape,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = lc.accentCyan)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        tr("Stwórz własną sytuację", "Create Custom Scenario"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.textPrimary
                                    )
                                    Text(
                                        tr(
                                            "Np. rozmowa o pracę na Seniora w Londynie, negocjacje lub code review.",
                                            "E.g., Senior job interview in London, client negotiation, or architecture review."
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = lc.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Saved Dialogue History Section
                if (history.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = lc.accentGold, modifier = Modifier.size(18.dp))
                            Text(
                                tr("Historia dialogów (${history.size})", "Dialogue History (${history.size})"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary
                            )
                        }
                    }
                    items(history, key = { "hist_${it.id}" }) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = lc.card),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, lc.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.feedbackEngine.click()
                                    viewingHistory = item
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        item.scenarioTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val scoreLoc = if (lang == AppLang.PL) java.util.Locale.forLanguageTag("pl-PL") else java.util.Locale.UK
                                    val turnNoun = com.engapp.lexiflow.ui.i18n.plPlural(item.turnsCompleted, "tura", "tury", "tur")
                                    Text(
                                        "${item.registerBadge} • ${item.turnsCompleted} ${tr(turnNoun, if (item.turnsCompleted == 1) "turn" else "turns")} • ${String.format(scoreLoc, "%.1f", item.averageScore)}/10",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = lc.accentCyan
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteRoleplayHistoryItem(item.id) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = tr("Usuń", "Delete"), tint = lc.textMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Active 4-Turn Roleplay Arena
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding()
            ) {
                // Pinned Mission Words Strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(lc.cardSubtle)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tr(
                            "SŁOWA MISJI (${state.usedTerms.size} / ${state.missionWords.size} użytych) — dotknij po podpowiedź",
                            "MISSION WORDS (${state.usedTerms.size} / ${state.missionWords.size} used) — tap for hint"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = lc.accentGold,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.missionWords.forEach { word ->
                            val used = word.term in state.usedTerms
                            val usedTint = if (isApple) AppleSystemColors.greenTint() else KnownGreen
                            val pendingTint = if (isApple) AppleSystemColors.indigoTint() else BrandPurple
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        inspectedMissionWord = if (inspectedMissionWord?.id == word.id) null else word
                                    },
                                color = if (used) usedTint.copy(alpha = if (lc.isDark) 0.24f else 0.14f) else pendingTint.copy(alpha = if (lc.isDark) 0.22f else 0.10f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (used) usedTint else pendingTint.copy(alpha = 0.55f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (used) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = lc.accentGreenText, modifier = Modifier.size(14.dp))
                                    }
                                    Text(
                                        text = word.term,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (used) lc.accentGreenText else lc.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Collapsible Hint Drawer for tapped mission word
                    inspectedMissionWord?.let { hintWord ->
                        Surface(
                            color = lc.card,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, lc.accentCyan.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${hintWord.term} — ${hintWord.translationPl}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = lc.accentPurple,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.speak(hintWord.term, entry = hintWord) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Wymowa", "Pronunciation"), tint = lc.accentCyan, modifier = Modifier.size(16.dp))
                                    }
                                }
                                val hintCollocs = remember(hintWord.collocationsJson) { hintWord.collocations().take(3) }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    hintCollocs.forEach { c ->
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    composer = if (composer.isBlank()) c else "${composer.trimEnd()} $c"
                                                },
                                            color = lc.elevated,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("+ $c", style = MaterialTheme.typography.labelSmall, color = lc.accentCyan, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Dialogue Transcript
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.messages, key = { it.id }) { msg ->
                        if (!msg.fromUser) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = lc.card),
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
                                    border = BorderStroke(1.dp, lc.border),
                                    modifier = Modifier.fillMaxWidth(0.88f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(scenario.roleTitle, style = MaterialTheme.typography.labelSmall, color = lc.accentCyan, fontWeight = FontWeight.Bold)
                                            Surface(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.speak(msg.text) },
                                                color = (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.22f else 0.14f),
                                                shape = CircleShape
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Posłuchaj", "Listen"), tint = lc.accentCyan, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = lc.textPrimary)
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val userBubbleTint = if (isApple) AppleSystemColors.indigoTint() else BrandPurple
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = userBubbleTint.copy(alpha = if (lc.isDark) 0.34f else 0.14f)),
                                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
                                    border = BorderStroke(1.dp, userBubbleTint.copy(alpha = 0.6f)),
                                    modifier = Modifier.fillMaxWidth(0.86f)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = lc.textPrimary)
                                    }
                                }
                                if (msg.microFeedbackPl.isNotBlank()) {
                                    Surface(
                                        color = lc.cardSubtle,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, lc.border),
                                        modifier = Modifier.fillMaxWidth(0.9f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = if (msg.usedTargets.isNotEmpty()) tr("✓ Użyto: ${msg.usedTargets.joinToString(", ")}", "✓ Used: ${msg.usedTargets.joinToString(", ")}")
                                                    else tr("Wskazówka trenera", "Coach Feedback"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (msg.usedTargets.isNotEmpty()) lc.accentGreenText else lc.accentGold,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (msg.turnScore > 0) {
                                                    Text("${msg.turnScore}/10", style = MaterialTheme.typography.labelSmall, color = lc.accentCyan, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            Text(msg.microFeedbackPl, style = MaterialTheme.typography.labelSmall, color = lc.textSecondary)
                                            if (msg.c2Upgrade.isNotBlank()) {
                                                Text(
                                                    "${scenario.levelBand}: “${msg.c2Upgrade}”",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                                    color = lc.accentViolet
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.isCompleted) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = lc.cardSuccess),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, (if (isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(tr("PODSUMOWANIE MISJI", "MISSION DEBRIEF"), style = MaterialTheme.typography.labelSmall, color = lc.accentGreenText, fontWeight = FontWeight.Bold)
                                    val scoreLoc = if (lang == com.engapp.lexiflow.ui.i18n.AppLang.PL) java.util.Locale.forLanguageTag("pl-PL") else java.util.Locale.UK
                                    Text(
                                        text = tr(
                                            "${state.usedTerms.size} / ${state.missionWords.size} użytych słów • Śr. ${String.format(scoreLoc, "%.1f", state.averageScore)}/10",
                                            "${state.usedTerms.size} / ${state.missionWords.size} words used • Avg ${String.format(scoreLoc, "%.1f", state.averageScore)}/10"
                                        ),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.textPrimary
                                    )
                                    Text(state.sessionSummaryPl, style = MaterialTheme.typography.bodySmall, color = lc.textSecondary)
                                    if (state.usedTerms.isNotEmpty()) {
                                        Button(
                                            onClick = { viewModel.syncRoleplayMissionToSrs() },
                                            enabled = !state.srsSynced,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                                            shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isApple) AppleSystemColors.GreenFill else KnownGreen,
                                                contentColor = if (isApple) Color.White else Color(0xFF042619)
                                            )
                                        ) {
                                            Text(
                                                if (state.srsSynced) tr("Zsynchronizowano z SRS ✓", "Synced to SRS ✓")
                                                else tr("Oznacz użyte słowa jako przećwiczone (SRS Dobrze)", "Mark Used Words Practised (SRS Good)"),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    GradientPillButton(
                                        text = tr("Wybierz inny scenariusz", "Choose Another Scenario"),
                                        onClick = {
                                            inspectedMissionWord = null
                                            viewModel.resetRoleplay()
                                        },
                                        heightDp = 48
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Reply Composer + Voice Dictation Status Strip
                if (!state.isCompleted) {
                    if (isDictating || !dictationError.isNullOrBlank() || !micDeniedMessage.isNullOrBlank()) {
                        val stripAccent = if (isDictating) {
                            if (isApple) AppleSystemColors.blueTint() else BrandCyan
                        } else {
                            if (isApple) AppleSystemColors.redTint() else RoseError
                        }
                        Surface(
                            color = stripAccent.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                            border = BorderStroke(
                                1.dp,
                                stripAccent.copy(alpha = if (isDictating) 0.5f else 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (isDictating) {
                                        Text(
                                            text = if (speechState.partialText.isNotBlank()) "“${speechState.partialText}”"
                                            else tr("Słucham ($asrLocale)… mów teraz", "Listening ($asrLocale)… speak now"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentCyan,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(lc.elevated)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(speechState.rmsDb.coerceIn(0.06f, 1f))
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(if (isApple) AppleSystemColors.blueTint() else BrandCyan)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = micDeniedMessage ?: dictationError.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentRoseText,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (micDeniedMessage != null) {
                                            TextButton(
                                                onClick = {
                                                    val intent = android.content.Intent(
                                                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        android.net.Uri.fromParts("package", context.packageName, null)
                                                    ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                                                    runCatching { context.startActivity(intent) }
                                                }
                                            ) {
                                                Text(
                                                    tr("Otwórz ustawienia aplikacji", "Open App Settings"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan
                                                )
                                            }
                                        }
                                    }
                                }
                                if (isDictating) {
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { viewModel.stopSpeechListening() },
                                        color = if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = tr("Zatrzymaj", "Stop"),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            micDeniedMessage = null
                                            viewModel.clearSpeechResult()
                                        },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = tr("Zamknij", "Dismiss"),
                                            tint = lc.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!state.error.isNullOrBlank()) {
                        val errTint = if (isApple) AppleSystemColors.redTint() else lc.accentRoseText
                        Surface(
                            color = errTint.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, errTint.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = state.error.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = errTint,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        val failed = state.lastFailedMessage
                                        if (!failed.isNullOrBlank()) {
                                            if (composer.isBlank()) {
                                                viewModel.sendRoleplayMessage(failed)
                                            } else {
                                                viewModel.sendRoleplayMessage(failed)
                                            }
                                        } else {
                                            viewModel.clearRoleplayError()
                                        }
                                    }
                                ) {
                                    Text(tr("Ponów", "Retry"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(lc.cardSubtle)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = composer,
                            onValueChange = { composer = it },
                            placeholder = { Text(tr("Odpowiedz lub podyktuj głosowo...", "Reply or dictate aloud...")) },
                            maxLines = 3,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !state.isSending) {
                                    viewModel.feedbackEngine.click()
                                    toggleDictation()
                                },
                            color = if (isDictating) (if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C))
                            else (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.22f else 0.14f),
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                if (isDictating) (if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C))
                                else (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = 0.55f)
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isDictating) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (isDictating) tr("Zatrzymaj dyktowanie", "Stop dictation") else {
                                        val ac = if (isUsAccent) "US" else "UK"
                                        tr("Dyktuj po angielsku ($ac)", "Dictate in $ac English")
                                    },
                                    tint = if (isDictating) Color.White else lc.accentCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        state.isSending -> if (LexiTheme.isApple) AppleSystemColors.primaryGradientBrush()
                                        else Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF0E7490)))
                                        composer.isBlank() -> Brush.linearGradient(listOf(lc.elevated, lc.elevated))
                                        LexiTheme.isApple -> AppleSystemColors.primaryGradientBrush()
                                        else -> Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF0E7490)))
                                    }
                                )
                                .clickable(enabled = composer.isNotBlank() && !state.isSending) {
                                    viewModel.feedbackEngine.click()
                                    viewModel.cancelSpeechListening()
                                    val outgoing = composer
                                    composer = ""
                                    viewModel.sendRoleplayMessage(outgoing)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (state.isSending) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = tr("Wyślij", "Send"),
                                    tint = if (composer.isNotBlank()) Color.White else lc.textMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        var titleDraft by rememberSaveable { mutableStateOf("") }
        var roleDraft by rememberSaveable { mutableStateOf("") }
        var settingDraft by rememberSaveable { mutableStateOf("") }
        var registerDraft by rememberSaveable { mutableStateOf("Executive") }
        val registers = listOf("Executive", "Interview", "Academic", if (isUsAccent) "Native US" else "Native UK", "Diplomacy")
        val suggestedWords = remember(toLearnEntries, allEntries, activeBand) {
            (toLearnEntries + allEntries)
                .filter { activeBand.matchesEntry(it) }
                .distinctBy { it.id }
                .ifEmpty { (toLearnEntries + allEntries).distinctBy { it.id } }
                .take(12)
        }
        var selectedMissionIdsCsv by rememberSaveable { mutableStateOf("") }
        val selectedMissionIds = remember(selectedMissionIdsCsv) {
            selectedMissionIdsCsv.split(',').mapNotNull { it.toLongOrNull() }.toSet()
        }

        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text(tr("Własny scenariusz Roleplay", "Custom Roleplay Scenario")) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it.take(60) },
                        label = { Text(tr("Tytuł sytuacji", "Scenario title")) },
                        placeholder = { Text(tr("Np. Rozmowa Senior Dev w Londynie", "E.g. Senior Dev Interview in London")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = roleDraft,
                        onValueChange = { roleDraft = it.take(48) },
                        label = { Text(tr("Rola rozmówcy", "Partner role")) },
                        placeholder = { Text(tr("Np. Hiring Manager", "E.g. Hiring Manager")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        registers.forEach { reg ->
                            FilterChip(
                                selected = registerDraft == reg,
                                onClick = { registerDraft = reg },
                                label = { Text(reg, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = settingDraft,
                        onValueChange = { settingDraft = it.take(240) },
                        label = { Text(tr("Opis kontekstu", "Context / goal")) },
                        placeholder = { Text(tr("Opisz sytuację i cel rozmowy...", "Describe the setting & goal...")) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (suggestedWords.isNotEmpty()) {
                        Text(
                            tr(
                                "Słowa misji (opcjonalnie, maks. 4): ${selectedMissionIds.size}/4",
                                "Mission words (optional, max 4): ${selectedMissionIds.size}/4"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = lc.accentGold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            suggestedWords.take(8).forEach { w ->
                                val isSel = w.id in selectedMissionIds
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        val next = when {
                                            isSel -> selectedMissionIds - w.id
                                            selectedMissionIds.size < 4 -> selectedMissionIds + w.id
                                            else -> selectedMissionIds
                                        }
                                        selectedMissionIdsCsv = next.joinToString(",")
                                    },
                                    label = { Text(w.term, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                    onClick = {
                        val chosenWords = suggestedWords.filter { it.id in selectedMissionIds }
                        viewModel.startCustomRoleplaySession(
                            title = titleDraft.ifBlank { lang.pick("Własna rozmowa ${activeBand.badge}", "Custom ${activeBand.badge} Dialogue") },
                            roleTitle = roleDraft.ifBlank {
                                if (isUsAccent) lang.pick("Amerykański rozmówca", "American Partner")
                                else lang.pick("Brytyjski rozmówca", "British Partner")
                            },
                            registerBadge = registerDraft,
                            setting = settingDraft,
                            missionWords = chosenWords
                        )
                        showCustomDialog = false
                    }
                ) {
                    Text(tr("Rozpocznij", "Start"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) {
                    Text(tr("Anuluj", "Cancel"))
                }
            }
        )
    }

    val historyItem = viewingHistory
    if (historyItem != null) {
        val transcript = remember(historyItem.id, historyItem.transcriptJson) {
            RoleplayEngine.decodeTranscript(historyItem.transcriptJson)
        }
        AlertDialog(
            onDismissRequest = { viewingHistory = null },
            title = { Text(historyItem.scenarioTitle, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        val scoreLoc = if (lang == AppLang.PL) java.util.Locale.forLanguageTag("pl-PL") else java.util.Locale.UK
                        Text(
                            "${historyItem.registerBadge} • ${historyItem.roleTitle} • ${String.format(scoreLoc, "%.1f", historyItem.averageScore)}/10",
                            style = MaterialTheme.typography.labelSmall,
                            color = lc.accentCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    itemsIndexed(transcript, key = { idx, msg -> "${idx}_${msg.id}" }) { _, msg ->
                        Surface(
                            color = if (msg.fromUser) (if (isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.16f else 0.10f) else lc.elevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    if (msg.fromUser) tr("Ty", "You") else historyItem.roleTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (msg.fromUser) lc.accentPurple else lc.accentCyan
                                )
                                Text(msg.text, style = MaterialTheme.typography.bodySmall, color = lc.textPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingHistory = null }) {
                    Text(tr("Zamknij", "Close"))
                }
            }
        )
    }
}
