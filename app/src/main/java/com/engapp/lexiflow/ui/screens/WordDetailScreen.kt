package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.domain.CustomEntryEditor
import com.engapp.lexiflow.domain.CustomWordEditDraft
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.hasUniqueArt
import com.engapp.lexiflow.data.local.synonyms
import com.engapp.lexiflow.data.local.wordFamilyItems
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.ui.components.AppleInsetDivider
import com.engapp.lexiflow.ui.components.AppleInsetGroupCard
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.EntryTypeBadge
import com.engapp.lexiflow.ui.components.HighlightedContextSentence
import com.engapp.lexiflow.ui.components.SpeakerPill
import com.engapp.lexiflow.ui.components.SpeakingPracticePanel
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordDetailScreen(
    wordId: Long,
    viewModel: LexiViewModel,
    onBack: () -> Unit,
    onPracticeWriting: (Long) -> Unit,
    onOpenWord: (Long) -> Unit = {}
) {
    val entry by viewModel.observeEntryById(wordId).collectAsStateWithLifecycle(initialValue = null)
    val trackIds by viewModel.observeTrackIdsForWord(wordId).collectAsStateWithLifecycle(initialValue = emptyList())
    val allTracks by viewModel.tracksWithProgress.collectAsStateWithLifecycle()
    val activeTracks by viewModel.activeTracksWithProgress.collectAsStateWithLifecycle()
    val activeEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val wordBand = remember(entry?.cefrLevel) {
        val cefr = entry?.cefrLevel.orEmpty()
        when {
            com.engapp.lexiflow.data.local.LevelBand.B1_B2.matchesCefr(cefr) &&
                !com.engapp.lexiflow.data.local.LevelBand.C1_C2.matchesCefr(cefr) ->
                com.engapp.lexiflow.data.local.LevelBand.B1_B2
            com.engapp.lexiflow.data.local.LevelBand.C1_C2.matchesCefr(cefr) &&
                !com.engapp.lexiflow.data.local.LevelBand.B1_B2.matchesCefr(cefr) ->
                com.engapp.lexiflow.data.local.LevelBand.C1_C2
            else -> com.engapp.lexiflow.data.local.LevelBand.ALL
        }
    }
    val visibleTracks = remember(activeTracks, allTracks, trackIds, entry?.isCustom, wordBand) {
        val activeFiltered = activeTracks.filter { twp ->
            !twp.track.isBuiltIn || entry?.isCustom == true || wordBand.matchesTrack(twp.track)
        }
        val activeIds = activeFiltered.map { it.track.id }.toSet()
        val extraAssigned = allTracks.filter { it.track.id in trackIds && it.track.id !in activeIds }
        activeFiltered + extraAssigned
    }
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.aiEnrichDetailState.collectAsStateWithLifecycle()
    val customArtStatus by viewModel.customArtState.collectAsStateWithLifecycle()
    val playbackSource by viewModel.lastPlaybackSource.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current
    var showEditDialog by androidx.compose.runtime.saveable.rememberSaveable(wordId) { mutableStateOf(false) }
    var showDeleteConfirm by androidx.compose.runtime.saveable.rememberSaveable(wordId) { mutableStateOf(false) }
    var showAddExampleDialog by androidx.compose.runtime.saveable.rememberSaveable(wordId) { mutableStateOf(false) }
    var showSpeakingStudio by androidx.compose.runtime.saveable.rememberSaveable(wordId) { mutableStateOf(false) }
    var inspectedExternalSyn by androidx.compose.runtime.saveable.rememberSaveable(wordId) { mutableStateOf<String?>(null) }
    var savedSynFeedback by remember(wordId) { mutableStateOf<String?>(null) }

    val catalogTermToId = remember(activeEntries) {
        activeEntries.associate { it.term.trim().lowercase() to it.id }
    }

    LaunchedEffect(wordId) {
        viewModel.clearDetailBanner()
        viewModel.clearCustomArtState()
        viewModel.autoGenerateArtIfNeeded(wordId)
    }

    androidx.compose.runtime.DisposableEffect(wordId) {
        onDispose {
            viewModel.clearCustomArtState()
            viewModel.clearAiEnrichDetailState()
        }
    }

    val word = entry
    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = { Text(word?.term ?: tr("Szczegóły", "Details"), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg),
                actions = {
                    if (word != null) {
                        IconButton(onClick = {
                            viewModel.feedbackEngine.toggle()
                            viewModel.toggleFavorite(word.id)
                        }) {
                            Icon(
                                imageVector = if (word.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = if (word.isFavorite) tr("Usuń z ulubionych", "Remove from favorites") else tr("Dodaj do ulubionych", "Add to favorites"),
                                tint = if (word.isFavorite) lc.accentGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (word?.isCustom == true) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = tr("Edytuj własne hasło", "Edit custom entry")
                            )
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = tr("Usuń własne hasło", "Delete custom entry")
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (word == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Real 3D Pixar-Style Illustration Hero Card + Generate Custom AI Art pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                WordIllustrationImage(
                    entry = word,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.86f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.56f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${word.cefrLevel} • ${word.registerTag}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (!isApple) {
                            Surface(
                                color = if (word.hasUniqueArt()) BrandPurple.copy(alpha = 0.8f) else Color.Black.copy(alpha = 0.56f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = if (word.hasUniqueArt()) tr("Grafika 3D 1:1", "1:1 3D Art") else tr("Scena 3D", "3D Scene"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.generateCustom3dArt(word.id) },
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = if (LexiTheme.isAppleNeon) Color(0xFFFF9EC7) else Color(0xFFFFD54F),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(tr("Grafika 3D AI", "AI 3D Art"), style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
                if (word.visualMetaphor.isNotBlank() && !isApple) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = word.visualMetaphor,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            customArtStatus?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EntryTypeBadge(word.entryType)
                Text(
                    text = word.partOfSpeech,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = word.term,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )

            // British Pronunciation Card (Primary UK + Slow UK + Secondary US)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("WYMOWA", "PRONUNCIATION"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        playbackSource?.let { src ->
                            Text(
                                text = src,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpeakerPill(
                            label = "🇬🇧 UK",
                            phonetic = word.phoneticUk,
                            onClick = { viewModel.speak(word.term, "UK", entry = word, slow = false) }
                        )
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.speak(word.term, entry = word, slow = true)
                                },
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.SlowMotionVideo,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("Wolno 0.7×", "Slow 0.7×"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        SpeakerPill(
                            label = "🇺🇸 US",
                            phonetic = word.phoneticUs.ifBlank { word.phoneticUk },
                            onClick = { viewModel.speak(word.term, "US", entry = word, slow = false) }
                        )
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showSpeakingStudio = !showSpeakingStudio },
                            color = if (showSpeakingStudio) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (showSpeakingStudio) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tr("Wymowa & Shadowing", "Speak & Shadow"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                    val wordExamples = remember(word.examplesJson) { word.examples() }
                    if (showSpeakingStudio) {
                        Spacer(modifier = Modifier.height(4.dp))
                        SpeakingPracticePanel(
                            entry = word,
                            sessionId = "word_detail_${word.id}",
                            viewModel = viewModel,
                            exampleSentence = wordExamples.firstOrNull()?.sentence
                        )
                    }
                }
            }

            // Knowledge State Toggle + SRS status
            val states = listOf(
                KnowledgeState.UNSEEN to tr("Nowe", "Unseen"),
                KnowledgeState.TO_LEARN to tr("Do nauki", "To Learn"),
                KnowledgeState.KNOWN to tr("Znam", "Known")
            )
            val segDensity = androidx.compose.ui.platform.LocalDensity.current
            val cappedSegDensity = remember(segDensity.density, segDensity.fontScale) {
                androidx.compose.ui.unit.Density(segDensity.density, segDensity.fontScale.coerceAtMost(1.15f))
            }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides cappedSegDensity
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    states.forEachIndexed { idx, (key, label) ->
                        SegmentedButton(
                            selected = word.knowledgeState == key,
                            onClick = { viewModel.setKnowledgeState(word.id, key) },
                            shape = SegmentedButtonDefaults.itemShape(idx, states.size),
                            icon = {}
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (word.knowledgeState == KnowledgeState.TO_LEARN) {
                Text(
                    text = tr(
                        "SRS: ${SrsScheduler.formatDueLabel(word.srsNextReviewAt, System.currentTimeMillis(), lang)} • Powt. ${word.srsRepetitions} • Łatw. ${word.srsEaseFactor}",
                        "SRS: ${SrsScheduler.formatDueLabel(word.srsNextReviewAt, System.currentTimeMillis(), lang)} • Rep ${word.srsRepetitions} • Ease ${word.srsEaseFactor}"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (SrsScheduler.isLeech(word)) {
                val warnColor = if (LexiTheme.isApple) AppleSystemColors.redTint() else lc.accentRoseText
                Surface(
                    color = warnColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, warnColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = warnColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = tr(
                                    "Trudne słówko (pijawka SRS • ${word.srsLapses} pomyłek)",
                                    "Tricky word (SRS leech • ${word.srsLapses} lapses)"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = warnColor
                            )
                            Text(
                                text = if (isApple) tr("Dodaj skojarzenie lub poćwicz w Pisaniu.", "Add a mnemonic or practice in Writing.")
                                else tr(
                                    "Zamiast kolejnej fiszki: dodaj własne skojarzenie poniżej lub ułóż zdanie w Laboratorium Pisania.",
                                    "Instead of another flashcard: add a personal mnemonic below or write a sentence in Writing Lab."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Definition, Polish Nuance & Polish Trap (Inset Grouped List in Apple style, separate cards in Neon)
            if (LexiTheme.isApple) {
                AppleInsetGroupCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            tr("DEFINICJA", "DEFINITION"),
                            style = MaterialTheme.typography.labelSmall,
                            color = LexiTheme.colors.textMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(word.definitionEn, style = MaterialTheme.typography.bodyLarge, color = LexiTheme.colors.textPrimary)
                    }
                    AppleInsetDivider()
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            tr("ZNACZENIE I NIUANS (PL)", "POLISH NUANCE"),
                            style = MaterialTheme.typography.labelSmall,
                            color = LexiTheme.colors.textMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            word.translationPl,
                            style = MaterialTheme.typography.titleMedium,
                            color = LexiTheme.colors.accentPurple,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (word.polishTrap.isNotBlank()) {
                        AppleInsetDivider()
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = LexiTheme.colors.accentGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = tr("PUŁAPKA PL", "POLISH LEARNER TRAP"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LexiTheme.colors.accentGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(word.polishTrap, style = MaterialTheme.typography.bodyMedium, color = LexiTheme.colors.textPrimary)
                            }
                        }
                    }
                }
            } else {
                // Definition & Polish card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(tr("DEFINICJA", "DEFINITION"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(word.definitionEn, style = MaterialTheme.typography.bodyLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(tr("ZNACZENIE I NIUANS (PL)", "POLISH NUANCE"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(word.translationPl, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Polish Learner Trap Callout
                if (word.polishTrap.isNotBlank()) {
                    val trapAccent = LexiTheme.colors.accentGold
                    Surface(
                        color = BrandGold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, trapAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = trapAccent, modifier = Modifier.size(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = tr("UWAGA NA PUŁAPKĘ! (dla Polaków)", "WATCH OUT! (Polish Learner Trap)"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = trapAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(word.polishTrap, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            // Personal Note / Mnemonic Card (available on ALL entries, saved in Room + Backup v4)
            run {
                var editingNote by androidx.compose.runtime.saveable.rememberSaveable(wordId) { mutableStateOf(false) }
                var noteDraft by androidx.compose.runtime.saveable.rememberSaveable(wordId, word.userNote) { mutableStateOf(word.userNote) }
                val lc = LexiTheme.colors
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (word.userNote.isNotBlank() || editingNote) lc.accentPurple.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("MOJA NOTATKA / SKOJARZENIE", "MY NOTE / MNEMONIC"),
                                style = MaterialTheme.typography.labelSmall,
                                color = lc.accentPurple,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            if (!editingNote) {
                                TextButton(
                                    onClick = {
                                        viewModel.feedbackEngine.click()
                                        noteDraft = word.userNote
                                        editingNote = true
                                    }
                                ) {
                                    Text(
                                        text = if (word.userNote.isBlank()) tr("+ Dodaj", "+ Add") else tr("Edytuj", "Edit"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = lc.accentCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (editingNote) {
                            OutlinedTextField(
                                value = noteDraft,
                                onValueChange = { if (it.length <= 500) noteDraft = it },
                                placeholder = {
                                    Text(tr("Np. skojarzenie, gdzie usłyszałeś słowo, cytat...", "e.g. mnemonic, where you heard it, nuance..."))
                                },
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                            ) {
                                if (word.userNote.isNotBlank()) {
                                    TextButton(onClick = {
                                        viewModel.saveUserNote(word.id, "")
                                        noteDraft = ""
                                        editingNote = false
                                    }) {
                                        Text(tr("Wyczyść", "Clear"), color = lc.accentRoseText)
                                    }
                                }
                                TextButton(onClick = {
                                    noteDraft = word.userNote
                                    editingNote = false
                                }) {
                                    Text(tr("Anuluj", "Cancel"))
                                }
                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                    onClick = {
                                        viewModel.saveUserNote(word.id, noteDraft)
                                        editingNote = false
                                    },
                                    minHeightDp = 44
                                ) {
                                    Text(tr("Zapisz", "Save"), fontWeight = FontWeight.Bold)
                                }
                            }
                        } else if (word.userNote.isNotBlank()) {
                            Text(
                                text = word.userNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = lc.textPrimary
                            )
                        } else {
                            Text(
                                text = if (isApple) tr("Dodaj własną notatkę...", "Add a personal note...")
                                else tr(
                                    "Dotknij „+ Dodaj”, aby zapisać własne skojarzenie lub kontekst.",
                                    "Tap “+ Add” to save a personal mnemonic or context."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = lc.textMuted,
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        noteDraft = ""
                                        editingNote = true
                                    }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Word Family Chips (tap to open or listen)
            val familyItems = remember(word.wordFamily) { word.wordFamilyItems() }
            if (familyItems.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("RODZINA WYRAZÓW I FORMY", "WORD FAMILY & FORMS"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            familyItems.forEach { item ->
                                val spoken = item.substringBefore("(").trim()
                                val linkedId = catalogTermToId[spoken.lowercase()]?.takeIf { it != word.id }
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (linkedId != null) onOpenWord(linkedId)
                                            else viewModel.speak(spoken)
                                        },
                                    color = if (linkedId != null) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = if (linkedId != null) {
                                        BorderStroke(1.dp, LexiTheme.colors.accentCyan.copy(alpha = 0.5f))
                                    } else null
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = item,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (linkedId != null) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                        if (linkedId != null) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = tr("Otwórz hasło", "Open entry"),
                                                tint = LexiTheme.colors.accentCyan,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Nuance Note
            if (word.nuanceNote.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(tr("UŻYCIE I REJESTR", "USAGE & REGISTER NOTE"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(word.nuanceNote, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Interactive Collocations Card (tap any chip to hear pronunciation!)
            val collocs = remember(word.collocationsJson) { word.collocations() }
            if (collocs.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("KOLOKACJE (${collocs.size})", "COLLOCATIONS (${collocs.size})"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = tr("Dotknij, aby odsłuchać", "Tap to listen"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            collocs.forEach { c ->
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.speak(c) },
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = c,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Contextual Examples with bold inline target highlighting + UK audio
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val detailExamples = remember(word.examplesJson) { word.examples() }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("PRZYKŁADY W KONTEKŚCIE (${detailExamples.size})", "CONTEXTUAL EXAMPLES (${detailExamples.size})"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { showAddExampleDialog = true },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr("Własny przykład", "Add example"), style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { viewModel.generateMoreExamplesForWord(word.id) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr("Więcej z AI", "More with AI"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                bannerMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
                detailExamples.forEach { ex ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    ex.contextLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                HighlightedContextSentence(
                                    sentence = ex.sentence,
                                    targetTerm = word.term,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            IconButton(
                                onClick = { viewModel.speak(ex.sentence) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = tr("Posłuchaj przykładu", "Listen to example"),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (CustomEntryEditor.canRemoveExample(word, ex)) {
                                IconButton(
                                    onClick = { viewModel.removeExampleFromWord(word.id, ex.sentence) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = tr("Usuń przykład", "Remove example"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Synonyms & Etymology
            val syns = remember(word.synonymsJson) { word.synonyms() }
            if (syns.isNotEmpty() || word.etymology.isNotBlank()) {
                val lc = LexiTheme.colors
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (syns.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    tr("BLISKIE SYNONIMY (${syns.size})", "NEAR SYNONYMS (${syns.size})"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    tr("Dotknij, aby otworzyć / odsłuchać", "Tap to open / listen"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lc.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                syns.forEach { rawSyn ->
                                    val syn = rawSyn.trim()
                                    if (syn.isNotEmpty()) {
                                        val linkedId = catalogTermToId[syn.lowercase()]?.takeIf { it != word.id }
                                        if (linkedId != null) {
                                            val chipAccent = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { onOpenWord(linkedId) },
                                                color = chipAccent.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.45f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(start = 2.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(CircleShape)
                                                            .clickable { viewModel.speak(syn) },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.VolumeUp,
                                                            contentDescription = tr("Odsłuchaj $syn", "Hear $syn"),
                                                            tint = chipAccent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = syn,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = lc.textPrimary
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.ArrowForward,
                                                        contentDescription = tr("Otwórz $syn", "Open $syn"),
                                                        tint = chipAccent,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            val isSelected = inspectedExternalSyn.equals(syn, ignoreCase = true)
                                            Surface(
                                                modifier = Modifier
                                                    .heightIn(min = 44.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        viewModel.speak(syn)
                                                        inspectedExternalSyn = syn
                                                        savedSynFeedback = null
                                                        viewModel.clearLookupState()
                                                    },
                                                color = if (isSelected) lc.elevated else MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) lc.accentPurple.copy(alpha = 0.6f) else lc.border
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.VolumeUp,
                                                        contentDescription = tr("Posłuchaj: $syn", "Hear $syn"),
                                                        tint = lc.textSecondary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = syn,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = lc.textPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            inspectedExternalSyn?.let { syn ->
                                val dictMatch = lookupState.dictResult?.takeIf {
                                    it.term.equals(syn, ignoreCase = true)
                                }
                                Surface(
                                    color = lc.cardSubtle,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, lc.accentPurple.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${if (isUsAccent) "🇺🇸" else "🇬🇧"} $syn",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = lc.accentCyan,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    inspectedExternalSyn = null
                                                    savedSynFeedback = null
                                                    viewModel.clearLookupState()
                                                },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = tr("Zamknij", "Close"),
                                                    tint = lc.textMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        when {
                                            lookupState.isLoading -> {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                    Text(
                                                        tr("Sprawdzam w słowniku online...", "Looking up online..."),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = lc.textSecondary
                                                    )
                                                }
                                            }
                                            dictMatch != null -> {
                                                Text(
                                                    text = dictMatch.definitionEn,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = lc.textPrimary
                                                )
                                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                                    enabled = savedSynFeedback == null,
                                                    onClick = {
                                                        viewModel.saveDictionaryResult(dictMatch, "") {
                                                            savedSynFeedback = lang.pick(
                                                                "Zapisano „$syn” do SRS ✓",
                                                                "Saved “$syn” to SRS ✓"
                                                            )
                                                        }
                                                    },
                                                    minHeightDp = 44
                                                ) {
                                                    Text(
                                                        text = savedSynFeedback ?: tr("Zapisz do SRS", "Save to SRS"),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            else -> {
                                                lookupState.error?.let { err ->
                                                    Text(
                                                        text = err,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = lc.accentRoseText
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = { viewModel.lookupOnline(syn) },
                                                    shape = RoundedCornerShape(10.dp)
                                                ) {
                                                    Text(
                                                        text = tr("Sprawdź online", "Look up online"),
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (word.etymology.isNotBlank()) {
                            Text(tr("POCHODZENIE / ETYMOLOGIA", "ORIGIN / ETYMOLOGY"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                            Text(word.etymology, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Tracks membership
            if (visibleTracks.isNotEmpty()) {
                Column {
                    Text(tr("ŚCIEŻKI I LISTY", "TRACKS & LISTS"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        visibleTracks.forEach { twp ->
                            val included = twp.track.id in trackIds
                            FilterChip(
                                selected = included,
                                onClick = { viewModel.toggleWordInTrack(twp.track.id, word.id, !included) },
                                label = { Text(twp.track.title) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                onClick = { onPracticeWriting(word.id) },
                modifier = Modifier.fillMaxWidth(),
                minHeightDp = 54
            ) {
                Icon(Icons.Default.EditNote, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("Ćwicz w laboratorium pisania", "Practice in Writing Lab"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm && word != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(tr("Usunąć własne hasło?", "Delete custom entry?")) },
            text = {
                Text(
                    tr(
                        "Hasło „${word.term}” oraz jego historia SRS zostaną trwale usunięte.",
                        "Entry \"${word.term}\" and its SRS history will be permanently deleted."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCustomWord(word.id)
                        showDeleteConfirm = false
                        onBack()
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
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(tr("Anuluj", "Cancel"))
                }
            }
        )
    }

    if (showAddExampleDialog && word != null) {
        var sentenceInput by androidx.compose.runtime.saveable.rememberSaveable(word.id) { mutableStateOf("") }
        var exampleError by androidx.compose.runtime.saveable.rememberSaveable(word.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddExampleDialog = false },
            title = { Text(tr("Dodaj własny przykład", "Add personal example")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sentenceInput,
                        onValueChange = {
                            sentenceInput = it
                            exampleError = null
                        },
                        label = { Text(tr("Zdanie z „${word.term}”", "Sentence using \"${word.term}\"")) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    exampleError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                    onClick = {
                        if (sentenceInput.trim().length < 6) {
                            exampleError = lang.pick("Wpisz co najmniej 6 znaków.", "Enter at least 6 characters.")
                        } else {
                            viewModel.addPersonalExample(word.id, sentenceInput) { added ->
                                if (added) {
                                    showAddExampleDialog = false
                                } else {
                                    exampleError = lang.pick("Takie zdanie już istnieje.", "This sentence already exists.")
                                }
                            }
                        }
                    }
                ) {
                    Text(tr("Dodaj", "Add"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddExampleDialog = false }) {
                    Text(tr("Anuluj", "Cancel"))
                }
            }
        )
    }

    if (showEditDialog && word != null) {
        val draftSaver = remember {
            androidx.compose.runtime.saveable.listSaver<com.engapp.lexiflow.domain.CustomWordEditDraft, String>(
                save = { d ->
                    listOf(
                        d.term, d.partOfSpeech, d.cefrLevel, d.registerTag, d.entryType,
                        d.phoneticUk, d.definitionEn, d.translationPl, d.nuanceNote,
                        d.collocationsRaw, d.synonymsRaw, d.polishTrap
                    )
                },
                restore = { list ->
                    com.engapp.lexiflow.domain.CustomWordEditDraft(
                        term = list.getOrElse(0) { "" },
                        partOfSpeech = list.getOrElse(1) { "word" },
                        cefrLevel = list.getOrElse(2) { "C1" },
                        registerTag = list.getOrElse(3) { "Neutral" },
                        entryType = list.getOrElse(4) { EntryType.WORD },
                        phoneticUk = list.getOrElse(5) { "" },
                        definitionEn = list.getOrElse(6) { "" },
                        translationPl = list.getOrElse(7) { "" },
                        nuanceNote = list.getOrElse(8) { "" },
                        collocationsRaw = list.getOrElse(9) { "" },
                        synonymsRaw = list.getOrElse(10) { "" },
                        polishTrap = list.getOrElse(11) { "" }
                    )
                }
            )
        }
        var draft by androidx.compose.runtime.saveable.rememberSaveable(word.id, stateSaver = draftSaver) {
            mutableStateOf(CustomEntryEditor.fromEntity(word))
        }
        var editError by androidx.compose.runtime.saveable.rememberSaveable(word.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(tr("Edytuj własne hasło", "Edit custom entry")) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft.term,
                        onValueChange = {
                            draft = draft.copy(term = it)
                            editError = null
                        },
                        label = { Text(tr("Słowo lub zwrot", "Word or phrase")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.translationPl,
                        onValueChange = {
                            draft = draft.copy(translationPl = it)
                            editError = null
                        },
                        label = { Text(tr("Znaczenie (PL)", "Polish meaning")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.definitionEn,
                        onValueChange = {
                            draft = draft.copy(definitionEn = it)
                            editError = null
                        },
                        label = { Text(tr("Definicja (EN)", "English definition")) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft.phoneticUk,
                            onValueChange = { draft = draft.copy(phoneticUk = it) },
                            label = { Text(tr("IPA (UK)", "UK IPA")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.partOfSpeech,
                            onValueChange = { draft = draft.copy(partOfSpeech = it) },
                            label = { Text(tr("Część mowy", "Part of speech")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = draft.registerTag,
                        onValueChange = { draft = draft.copy(registerTag = it) },
                        label = { Text(tr("Rejestr", "Register")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("B1", "B2", "C1", "C2").forEach { lvl ->
                            FilterChip(
                                selected = draft.cefrLevel == lvl,
                                onClick = { draft = draft.copy(cefrLevel = lvl) },
                                label = { Text(lvl) }
                            )
                        }
                        listOf(
                            EntryType.WORD to tr("Słowo", "Word"),
                            EntryType.IDIOM to tr("Idiom", "Idiom"),
                            EntryType.PHRASAL_VERB to tr("Phrasal", "Phrasal")
                        ).forEach { (typeKey, typeLabel) ->
                            FilterChip(
                                selected = draft.entryType == typeKey,
                                onClick = { draft = draft.copy(entryType = typeKey) },
                                label = { Text(typeLabel) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draft.collocationsRaw,
                        onValueChange = { draft = draft.copy(collocationsRaw = it) },
                        label = { Text(tr("Kolokacje (oddzielone przecinkiem)", "Collocations (comma-separated)")) },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.synonymsRaw,
                        onValueChange = { draft = draft.copy(synonymsRaw = it) },
                        label = { Text(tr("Synonimy (oddzielone przecinkiem)", "Synonyms (comma-separated)")) },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.nuanceNote,
                        onValueChange = { draft = draft.copy(nuanceNote = it) },
                        label = { Text(tr("Notatka i rejestr", "Usage & personal note")) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.polishTrap,
                        onValueChange = { draft = draft.copy(polishTrap = it) },
                        label = { Text(tr("Pułapka dla Polaków (opcjonalnie)", "Polish learner trap (optional)")) },
                        minLines = 1,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    editError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                    onClick = {
                        viewModel.updateCustomWord(word.id, draft) { res ->
                            res.onSuccess {
                                showEditDialog = false
                            }.onFailure { err ->
                                editError = when (err.message) {
                                    "EMPTY_TERM" -> lang.pick("Podaj słowo lub zwrot.", "Enter a word or phrase.")
                                    "EMPTY_MEANING" -> lang.pick("Podaj definicję EN lub znaczenie PL.", "Enter an English definition or Polish meaning.")
                                    "DUPLICATE_TERM" -> lang.pick("Takie hasło już istnieje w słowniku.", "An entry with this term already exists.")
                                    else -> err.message ?: lang.pick("Nie udało się zapisać zmian.", "Failed to save changes.")
                                }
                            }
                        }
                    }
                ) {
                    Text(tr("Zapisz zmiany", "Save changes"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(tr("Anuluj", "Cancel"))
                }
            }
        )
    }
}
