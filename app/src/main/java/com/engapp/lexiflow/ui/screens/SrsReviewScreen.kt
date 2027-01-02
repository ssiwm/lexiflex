package com.engapp.lexiflow.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.domain.PracticeExerciseGenerator
import com.engapp.lexiflow.domain.PracticeMode
import com.engapp.lexiflow.domain.ReviewDeckType
import com.engapp.lexiflow.domain.ReviewPlanner
import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.ReviewUndoSnapshot
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.domain.SrsState
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.DailyGoalCelebrationOverlay
import com.engapp.lexiflow.ui.components.EmptyStateCard
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.HighlightedContextSentence
import com.engapp.lexiflow.ui.components.PointsToastOverlay
import com.engapp.lexiflow.ui.components.PolishFlagBadge
import com.engapp.lexiflow.ui.components.SpeakingPracticePanel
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
fun SrsReviewScreen(
    viewModel: LexiViewModel,
    initialModeKey: String = "ADAPTIVE",
    deckKey: String = "DUE_NOW",
    sessionLimit: Int = 20,
    trackId: String = "",
    onBack: () -> Unit,
    onPracticeWriting: (Long) -> Unit
) {
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val activeEntries = remember(allEntries, activeBand) {
        allEntries.filter { activeBand.matchesEntry(it) }.ifEmpty { allEntries }
    }
    val allCrossRefsOrNull by viewModel.allCrossRefsOrNull.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val artStatus by viewModel.customArtState.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current

    val deckType = remember(deckKey) { ReviewDeckType.fromKey(deckKey) }
    val crossRefsReady = trackId.isBlank() || allCrossRefsOrNull != null
    val sessionCacheKey = remember(initialModeKey, deckKey, sessionLimit, trackId, activeBand) {
        "$initialModeKey|$deckKey|$sessionLimit|$trackId|${activeBand.key}"
    }
    val restoredCache = remember(sessionCacheKey) {
        viewModel.activeSrsCache?.takeIf { it.key == sessionCacheKey }
    }
    val exitSession: () -> Unit = {
        viewModel.clearActiveSrsCache(sessionCacheKey)
        onBack()
    }

    var sessionSeed by remember { mutableIntStateOf(0) }
    var reconciledCache by remember(sessionCacheKey) { mutableStateOf(false) }
    var initialQueueState by remember(deckType, sessionLimit, trackId, activeBand, sessionSeed) {
        mutableStateOf<List<com.engapp.lexiflow.data.local.VocabEntryEntity>?>(
            if (sessionSeed == 0) restoredCache?.initialQueue else null
        )
    }
    LaunchedEffect(settingsLoaded, allEntries, activeEntries, crossRefsReady, deckType, sessionLimit, trackId, activeBand, sessionSeed) {
        if (!settingsLoaded) return@LaunchedEffect
        val queueSource = if (trackId.isBlank()) activeEntries else allEntries
        if (sessionSeed == 0 && restoredCache != null && !reconciledCache && allEntries.isNotEmpty()) {
            val liveById = allEntries.associateBy { it.id }
            val liveInit = restoredCache.initialQueue.mapNotNull { liveById[it.id] }
            initialQueueState = liveInit
            reconciledCache = true
        } else if (initialQueueState == null && queueSource.isNotEmpty() && crossRefsReady) {
            val ids = if (trackId.isBlank()) null
            else allCrossRefsOrNull.orEmpty().filter { it.trackId == trackId }.map { it.wordId }.toSet()
            initialQueueState = ReviewPlanner.buildReviewQueue(
                deckType = deckType,
                allEntries = queueSource,
                sessionLimit = sessionLimit,
                nowMillis = System.currentTimeMillis(),
                trackWordIds = ids
            )
        }
    }
    val initialQueue = initialQueueState.orEmpty()

    var sessionState by remember(initialQueue) {
        mutableStateOf(
            if (sessionSeed == 0 && restoredCache != null && allEntries.isNotEmpty() && initialQueue.isNotEmpty()) {
                val liveById = allEntries.associateBy { it.id }
                val liveQueue = restoredCache.session.remainingQueue.mapNotNull { liveById[it.id] }
                if (liveQueue.isEmpty() && restoredCache.session.answeredCount == 0) {
                    ReviewPlanner.createSession(initialQueue)
                } else {
                    restoredCache.session.copy(remainingQueue = liveQueue)
                }
            } else if (sessionSeed == 0 && restoredCache != null && restoredCache.initialQueue === initialQueueState) {
                restoredCache.session
            } else {
                ReviewPlanner.createSession(initialQueue)
            }
        )
    }

    var selectedMode by remember(initialModeKey) {
        mutableStateOf(restoredCache?.selectedMode ?: PracticeMode.fromKey(initialModeKey))
    }
    var imageRevealed by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showPolish by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var showRatingRow by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showCelebration by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var celebratedOnce by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var lastToastDelta by remember { mutableStateOf<Int?>(null) }
    var requeueBannerText by remember { mutableStateOf<String?>(null) }
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val isImeVisible = WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
    var lastUndoSnapshot by remember(initialQueue) {
        mutableStateOf(
            if (sessionSeed == 0 && restoredCache != null) {
                val snap = restoredCache.lastUndo
                val existsInDb = snap != null && (allEntries.isEmpty() || allEntries.any { it.id == snap.previousEntry.id })
                if (existsInDb) snap else null
            } else {
                null
            }
        )
    }
    LaunchedEffect(sessionState, initialQueueState, selectedMode, lastUndoSnapshot) {
        val q = initialQueueState
        if (q != null && !sessionState.isFinished) {
            viewModel.activeSrsCache = com.engapp.lexiflow.ui.viewmodel.LexiViewModel.ActiveSrsCache(
                key = sessionCacheKey,
                initialQueue = q,
                session = sessionState,
                selectedMode = selectedMode,
                lastUndo = lastUndoSnapshot
            )
        } else if (sessionState.isFinished) {
            viewModel.clearActiveSrsCache(sessionCacheKey)
        }
    }
    var undoNoticeText by remember { mutableStateOf<String?>(null) }

    // Interactive stage state (reset per card)
    var selectedOption by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var spellingInput by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var spellingSubmitted by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var spellingCorrect by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showRecallDefHint by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(lastToastDelta) {
        if (lastToastDelta != null) {
            delay(1350)
            lastToastDelta = null
        }
    }

    LaunchedEffect(requeueBannerText) {
        if (requeueBannerText != null) {
            delay(2200)
            requeueBannerText = null
        }
    }

    LaunchedEffect(undoNoticeText) {
        if (undoNoticeText != null) {
            delay(2000)
            undoNoticeText = null
        }
    }

    val index = sessionState.answeredCount
    val current = sessionState.currentCard
    val requestExit: () -> Unit = {
        if (showCelebration) {
            showCelebration = false
        } else {
            val activeProgress = !sessionState.isFinished &&
                current != null &&
                (sessionState.answeredCount > 0 || spellingInput.isNotBlank())
            if (activeProgress) showExitConfirm = true else exitSession()
        }
    }
    androidx.activity.compose.BackHandler(onBack = requestExit)
    val distractorPool = remember(trackId, activeEntries, allEntries) {
        if (trackId.isBlank()) activeEntries.ifEmpty { allEntries } else allEntries
    }
    val activeStage = remember(selectedMode, index, current?.id, distractorPool.size) {
        if (current == null) PracticeMode.FLASHCARD
        else PracticeExerciseGenerator.pickStageForCard(selectedMode, index, current, distractorPool.size)
    }

    val clozeQ = remember(current?.id, index, distractorPool.size, activeBand, activeStage) {
        if (current != null && activeStage == PracticeMode.CLOZE) {
            PracticeExerciseGenerator.buildClozeQuestion(current, distractorPool, seed = index + current.id.toInt())
        } else null
    }

    val collocQ = remember(current?.id, index, distractorPool.size, activeBand, activeStage) {
        if (current != null && activeStage == PracticeMode.COLLOCATION) {
            PracticeExerciseGenerator.buildCollocationQuestion(current, distractorPool, seed = index + current.id.toInt())
        } else null
    }

    val activeRecallPrompt = remember(current?.id, index, activeStage) {
        if (current != null && activeStage == PracticeMode.ACTIVE_RECALL) {
            PracticeExerciseGenerator.buildActiveRecallPrompt(current, seed = index + current.id.toInt())
        } else null
    }
    val effectiveStage = when {
        activeStage == PracticeMode.CLOZE && clozeQ == null -> PracticeMode.FLASHCARD
        activeStage == PracticeMode.COLLOCATION && collocQ == null -> PracticeMode.FLASHCARD
        activeStage == PracticeMode.ACTIVE_RECALL && activeRecallPrompt == null -> PracticeMode.FLASHCARD
        else -> activeStage
    }

    fun resetCardState() {
        imageRevealed = false
        showRatingRow = false
        selectedOption = null
        spellingInput = ""
        spellingSubmitted = false
        spellingCorrect = false
        showRecallDefHint = false
    }

    fun performUndo() {
        val snap = lastUndoSnapshot ?: return
        viewModel.undoSrsReview(snap)
        sessionState = snap.previousSession
        lastUndoSnapshot = null
        requeueBannerText = null
        lastToastDelta = null
        undoNoticeText = lang.pick(
            "Cofnięto ocenę: ${snap.previousEntry.term}",
            "Undid rating: ${snap.previousEntry.term}"
        )
        resetCardState()
    }

    var savedCardId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(current?.id) {
        val id = current?.id ?: return@LaunchedEffect
        if (savedCardId != null && savedCardId != id) {
            resetCardState()
        }
        savedCardId = id
    }

    LaunchedEffect(current?.id, activeStage, sessionState.answeredCount) {
        viewModel.stopVoiceSession()
        if (current != null && activeStage == PracticeMode.LISTENING) {
            viewModel.speak(current.term, entry = current)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearCustomArtState()
            viewModel.stopVoiceSession()
        }
    }

    val lc = LexiTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(lc.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (initialQueueState == null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = lc.textPrimary)
            }
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan)
        } else if (initialQueue.isEmpty()) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = lc.textPrimary)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EmptyStateCard(
                    title = tr("Brak kart w tym zestawie", "No cards in this deck"),
                    message = tr("Dodaj słówka z Mapy wiedzy lub Słownika, aby rozpocząć powtórkę.", "Add words from Knowledge Map or Dictionary to start reviewing.")
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("Wróć", "Back"), fontWeight = FontWeight.Bold)
                }
            }
        } else if (showCelebration) {
            DailyGoalCelebrationOverlay(
                pointsEarned = stats.todayPoints.coerceAtLeast(15),
                dailyGoal = stats.dailyPointGoal,
                onContinue = { showCelebration = false },
                levelBadge = activeBand.badge
            )
        } else if (current == null) {
            val missedWords = remember(sessionState.missedWordIds, allEntries) {
                val byId = allEntries.associateBy { it.id }
                sessionState.missedWordIds.mapNotNull { byId[it] }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = (if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, (if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = 0.45f))
                ) {
                    Text(
                        text = tr("SESJA UKOŃCZONA", "SESSION COMPLETE"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = lc.accentGreenText,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
                Text(
                    text = tr("${sessionState.accuracyPercent}% skuteczności", "${sessionState.accuracyPercent}% accuracy"),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = lc.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = tr(
                        "${sessionState.answeredCount} odpowiedzi • +${sessionState.pointsEarned} pkt" +
                            if (sessionState.promotedToKnownCount > 0) " • ${sessionState.promotedToKnownCount} opanowane" else "",
                        "${sessionState.answeredCount} answers • +${sessionState.pointsEarned} pts" +
                            if (sessionState.promotedToKnownCount > 0) " • ${sessionState.promotedToKnownCount} mastered" else ""
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = lc.accentCyan,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = lc.card),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, lc.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val isAppleNeonSrs = LexiTheme.isApple && LexiTheme.isAppleNeon
                    val againSumCol = if (LexiTheme.isApple) AppleSystemColors.redTint() else lc.accentRoseText
                    val hardSumCol = if (isAppleNeonSrs) (if (lc.isDark) Color(0xFFFFB340) else Color(0xFF9A3412)) else lc.accentGold
                    val goodSumCol = lc.accentPurple
                    val easySumCol = if (isAppleNeonSrs) (if (lc.isDark) Color(0xFF38BDF8) else Color(0xFF0E7490)) else lc.accentCyan
                    if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                SummaryCountPill(ReviewQuality.AGAIN.label(lang), sessionState.againCount, againSumCol)
                                SummaryCountPill(ReviewQuality.HARD.label(lang), sessionState.hardCount, hardSumCol)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                SummaryCountPill(ReviewQuality.GOOD.label(lang), sessionState.goodCount, goodSumCol)
                                SummaryCountPill(ReviewQuality.EASY.label(lang), sessionState.easyCount, easySumCol)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            SummaryCountPill(ReviewQuality.AGAIN.label(lang), sessionState.againCount, againSumCol)
                            SummaryCountPill(ReviewQuality.HARD.label(lang), sessionState.hardCount, hardSumCol)
                            SummaryCountPill(ReviewQuality.GOOD.label(lang), sessionState.goodCount, goodSumCol)
                            SummaryCountPill(ReviewQuality.EASY.label(lang), sessionState.easyCount, easySumCol)
                        }
                    }
                }
                if (missedWords.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.cardDanger),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, (if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = tr("Do utrwalenia (${missedWords.size})", "To reinforce (${missedWords.size})"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                missedWords.forEach { w ->
                                    Surface(
                                        color = (if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError).copy(alpha = if (lc.isDark) 0.12f else 0.10f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = w.term,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentRoseText,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    GradientPillButton(
                        text = tr("Powtórz błędne (${missedWords.size})", "Retry missed (${missedWords.size})"),
                        onClick = {
                            lastUndoSnapshot = null
                            resetCardState()
                            sessionState = ReviewPlanner.createSession(missedWords)
                        },
                        heightDp = 52
                    )
                }
                if (lastUndoSnapshot != null) {
                    OutlinedButton(
                        onClick = { performUndo() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 14.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("Cofnij ostatnią kartę", "Undo last card"), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = {
                        lastUndoSnapshot = null
                        resetCardState()
                        sessionSeed++
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 14.dp)
                ) {
                    Text(tr("Kolejna seria", "Next batch"), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 14.dp)
                ) {
                    Text(tr("Wróć do Powtórek", "Back to Reviews"))
                }
            }
        } else {
            val allExamples = remember(current.examplesJson) {
                current.examples().filter { it.sentence.isNotBlank() }
            }
            var exampleIdx by remember(current.id, sessionState.answeredCount) { mutableIntStateOf(0) }
            val activeExample = allExamples.getOrNull(if (allExamples.isEmpty()) 0 else exampleIdx % allExamples.size)
            val safeExampleIdx = if (allExamples.isEmpty()) 0 else exampleIdx % allExamples.size
            val totalDyn = (sessionState.answeredCount + sessionState.remainingQueue.size).coerceAtLeast(1)
            val progressFrac = (sessionState.answeredCount.toFloat() / totalDyn.toFloat()).coerceIn(0f, 1f)
            val hideWrittenTerm = (effectiveStage == PracticeMode.CLOZE && !showRatingRow) ||
                ((effectiveStage == PracticeMode.LISTENING || effectiveStage == PracticeMode.ACTIVE_RECALL) && !spellingSubmitted)
            val hideHeaderAudio = (effectiveStage == PracticeMode.ACTIVE_RECALL && !spellingSubmitted) ||
                (effectiveStage == PracticeMode.CLOZE && !showRatingRow)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Immersive Header + Mode Selector Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = requestExit, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = lc.textPrimary)
                            }
                            if (lastUndoSnapshot != null) {
                                IconButton(onClick = { performUndo() }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = tr("Cofnij ocenę", "Undo rating"),
                                        tint = lc.accentCyan
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (hideWrittenTerm) "???" else current.term,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val isUsSrs = settings.accent.equals("US", ignoreCase = true)
                            val srsPhonetic = if (isUsSrs) current.phoneticUs.ifBlank { current.phoneticUk } else current.phoneticUk
                            if (!hideHeaderAudio) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.speak(current.term, entry = current)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = lc.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (hideWrittenTerm) {
                                            if (isUsSrs) tr("Dotknij, aby odsłuchać US", "Tap to hear US")
                                            else tr("Dotknij, aby odsłuchać UK", "Tap to hear UK")
                                        } else srsPhonetic,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = lc.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Text(
                                    text = tr("Ukryte przed odpowiedzią", "Hidden until revealed"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lc.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!hideHeaderAudio) {
                                IconButton(
                                    onClick = { viewModel.speak(current.term, entry = current, slow = true) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.SlowMotionVideo, contentDescription = tr("Wolno 0.7x", "Slow 0.7x"), tint = lc.accentCyan)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    // Sleek cyan progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(lc.elevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFrac)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PracticeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = {
                                    selectedMode = mode
                                    resetCardState()
                                },
                                label = { Text(mode.label(lang, settings.accent), style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                }

                // Scrollable Visual + Overlapping Elevated Dark Card
                val cardAlpha = remember(current.id, sessionState.answeredCount) { Animatable(0f) }
                LaunchedEffect(current.id, sessionState.answeredCount) {
                    cardAlpha.snapTo(0.25f)
                    cardAlpha.animateTo(1f, animationSpec = tween(220))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = cardAlpha.value
                            translationY = (1f - cardAlpha.value) * 18f
                        }
                        .verticalScroll(rememberScrollState())
                ) {
                    val collapseHeroForIme = isImeVisible && !spellingSubmitted &&
                        (effectiveStage == PracticeMode.LISTENING || effectiveStage == PracticeMode.ACTIVE_RECALL)
                    if (!collapseHeroForIme) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(235.dp)
                            .clickable {
                                if (!imageRevealed) viewModel.feedbackEngine.flip()
                                imageRevealed = true
                            }
                    ) {
                        val liveCard = remember(current.id, allEntries) {
                            allEntries.firstOrNull { it.id == current.id } ?: current
                        }
                        WordIllustrationImage(
                            entry = liveCard,
                            blurred = !imageRevealed,
                            contentDescription = if (imageRevealed) liveCard.term else tr("Ilustracja ukryta", "Hidden illustration"),
                            modifier = Modifier.fillMaxSize()
                        )
                        if (!imageRevealed) {
                            if (LexiTheme.isApple) {
                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                    onClick = {
                                        viewModel.feedbackEngine.flip()
                                        imageRevealed = true
                                    },
                                    modifier = Modifier.align(Alignment.Center),
                                    minHeightDp = 44
                                ) {
                                    Text(
                                        text = tr("Pokaż obrazek", "Show Image"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            viewModel.feedbackEngine.flip()
                                            imageRevealed = true
                                        },
                                    color = BrandPurple,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = tr("Pokaż obrazek", "Show Image"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopStart)
                                .padding(start = 12.dp, top = 12.dp, end = 64.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.68f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = effectiveStage.label(lang, settings.accent).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (SrsScheduler.isLeech(current)) {
                                Surface(
                                    color = (if (LexiTheme.isApple) AppleSystemColors.RedFill else Color(0xFFBE123C)).copy(alpha = 0.92f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            viewModel.feedbackEngine.click()
                                            onPracticeWriting(current.id)
                                        }
                                ) {
                                    Text(
                                        text = tr("PIJAWKA (${current.srsLapses})", "LEECH (${current.srsLapses})"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                        if (sessionState.isCurrentRequeued) {
                            Surface(
                                color = if (LexiTheme.isApple) AppleSystemColors.RedFill else Color(0xFFBE123C),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = tr("POWTÓRKA PO BŁĘDZIE", "RETRY CARD"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else if (deckType != ReviewDeckType.DUE_NOW || trackId.isNotBlank()) {
                            Surface(
                                color = if (LexiTheme.isApple) AppleSystemColors.BlueFill else Color(0xFF6D28D9),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = deckType.title(lang).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clickable { menuOpen = true },
                                color = Color.Black.copy(alpha = 0.55f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.MoreHoriz, contentDescription = tr("Więcej", "More"), tint = Color.White)
                                }
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(tr("Generuj grafikę 3D AI", "Generate AI 3D Art")) },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.generateCustom3dArt(current.id)
                                        imageRevealed = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Ćwicz w pisaniu", "Practice in Writing Lab")) },
                                    onClick = {
                                        menuOpen = false
                                        onPracticeWriting(current.id)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Zmień rozmiar czcionki", "Change font size")) },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.cycleTextScale()
                                    }
                                )
                            }
                        }
                    }
                    }

                    // Overlapping Elevated Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.card),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, lc.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = if (collapseHeroForIme) 0.dp else (-22).dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${current.partOfSpeech} • ${current.cefrLevel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = lc.accentCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (!(effectiveStage == PracticeMode.ACTIVE_RECALL && !spellingSubmitted)) {
                                        Surface(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    val phrase = if (effectiveStage == PracticeMode.LISTENING) current.term else activeExample?.sentence ?: current.term
                                                    viewModel.speak(phrase, entry = if (effectiveStage == PracticeMode.LISTENING || activeExample == null) current else null)
                                                },
                                            color = if (LexiTheme.isApple) AppleSystemColors.BlueFill else BrandCyan,
                                            shape = CircleShape
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = tr("Odsłuchaj wymowę", "Listen to pronunciation"),
                                                    tint = if (LexiTheme.isApple) Color.White else Color(0xFF06252B),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                    PolishFlagBadge(
                                        active = showPolish,
                                        onClick = { showPolish = !showPolish }
                                    )
                                }
                            }

                            artStatus?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.labelSmall, color = lc.accentCyan)
                            }

                            when {
                                effectiveStage == PracticeMode.CLOZE && clozeQ != null -> {
                                    Text(
                                        text = tr("Uzupełnij zdanie (${clozeQ.contextLabel}):", "Complete the ${clozeQ.contextLabel} sentence:"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = lc.textMuted
                                    )
                                    if (selectedOption == null) {
                                        Text(
                                            text = clozeQ.maskedSentence,
                                            style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
                                            color = lc.textPrimary,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 25.sp
                                        )
                                    } else {
                                        HighlightedContextSentence(
                                            sentence = clozeQ.fullSentence,
                                            targetTerm = current.term,
                                            style = MaterialTheme.typography.titleMedium.copy(fontStyle = FontStyle.Italic),
                                            highlightColor = lc.accentViolet,
                                            baseColor = lc.textSecondary,
                                            textAlign = TextAlign.Center,
                                            showBackgroundPill = false
                                        )
                                    }
                                    if (showPolish) {
                                        Text(current.translationPl, style = MaterialTheme.typography.bodyMedium, color = lc.accentViolet, fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        clozeQ.options.forEach { opt ->
                                            val isPicked = selectedOption == opt
                                            val isCorrect = opt.equals(clozeQ.correctAnswer, ignoreCase = true)
                                            val okColor = if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                                            val errColor = if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                                            val bg = when {
                                                selectedOption == null -> lc.elevated
                                                isCorrect -> okColor.copy(alpha = if (lc.isDark) 0.25f else 0.16f)
                                                isPicked -> errColor.copy(alpha = if (lc.isDark) 0.28f else 0.16f)
                                                else -> lc.cardSubtle
                                            }
                                            val borderCol = when {
                                                selectedOption == null -> lc.borderStrong
                                                isCorrect -> okColor
                                                isPicked -> errColor
                                                else -> lc.border
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(enabled = selectedOption == null) {
                                                        selectedOption = opt
                                                        imageRevealed = true
                                                        showRatingRow = true
                                                        if (isCorrect) viewModel.feedbackEngine.success() else viewModel.feedbackEngine.error()
                                                        viewModel.speak(current.term, entry = current)
                                                    },
                                                color = bg,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, borderCol)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = opt,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = if (isCorrect && selectedOption != null) FontWeight.Bold else FontWeight.Medium,
                                                        color = lc.textPrimary,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (selectedOption != null && isCorrect) {
                                                        Icon(Icons.Default.Check, contentDescription = tr("Poprawna", "Correct"), tint = if (LexiTheme.isApple) okColor else lc.accentGreenText, modifier = Modifier.size(18.dp))
                                                    } else if (selectedOption != null && isPicked) {
                                                        Icon(Icons.Default.Close, contentDescription = tr("Błędna", "Incorrect"), tint = if (LexiTheme.isApple) errColor else lc.accentRoseText, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                effectiveStage == PracticeMode.COLLOCATION && collocQ != null -> {
                                    Text(
                                        text = tr("Wybierz naturalną kolokację:", "Choose the natural collocation:"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = lc.textMuted
                                    )
                                    Text(
                                        text = current.term,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.textPrimary
                                    )
                                    if (showPolish) {
                                        Text(current.translationPl, style = MaterialTheme.typography.bodyMedium, color = lc.accentViolet)
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        collocQ.options.forEach { opt ->
                                            val isPicked = selectedOption == opt
                                            val isCorrect = opt == collocQ.correctCollocation
                                            val okColor = if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                                            val errColor = if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                                            val bg = when {
                                                selectedOption == null -> lc.elevated
                                                isCorrect -> okColor.copy(alpha = if (lc.isDark) 0.25f else 0.16f)
                                                isPicked -> errColor.copy(alpha = if (lc.isDark) 0.28f else 0.16f)
                                                else -> lc.cardSubtle
                                            }
                                            val borderCol = when {
                                                selectedOption == null -> lc.borderStrong
                                                isCorrect -> okColor
                                                isPicked -> errColor
                                                else -> lc.border
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(enabled = selectedOption == null) {
                                                        selectedOption = opt
                                                        imageRevealed = true
                                                        showRatingRow = true
                                                        if (isCorrect) viewModel.feedbackEngine.success() else viewModel.feedbackEngine.error()
                                                        viewModel.speak(collocQ.correctCollocation)
                                                    },
                                                color = bg,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, borderCol)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = opt,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = if (isCorrect && selectedOption != null) FontWeight.Bold else FontWeight.Medium,
                                                        color = lc.textPrimary,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (selectedOption != null && isCorrect) {
                                                        Icon(Icons.Default.Check, contentDescription = tr("Poprawna", "Correct"), tint = if (LexiTheme.isApple) okColor else lc.accentGreenText, modifier = Modifier.size(18.dp))
                                                    } else if (selectedOption != null && isPicked) {
                                                        Icon(Icons.Default.Close, contentDescription = tr("Błędna", "Incorrect"), tint = if (LexiTheme.isApple) errColor else lc.accentRoseText, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (selectedOption != null && activeExample != null) {
                                        ExampleSentenceBox(
                                            sentence = activeExample.sentence,
                                            targetTerm = current.term,
                                            contextLabel = activeExample.contextLabel,
                                            exampleIndex = safeExampleIdx,
                                            exampleCount = allExamples.size,
                                            onNextExample = { exampleIdx = (safeExampleIdx + 1) % allExamples.size },
                                            onSpeak = { viewModel.speak(activeExample.sentence) }
                                        )
                                    }
                                }

                                effectiveStage == PracticeMode.LISTENING -> {
                                    Text(
                                        text = if (settings.accent.equals("US", ignoreCase = true)) {
                                            tr("Posłuchaj wymowy US i wpisz dokładną pisownię:", "Listen in US English & type the exact spelling:")
                                        } else {
                                            tr("Posłuchaj wymowy UK i wpisz dokładną pisownię:", "Listen in British RP & type the exact spelling:")
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = lc.textMuted
                                    )
                                    if (showPolish) {
                                        Text(
                                            text = current.translationPl,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = lc.accentViolet,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    val submitSpelling = {
                                        val isOk = PracticeExerciseGenerator.checkSpellingAnswer(spellingInput, current.term)
                                        spellingCorrect = isOk
                                        spellingSubmitted = true
                                        imageRevealed = true
                                        showRatingRow = true
                                        keyboardController?.hide()
                                        if (isOk) viewModel.feedbackEngine.success() else viewModel.feedbackEngine.error()
                                    }
                                    OutlinedTextField(
                                        value = spellingInput,
                                        onValueChange = { if (!spellingSubmitted) spellingInput = it },
                                        placeholder = { Text(tr("Wpisz słowo lub zwrot...", "Type word or phrase...")) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { submitSpelling() }),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    if (!spellingSubmitted) {
                                        if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        spellingInput = PracticeExerciseGenerator.nextHintPrefix(spellingInput, current.term)
                                                    },
                                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(tr("Podpowiedź", "Hint"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                                    onClick = submitSpelling,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    minHeightDp = 48
                                                ) {
                                                    Text(tr("Sprawdź pisownię", "Check Spelling"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                                OutlinedButton(
                                                    onClick = {
                                                        spellingInput = PracticeExerciseGenerator.nextHintPrefix(spellingInput, current.term)
                                                    },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(tr("Podpowiedź", "Hint"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                                    onClick = submitSpelling,
                                                    modifier = Modifier.weight(1.4f),
                                                    minHeightDp = 48
                                                ) {
                                                    Text(tr("Sprawdź pisownię", "Check Spelling"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    } else {
                                        val okCol = if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                                        val errCol = if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                                        Surface(
                                            color = (if (spellingCorrect) okCol else errCol).copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            val dispPh = if (settings.accent.equals("US", ignoreCase = true)) current.phoneticUs.ifBlank { current.phoneticUk } else current.phoneticUk
                                            Text(
                                                text = if (spellingCorrect) tr("Bez błędu! ${current.term} ($dispPh)", "Spot on! ${current.term} ($dispPh)")
                                                else tr("Poprawna pisownia: ${current.term} ($dispPh)", "Correct spelling: ${current.term} ($dispPh)"),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (spellingCorrect) (if (LexiTheme.isApple) okCol else lc.accentGreenText) else (if (LexiTheme.isApple) errCol else lc.accentRoseText),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                        if (activeExample != null) {
                                            ExampleSentenceBox(
                                                sentence = activeExample.sentence,
                                                targetTerm = current.term,
                                                contextLabel = activeExample.contextLabel,
                                                exampleIndex = safeExampleIdx,
                                                exampleCount = allExamples.size,
                                                onNextExample = { exampleIdx = (safeExampleIdx + 1) % allExamples.size },
                                                onSpeak = { viewModel.speak(activeExample.sentence) }
                                            )
                                        }
                                    }
                                }

                                effectiveStage == PracticeMode.ACTIVE_RECALL && activeRecallPrompt != null -> {
                                    val submitRecall = {
                                        val isOk = PracticeExerciseGenerator.checkActiveRecallAnswer(
                                            input = spellingInput,
                                            expected = current.term,
                                            surfaceForm = activeRecallPrompt.surfaceForm
                                        )
                                        spellingCorrect = isOk
                                        spellingSubmitted = true
                                        imageRevealed = true
                                        showRatingRow = true
                                        keyboardController?.hide()
                                        if (isOk) viewModel.feedbackEngine.success() else viewModel.feedbackEngine.error()
                                        viewModel.speak(current.term, entry = current)
                                    }

                                    Text(
                                        text = tr(
                                            "Przypomnij sobie angielskie słowo z pamięci (PL → EN):",
                                            "Recall the English term from memory (PL → EN):"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = lc.textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = activeRecallPrompt.polishCue,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = lc.accentViolet,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Surface(
                                        color = lc.elevated,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${current.registerTag} • ${current.partOfSpeech}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentCyan,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }

                                    if (!spellingSubmitted) {
                                        activeRecallPrompt.maskedSentence?.let { masked ->
                                            Surface(
                                                color = lc.cardSubtle,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, lc.border),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    activeRecallPrompt.contextLabel?.let { ctx ->
                                                        Text(
                                                            text = ctx.uppercase(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = lc.accentCyan,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    Text(
                                                        text = "“$masked”",
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                                        color = lc.textSecondary,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                }
                                            }
                                        }

                                        if (showRecallDefHint) {
                                            val recallHintAccent = if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple
                                            Surface(
                                                color = recallHintAccent.copy(alpha = if (lc.isDark) 0.16f else 0.09f),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, recallHintAccent.copy(alpha = 0.4f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = current.definitionEn,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = lc.textPrimary,
                                                        textAlign = TextAlign.Center
                                                    )
                                                    Text(
                                                        text = activeRecallPrompt.letterMaskHint,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = lc.accentCyan,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        } else {
                                            TextButton(onClick = { showRecallDefHint = true }) {
                                                Text(
                                                    text = tr("Pokaż definicję (EN) i maskę liter", "Show English definition & letter hint"),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = lc.accentCyan
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = spellingInput,
                                            onValueChange = { spellingInput = it },
                                            placeholder = { Text(tr("Wpisz słowo lub zwrot po angielsku...", "Type the English word or phrase...")) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                            keyboardActions = KeyboardActions(onDone = { submitRecall() }),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                                    onClick = submitRecall,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    minHeightDp = 48
                                                ) {
                                                    Text(tr("Sprawdź", "Check"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        spellingInput = PracticeExerciseGenerator.nextHintPrefix(spellingInput, current.term)
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(tr("Podpowiedź", "Hint"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        } else {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        spellingInput = PracticeExerciseGenerator.nextHintPrefix(spellingInput, current.term)
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(tr("Podpowiedź", "Hint"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                                    onClick = submitRecall,
                                                    modifier = Modifier.weight(1.3f),
                                                    minHeightDp = 48
                                                ) {
                                                    Text(tr("Sprawdź", "Check"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                keyboardController?.hide()
                                                spellingCorrect = false
                                                spellingSubmitted = true
                                                imageRevealed = true
                                                showRatingRow = true
                                                viewModel.speak(current.term, entry = current)
                                            }
                                        ) {
                                            Text(
                                                text = tr("Nie pamiętam — pokaż odpowiedź", "I don't know — reveal answer"),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = lc.textMuted
                                            )
                                        }
                                    } else {
                                        Surface(
                                            color = (if (spellingCorrect) {
                                                if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                                            } else {
                                                if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                                            }).copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (spellingCorrect) {
                                                    val dispPh = if (settings.accent.equals("US", ignoreCase = true)) current.phoneticUs.ifBlank { current.phoneticUk } else current.phoneticUk
                                                    tr("Świetnie! ${current.term} ($dispPh)", "Spot on! ${current.term} ($dispPh)")
                                                } else {
                                                    val dispPh = if (settings.accent.equals("US", ignoreCase = true)) current.phoneticUs.ifBlank { current.phoneticUk } else current.phoneticUk
                                                    tr("Poprawna odpowiedź: ${current.term} ($dispPh)", "Correct answer: ${current.term} ($dispPh)")
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (spellingCorrect) lc.accentGreenText else lc.accentRoseText,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                        if (activeExample != null) {
                                            ExampleSentenceBox(
                                                sentence = activeExample.sentence,
                                                targetTerm = current.term,
                                                contextLabel = activeExample.contextLabel,
                                                exampleIndex = safeExampleIdx,
                                                exampleCount = allExamples.size,
                                                onNextExample = { exampleIdx = (safeExampleIdx + 1) % allExamples.size },
                                                onSpeak = { viewModel.speak(activeExample.sentence) }
                                            )
                                        }
                                    }
                                }

                                effectiveStage == PracticeMode.SPEAKING -> {
                                    val isUsSpk = settings.accent.equals("US", ignoreCase = true)
                                    val spkAccentTag = if (isUsSpk) "US" else "UK"
                                    Text(
                                        text = tr(
                                            "Wypowiedz słowo lub zdanie na głos ($spkAccentTag) i porównaj w Shadowing:",
                                            "Say the word or sentence aloud ($spkAccentTag) & compare via Shadowing:"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = lc.textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                    val spkPhonetic = if (isUsSpk) current.phoneticUs.ifBlank { current.phoneticUk } else current.phoneticUk
                                    if (spkPhonetic.isNotBlank()) {
                                        Text(
                                            text = "${if (isUsSpk) "🇺🇸" else "🇬🇧"} $spkPhonetic",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = lc.accentCyan,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (showPolish) {
                                        Text(
                                            text = current.translationPl,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = lc.accentViolet,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    SpeakingPracticePanel(
                                        entry = current,
                                        sessionId = "srs_${current.id}",
                                        viewModel = viewModel,
                                        exampleSentence = activeExample?.sentence,
                                        compactHeader = true,
                                        onCompletedAttempt = {
                                            imageRevealed = true
                                            showRatingRow = true
                                        }
                                    )
                                }

                                else -> {
                                    // Visual & Audio Recall Flashcard — hide definition/example/PL until revealed!
                                    if (showRatingRow) {
                                        Text(
                                            text = current.definitionEn,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 19.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = lc.textPrimary,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 26.sp
                                        )
                                        if (activeExample != null) {
                                            ExampleSentenceBox(
                                                sentence = activeExample.sentence,
                                                targetTerm = current.term,
                                                contextLabel = activeExample.contextLabel,
                                                exampleIndex = safeExampleIdx,
                                                exampleCount = allExamples.size,
                                                onNextExample = { exampleIdx = (safeExampleIdx + 1) % allExamples.size },
                                                onSpeak = { viewModel.speak(activeExample.sentence) }
                                            )
                                        }
                                        if (showPolish) {
                                            Text(
                                                text = current.translationPl,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = lc.accentViolet,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = tr(
                                                "Przypomnij sobie znaczenie, a następnie odsłoń odpowiedź.",
                                                "Recall the meaning first, then reveal the answer."
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = lc.textMuted,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 12.dp)
                                        )
                                    }
                                }
                            }

                            // Interactive UK-audio collocations strip after reveal
                            val collocs = remember(current.collocationsJson) { current.collocations().take(4) }
                            if (collocs.isNotEmpty() && showRatingRow && effectiveStage != PracticeMode.COLLOCATION) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    collocs.forEach { c ->
                                        Surface(
                                            modifier = Modifier
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { viewModel.speak(c) },
                                            color = lc.elevated,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = lc.accentCyan, modifier = Modifier.size(12.dp))
                                                Text(c, style = MaterialTheme.typography.labelSmall, color = lc.textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Action Area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!showRatingRow && effectiveStage == PracticeMode.FLASHCARD) {
                        GradientPillButton(
                            text = tr("Pokaż odpowiedź", "Show Answer"),
                            onClick = {
                                viewModel.feedbackEngine.flip()
                                imageRevealed = true
                                showRatingRow = true
                            },
                            heightDp = 56
                        )
                    } else if (!showRatingRow && effectiveStage == PracticeMode.SPEAKING) {
                        OutlinedButton(
                            onClick = {
                                imageRevealed = true
                                showRatingRow = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = tr("Pokaż oceny (pomiń mówienie)", "Show ratings (skip speaking)"),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (showRatingRow) {
                        val srsState = SrsState(
                            easeFactor = current.srsEaseFactor,
                            intervalDays = current.srsIntervalDays,
                            repetitions = current.srsRepetitions,
                            lapses = current.srsLapses,
                            nextReviewAt = current.srsNextReviewAt
                        )
                        SrsRatingBar(
                            srsState = srsState,
                            lang = lang,
                            onSelectQuality = { quality ->
                                val prevPoints = stats.todayPoints
                                val gain = when (quality) {
                                    ReviewQuality.AGAIN -> 5
                                    ReviewQuality.HARD -> 10
                                    ReviewQuality.GOOD -> 15
                                    ReviewQuality.EASY -> 20
                                }
                                when (quality) {
                                    ReviewQuality.AGAIN -> viewModel.feedbackEngine.error()
                                    ReviewQuality.HARD -> viewModel.feedbackEngine.click()
                                    ReviewQuality.GOOD, ReviewQuality.EASY -> viewModel.feedbackEngine.success()
                                }
                                lastToastDelta = gain
                                val nowMs = System.currentTimeMillis()
                                val fuzzSeed = nowMs + current.id * 31L
                                val epochDay = java.time.LocalDate.now().toEpochDay()
                                lastUndoSnapshot = ReviewPlanner.captureUndo(
                                    state = sessionState,
                                    quality = quality,
                                    nowMillis = nowMs,
                                    applyFuzz = true,
                                    fuzzSeed = fuzzSeed,
                                    recordedEpochDay = epochDay
                                )
                                viewModel.recordSrsReview(
                                    wordId = current.id,
                                    quality = quality,
                                    nowMillis = nowMs,
                                    fuzzSeed = fuzzSeed,
                                    recordedEpochDay = epochDay
                                )
                                val updated = ReviewPlanner.applyAnswer(
                                    state = sessionState,
                                    quality = quality,
                                    nowMillis = nowMs,
                                    lang = lang,
                                    applyFuzz = true,
                                    fuzzSeed = fuzzSeed
                                )
                                sessionState = updated
                                if (updated.lastFeedbackBanner != null) {
                                    requeueBannerText = updated.lastFeedbackBanner
                                }
                                if (!celebratedOnce && prevPoints < stats.dailyPointGoal && prevPoints + gain >= stats.dailyPointGoal) {
                                    celebratedOnce = true
                                    viewModel.feedbackEngine.levelUp()
                                    showCelebration = true
                                }
                                resetCardState()
                            }
                        )
                    }
                }
            }
        }

        requeueBannerText?.let { banner ->
            Surface(
                color = if (LexiTheme.isApple) AppleSystemColors.RedFill else Color(0xFFBE123C),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 116.dp)
            ) {
                Text(
                    text = banner,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        undoNoticeText?.let { notice ->
            Surface(
                color = (if (LexiTheme.isApple) AppleSystemColors.BlueFill else BrandPurple).copy(alpha = 0.94f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 116.dp)
            ) {
                Text(
                    text = notice,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        PointsToastOverlay(
            delta = lastToastDelta,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 68.dp)
        )
    }

    if (showExitConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text(tr("Zakończyć sesję?", "End review session?")) },
            text = {
                Text(
                    tr(
                        "Masz rozpoczętą sesję (${sessionState.answeredCount} ocenionych). Czy na pewno chcesz wyjść?",
                        "You have an active session (${sessionState.answeredCount} reviewed). Are you sure you want to leave?"
                    )
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showExitConfirm = false
                        exitSession()
                    }
                ) {
                    Text(tr("Zakończ i wyjdź", "End & Exit"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showExitConfirm = false }) {
                    Text(tr("Wróć do nauki", "Continue"))
                }
            }
        )
    }
}

@Composable
private fun SummaryCountPill(label: String, count: Int, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LexiTheme.colors.textMuted
        )
    }
}
