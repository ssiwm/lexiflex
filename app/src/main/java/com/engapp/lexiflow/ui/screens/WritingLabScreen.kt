package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.WritingSubmissionEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleChevronRow
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.CefrBadge
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.PillTag
import androidx.compose.ui.draw.clip
import com.engapp.lexiflow.ui.components.ScoreGaugePill
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.AmberWarn
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WritingLabScreen(
    viewModel: LexiViewModel,
    preselectedWordId: Long? = null,
    onBack: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenRoleplay: () -> Unit = {}
) {
    val catalogEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val allEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val toLearnEntriesRaw by viewModel.toLearnEntries.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val toLearnEntries = remember(toLearnEntriesRaw, activeBand) {
        toLearnEntriesRaw.filter { activeBand.matchesEntry(it) }
    }
    val history by viewModel.writingHistory.collectAsStateWithLifecycle()
    val writingState by viewModel.writingState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var freeMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var selectedWordId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(preselectedWordId) }
    var appliedPreselectId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var showHints by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var userInput by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var submissionToDelete by remember { mutableStateOf<WritingSubmissionEntity?>(null) }
    var targetWord by remember(selectedWordId, allEntries, catalogEntries, preselectedWordId, appliedPreselectId) {
        val id = selectedWordId
        val resolved = if (id == null) null
        else if (id == preselectedWordId && appliedPreselectId == preselectedWordId) {
            catalogEntries.firstOrNull { it.id == id }
        } else {
            allEntries.firstOrNull { it.id == id }
        }
        mutableStateOf(resolved)
    }

    LaunchedEffect(preselectedWordId, activeBand, allEntries, catalogEntries, toLearnEntries, freeMode) {
        if (allEntries.isEmpty() && catalogEntries.isEmpty()) return@LaunchedEffect
        if (preselectedWordId != null && appliedPreselectId != preselectedWordId) {
            val found = catalogEntries.firstOrNull { it.id == preselectedWordId }
                ?: allEntries.firstOrNull { it.id == preselectedWordId }
            if (found != null) {
                selectedWordId = found.id
                targetWord = found
                freeMode = false
                appliedPreselectId = preselectedWordId
                viewModel.clearWritingResult()
                return@LaunchedEffect
            }
        }
        val currentMatches = if (selectedWordId != null && selectedWordId == preselectedWordId && appliedPreselectId == preselectedWordId) {
            catalogEntries.firstOrNull { it.id == selectedWordId }
        } else {
            selectedWordId?.let { id -> allEntries.firstOrNull { it.id == id } }
        }
        if (!freeMode && currentMatches == null && allEntries.isNotEmpty()) {
            val fallback = toLearnEntries.firstOrNull() ?: allEntries.first()
            selectedWordId = fallback.id
            targetWord = fallback
        }
    }

    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { viewModel.clearWritingResult() }
    }
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        tr("Laboratorium pisania", "Writing Lab"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                actions = {
                    com.engapp.lexiflow.ui.components.CappedFontScale(maxScale = 1.10f) {
                        PillTag(
                            text = if (settings.hasActiveKey()) settings.activeProvider.displayName else tr("Offline", "Offline"),
                            containerColor = if (settings.hasActiveKey()) {
                                (if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.secondary).copy(alpha = if (lc.isDark) 0.16f else 0.12f)
                            } else {
                                (if (isApple) AppleSystemColors.orangeTint() else AmberWarn).copy(alpha = if (lc.isDark) 0.16f else 0.12f)
                            },
                            contentColor = if (settings.hasActiveKey()) {
                                if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.secondary
                            } else {
                                if (isApple) AppleSystemColors.orangeTint() else lc.accentGoldText
                            },
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenSettings)
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = tr("Ustawienia", "Settings"),
                            tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg)
            )
        }
    ) { innerPadding ->
    val writingListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(writingState.latestEvaluation) {
        if (writingState.latestEvaluation != null) {
            focusManager.clearFocus()
            writingListState.animateScrollToItem(3)
        }
    }
    LazyColumn(
        state = writingListState,
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isApple) {
            item {
                AppleCard {
                    AppleChevronRow(
                        title = "AI Roleplay",
                        trailingText = tr("4 tury", "4 turns"),
                        leadingIcon = Icons.Default.Forum,
                        iconTint = AppleSystemColors.indigoTint(),
                        onClick = onOpenRoleplay
                    )
                }
            }
        } else {
        // Roleplay shortcut banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenRoleplay),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(Icons.Default.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Column {
                                Text(tr("Misja AI Roleplay (4 tury)", "4-Turn AI Roleplay Mission"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(tr("Wpleć 4 słowa misji w angielski dialog", "Weave 4 mission words into an English dialogue"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(tr("Start →", "Start →"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
            }
        }
        }

        // Target selector card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val modes = listOf(
                            false to tr("Wybrane słowo", "Target Word"),
                            true to tr("Wolne pisanie", "Free Writing")
                        )
                        val segBaseDensity = androidx.compose.ui.platform.LocalDensity.current
                        val segCappedDensity = androidx.compose.ui.unit.Density(
                            density = segBaseDensity.density,
                            fontScale = segBaseDensity.fontScale.coerceAtMost(1.15f)
                        )
                        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides segCappedDensity) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                                modes.forEachIndexed { idx, (isFree, label) ->
                                    SegmentedButton(
                                        selected = freeMode == isFree,
                                        onClick = {
                                            viewModel.feedbackEngine.tick()
                                            if (freeMode != isFree) {
                                                freeMode = isFree
                                                viewModel.clearWritingResult()
                                            }
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                        icon = {}
                                    ) {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (!freeMode && allEntries.isNotEmpty()) {
                            IconButton(onClick = {
                                viewModel.feedbackEngine.click()
                                val pool = if (toLearnEntries.size >= 2) toLearnEntries else allEntries
                                val nextWord = pool.filter { it.id != targetWord?.id }.randomOrNull() ?: pool.first()
                                selectedWordId = nextWord.id
                                targetWord = nextWord
                                viewModel.clearWritingResult()
                            }) {
                                Icon(Icons.Default.Shuffle, contentDescription = tr("Następne słowo", "Next word"))
                            }
                        }
                    }

                    if (!freeMode && targetWord != null) {
                        val w = targetWord!!
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WordIllustrationImage(
                                entry = w,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(w.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    CefrBadge(w.cefrLevel)
                                    IconButton(onClick = { viewModel.speak(w.term, entry = w) }, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Wymowa", "Pronunciation"), modifier = Modifier.size(18.dp))
                                    }
                                }
                                val isUsWriting = settings.accent.equals("US", ignoreCase = true)
                                val writingPhonetic = if (isUsWriting) w.phoneticUs.ifBlank { w.phoneticUk } else w.phoneticUk
                                Text(
                                    text = "${if (isUsWriting) "🇺🇸" else "🇬🇧"} $writingPhonetic  •  PL: ${w.translationPl}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        val targetCollocs = remember(w.collocationsJson) { w.collocations() }
                        if (targetCollocs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                if (isApple) tr("KOLOKACJE", "COLLOCATIONS")
                                else tr(
                                    "KOLOKACJE — dotknij, aby wstawić do zdania:",
                                    "COLLOCATIONS — tap to insert into your sentence:"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                targetCollocs.forEach { c ->
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                userInput = if (userInput.isBlank()) c else "${userInput.trimEnd()} $c"
                                                viewModel.speak(c)
                                            },
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "+ $c",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        TextButton(
                            onClick = { showHints = !showHints },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(if (showHints) tr("Ukryj definicję", "Hide definition") else tr("Pokaż podpowiedź (EN)", "Show EN definition hint"))
                        }
                        if (showHints) {
                            Text(w.definitionEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else if (freeMode && !isApple) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            tr(
                                "Napisz dowolne zdanie, opinię lub akapit. Egzaminator AI oceni gramatykę, naturalność i rejestr, a potem zaproponuje bardziej naturalną wersję.",
                                "Write any sentence, opinion, or short paragraph. The AI examiner will evaluate grammar, naturalness, and register, then propose a polished rewrite."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Input box & Submit CTA
        item {
            OutlinedTextField(
                value = userInput,
                onValueChange = { userInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        if (freeMode) tr("Twój tekst po angielsku", "Your English text")
                        else tr("Napisz zdanie używając „${targetWord?.term.orEmpty()}”", "Write a sentence using \"${targetWord?.term.orEmpty()}\"")
                    )
                },
                placeholder = {
                    Text(
                        if (isApple) tr("Napisz zdanie...", "Write a sentence...")
                        else tr("Ułóż naturalne, zniuansowane zdanie w kontekście...", "Craft a natural, nuanced sentence in context...")
                    )
                },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            val submitCtaLabel = if (settings.hasActiveKey()) {
                tr("Analizuj z AI", "Analyze with AI")
            } else {
                tr("Sprawdź lokalnie (offline)", "Check Locally (Offline)")
            }
            if (isApple) {
                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.analyzeWriting(if (freeMode) null else targetWord, userInput)
                    },
                    enabled = userInput.isNotBlank(),
                    isLoading = writingState.isAnalyzing,
                    modifier = Modifier.fillMaxWidth(),
                    minHeightDp = 52
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(submitCtaLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        viewModel.feedbackEngine.click()
                        focusManager.clearFocus()
                        viewModel.analyzeWriting(if (freeMode) null else targetWord, userInput)
                    },
                    enabled = userInput.isNotBlank() && !writingState.isAnalyzing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(if (isApple) 999.dp else 16.dp)
                ) {
                    if (writingState.isAnalyzing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(tr("Ocenianie...", "Evaluating..."))
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(submitCtaLabel, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            writingState.error?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Evaluation result card
        writingState.latestEvaluation?.let { eval ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val providerLabel = when (eval.providerUsed.uppercase()) {
                                "LOCAL_HEURISTIC", "OFFLINE_FALLBACK" -> tr("Analiza offline", "Offline Check")
                                else -> eval.providerUsed
                            }
                            Text(tr("OCENA • $providerLabel", "FEEDBACK • $providerLabel"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            if (!freeMode) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val usageColor = if (eval.usedTargetCorrectly) LexiTheme.colors.accentGreenText else LexiTheme.colors.accentGoldText
                                    Icon(
                                        imageVector = if (eval.usedTargetCorrectly) Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = usageColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (eval.usedTargetCorrectly) tr("Poprawne użycie", "Target used well") else tr("Sprawdź użycie słowa", "Check target usage"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = usageColor
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScoreGaugePill(tr("Gramatyka", "Grammar"), eval.scoreGrammar, Modifier.weight(1f))
                            ScoreGaugePill(tr("Naturalność", "Naturalness"), eval.scoreNaturalness, Modifier.weight(1f))
                            ScoreGaugePill(tr("Rejestr", "Register"), eval.scoreRegister, Modifier.weight(1f))
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(tr("MINIMALNA KOREKTA", "MINIMAL CORRECTION"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(eval.correctedSentence, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tr("ULEPSZONA WERSJA (NATIVE)", "POLISHED NATIVE UPGRADE"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(eval.c2UpgradeSentence, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                                IconButton(onClick = { viewModel.speak(eval.c2UpgradeSentence) }, modifier = Modifier.size(44.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Odsłuchaj ulepszoną wersję", "Listen to polished upgrade"), tint = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }

                        Column {
                            Text(tr("WYJAŚNIENIE I NIUANSE", "EXPLANATION & NUANCE"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(eval.feedbackPl, style = MaterialTheme.typography.bodyMedium)
                        }

                        if (eval.collocationTips.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                eval.collocationTips.forEach { tip ->
                                    PillTag(tip, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                        }

                        if (eval.providerUsed == "LOCAL_HEURISTIC" || eval.providerUsed == "OFFLINE_FALLBACK") {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(tr("Konfiguruj Gemini / Claude / OpenAI →", "Configure Gemini / Claude / OpenAI →"))
                            }
                        }
                    }
                }
            }
        }

        // Past submissions history
        if (history.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tr("OSTATNIE PRACE (${history.size})", "RECENT SUBMISSIONS (${history.size})"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
            items(history.take(15), key = { it.id }) { sub ->
                var expanded by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sub.targetTerm.ifBlank { tr("Wolne pisanie", "Free Writing") },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "G:${sub.scoreGrammar} N:${sub.scoreNaturalness} R:${sub.scoreRegister}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { submissionToDelete = sub },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = tr("Usuń wpis", "Delete submission"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(sub.userSentence, style = MaterialTheme.typography.bodyMedium, maxLines = if (expanded) 10 else 2)
                        if (expanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(tr("Ulepszenie: ", "Upgrade: ") + sub.c2UpgradeSentence, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Medium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(sub.feedbackPl, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    }

    val pendingDelete = submissionToDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { submissionToDelete = null },
            title = { Text(tr("Usunąć wpis z historii?", "Delete submission?")) },
            text = {
                Text(
                    tr(
                        "„${pendingDelete.userSentence.take(120)}” zostanie usunięte z historii pisania.",
                        "\"${pendingDelete.userSentence.take(120)}\" will be removed from your writing history."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteWritingSubmission(pendingDelete.id)
                        submissionToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 12.dp)
                ) {
                    Text(tr("Usuń", "Delete"))
                }
            },
            dismissButton = {
                TextButton(onClick = { submissionToDelete = null }) {
                    Text(tr("Anuluj", "Cancel"))
                }
            }
        )
    }
}
