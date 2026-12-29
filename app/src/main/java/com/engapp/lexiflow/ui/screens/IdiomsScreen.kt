package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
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
import com.engapp.lexiflow.ui.components.AppleSystemColors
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
    onBack: () -> Unit = {},
    onOpenWord: (Long) -> Unit,
    onStartQuiz: () -> Unit
) {
    val rawItems by viewModel.idiomsAndPhrasals.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val allItems = remember(rawItems, activeBand) {
        rawItems.filter { activeBand.matchesEntry(it) }.ifEmpty { rawItems }
    }
    var tabIdx by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var search by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }

    val tabs = listOf(tr("Wszystkie", "All"), tr("Idiomy", "Idioms"), "Phrasal Verbs")
    val filtered = remember(allItems, tabIdx, search) {
        val q = search.trim().lowercase()
        allItems.filter { item ->
            val matchType = when (tabIdx) {
                1 -> item.entryType == EntryType.IDIOM
                2 -> item.entryType == EntryType.PHRASAL_VERB
                else -> true
            }
            val matchQuery = q.isEmpty() ||
                item.term.lowercase().contains(q) ||
                item.translationPl.lowercase().contains(q) ||
                item.definitionEn.lowercase().contains(q)
            matchType && matchQuery
        }
    }

    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    androidx.compose.material3.Scaffold(
        containerColor = lc.bg,
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = {
                    Text(
                        tr("Idiomy i phrasale", "Idioms & Phrasals"),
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
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            if (isApple) {
                GradientPillButton(
                    text = tr("Start quizu (8 pytań)", "Start Quiz (8 Questions)"),
                    onClick = onStartQuiz,
                    heightDp = 50
                )
            } else {
                Button(
                    onClick = onStartQuiz,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Default.Quiz, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tr("Start quizu kontekstowego (8 pytań)", "Start Context Quiz (8 Questions)"), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item {
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            val cappedDensity = androidx.compose.ui.unit.Density(
                density = baseDensity.density,
                fontScale = baseDensity.fontScale.coerceAtMost(1.15f)
            )
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides cappedDensity) {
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
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(tr("Filtruj idiomy lub phrasal verbs...", "Filter idioms or phrasal verbs...")) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }
        if (filtered.isEmpty()) {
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
}
