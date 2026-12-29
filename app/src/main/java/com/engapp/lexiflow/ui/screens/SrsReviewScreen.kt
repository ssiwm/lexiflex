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
    androidx.activity.compose.BackHandler(onBack = exitSession)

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
    var imageRevealed by remember { mutableStateOf(false) }
    var showPolish by remember { mutableStateOf(true) }
    var showRatingRow by remember { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }
    var celebratedOnce by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var lastToastDelta by remember { mutableStateOf<Int?>(null) }
    var requeueBannerText by remember { mutableStateOf<String?>(null) }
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
    var selectedOption by remember { mutableStateOf<String?>(null) }
    var spellingInput by remember { mutableStateOf("") }
    var spellingSubmitted by remember { mutableStateOf(false) }
    var spellingCorrect by remember { mutableStateOf(false) }
    var showRecallDefHint by remember { mutableStateOf(false) }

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

    LaunchedEffect(current?.id, activeStage, sessionState.answeredCount) {
        viewModel.stopVoiceSession()
        if (current != null && activeStage == PracticeMode.LISTENING) {
            viewModel.speak(current.term, "UK", entry = current)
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
                onContinue = { showCelebration = false }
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
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        SummaryCountPill(ReviewQuality.AGAIN.label(lang), sessionState.againCount, if (LexiTheme.isApple) AppleSystemColors.redTint() else lc.accentRoseText)
                        SummaryCountPill(ReviewQuality.HARD.label(lang), sessionState.hardCount, lc.accentGold)
                        SummaryCountPill(ReviewQuality.GOOD.label(lang), sessionState.goodCount, lc.accentPurple)
                        SummaryCountPill(ReviewQuality.EASY.label(lang), sessionState.easyCount, lc.accentCyan)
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
                            IconButton(onClick = exitSession) {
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
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        viewModel.speak(current.term, "UK", entry = current)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = tr("Odsłuchaj po brytyjsku", "Speak British UK"),
                                    tint = lc.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (hideWrittenTerm) tr("Dotknij, aby odsłuchać UK", "Tap to hear UK") else current.phoneticUk,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = lc.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.cycleTextScale() },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Default.FormatSize,
                                    contentDescription = tr("Zmień rozmiar czcionki", "Change font size"),
                                    tint = if (settings.textScale > 1.05f) lc.accentPurple else lc.textSecondary
                                )
                            }
                            IconButton(
                                onClick = { viewModel.speak(current.term, "UK", entry = current, slow = true) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(Icons.Default.SlowMotionVideo, contentDescription = tr("Wolne UK 0.7x", "Slow UK 0.7x"), tint = lc.accentCyan)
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
                                label = { Text(mode.label(lang), style = MaterialTheme.typography.labelSmall, maxLines = 1) }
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
                        if (SrsScheduler.isLeech(current)) {
                            Surface(
                                color = Color(0xFFBE123C).copy(alpha = 0.92f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 12.dp, end = 58.dp, start = 120.dp)
                                    .clickable {
                                        viewModel.feedbackEngine.click()
                                        onPracticeWriting(current.id)
                                    }
                            ) {
                                Text(
                                    text = tr("PIJAWKA (${current.srsLapses}) • Ćwicz zdanie", "LEECH (${current.srsLapses}) • Write"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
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
                        Surface(
                            color = Color.Black.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = effectiveStage.label(lang).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .size(38.dp)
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
                            .offset(y = (-22).dp)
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
                                                .size(34.dp)
                                                .clickable {
                                                    val phrase = if (effectiveStage == PracticeMode.LISTENING) current.term else activeExample?.sentence ?: current.term
                                                    viewModel.speak(phrase, "UK", entry = if (effectiveStage == PracticeMode.LISTENING || activeExample == null) current else null)
                                                },
                                            color = if (LexiTheme.isApple) AppleSystemColors.BlueFill else BrandCyan,
                                            shape = CircleShape
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = tr("Posłuchaj brytyjskiego angielskiego", "Hear UK English"),
                                                    tint = if (LexiTheme.isApple) Color.White else Color(0xFF06252B),
                                                    modifier = Modifier.size(19.dp)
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
                                                        viewModel.speak(current.term, "UK", entry = current)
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
                                        text = tr("Wybierz naturalną brytyjską kolokację:", "Choose the natural British collocation:"),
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
                                                        viewModel.speak(collocQ.correctCollocation, "UK")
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
                                            onSpeak = { viewModel.speak(activeExample.sentence, "UK") }
                                        )
                                    }
                                }

                                effectiveStage == PracticeMode.LISTENING -> {
                                    Text(
                                        text = tr("Posłuchaj wymowy UK i wpisz dokładną pisownię:", "Listen in British RP & type the exact spelling:"),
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
                                    OutlinedTextField(
                                        value = spellingInput,
                                        onValueChange = { if (!spellingSubmitted) spellingInput = it },
                                        placeholder = { Text(tr("Wpisz słowo lub zwrot...", "Type word or phrase...")) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    if (!spellingSubmitted) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = {
                                                    spellingInput = PracticeExerciseGenerator.nextHintPrefix(spellingInput, current.term)
                                                },
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(tr("Podpowiedź", "Hint"))
                                            }
                                            com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                                onClick = {
                                                    spellingCorrect = PracticeExerciseGenerator.checkSpellingAnswer(spellingInput, current.term)
                                                    spellingSubmitted = true
                                                    imageRevealed = true
                                                    showRatingRow = true
                                                },
                                                modifier = Modifier.weight(1.4f),
                                                minHeightDp = 48
                                            ) {
                                                Text(tr("Sprawdź pisownię", "Check Spelling"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                            Text(
                                                text = if (spellingCorrect) tr("Bez błędu! ${current.term} (${current.phoneticUk})", "Spot on! ${current.term} (${current.phoneticUk})")
                                                else tr("Poprawna pisownia: ${current.term} (${current.phoneticUk})", "Correct spelling: ${current.term} (${current.phoneticUk})"),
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
                                                onSpeak = { viewModel.speak(activeExample.sentence, "UK") }
                                            )
                                        }
                                    }
                                }

                                effectiveStage == PracticeMode.ACTIVE_RECALL && activeRecallPrompt != null -> {
                                    val submitRecall = {
                                        spellingCorrect = PracticeExerciseGenerator.checkActiveRecallAnswer(
                                            input = spellingInput,
                                            expected = current.term,
                                            surfaceForm = activeRecallPrompt.surfaceForm
                                        )
                                        spellingSubmitted = true
                                        imageRevealed = true
                                        showRatingRow = true
                                        viewModel.speak(current.term, "UK", entry = current)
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
                                                Text(tr("Sprawdź", "Check"), fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                spellingCorrect = false
                                                spellingSubmitted = true
                                                imageRevealed = true
                                                showRatingRow = true
                                                viewModel.speak(current.term, "UK", entry = current)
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
                                                    tr("Świetnie! ${current.term} (${current.phoneticUk})", "Spot on! ${current.term} (${current.phoneticUk})")
                                                } else {
                                                    tr("Poprawna odpowiedź: ${current.term} (${current.phoneticUk})", "Correct answer: ${current.term} (${current.phoneticUk})")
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
                                                onSpeak = { viewModel.speak(activeExample.sentence, "UK") }
                                            )
                                        }
                                    }
                                }

                                effectiveStage == PracticeMode.SPEAKING -> {
                                    Text(
                                        text = tr(
                                            "Wypowiedz słowo lub zdanie na głos (UK) i porównaj w Shadowing:",
                                            "Say the word or sentence aloud (UK) & compare via Shadowing:"
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = lc.textMuted,
                                        textAlign = TextAlign.Center
                                    )
                                    if (current.phoneticUk.isNotBlank()) {
                                        Text(
                                            text = "🇬🇧 ${current.phoneticUk}",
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
                                    // Visual & Audio Recall Flashcard (WordUp Screenshot 2)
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
                                            onSpeak = { viewModel.speak(activeExample.sentence, "UK") }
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
                                }
                            }

                            // Interactive UK-audio collocations strip after reveal
                            val collocs = current.collocations().take(4)
                            if (collocs.isNotEmpty() && showRatingRow && effectiveStage != PracticeMode.COLLOCATION) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    collocs.forEach { c ->
                                        Surface(
                                            modifier = Modifier.clickable { viewModel.speak(c, "UK") },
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
                            text = tr("Pokaż odpowiedź", "Continue"),
                            onClick = {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val ratingColors = if (LexiTheme.isApple) {
                                if (LexiTheme.isAppleNeon) {
                                    if (lc.isDark) {
                                        listOf(
                                            ReviewQuality.AGAIN to Color(0xFFC8193B),
                                            ReviewQuality.HARD to Color(0xFF9D174D),
                                            ReviewQuality.GOOD to Color(0xFFD91B60),
                                            ReviewQuality.EASY to Color(0xFF7E22CE)
                                        )
                                    } else {
                                        listOf(
                                            ReviewQuality.AGAIN to Color(0xFFB91C3C),
                                            ReviewQuality.HARD to Color(0xFF831843),
                                            ReviewQuality.GOOD to Color(0xFFB81862),
                                            ReviewQuality.EASY to Color(0xFF6D28D9)
                                        )
                                    }
                                } else if (lc.isDark) {
                                    listOf(
                                        ReviewQuality.AGAIN to Color(0xFFB81D2B),
                                        ReviewQuality.HARD to Color(0xFFB45309),
                                        ReviewQuality.GOOD to Color(0xFF0055B8),
                                        ReviewQuality.EASY to Color(0xFF146C2E)
                                    )
                                } else {
                                    listOf(
                                        ReviewQuality.AGAIN to Color(0xFFC82333),
                                        ReviewQuality.HARD to Color(0xFFA65900),
                                        ReviewQuality.GOOD to Color(0xFF0055B8),
                                        ReviewQuality.EASY to Color(0xFF1A7F37)
                                    )
                                }
                            } else {
                                listOf(
                                    ReviewQuality.AGAIN to Color(0xFFBE123C),
                                    ReviewQuality.HARD to Color(0xFFB45309),
                                    ReviewQuality.GOOD to BrandPurple,
                                    ReviewQuality.EASY to Color(0xFF0E7490)
                                )
                            }
                            ratingColors.forEach { (quality, accent) ->
                                val interval = SrsScheduler.previewIntervalLabel(srsState, quality, lang)
                                Button(
                                    onClick = {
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
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 58.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            quality.label(lang),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            interval,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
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
