package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.hasUniqueArt
import com.engapp.lexiflow.domain.TriageFilter
import com.engapp.lexiflow.domain.TriageHelper
import com.engapp.lexiflow.domain.TriageUndoSnapshot
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.DiamondPointsBadge
import com.engapp.lexiflow.ui.components.EmptyStateCard
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TriageScreen(
    viewModel: LexiViewModel,
    initialWordId: Long? = null,
    onBack: () -> Unit,
    onOpenWord: (Long) -> Unit,
    onPracticeWriting: (Long) -> Unit,
    onOpenArtStudio: () -> Unit
) {
    val allEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val artStatus by viewModel.customArtState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val isApple = LexiTheme.isApple
    val lang = LocalAppLang.current

    // Deterministic Band ordering: B1–B2 first when viewing combined B1–C2, then C1–C2
    val orderedEntries = remember(allEntries) {
        allEntries.sortedWith(
            compareBy<com.engapp.lexiflow.data.local.VocabEntryEntity> {
                if (it.cefrLevel.contains("B", ignoreCase = true)) 0 else 1
            }.thenBy { it.frequencyRank }.thenBy { it.id }
        )
    }

    var activeFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(TriageFilter.ALL) }
    var lastUndo by remember { mutableStateOf<TriageUndoSnapshot?>(null) }
    var undoBannerText by remember { mutableStateOf<String?>(null) }
    var pendingScrollWordId by remember { mutableStateOf<Long?>(null) }
    var initialWordHandled by androidx.compose.runtime.saveable.rememberSaveable(initialWordId) { mutableStateOf(false) }

    val unseenCount = remember(orderedEntries) { orderedEntries.count { it.knowledgeState == KnowledgeState.UNSEEN } }
    val toLearnCount = remember(orderedEntries) { orderedEntries.count { it.knowledgeState == KnowledgeState.TO_LEARN } }
    val displayedEntries = remember(orderedEntries, activeFilter) {
        TriageHelper.filterEntries(orderedEntries, activeFilter)
    }

    val ranges = remember(displayedEntries.size) {
        val total = displayedEntries.size
        if (total == 0) emptyList()
        else (0 until total step 100).map { start -> start to minOf(start + 100, total) }
    }
    var selectedRangeIdx by remember { mutableIntStateOf(0) }
    var showRangeMenu by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { displayedEntries.size }
    )

    LaunchedEffect(undoBannerText) {
        if (undoBannerText != null) {
            delay(2_500L)
            undoBannerText = null
        }
    }

    LaunchedEffect(initialWordId, displayedEntries.size, activeBand, settingsLoaded) {
        if (settingsLoaded && !initialWordHandled && initialWordId != null && initialWordId > 0L && displayedEntries.isNotEmpty()) {
            val idx = displayedEntries.indexOfFirst { it.id == initialWordId }
            if (idx >= 0) {
                selectedRangeIdx = idx / 100
                pagerState.scrollToPage(idx)
            }
            initialWordHandled = true
        }
    }

    LaunchedEffect(displayedEntries.size, activeBand) {
        val clamped = TriageHelper.clampPage(pagerState.currentPage, displayedEntries.size)
        if (clamped != pagerState.currentPage) {
            pagerState.scrollToPage(clamped)
        }
        if (ranges.isNotEmpty()) {
            selectedRangeIdx = clamped / 100
        } else {
            selectedRangeIdx = 0
        }
    }

    LaunchedEffect(pendingScrollWordId, displayedEntries) {
        val targetId = pendingScrollWordId ?: return@LaunchedEffect
        if (displayedEntries.isEmpty()) return@LaunchedEffect
        val idx = displayedEntries.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            selectedRangeIdx = idx / 100
            pagerState.scrollToPage(idx)
            pendingScrollWordId = null
        } else {
            kotlinx.coroutines.delay(2_000L)
            if (pendingScrollWordId == targetId) {
                pendingScrollWordId = null
            }
        }
    }

    val currentEntry = displayedEntries.getOrNull(pagerState.currentPage)
    DisposableEffect(Unit) {
        onDispose { viewModel.clearCustomArtState() }
    }
    LaunchedEffect(currentEntry?.id, pendingScrollWordId, initialWordHandled) {
        if (pendingScrollWordId != null) return@LaunchedEffect
        if (!initialWordHandled && initialWordId != null && initialWordId > 0L) return@LaunchedEffect
        val item = currentEntry ?: return@LaunchedEffect
        if (settings.autoSpeakOnSwipe) {
            viewModel.speak(item.term, entry = item)
        }
        viewModel.autoGenerateArtIfNeeded(item.id)
    }
    LaunchedEffect(pagerState.currentPage, activeFilter) {
        if (displayedEntries.isNotEmpty() && activeFilter == TriageFilter.ALL) {
            selectedRangeIdx = pagerState.currentPage / 100
        }
    }

    val lc = LexiTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(lc.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with Back, Title, Auto-Speak toggle, Art Studio, and Diamond Points
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        color = lc.elevated,
                        shape = CircleShape
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = tr("Wstecz", "Back"), tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary)
                        }
                    }
                    Text(
                        text = tr("Mapa wiedzy", "Knowledge Map"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = lc.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val undoSnap = lastUndo
                    if (undoSnap != null) {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.undoTriageDecision(undoSnap)
                                    activeFilter = undoSnap.filterAtDecision
                                    pendingScrollWordId = undoSnap.wordId
                                    lastUndo = null
                                    undoBannerText = lang.pick(
                                        "Cofnięto: ${undoSnap.term}",
                                        "Undid: ${undoSnap.term}"
                                    )
                                },
                            color = (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.25f else 0.14f),
                            shape = CircleShape
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = tr("Cofnij decyzję", "Undo decision"),
                                    tint = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (undoSnap == null) {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable { viewModel.cycleTextScale() },
                            color = if (settings.textScale > 1.05f) (if (isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.28f else 0.14f) else lc.elevated,
                            shape = CircleShape
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.FormatSize,
                                    contentDescription = tr("Zmień rozmiar czcionki", "Change font size"),
                                    tint = if (settings.textScale > 1.05f) (if (isApple) AppleSystemColors.indigoTint() else lc.accentPurple) else lc.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                viewModel.updateSettingsField { it.copy(autoSpeakOnSwipe = !it.autoSpeakOnSwipe) }
                            },
                        color = if (settings.autoSpeakOnSwipe) (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.25f else 0.14f) else lc.elevated,
                        shape = CircleShape
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (settings.autoSpeakOnSwipe) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = tr("Auto-odtwarzanie przy przesunięciu", "Auto-speak on swipe"),
                                tint = if (settings.autoSpeakOnSwipe) (if (isApple) AppleSystemColors.blueTint() else lc.accentCyan) else lc.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenArtStudio),
                        color = lc.elevated,
                        shape = CircleShape
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Palette, contentDescription = tr("Studio grafik 3D", "3D Art Studio"), tint = lc.accentPurple, modifier = Modifier.size(18.dp))
                        }
                    }
                    DiamondPointsBadge(points = stats.totalPoints, darkPill = true)
                }
            }

            // Quick filter chips (All / Unseen / To Learn)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TriageFilter.ALL to orderedEntries.size,
                    TriageFilter.UNSEEN to unseenCount,
                    TriageFilter.TO_LEARN to toLearnCount
                ).forEach { (filter, count) ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = {
                            if (activeFilter != filter) {
                                activeFilter = filter
                                selectedRangeIdx = 0
                                scope.launch { pagerState.scrollToPage(0) }
                            }
                        },
                        label = {
                            Text(
                                text = "${filter.label(lang)} ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            undoBannerText?.let { msg ->
                Surface(
                    color = (if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.20f else 0.12f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 2.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = lc.accentCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            artStatus?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.labelSmall,
                    color = lc.accentCyan,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 2.dp)
                )
            }

            if (orderedEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            } else if (displayedEntries.isEmpty() && orderedEntries.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyStateCard(
                        title = tr("Brak kart w tym filtrze", "No cards in this filter"),
                        message = tr(
                            "Wszystkie hasła z tej grupy zostały już oznaczone.",
                            "All entries in this group have already been triaged."
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                        onClick = {
                            activeFilter = TriageFilter.ALL
                            scope.launch { pagerState.scrollToPage(0) }
                        }
                    ) {
                        Text(tr("Pokaż wszystkie", "Show all"), fontWeight = FontWeight.Bold)
                    }
                }
            } else if (displayedEntries.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    key = { idx -> displayedEntries.getOrNull(idx)?.id ?: idx.toLong() },
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 4.dp)
                ) { page ->
                    val entry = displayedEntries.getOrNull(page) ?: return@HorizontalPager
                    var menuOpen by remember { mutableStateOf(false) }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.card),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, lc.border),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                // Full-bleed 3D Pixar artwork with smooth bottom vignette
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (settings.textScale >= 1.25f) 150.dp else 170.dp)
                                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                ) {
                                    WordIllustrationImage(
                                        entry = entry,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(68.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, lc.card)
                                                )
                                            )
                                    )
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
                                                Icon(Icons.Default.MoreHoriz, contentDescription = tr("Opcje", "Options"), tint = Color.White)
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(tr("Generuj grafikę 3D AI", "Generate AI 3D Art")) },
                                                onClick = {
                                                    menuOpen = false
                                                    viewModel.generateCustom3dArt(entry.id)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(tr("Ćwicz w pisaniu", "Practice in Writing Lab")) },
                                                onClick = {
                                                    menuOpen = false
                                                    onPracticeWriting(entry.id)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(tr("Otwórz pełną kartę", "Open Full Word Card")) },
                                                onClick = {
                                                    menuOpen = false
                                                    onOpenWord(entry.id)
                                                }
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "#${page + 1} • ${entry.cefrLevel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (entry.hasUniqueArt() && !LexiTheme.isApple) {
                                            Surface(
                                                color = BrandPurple.copy(alpha = 0.78f),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = tr("1:1 3D", "1:1 Art"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Lower dark details section
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = entry.term,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = lc.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { viewModel.speak(entry.term, entry = entry) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = tr("Wymowa", "Pronunciation"),
                                                tint = lc.textPrimary
                                            )
                                        }
                                    }
                                    val triagePhonetic = if (settings.accent.equals("US", ignoreCase = true)) entry.phoneticUs.ifBlank { entry.phoneticUk } else entry.phoneticUk
                                    Text(
                                        text = "$triagePhonetic  ·  ${entry.registerTag}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = lc.textMuted
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = entry.translationPl,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = lc.accentViolet,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    Text(
                                        text = entry.definitionEn,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = lc.textSecondary,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val entryExamples = remember(entry.examplesJson) {
                                        entry.examples().filter { it.sentence.isNotBlank() }
                                    }
                                    var exampleIdx by remember(entry.id) { mutableIntStateOf(0) }
                                    if (entryExamples.isNotEmpty()) {
                                        val safeIdx = exampleIdx % entryExamples.size
                                        val activeEx = entryExamples[safeIdx]
                                        Spacer(modifier = Modifier.height(2.dp))
                                        ExampleSentenceBox(
                                            sentence = activeEx.sentence,
                                            targetTerm = entry.term,
                                            contextLabel = activeEx.contextLabel,
                                            exampleIndex = safeIdx,
                                            exampleCount = entryExamples.size,
                                            onNextExample = { exampleIdx = (safeIdx + 1) % entryExamples.size },
                                            onSpeak = { viewModel.speak(activeEx.sentence) }
                                        )
                                    }
                                    val collocs = remember(entry.collocationsJson) { entry.collocations().take(2) }
                                    if (collocs.isNotEmpty()) {
                                        Text(
                                            text = collocs.joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = if (isApple) tr("Szczegóły", "Details") else tr("Więcej...", "Learn more..."),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isApple) AppleSystemColors.blueTint() else lc.textSecondary,
                                        textDecoration = if (isApple) TextDecoration.None else TextDecoration.Underline,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onOpenWord(entry.id) }
                                            .heightIn(min = 44.dp)
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isApple) {
                                        com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                            onClick = {
                                                viewModel.feedbackEngine.click()
                                                lastUndo = TriageUndoSnapshot(
                                                    wordId = entry.id,
                                                    term = entry.term,
                                                    previousState = entry.knowledgeState,
                                                    previousNextReviewAt = entry.srsNextReviewAt,
                                                    previousIntervalDays = entry.srsIntervalDays,
                                                    previousRepetitions = entry.srsRepetitions,
                                                    awardedPointsDelta = if (entry.knowledgeState != KnowledgeState.TO_LEARN) 10 else 0,
                                                    awardedWordsLearnedDelta = 0,
                                                    filterAtDecision = activeFilter
                                                )
                                                viewModel.setKnowledgeState(entry.id, KnowledgeState.TO_LEARN)
                                                if (TriageHelper.shouldAdvancePageAfterDecision(activeFilter, KnowledgeState.TO_LEARN)) {
                                                    scope.launch {
                                                        if (page + 1 < displayedEntries.size) {
                                                            pagerState.animateScrollToPage(page + 1)
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            minHeightDp = 48
                                        ) {
                                            Text(
                                                tr("Do nauki", "Should Learn"),
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                viewModel.feedbackEngine.click()
                                                lastUndo = TriageUndoSnapshot(
                                                    wordId = entry.id,
                                                    term = entry.term,
                                                    previousState = entry.knowledgeState,
                                                    previousNextReviewAt = entry.srsNextReviewAt,
                                                    previousIntervalDays = entry.srsIntervalDays,
                                                    previousRepetitions = entry.srsRepetitions,
                                                    awardedPointsDelta = if (entry.knowledgeState != KnowledgeState.TO_LEARN) 10 else 0,
                                                    awardedWordsLearnedDelta = 0,
                                                    filterAtDecision = activeFilter
                                                )
                                                viewModel.setKnowledgeState(entry.id, KnowledgeState.TO_LEARN)
                                                if (TriageHelper.shouldAdvancePageAfterDecision(activeFilter, KnowledgeState.TO_LEARN)) {
                                                    scope.launch {
                                                        if (page + 1 < displayedEntries.size) {
                                                            pagerState.animateScrollToPage(page + 1)
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = BrandPurple,
                                                contentColor = Color.White
                                            )
                                        ) {
                                            Text(
                                                tr("Do nauki", "Should Learn"),
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.feedbackEngine.click()
                                            lastUndo = TriageUndoSnapshot(
                                                wordId = entry.id,
                                                term = entry.term,
                                                previousState = entry.knowledgeState,
                                                previousNextReviewAt = entry.srsNextReviewAt,
                                                previousIntervalDays = entry.srsIntervalDays,
                                                previousRepetitions = entry.srsRepetitions,
                                                awardedPointsDelta = if (entry.knowledgeState != KnowledgeState.KNOWN) 10 else 0,
                                                awardedWordsLearnedDelta = if (entry.knowledgeState != KnowledgeState.KNOWN) 1 else 0,
                                                filterAtDecision = activeFilter
                                            )
                                            viewModel.setKnowledgeState(entry.id, KnowledgeState.KNOWN)
                                            if (TriageHelper.shouldAdvancePageAfterDecision(activeFilter, KnowledgeState.KNOWN)) {
                                                scope.launch {
                                                    if (page + 1 < displayedEntries.size) {
                                                        pagerState.animateScrollToPage(page + 1)
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (LexiTheme.isApple) AppleSystemColors.GreenFill else Color(0xFF0E7490),
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text(
                                            tr("Już znam", "Already Knew"),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom 100-Cell Pixel Matrix Knowledge Grid (Bands 1..10) when showing All
            if (activeFilter == TriageFilter.ALL && ranges.isNotEmpty()) {
                val (startIdx, endIdx) = ranges[selectedRangeIdx.coerceIn(0, ranges.lastIndex)]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showRangeMenu = true },
                            color = lc.elevated,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tr("Zakres ${startIdx + 1} - $endIdx", "Range ${startIdx + 1} - $endIdx"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = lc.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = lc.textPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(expanded = showRangeMenu, onDismissRequest = { showRangeMenu = false }) {
                            ranges.forEachIndexed { idx, (s, e) ->
                                val slice = displayedEntries.subList(s, e)
                                val covered = slice.count { it.knowledgeState != KnowledgeState.UNSEEN }
                                val spanTag = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.ALL) {
                                    val hasB = slice.any { it.cefrLevel.contains("B", ignoreCase = true) }
                                    val hasC = slice.any { it.cefrLevel.contains("C", ignoreCase = true) }
                                    when {
                                        hasB && hasC -> " • B1–C2"
                                        hasB -> " • B1–B2"
                                        else -> " • C1–C2"
                                    }
                                } else ""
                                DropdownMenuItem(
                                    text = { Text(tr("Zakres ${s + 1} - $e$spanTag  ($covered/${e - s})", "Range ${s + 1} - $e$spanTag  ($covered/${e - s})")) },
                                    onClick = {
                                        selectedRangeIdx = idx
                                        showRangeMenu = false
                                        scope.launch { pagerState.scrollToPage(s) }
                                    }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (row in 0 until 5) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                for (col in 0 until 20) {
                                    val idx = startIdx + row * 20 + col
                                    val item = displayedEntries.getOrNull(idx)
                                    val isCurrent = idx == pagerState.currentPage
                                    val cellColor = when (item?.knowledgeState) {
                                        KnowledgeState.KNOWN -> if (LexiTheme.isApple) AppleSystemColors.greenTint() else BrandCyan
                                        KnowledgeState.TO_LEARN -> if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandPurple
                                        else -> lc.matrixEmpty
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (item != null) cellColor else Color.Transparent)
                                            .then(
                                                if (isCurrent) Modifier.border(2.dp, lc.matrixCurrentBorder, RoundedCornerShape(2.dp))
                                                else Modifier
                                            )
                                            .clickable(enabled = item != null) {
                                                scope.launch { pagerState.animateScrollToPage(idx) }
                                            }
                                            .clearAndSetSemantics {}
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (activeFilter != TriageFilter.ALL && displayedEntries.isNotEmpty()) {
                Surface(
                    color = lc.elevated,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = tr(
                            "Karta ${pagerState.currentPage + 1} z ${displayedEntries.size} • ${activeFilter.label(lang)}",
                            "Card ${pagerState.currentPage + 1} of ${displayedEntries.size} • ${activeFilter.label(lang)}"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = lc.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
