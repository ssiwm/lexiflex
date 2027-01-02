package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleLargeHeader
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.CappedFontScale
import com.engapp.lexiflow.ui.components.CefrBadge
import com.engapp.lexiflow.ui.components.EmptyStateCard
import com.engapp.lexiflow.ui.components.EntryTypeBadge
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.HighlightedContextSentence
import androidx.compose.ui.draw.clip
import com.engapp.lexiflow.ui.components.KnowledgeChip
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdiomsScreen(
    viewModel: LexiViewModel,
    initialTab: Int = 0, // 0 = Idioms, 1 = Phrasal Verbs, 2 = All
    isTopLevel: Boolean = false,
    onBack: () -> Unit = {},
    onOpenWord: (Long) -> Unit,
    onOpenSettings: () -> Unit = {},
    onStartQuiz: (String) -> Unit
) {
    val rawItems by viewModel.idiomsAndPhrasals.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val allItems = remember(rawItems, activeBand) {
        rawItems.filter { activeBand.matchesEntry(it) }.ifEmpty { rawItems }
    }
    var tabIdx by androidx.compose.runtime.saveable.rememberSaveable(initialTab) { mutableIntStateOf(initialTab) }
    var search by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }

    val tabs = listOf(tr("Idiomy", "Idioms"), tr("Phrasale", "Phrasals"), tr("Wszystkie", "All"))
    val catalogLoaded by viewModel.catalogLoaded.collectAsStateWithLifecycle()
    val filteredOrNull by androidx.compose.runtime.produceState<List<com.engapp.lexiflow.data.local.VocabEntryEntity>?>(
        initialValue = null,
        catalogLoaded, allItems, tabIdx, search
    ) {
        if (!catalogLoaded) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val q = search.trim()
            allItems.filter { item ->
                val matchType = when (tabIdx) {
                    0 -> item.entryType == EntryType.IDIOM
                    1 -> item.entryType == EntryType.PHRASAL_VERB
                    else -> true
                }
                val matchQuery = q.isEmpty() ||
                    item.term.contains(q, ignoreCase = true) ||
                    item.translationPl.contains(q, ignoreCase = true) ||
                    item.definitionEn.contains(q, ignoreCase = true)
                matchType && matchQuery
            }
        }
    }
    val filtered = filteredOrNull.orEmpty()
    val quizType = when (tabIdx) {
        0 -> "IDIOM"
        1 -> "PHRASAL_VERB"
        else -> "ALL"
    }
    val quizLabelApple = when (tabIdx) {
        0 -> tr("Quiz: Idiomy (8 pytań)", "Idioms Quiz (8 Questions)")
        1 -> tr("Quiz: Phrasal Verbs (8 pytań)", "Phrasal Verbs Quiz (8 Questions)")
        else -> tr("Quiz: Mix (8 pytań)", "Mixed Quiz (8 Questions)")
    }
    val quizLabelNeon = when (tabIdx) {
        0 -> tr("Start quizu idiomów (8 pytań)", "Start Idioms Quiz (8 Questions)")
        1 -> tr("Start quizu Phrasal Verbs (8 pytań)", "Start Phrasal Verbs Quiz (8 Questions)")
        else -> tr("Start quizu kontekstowego (8 pytań)", "Start Context Quiz (8 Questions)")
    }
    val searchPlaceholder = when (tabIdx) {
        0 -> tr("Filtruj idiomy...", "Filter idioms...")
        1 -> tr("Filtruj phrasal verbs...", "Filter phrasal verbs...")
        else -> tr("Filtruj idiomy lub phrasal verbs...", "Filter idioms or phrasal verbs...")
    }

    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    val content: @Composable (PaddingValues) -> Unit = { innerPadding ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(lc.bg)
            .padding(innerPadding),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = if (isTopLevel && isApple) 0.dp else 12.dp,
            bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isTopLevel && isApple) {
            item {
                AppleLargeHeader(
                    title = when (tabIdx) {
                        0 -> tr("Idiomy", "Idioms")
                        1 -> "Phrasal Verbs"
                        else -> tr("Idiomy i phrasale", "Idioms & Phrasals")
                    },
                    horizontalPaddingDp = 0
                ) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = tr("Ustawienia", "Settings"),
                            tint = AppleSystemColors.blueTint()
                        )
                    }
                }
            }
        }
        item {
            if (isApple) {
                GradientPillButton(
                    text = quizLabelApple,
                    onClick = { onStartQuiz(quizType) },
                    heightDp = 50
                )
            } else {
                Button(
                    onClick = { onStartQuiz(quizType) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Quiz, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(quizLabelNeon, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item {
            CappedFontScale(maxScale = 1.15f) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = tabIdx == idx,
                            onClick = { tabIdx = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                            icon = {}
                        ) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }
        }
        item {
            val focusMgr = androidx.compose.ui.platform.LocalFocusManager.current
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(searchPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                androidx.compose.material.icons.Icons.Default.Close,
                                contentDescription = tr("Wyczyść", "Clear")
                            )
                        }
                    }
                } else null,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onSearch = { focusMgr.clearFocus() }
                ),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }
        if (filteredOrNull == null) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = tr("Brak wyrażeń", "No expressions found"),
                    message = tr("Zmień zapytanie lub przełącz filtr.", "Adjust your search query or switch between Idioms and Phrasal Verbs.")
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val idiomCardBody: @Composable () -> Unit = {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WordIllustrationImage(
                                entry = item,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = item.term,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.speak(item.term, entry = item) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = tr("Wymowa", "Pronunciation"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (!isLargeFont) {
                                        KnowledgeChip(
                                            state = item.knowledgeState,
                                            onClick = {
                                                viewModel.setKnowledgeState(item.id, KnowledgeState.nextCycle(item.knowledgeState))
                                            }
                                        )
                                    }
                                }
                                if (isLargeFont) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    KnowledgeChip(
                                        state = item.knowledgeState,
                                        onClick = {
                                            viewModel.setKnowledgeState(item.id, KnowledgeState.nextCycle(item.knowledgeState))
                                        }
                                    )
                                }
                                val itemPhonetic = if (isUsAccent) item.phoneticUs.ifBlank { item.phoneticUk } else item.phoneticUk
                                if (itemPhonetic.isNotBlank()) {
                                    Text(
                                        text = "${if (isUsAccent) "🇺🇸" else "🇬🇧"} $itemPhonetic",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "PL: ${item.translationPl}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.definitionEn,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val collocs = remember(item.collocationsJson) { item.collocations().take(2) }
                        if (collocs.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = collocs.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val firstEx = remember(item.examplesJson) { item.examples().firstOrNull() }
                        firstEx?.let { ex ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                HighlightedContextSentence(
                                    sentence = "“${ex.sentence}”",
                                    targetTerm = item.term,
                                    style = MaterialTheme.typography.bodySmall,
                                    baseColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            EntryTypeBadge(item.entryType)
                            CefrBadge(item.cefrLevel)
                            Text(
                                text = item.registerTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }
                }
                if (isApple) {
                    AppleCard(cornerRadiusDp = 18, onClick = { onOpenWord(item.id) }) { idiomCardBody() }
                } else {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenWord(item.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f))
                    ) { idiomCardBody() }
                }
            }
        }
    }
    }
    if (isTopLevel) {
        content(PaddingValues(0.dp))
    } else {
        androidx.compose.material3.Scaffold(
            containerColor = lc.bg,
            topBar = {
                androidx.compose.material3.TopAppBar(
                    title = {
                        Text(
                            when (tabIdx) {
                                1 -> "Phrasal Verbs"
                                0 -> tr("Idiomy", "Idioms")
                                else -> tr("Idiomy i phrasale", "Idioms & Phrasals")
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        androidx.compose.material3.IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("Wstecz", "Back"),
                                tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                            )
                        }
                    },
                    colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = lc.bg)
                )
            }
        ) { innerPadding ->
            content(innerPadding)
        }
    }
}
