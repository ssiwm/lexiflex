package com.engapp.lexiflow.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.hasUniqueArt
import com.engapp.lexiflow.domain.QuizArenaEngine
import com.engapp.lexiflow.domain.QuizMode
import com.engapp.lexiflow.domain.QuizScope
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleChevronRow
import com.engapp.lexiflow.ui.components.AppleInsetDivider
import com.engapp.lexiflow.ui.components.AppleInsetGroupCard
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.theme.RoseError
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizArenaScreen(
    viewModel: LexiViewModel,
    autoStartDaily: Boolean = false,
    onBack: () -> Unit,
    onOpenPolishTraps: () -> Unit,
    onOpenIdiomQuiz: () -> Unit,
    onOpenPhrasalQuiz: () -> Unit = {},
    onOpenWord: (Long) -> Unit
) {
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val activeEntries = remember(allEntries, activeBand) {
        allEntries.filter { activeBand.matchesEntry(it) }.ifEmpty { allEntries }
    }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val crossRefs by viewModel.allCrossRefs.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current

    var selectedScope by rememberSaveable { mutableStateOf(QuizScope.ALL) }
    var activeMode by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.Saver<QuizMode?, String>(
            save = { it?.name ?: "" },
            restore = { raw -> if (raw.isEmpty()) null else runCatching { QuizMode.valueOf(raw) }.getOrNull() }
        )
    ) { mutableStateOf<QuizMode?>(null) }
    var sessionSeed by rememberSaveable { mutableIntStateOf((System.currentTimeMillis() % 10_000L).toInt()) }

    val uniqueArtTotal = remember(activeEntries) { activeEntries.count { it.hasUniqueArt() } }
    val trapsCount = remember(activeEntries) { activeEntries.count { it.polishTrap.isNotBlank() } }
    val idiomsOnlyCount = remember(activeEntries) {
        activeEntries.count { it.entryType == com.engapp.lexiflow.data.local.EntryType.IDIOM }
    }
    val phrasalsOnlyCount = remember(activeEntries) {
        activeEntries.count { it.entryType == com.engapp.lexiflow.data.local.EntryType.PHRASAL_VERB }
    }
    val visibleScopes = remember(activeBand) { QuizScope.forBand(activeBand) }
    var lastObservedBandKey by rememberSaveable { mutableStateOf("") }
    val scopeSource = activeEntries
    val priorityMatchesCount = remember(scopeSource, settings.profile.focusTrackIds, crossRefs) {
        val trackSet = settings.profile.focusTrackIds.toSet()
        if (trackSet.isEmpty()) 0
        else {
            val wordIds = crossRefs.filter { it.trackId in trackSet }.map { it.wordId }.toSet()
            scopeSource.count { it.id in wordIds }
        }
    }
    LaunchedEffect(priorityMatchesCount, crossRefs.size, settingsLoaded) {
        if (settingsLoaded && selectedScope == QuizScope.PRIORITY_TRACKS && crossRefs.isNotEmpty() && priorityMatchesCount < 4) {
            selectedScope = QuizScope.ALL
        }
    }
    val filteredPool = remember(scopeSource, selectedScope, settings.profile.focusTrackIds, crossRefs) {
        QuizArenaEngine.filterPool(scopeSource, selectedScope, settings.profile.focusTrackIds, crossRefs)
    }

    // Active quiz session state (survives navigation to missed word detail & config changes)
    var qIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedOption by rememberSaveable { mutableStateOf<String?>(null) }
    var showHint by rememberSaveable { mutableStateOf(false) }
    var correctCount by rememberSaveable { mutableIntStateOf(0) }
    var answeredCount by rememberSaveable { mutableIntStateOf(0) }
    var streak by rememberSaveable { mutableIntStateOf(0) }
    var maxStreak by rememberSaveable { mutableIntStateOf(0) }
    var secondsLeft by rememberSaveable { mutableIntStateOf(60) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var isNewRecord by rememberSaveable { mutableStateOf(false) }
    var earnedPoints by rememberSaveable { mutableIntStateOf(0) }
    var addedMissedToSrs by rememberSaveable { mutableStateOf(false) }
    var dailyBonusAwarded by rememberSaveable { mutableStateOf(false) }
    var autoDailyConsumed by rememberSaveable { mutableStateOf(false) }
    var syncedSrsCount by rememberSaveable { mutableIntStateOf(0) }
    var frozenPool by remember { mutableStateOf<List<com.engapp.lexiflow.data.local.VocabEntryEntity>>(emptyList()) }
    var frozenAll by remember { mutableStateOf<List<com.engapp.lexiflow.data.local.VocabEntryEntity>>(emptyList()) }
    LaunchedEffect(activeBand, settingsLoaded) {
        if (!settingsLoaded) return@LaunchedEffect
        if (lastObservedBandKey.isNotEmpty() && lastObservedBandKey != activeBand.key) {
            activeMode = null
            frozenPool = emptyList()
            frozenAll = emptyList()
        }
        lastObservedBandKey = activeBand.key
        if (selectedScope !in visibleScopes) selectedScope = QuizScope.ALL
    }
    val longListSaver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Long>, Long>(
        save = { it.toList() },
        restore = { list -> mutableStateListOf<Long>().apply { addAll(list) } }
    )
    val missedWordIds = rememberSaveable(saver = longListSaver) { mutableStateListOf<Long>() }
    val correctWordIds = rememberSaveable(saver = longListSaver) { mutableStateListOf<Long>() }

    // Match pairs state
    var roundIdx by rememberSaveable { mutableIntStateOf(0) }
    var selectedTermId by remember { mutableStateOf<Long?>(null) }
    var wrongFlashIds by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var matchMistakes by rememberSaveable { mutableIntStateOf(0) }
    val matchedInRound = rememberSaveable(saver = longListSaver) { mutableStateListOf<Long>() }

    val effectivePool = frozenPool.ifEmpty { filteredPool }
    val effectiveAll = frozenAll.ifEmpty { scopeSource.ifEmpty { allEntries } }

    var showExitConfirm by remember { mutableStateOf(false) }
    val requestQuitArena: () -> Unit = {
        val m = activeMode
        val activeRun = m != null && !finished &&
            (answeredCount > 0 || m == QuizMode.BLITZ_60S || m == QuizMode.DAILY_CHALLENGE || matchMistakes > 0 || matchedInRound.isNotEmpty())
        if (activeRun) showExitConfirm = true else activeMode = null
    }
    BackHandler(enabled = activeMode != null) {
        requestQuitArena()
    }

    LaunchedEffect(activeMode, filteredPool, scopeSource, allEntries, crossRefs, settingsLoaded) {
        if (settingsLoaded && activeMode != null && frozenPool.isEmpty() && allEntries.isNotEmpty() &&
            (selectedScope != QuizScope.PRIORITY_TRACKS || crossRefs.isNotEmpty())
        ) {
            frozenPool = filteredPool
            frozenAll = scopeSource.ifEmpty { allEntries }
        }
    }

    val mcqAccent = if (settings.accent.equals("US", ignoreCase = true)) "US" else "UK"
    val mcqQuestions by produceState<List<com.engapp.lexiflow.domain.ArenaMcqQuestion>?>(
        initialValue = null,
        key1 = activeMode,
        key2 = effectivePool to effectiveAll,
        key3 = Triple(sessionSeed, lang, mcqAccent)
    ) {
        val m = activeMode
        if (m == null || m == QuizMode.MATCH_PAIRS) {
            value = emptyList()
        } else {
            value = null
            value = when (m) {
                QuizMode.DAILY_CHALLENGE -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    QuizArenaEngine.buildDailyChallengeQuestions(
                        pool = effectivePool,
                        allEntries = effectiveAll,
                        daySeed = java.time.LocalDate.now().toEpochDay().toInt(),
                        lang = lang,
                        accent = mcqAccent
                    )
                }
                else -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    QuizArenaEngine.buildMcqQuestions(m, effectivePool, effectiveAll, m.defaultQuestions, sessionSeed, lang, mcqAccent)
                }
            }
        }
    }

    val matchRounds by produceState<List<com.engapp.lexiflow.domain.MatchPairsRound>?>(
        initialValue = null,
        key1 = activeMode,
        key2 = effectivePool to effectiveAll,
        key3 = sessionSeed
    ) {
        if (activeMode != QuizMode.MATCH_PAIRS) {
            value = emptyList()
        } else {
            value = null
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                QuizArenaEngine.buildMatchPairsRounds(effectivePool, effectiveAll, rounds = 3, pairsPerRound = 5, seed = sessionSeed)
            }
        }
    }

    fun startMode(mode: QuizMode) {
        if (filteredPool.size < 4 && allEntries.size < 4) return
        frozenPool = filteredPool
        frozenAll = scopeSource.ifEmpty { allEntries }
        sessionSeed = (System.currentTimeMillis() % 100_000L).toInt()
        qIndex = 0
        selectedOption = null
        showHint = false
        correctCount = 0
        answeredCount = 0
        streak = 0
        maxStreak = 0
        secondsLeft = if (mode == QuizMode.DAILY_CHALLENGE) 90 else 60
        finished = false
        isNewRecord = false
        earnedPoints = 0
        addedMissedToSrs = false
        dailyBonusAwarded = false
        syncedSrsCount = 0
        missedWordIds.clear()
        correctWordIds.clear()
        roundIdx = 0
        selectedTermId = null
        wrongFlashIds = null
        matchMistakes = 0
        matchedInRound.clear()
        activeMode = mode
    }

    LaunchedEffect(uniqueArtTotal, activeEntries.size, settingsLoaded) {
        if (settingsLoaded && activeEntries.isNotEmpty() && selectedScope == QuizScope.UNIQUE_ART && uniqueArtTotal < 4) {
            selectedScope = QuizScope.ALL
        }
    }

    LaunchedEffect(autoStartDaily, activeEntries.size, autoDailyConsumed, settingsLoaded) {
        if (settingsLoaded && autoStartDaily && !autoDailyConsumed && activeMode == null && activeEntries.size >= 4) {
            autoDailyConsumed = true
            startMode(QuizMode.DAILY_CHALLENGE)
        }
    }

    fun finalizeSession(mode: QuizMode, finalScore: Int, finalCorrect: Int, finalMaxStreak: Int) {
        if (finished) return
        val pts = QuizArenaEngine.calculatePoints(finalCorrect, finalMaxStreak, mode)
        earnedPoints = pts
        if (mode == QuizMode.DAILY_CHALLENGE) {
            if (finalCorrect > 0) {
                isNewRecord = viewModel.recordQuizArenaResult(mode.key, finalScore, 0)
                viewModel.completeDailyChallenge(pts) { bonus ->
                    dailyBonusAwarded = bonus
                    if (bonus) earnedPoints = pts + 50
                }
            } else {
                viewModel.feedbackEngine.error()
            }
        } else {
            isNewRecord = viewModel.recordQuizArenaResult(mode.key, finalScore, pts)
            if (isNewRecord) viewModel.feedbackEngine.levelUp() else viewModel.feedbackEngine.success()
        }
        if (settings.syncQuizToSrs && correctWordIds.isNotEmpty()) {
            viewModel.syncQuizCorrectToSrs(correctWordIds.toList()) { count ->
                syncedSrsCount = count
            }
        }
        showExitConfirm = false
        finished = true
    }

    // 60s Blitz / 90s Daily Challenge countdown timer
    val mcqReady = !mcqQuestions.isNullOrEmpty()
    LaunchedEffect(activeMode, sessionSeed, finished, mcqReady, showExitConfirm) {
        if ((activeMode == QuizMode.BLITZ_60S || activeMode == QuizMode.DAILY_CHALLENGE) && !finished && mcqReady && !showExitConfirm) {
            val active = activeMode ?: return@LaunchedEffect
            while (secondsLeft > 0 && !showExitConfirm) {
                delay(1000L)
                if (!showExitConfirm) {
                    secondsLeft--
                }
            }
            if (!showExitConfirm) {
                finalizeSession(active, correctCount, correctCount, maxStreak)
            }
        }
    }

    // 60s Blitz auto-advance after answering
    LaunchedEffect(selectedOption, activeMode, qIndex, finished, mcqReady, showExitConfirm) {
        val loaded = mcqQuestions
        if (activeMode == QuizMode.BLITZ_60S && selectedOption != null && !finished && !showExitConfirm && loaded != null && loaded.isNotEmpty()) {
            delay(420L)
            if (showExitConfirm || finished) return@LaunchedEffect
            selectedOption = null
            if (qIndex + 1 < loaded.size) {
                qIndex++
            } else {
                finalizeSession(QuizMode.BLITZ_60S, correctCount, correctCount, maxStreak)
            }
        }
    }

    // Match pairs wrong flash reset
    LaunchedEffect(wrongFlashIds) {
        if (wrongFlashIds != null) {
            delay(420L)
            wrongFlashIds = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LexiTheme.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val mode = activeMode
        val lc = LexiTheme.colors
        val isApple = LexiTheme.isApple
        if (mode == null) {
            // === QUIZ ARENA HUB ===
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Wstecz", "Back"), tint = lc.textPrimary)
                            }
                            Text(
                                text = tr("Centrum Quizów", "Quiz Arena"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = lc.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = lc.card,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = tr("${settings.totalQuizzesCompleted} ukończ.", "${settings.totalQuizzesCompleted} done"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.accentGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Scope selector chips
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visibleScopes
                                .filter { scope ->
                                    when (scope) {
                                        QuizScope.UNIQUE_ART -> uniqueArtTotal >= 4
                                        QuizScope.PRIORITY_TRACKS -> priorityMatchesCount >= 4
                                        else -> true
                                    }
                                }
                                .forEach { scope ->
                                    FilterChip(
                                        selected = selectedScope == scope,
                                        onClick = { selectedScope = scope },
                                        label = { Text(scope.label(lang), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                        }
                        if (!isApple) {
                            Text(
                                text = tr(
                                    "Pula pytań: ${filteredPool.size} haseł (${selectedScope.label(lang)})",
                                    "Question pool: ${filteredPool.size} items (${selectedScope.label(lang)})"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = lc.textMuted
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isApple) tr("Synchronizuj z SRS", "Sync to SRS")
                                else tr("Zaliczaj poprawne „W nauce” jako lekkie powtórki SRS", "Count correct 'Learning' answers toward SRS"),
                                style = MaterialTheme.typography.bodySmall,
                                color = lc.textSecondary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            androidx.compose.material3.Switch(
                                checked = settings.syncQuizToSrs,
                                onCheckedChange = { enabled ->
                                    viewModel.feedbackEngine.toggle()
                                    viewModel.updateSettingsField { it.copy(syncQuizToSrs = enabled) }
                                }
                            )
                        }
                    }
                }

                // Featured Daily Challenge Card (5 questions / 90s / +50 pt bonus)
                item {
                    val todayEpoch = java.time.LocalDate.now().toEpochDay()
                    val dailyDone = settings.lastDailyChallengeDay >= todayEpoch
                    val dailyBody: @Composable () -> Unit = {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    val dcColor = if (dailyDone) (if (isApple) AppleSystemColors.greenTint() else KnownGreen)
                                    else (if (isApple) AppleSystemColors.blueTint() else BrandCyan)
                                    Surface(
                                        color = dcColor.copy(alpha = if (lc.isDark) 0.18f else 0.12f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Timer,
                                            contentDescription = null,
                                            tint = dcColor,
                                            modifier = Modifier.padding(7.dp).size(22.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            QuizMode.DAILY_CHALLENGE.title(lang),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = lc.textPrimary
                                        )
                                        Text(
                                            if (dailyDone) tr("Ukończono ✓", "Completed ✓")
                                            else if (isApple) tr("5 pytań · 90 s", "5 questions · 90s")
                                            else QuizMode.DAILY_CHALLENGE.subtitle(lang),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.textSecondary
                                        )
                                    }
                                }
                                Surface(color = if (isApple) lc.elevated else lc.pillDark, shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = if (dailyDone) "✓" else "+50",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (dailyDone) (if (isApple) AppleSystemColors.greenTint() else lc.accentGreenText)
                                        else (if (isApple) AppleSystemColors.blueTint() else lc.accentCyan),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            GradientPillButton(
                                text = if (dailyDone) tr("Powtórz", "Replay")
                                else tr("Start (90s)", "Start (90s)"),
                                onClick = { startMode(QuizMode.DAILY_CHALLENGE) },
                                heightDp = 48
                            )
                        }
                    }
                    if (isApple) {
                        AppleCard(cornerRadiusDp = 22) { dailyBody() }
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = lc.cardTinted),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(
                                1.5.dp,
                                Brush.linearGradient(
                                    if (dailyDone) listOf(KnownGreen, BrandCyan) else listOf(BrandCyan, BrandPurple)
                                )
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) { dailyBody() }
                    }
                }

                // Featured 60s Blitz Card
                item {
                    val blitzBody: @Composable () -> Unit = {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    val bColor = if (isApple) AppleSystemColors.orangeTint() else BrandGold
                                    Surface(color = bColor.copy(alpha = if (lc.isDark) 0.18f else 0.12f), shape = RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = bColor, modifier = Modifier.padding(7.dp).size(22.dp))
                                    }
                                    Column {
                                        Text(QuizMode.BLITZ_60S.title(lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                                        if (!isApple) {
                                            Text(QuizMode.BLITZ_60S.subtitle(lang), style = MaterialTheme.typography.labelSmall, color = lc.textSecondary)
                                        }
                                    }
                                }
                                Surface(color = if (isApple) lc.elevated else lc.pillDark, shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = tr("Rekord: ", "Best: ") + settings.bestScoreFor(QuizMode.BLITZ_60S.key),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (isApple) AppleSystemColors.orangeTint() else lc.accentGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            GradientPillButton(
                                text = tr("Start Blitz 60s", "Start 60s Blitz"),
                                onClick = { startMode(QuizMode.BLITZ_60S) },
                                heightDp = 48
                            )
                        }
                    }
                    if (isApple) {
                        AppleCard(cornerRadiusDp = 22) { blitzBody() }
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = lc.cardTinted),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(BrandPurple, BrandGold))),
                            modifier = Modifier.fillMaxWidth()
                        ) { blitzBody() }
                    }
                }

                // 2x2 Quiz Mode Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Tryby Quiz Arena", "Quiz Arena Modes"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ArenaModeCard(
                                title = if (uniqueArtTotal >= 4) QuizMode.VISUAL_3D.title(lang) else tr("Zagadka z metafory", "Visual Metaphor"),
                                subtitle = if (uniqueArtTotal >= 4) tr("Rozpoznaj po obrazku", "Identify by art") else tr("Zgadnij po metaforze", "Guess by metaphor"),
                                badge = if (uniqueArtTotal >= 4) "$uniqueArtTotal 1:1" else "META",
                                record = tr("Rekord: ", "Best: ") + "${settings.bestScoreFor(QuizMode.VISUAL_3D.key)}/10",
                                icon = Icons.Default.Palette,
                                accent = BrandPurple,
                                modifier = Modifier.weight(1f),
                                onClick = { startMode(QuizMode.VISUAL_3D) }
                            )
                            ArenaModeCard(
                                title = QuizMode.MATCH_PAIRS.title(lang),
                                subtitle = tr("3 rundy × 5 par", "3 rounds × 5 pairs"),
                                badge = "EN↔PL",
                                record = tr("Rekord: ", "Best: ") + "${settings.bestScoreFor(QuizMode.MATCH_PAIRS.key)}/15",
                                icon = Icons.AutoMirrored.Filled.CompareArrows,
                                accent = BrandCyan,
                                modifier = Modifier.weight(1f),
                                onClick = { startMode(QuizMode.MATCH_PAIRS) }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ArenaModeCard(
                                title = QuizMode.SYNONYMS_REGISTER.title(lang, activeBand),
                                subtitle = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) tr("Niuanse B1–B2", "B1–B2 nuance")
                                else if (activeBand == com.engapp.lexiflow.data.local.LevelBand.ALL) tr("Niuanse B1–C2", "B1–C2 nuance")
                                else tr("Niuanse C2", "C2 nuance"),
                                badge = when (activeBand) {
                                    com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> "B2"
                                    com.engapp.lexiflow.data.local.LevelBand.ALL -> "B1–C2"
                                    com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> "C2"
                                },
                                record = tr("Rekord: ", "Best: ") + "${settings.bestScoreFor(QuizMode.SYNONYMS_REGISTER.key)}/10",
                                icon = Icons.Default.Psychology,
                                accent = Color(0xFF10B981),
                                modifier = Modifier.weight(1f),
                                onClick = { startMode(QuizMode.SYNONYMS_REGISTER) }
                            )
                            ArenaModeCard(
                                title = QuizMode.CPE_USE_OF_ENGLISH.title(lang, activeBand),
                                subtitle = tr("Cloze i kolokacje", "Cloze & collocations"),
                                badge = when (activeBand) {
                                    com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> "FCE"
                                    com.engapp.lexiflow.data.local.LevelBand.ALL -> "FCE–CPE"
                                    com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> "CPE"
                                },
                                record = tr("Rekord: ", "Best: ") + "${settings.bestScoreFor(QuizMode.CPE_USE_OF_ENGLISH.key)}/10",
                                icon = Icons.Default.School,
                                accent = BrandGold,
                                modifier = Modifier.weight(1f),
                                onClick = { startMode(QuizMode.CPE_USE_OF_ENGLISH) }
                            )
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = lc.card),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(
                                1.25.dp,
                                if (isApple) {
                                    Brush.linearGradient(listOf(AppleSystemColors.blueTint(), AppleSystemColors.indigoTint()))
                                } else {
                                    Brush.linearGradient(listOf(BrandCyan, BrandPurple))
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { startMode(QuizMode.UPGRADE_B2_C2) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val upAccent = if (isApple) AppleSystemColors.blueTint() else BrandCyan
                                Surface(
                                    color = upAccent.copy(alpha = if (lc.isDark) 0.2f else 0.12f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = if (isApple) upAccent else lc.accentCyan,
                                        modifier = Modifier.padding(9.dp).size(22.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = QuizMode.UPGRADE_B2_C2.title(lang, activeBand),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = lc.textPrimary
                                        )
                                        Surface(
                                            color = (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.26f else 0.12f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = when (activeBand) {
                                                    com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> "B2"
                                                    com.engapp.lexiflow.data.local.LevelBand.ALL -> "B1–C2"
                                                    com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> "C2"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = lc.accentPurple,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = QuizMode.UPGRADE_B2_C2.subtitle(lang, activeBand),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = lc.textSecondary
                                    )
                                    Text(
                                        text = tr("Rekord: ", "Best: ") + "${settings.bestScoreFor(QuizMode.UPGRADE_B2_C2.key)}/10",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.accentGold
                                    )
                                }
                            }
                        }
                    }
                }

                // Specialized Existing Quizzes Unified
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Specjalistyczne", "Specialized"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                        if (isApple) {
                            AppleInsetGroupCard {
                                AppleChevronRow(
                                    title = tr("Pułapki PL", "Polish Traps"),
                                    trailingText = "$trapsCount",
                                    leadingIcon = Icons.Default.Warning,
                                    iconTint = AppleSystemColors.orangeTint(),
                                    onClick = onOpenPolishTraps
                                )
                                AppleInsetDivider(startInsetDp = 58)
                                AppleChevronRow(
                                    title = tr("Idiomy", "Idioms Quiz"),
                                    trailingText = "$idiomsOnlyCount",
                                    leadingIcon = Icons.Default.Forum,
                                    iconTint = AppleSystemColors.indigoTint(),
                                    onClick = onOpenIdiomQuiz
                                )
                                AppleInsetDivider(startInsetDp = 58)
                                AppleChevronRow(
                                    title = "Phrasal Verbs",
                                    trailingText = "$phrasalsOnlyCount",
                                    leadingIcon = Icons.Default.Forum,
                                    iconTint = AppleSystemColors.greenTint(),
                                    onClick = onOpenPhrasalQuiz
                                )
                            }
                        } else {
                            SpecialistQuizRow(
                                title = tr("Quiz polskich pułapek", "Polish Traps Quiz"),
                                subtitle = tr("$trapsCount typowych błędów Polaków i false friends", "$trapsCount common Polish learner traps & false friends"),
                                icon = Icons.Default.Warning,
                                accent = Color(0xFFFFB830),
                                onClick = onOpenPolishTraps
                            )
                            SpecialistQuizRow(
                                title = tr("Quiz idiomów", "Idioms Quiz"),
                                subtitle = tr("$idiomsOnlyCount idiomów (${activeBand.badge})", "$idiomsOnlyCount idioms (${activeBand.badge})"),
                                icon = Icons.Default.Forum,
                                accent = BrandPurple,
                                onClick = onOpenIdiomQuiz
                            )
                            SpecialistQuizRow(
                                title = "Quiz: Phrasal Verbs",
                                subtitle = tr("$phrasalsOnlyCount czasowników frazowych (${activeBand.badge})", "$phrasalsOnlyCount phrasal verbs (${activeBand.badge})"),
                                icon = Icons.Default.Forum,
                                accent = BrandCyan,
                                onClick = onOpenPhrasalQuiz
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(10.dp)) }
            }
        } else if (finished) {
            // === SUMMARY VIEW ===
            val totalPairs = matchRounds.orEmpty().sumOf { it.pairs.size }.coerceAtLeast(1)
            val totalForAccuracy = if (mode == QuizMode.MATCH_PAIRS) totalPairs + matchMistakes else answeredCount
            val accuracy = if (totalForAccuracy == 0) 0 else ((correctCount * 100) / totalForAccuracy).coerceIn(0, 100)
            val displayScore = if (mode == QuizMode.MATCH_PAIRS) (totalPairs - matchMistakes).coerceIn(0, totalPairs) else correctCount
            val maxScoreLabel = if (mode == QuizMode.BLITZ_60S) tr("$displayScore trafień", "$displayScore correct")
            else if (mode == QuizMode.MATCH_PAIRS) "$displayScore / $totalPairs"
            else "$displayScore / ${mcqQuestions.orEmpty().size.coerceAtLeast(1)}"
            val missedEntries = remember(missedWordIds.toList(), allEntries) {
                val map = allEntries.associateBy { it.id }
                missedWordIds.distinct().mapNotNull { map[it] }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (isNewRecord) {
                    Surface(
                        color = (if (LexiTheme.isApple) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = 0.2f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, lc.accentGold)
                    ) {
                        Text(
                            text = tr("NOWY REKORD!", "NEW BEST!"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = lc.accentGold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                    }
                }
                Text(mode.title(lang, activeBand), style = MaterialTheme.typography.titleMedium, color = lc.accentCyan, fontWeight = FontWeight.Bold)
                Text(maxScoreLabel, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = lc.textPrimary)
                Text(
                    text = tr(
                        "$accuracy% skuteczności • maks. seria ×$maxStreak • +$earnedPoints pkt",
                        "$accuracy% accuracy • best streak ×$maxStreak • +$earnedPoints pts"
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = lc.textSecondary,
                    textAlign = TextAlign.Center
                )
                if (dailyBonusAwarded) {
                    Surface(
                        color = (if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = tr("Bonus Wyzwania Dnia +50 pkt przyznany!", "Daily Challenge +50 pt bonus awarded!"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = lc.accentCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                if (syncedSrsCount > 0) {
                    Text(
                        text = tr("Zsynchronizowano z SRS: $syncedSrsCount słów", "Synced with SRS: $syncedSrsCount words"),
                        style = MaterialTheme.typography.labelSmall,
                        color = lc.accentGreenText
                    )
                }

                if (missedEntries.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.cardDanger),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, (if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Błędne odpowiedzi (${missedEntries.size})", "Missed items (${missedEntries.size})"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                missedEntries.forEach { entry ->
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { onOpenWord(entry.id) },
                                        color = (if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError).copy(alpha = if (lc.isDark) 0.12f else 0.10f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = entry.term,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = lc.accentRoseText,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    GradientPillButton(
                        text = if (addedMissedToSrs) tr("Dodano do powtórek SRS ✓", "Added to SRS reviews ✓")
                        else tr("Dodaj błędne do SRS (${missedEntries.size})", "Add missed to SRS (${missedEntries.size})"),
                        onClick = {
                            if (!addedMissedToSrs) {
                                viewModel.addWordsToSrsQueue(missedEntries.map { it.id })
                                addedMissedToSrs = true
                            }
                        },
                        heightDp = 50
                    )
                }

                OutlinedButton(
                    onClick = { startMode(mode) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(tr("Zagraj ponownie", "Play again"), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { activeMode = null },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(tr("Wróć do Centrum Quizów", "Back to Quiz Arena"))
                }
            }
        } else if (mode == QuizMode.MATCH_PAIRS) {
            // === MATCH PAIRS RUNNER ===
            val loadedRounds = matchRounds
            if (loadedRounds == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            } else if (loadedRounds.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OutlinedButton(onClick = { activeMode = null }, shape = RoundedCornerShape(14.dp)) {
                        Text(tr("Wróć do Centrum Quizów", "Back to Quiz Arena"))
                    }
                }
            } else {
            val matchRounds = loadedRounds
            val round = matchRounds.getOrNull(roundIdx)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = requestQuitArena, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = lc.textPrimary)
                    }
                    Text(
                        text = tr("Runda ${roundIdx + 1} / ${matchRounds.size.coerceAtLeast(1)}", "Round ${roundIdx + 1} / ${matchRounds.size.coerceAtLeast(1)}"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = lc.textPrimary
                    )
                    Surface(color = lc.card, shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = tr("Błędy: $matchMistakes", "Mistakes: $matchMistakes"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (matchMistakes == 0) lc.accentGreenText else (if (isApple) AppleSystemColors.redTint() else lc.accentRoseText),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                val totalPairs = matchRounds.sumOf { it.pairs.size }.coerceAtLeast(1)
                val completedPairs = matchRounds.take(roundIdx).sumOf { it.pairs.size } + matchedInRound.size
                val progress = if (matchRounds.isNotEmpty()) {
                    (completedPairs.toFloat() / totalPairs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                    color = if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan,
                    trackColor = lc.elevated
                )

                Text(
                    text = tr("Połącz angielskie hasło z polskim znaczeniem", "Match each English term with its Polish meaning"),
                    style = MaterialTheme.typography.bodySmall,
                    color = lc.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                if (round != null) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            round.shuffledTerms.forEach { item ->
                                val matched = item.wordId in matchedInRound
                                val selected = selectedTermId == item.wordId
                                val wrong = wrongFlashIds?.first == item.wordId
                                MatchTile(
                                    text = item.term,
                                    subtitle = if (settings.accent.equals("US", ignoreCase = true)) item.phoneticUs.ifBlank { item.phoneticUk } else item.phoneticUk,
                                    matched = matched,
                                    selected = selected,
                                    wrong = wrong,
                                    onClick = {
                                        if (!matched) {
                                            selectedTermId = item.wordId
                                            viewModel.speak(item.term)
                                        }
                                    }
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            round.shuffledTranslations.forEach { item ->
                                val matched = item.wordId in matchedInRound
                                val wrong = wrongFlashIds?.second == item.wordId
                                MatchTile(
                                    text = item.translationPl,
                                    subtitle = null,
                                    matched = matched,
                                    selected = false,
                                    wrong = wrong,
                                    onClick = {
                                        val chosen = selectedTermId ?: return@MatchTile
                                        if (matched) return@MatchTile
                                        if (chosen == item.wordId) {
                                            viewModel.feedbackEngine.success()
                                            matchedInRound.add(item.wordId)
                                            if (item.wordId !in correctWordIds) correctWordIds.add(item.wordId)
                                            correctCount++
                                            streak++
                                            if (streak > maxStreak) maxStreak = streak
                                            selectedTermId = null
                                            if (matchedInRound.size >= round.pairs.size) {
                                                if (roundIdx + 1 < matchRounds.size) {
                                                    matchedInRound.clear()
                                                    roundIdx++
                                                } else {
                                                    val totalPairs = matchRounds.sumOf { it.pairs.size }.coerceAtLeast(1)
                                                    val finalScore = (totalPairs - matchMistakes).coerceIn(0, totalPairs)
                                                    finalizeSession(QuizMode.MATCH_PAIRS, finalScore, finalScore, maxStreak)
                                                }
                                            }
                                        } else {
                                            viewModel.feedbackEngine.error()
                                            matchMistakes++
                                            streak = 0
                                            wrongFlashIds = chosen to item.wordId
                                            if (chosen !in missedWordIds) missedWordIds.add(chosen)
                                            selectedTermId = null
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            }
        } else {
            // === MCQ & 60s BLITZ RUNNER ===
            val loadedMcq = mcqQuestions
            if (loadedMcq == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            } else {
            val mcqQuestions = loadedMcq
            val q = mcqQuestions.getOrNull(qIndex)
            LaunchedEffect(mode, qIndex, mcqQuestions.size, finished) {
                if (!finished && mcqQuestions.isNotEmpty() && qIndex >= mcqQuestions.size) {
                    finalizeSession(mode, correctCount, correctCount, maxStreak)
                }
            }
            if (q == null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OutlinedButton(onClick = { activeMode = null }, shape = RoundedCornerShape(14.dp)) {
                        Text(tr("Wróć do Centrum Quizów", "Back to Quiz Arena"))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = requestQuitArena, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = lc.textPrimary)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (mode == QuizMode.BLITZ_60S) {
                                val warn = secondsLeft <= 10
                                val warnColor = if (isApple) AppleSystemColors.redTint() else lc.accentRoseText
                                Surface(
                                    color = if (warn) warnColor.copy(alpha = if (lc.isDark) 0.2f else 0.10f) else lc.accentGold.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Timer, contentDescription = null, tint = if (warn) warnColor else lc.accentGold, modifier = Modifier.size(15.dp))
                                        Text("${secondsLeft}s", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = if (warn) warnColor else lc.accentGold)
                                    }
                                }
                            } else {
                                Text("${qIndex + 1} / ${mcqQuestions.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                                if (mode == QuizMode.DAILY_CHALLENGE) {
                                    val warn = secondsLeft <= 15
                                    val warnColor = if (isApple) AppleSystemColors.redTint() else lc.accentRoseText
                                    Surface(
                                        color = if (warn) warnColor.copy(alpha = if (lc.isDark) 0.2f else 0.10f) else lc.accentCyan.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Default.Timer, contentDescription = null, tint = if (warn) warnColor else lc.accentCyan, modifier = Modifier.size(14.dp))
                                            Text("${secondsLeft}s", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = if (warn) warnColor else lc.accentCyan)
                                        }
                                    }
                                }
                            }
                            if (streak >= 2) {
                                Surface(color = (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.28f else 0.14f), shape = RoundedCornerShape(999.dp)) {
                                    Text("×$streak", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = lc.accentPurple, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                        Surface(color = (if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                            Text("$correctCount ✓", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = lc.accentGreenText, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }

                    val prog = if (mode == QuizMode.BLITZ_60S) (secondsLeft / 60f).coerceIn(0f, 1f)
                    else ((qIndex + 1).toFloat() / mcqQuestions.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val warnTimer = (mode == QuizMode.BLITZ_60S && secondsLeft <= 10) ||
                        (mode == QuizMode.DAILY_CHALLENGE && secondsLeft <= 15)
                    LinearProgressIndicator(
                        progress = { prog },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)),
                        color = if (warnTimer) {
                            if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                        } else {
                            if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan
                        },
                        trackColor = lc.elevated
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (q.showImage) {
                            WordIllustrationImage(
                                entry = q.entry,
                                blurred = false,
                                contentDescription = tr("Ilustracja zagadki", "Quiz illustration"),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            )
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = lc.card),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = (if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                        Text(
                                            text = q.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentCyan,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (q.speakText != null) {
                                        IconButton(
                                            onClick = { viewModel.speak(q.speakText, entry = q.entry) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Wymowa", "Pronunciation"), tint = lc.accentCyan)
                                        }
                                    } else if (q.showImage && q.entry.visualMetaphor.isNotBlank()) {
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { showHint = !showHint },
                                            color = (if (LexiTheme.isApple) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.Lightbulb, contentDescription = null, tint = lc.accentGold, modifier = Modifier.size(13.dp))
                                                Text(tr("Podpowiedź", "Hint"), style = MaterialTheme.typography.labelSmall, color = lc.accentGold)
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = q.promptTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = lc.textPrimary
                                )
                                Text(
                                    text = q.promptSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = lc.textMuted
                                )
                                if (showHint && q.showImage) {
                                    Text(
                                        text = q.entry.visualMetaphor,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = lc.accentGold,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // 4 Options
                        q.options.forEach { opt ->
                            val isChosen = selectedOption == opt
                            val isRight = opt == q.correctOption
                            val okColor = if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                            val errColor = if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                            val bg = when {
                                selectedOption == null -> lc.card
                                isRight -> okColor.copy(alpha = if (lc.isDark) 0.22f else 0.14f)
                                isChosen -> errColor.copy(alpha = if (lc.isDark) 0.22f else 0.14f)
                                else -> lc.cardSubtle
                            }
                            val border = when {
                                selectedOption == null -> lc.border
                                isRight -> okColor
                                isChosen -> errColor
                                else -> lc.border
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = selectedOption == null) {
                                        selectedOption = opt
                                        answeredCount++
                                        if (opt == q.correctOption) {
                                            viewModel.feedbackEngine.success()
                                            if (q.entry.id !in correctWordIds) correctWordIds.add(q.entry.id)
                                            correctCount++
                                            streak++
                                            if (streak > maxStreak) maxStreak = streak
                                        } else {
                                            viewModel.feedbackEngine.error()
                                            streak = 0
                                            if (q.entry.id !in missedWordIds) missedWordIds.add(q.entry.id)
                                        }
                                    },
                                colors = CardDefaults.cardColors(containerColor = bg),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(if (selectedOption != null && (isRight || isChosen)) 1.5.dp else 1.dp, border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = opt,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = lc.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selectedOption != null && isRight) {
                                        Icon(Icons.Default.Check, contentDescription = tr("Poprawna", "Correct"), tint = lc.accentGreenText)
                                    } else if (selectedOption != null && isChosen) {
                                        Icon(Icons.Default.Close, contentDescription = tr("Błędna", "Incorrect"), tint = lc.accentRoseText)
                                    }
                                }
                            }
                        }

                        if (selectedOption != null && mode != QuizMode.BLITZ_60S) {
                            Surface(
                                color = lc.cardInfo,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, lc.accentCyan.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = q.explanationPl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = lc.textSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.speak(q.entry.term, entry = q.entry) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Odsłuchaj", "Listen"), tint = lc.accentCyan)
                                    }
                                }
                            }
                            val qEx = remember(q.entry.examplesJson) {
                                q.entry.examples().firstOrNull { it.sentence.isNotBlank() }
                            }
                            if (qEx != null) {
                                ExampleSentenceBox(
                                    sentence = qEx.sentence,
                                    targetTerm = q.entry.term,
                                    contextLabel = qEx.contextLabel,
                                    onSpeak = { viewModel.speak(qEx.sentence) }
                                )
                            }
                            GradientPillButton(
                                text = if (qIndex + 1 < mcqQuestions.size) tr("Następne pytanie →", "Next question →") else tr("Zobacz wynik", "See results"),
                                onClick = {
                                    selectedOption = null
                                    showHint = false
                                    if (qIndex + 1 < mcqQuestions.size) {
                                        qIndex++
                                    } else {
                                        finalizeSession(mode, correctCount, correctCount, maxStreak)
                                    }
                                },
                                heightDp = 50
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showExitConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text(tr("Zakończyć quiz?", "Quit quiz?")) },
            text = {
                Text(
                    tr(
                        "Masz rozpoczętą rundę w Quiz Arenie. Czy na pewno chcesz przerwać i wrócić do menu?",
                        "You have an active Quiz Arena round. Are you sure you want to quit to the menu?"
                    )
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showExitConfirm = false
                        activeMode = null
                    }
                ) {
                    Text(tr("Zakończ", "Quit"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showExitConfirm = false }) {
                    Text(tr("Kontynuuj", "Continue"))
                }
            }
        )
    }
}

@Composable
private fun ArenaModeCard(
    title: String,
    subtitle: String,
    badge: String,
    record: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val displayAccent = if (isApple) {
        when (accent) {
            BrandGold -> AppleSystemColors.orangeTint()
            BrandCyan -> AppleSystemColors.blueTint()
            BrandPurple -> AppleSystemColors.indigoTint()
            Color(0xFF10B981) -> AppleSystemColors.greenTint()
            else -> accent
        }
    } else {
        when {
            !lc.isDark && accent == BrandGold -> lc.accentGoldText
            !lc.isDark && accent == BrandCyan -> lc.accentCyan
            !lc.isDark && accent == Color(0xFF10B981) -> lc.accentGreenText
            accent == BrandPurple -> lc.accentPurple
            else -> accent
        }
    }
    val modeBody: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(color = displayAccent.copy(alpha = if (lc.isDark) 0.18f else 0.12f), shape = RoundedCornerShape(10.dp)) {
                    Icon(icon, contentDescription = null, tint = displayAccent, modifier = Modifier.padding(7.dp).size(18.dp))
                }
                Surface(color = if (isApple) lc.elevated else lc.pillDark, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = displayAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!isApple) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = lc.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(record, style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = if (isApple) lc.textMuted else lc.accentGold, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (isApple) {
        AppleCard(modifier = modifier, cornerRadiusDp = 18, onClick = onClick) { modeBody() }
    } else {
        Card(
            modifier = modifier.clickable(onClick = onClick),
            colors = CardDefaults.cardColors(containerColor = lc.card),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, displayAccent.copy(alpha = 0.35f))
        ) { modeBody() }
    }
}

@Composable
private fun SpecialistQuizRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val lc = LexiTheme.colors
    val displayAccent = when {
        !lc.isDark && accent == Color(0xFFFFB830) -> lc.accentGold
        !lc.isDark && accent == BrandCyan -> lc.accentCyan
        accent == BrandPurple -> lc.accentPurple
        else -> accent
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = lc.card),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, displayAccent.copy(alpha = 0.32f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(color = displayAccent.copy(alpha = if (lc.isDark) 0.18f else 0.12f), shape = RoundedCornerShape(12.dp)) {
                Icon(icon, contentDescription = null, tint = displayAccent, modifier = Modifier.padding(9.dp).size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = lc.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(tr("Rozpocznij →", "Start →"), style = MaterialTheme.typography.labelMedium, color = displayAccent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MatchTile(
    text: String,
    subtitle: String?,
    matched: Boolean,
    selected: Boolean,
    wrong: Boolean,
    onClick: () -> Unit
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val bg = when {
        matched -> (if (isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = if (lc.isDark) 0.16f else 0.12f)
        wrong -> (if (isApple) AppleSystemColors.redTint() else RoseError).copy(alpha = if (lc.isDark) 0.25f else 0.14f)
        selected -> (if (isApple) AppleSystemColors.blueTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.22f else 0.14f)
        else -> lc.card
    }
    val border = when {
        matched -> (if (isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = 0.65f)
        wrong -> if (isApple) AppleSystemColors.redTint() else RoseError
        selected -> if (isApple) AppleSystemColors.blueTint() else lc.accentCyan
        else -> lc.border
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !matched, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected || wrong || matched) 1.5.dp else 1.dp, border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (matched) lc.accentGreenText else lc.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank() && !matched) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = lc.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (matched) {
                Icon(Icons.Default.Check, contentDescription = null, tint = lc.accentGreenText, modifier = Modifier.size(14.dp))
            }
        }
    }
}
