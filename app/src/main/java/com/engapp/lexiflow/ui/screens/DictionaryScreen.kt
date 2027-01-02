package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.domain.DictFilter
import com.engapp.lexiflow.domain.DictSort
import com.engapp.lexiflow.domain.DictionaryFilterEngine
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleLargeHeader
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.CefrBadge
import com.engapp.lexiflow.ui.components.EmptyStateCard
import com.engapp.lexiflow.ui.components.EntryTypeBadge
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.components.HighlightedContextSentence
import androidx.compose.ui.draw.clip
import com.engapp.lexiflow.ui.components.KnowledgeChip
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@Composable
fun DictionaryScreen(
    viewModel: LexiViewModel,
    onOpenWord: (Long) -> Unit,
    onOpenReader: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val entries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val accentCode = if (isUsAccent) "US" else "UK"
    val lang = LocalAppLang.current
    val isApple = LexiTheme.isApple

    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var activeFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(DictFilter.ALL) }
    var activeSort by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(DictSort.ALPHA_AZ) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showAddDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    val visibleFilters = remember(activeBand) { DictFilter.forBand(activeBand) }
    LaunchedEffect(activeBand, settingsLoaded) {
        if (settingsLoaded && activeFilter !in visibleFilters) activeFilter = DictFilter.ALL
    }

    val catalogLoaded by viewModel.catalogLoaded.collectAsStateWithLifecycle()
    val filteredOrNull by androidx.compose.runtime.produceState<List<com.engapp.lexiflow.data.local.VocabEntryEntity>?>(
        initialValue = null,
        catalogLoaded, entries, query, activeFilter, activeSort
    ) {
        if (!catalogLoaded) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            DictionaryFilterEngine.filterAndSort(
                entries = entries,
                query = query,
                filter = activeFilter,
                sort = activeSort
            )
        }
    }
    val filtered = filteredOrNull.orEmpty()

    Scaffold(
        containerColor = LexiTheme.colors.bg,
        contentWindowInsets = if (isApple) androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
        floatingActionButton = {
            if (!isApple) {
                FloatingActionButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = tr("Dodaj własne słowo", "Add custom word"))
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isApple) {
                AppleLargeHeader(title = tr("Słownik", "Dictionary")) {
                    IconButton(onClick = onOpenReader) {
                        Icon(Icons.AutoMirrored.Filled.Article, contentDescription = tr("Czytnik", "Reader"), tint = AppleSystemColors.blueTint())
                    }
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = tr("Dodaj", "Add"), tint = AppleSystemColors.blueTint())
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = tr("Ustawienia", "Settings"), tint = AppleSystemColors.blueTint())
                    }
                }
            }
            // Search & filter controls
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = if (isApple) 4.dp else 8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isBlank()) viewModel.clearLookupState()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            if (isApple) tr("Szukaj...", "Search...")
                            else tr("Szukaj w ${entries.size} hasłach ${activeBand.badge} (EN/PL)...", "Search ${entries.size} ${activeBand.badge} entries (EN/PL)...")
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = {
                                query = ""
                                viewModel.clearLookupState()
                            }) {
                                Icon(Icons.Default.Clear, contentDescription = tr("Wyczyść", "Clear"))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(if (isApple) 12.dp else 16.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visibleFilters.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label(lang), maxLines = 1) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val entryNoun = com.engapp.lexiflow.ui.i18n.plPlural(filtered.size, "hasło", "hasła", "haseł")
                    val entryEn = if (filtered.size == 1) "entry" else "entries"
                    Text(
                        text = tr("${filtered.size} $entryNoun", "${filtered.size} $entryEn"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { sortMenuOpen = true },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = tr("Sortuj", "Sort"),
                                    tint = LexiTheme.colors.accentCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = tr("Sortuj: ", "Sort: ") + activeSort.label(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            DictSort.entries.forEach { sortOption ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = sortOption.label(lang),
                                            fontWeight = if (sortOption == activeSort) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        activeSort = sortOption
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (query.trim().length >= 2) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.lookupOnline(query.trim()) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 12.dp)
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Słownik online", "Online Dict"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                            onClick = { viewModel.enrichWithAi(query.trim()) },
                            modifier = Modifier.weight(1f),
                            minHeightDp = 48
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Wpis AI", "AI Entry"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = if (isApple) 24.dp else 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Online / AI lookup card
                if (lookupState.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                lookupState.error?.let { err ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                lookupState.aiResult?.let { ai ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(tr("Wzbogacono AI (${settings.activeProvider.displayName})", "AI Enriched (${settings.activeProvider.displayName})"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    CefrBadge(ai.cefrLevel)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(ai.term, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                val aiPhon = if (accentCode == "US") ai.phoneticUs.ifBlank { ai.phoneticUk } else ai.phoneticUk
                                Text("${ai.partOfSpeech} • $aiPhon", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(ai.definitionEn, style = MaterialTheme.typography.bodyMedium)
                                Text("PL: ${ai.translationPl}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                                if (ai.nuanceNote.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(ai.nuanceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val aiEx = ai.examples.firstOrNull { it.sentence.isNotBlank() }
                                if (aiEx != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    ExampleSentenceBox(
                                        sentence = aiEx.sentence,
                                        targetTerm = ai.term,
                                        contextLabel = aiEx.contextLabel,
                                        onSpeak = { viewModel.speak(aiEx.sentence, accentCode) }
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                    onClick = { viewModel.saveAiEnrichment(ai) { id -> onOpenWord(id) } }
                                ) {
                                    Text(tr("Zapisz do słownika i SRS", "Save to Dictionary & SRS"))
                                }
                            }
                        }
                    }
                }
                lookupState.dictResult?.let { res ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(res.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(res.term, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("${res.partOfSpeech} ${res.phonetic}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(res.definitionEn, style = MaterialTheme.typography.bodyMedium)
                                val dictEx = res.examples.firstOrNull { it.sentence.isNotBlank() }
                                if (dictEx != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    ExampleSentenceBox(
                                        sentence = dictEx.sentence,
                                        targetTerm = res.term,
                                        contextLabel = dictEx.contextLabel,
                                        onSpeak = { viewModel.speak(dictEx.sentence, accentCode) }
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                        onClick = { viewModel.saveDictionaryResult(res, "") { id -> onOpenWord(id) } }
                                    ) {
                                        Text(tr("Zapisz i ucz się", "Save & Learn"))
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.enrichWithAi(res.term) },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(tr("Dodaj niuans PL (AI)", "Add PL nuance (AI)"))
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredOrNull == null) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = tr("Brak wyników", "No matches"),
                            message = if (isApple) tr("Spróbuj wyszukać online lub dotknij +.", "Search online or tap +.")
                            else tr(
                                "Wyszukaj online przez Free Dictionary API lub Wpis AI powyżej, albo dotknij +, aby dodać własne hasło.",
                                "Try searching online using Free Dictionary API or AI Entry above, or tap + to add your own."
                            )
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { entry ->
                        VocabListRow(
                            entry = entry,
                            onSpeak = { viewModel.speak(entry.term, accentCode, entry = entry) },
                            onSpeakSentence = { sentence -> viewModel.speak(sentence, accentCode) },
                            accentCode = accentCode,
                            onToggleFavorite = { viewModel.toggleFavorite(entry.id) },
                            onToggleKnowledge = {
                                viewModel.setKnowledgeState(entry.id, KnowledgeState.nextCycle(entry.knowledgeState))
                            },
                            onClick = { onOpenWord(entry.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val defaultCefr = if (settings.profile.resolvedLevelBand() == com.engapp.lexiflow.data.local.LevelBand.B1_B2) "B2" else "C1"
        AddCustomWordDialog(
            defaultCefr = defaultCefr,
            onDismiss = { showAddDialog = false },
            onSave = { term, pos, cefr, reg, type, defEn, pl, ex, nuance ->
                viewModel.addCustomWord(term, pos, cefr, reg, type, defEn, pl, ex, nuance) { id ->
                    showAddDialog = false
                    onOpenWord(id)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VocabListRow(
    entry: VocabEntryEntity,
    onSpeak: () -> Unit,
    onSpeakSentence: (String) -> Unit,
    onToggleKnowledge: () -> Unit,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    accentCode: String = "UK"
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val collocsPreview = remember(entry.collocationsJson) {
        entry.collocations().take(2).joinToString(" · ")
    }
    val primaryExample = remember(entry.examplesJson) {
        entry.examples().firstOrNull { it.sentence.isNotBlank() }
    }
    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WordIllustrationImage(
                entry = entry,
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = if (isLargeFont) 0.dp else 4.dp)
                    ) {
                        Text(
                            text = entry.term,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(onClick = onSpeak, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (accentCode == "US") tr("Wymowa amerykańska US", "Speak American US") else tr("Wymowa brytyjska UK", "Speak British UK"),
                                tint = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (onToggleFavorite != null) {
                            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = if (entry.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = if (entry.isFavorite) tr("Usuń z ulubionych", "Unfavorite") else tr("Dodaj do ulubionych", "Favorite"),
                                    tint = if (entry.isFavorite) lc.accentGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (!isLargeFont) {
                        KnowledgeChip(state = entry.knowledgeState, onClick = onToggleKnowledge)
                    }
                }
                val displayPhonetic = if (accentCode == "US") entry.phoneticUs.ifBlank { entry.phoneticUk } else entry.phoneticUk
                val flagLabel = if (accentCode == "US") "🇺🇸" else "🇬🇧"
                if (isLargeFont) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (displayPhonetic.isNotBlank()) {
                            Text(
                                text = "$flagLabel $displayPhonetic",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        KnowledgeChip(state = entry.knowledgeState, onClick = onToggleKnowledge)
                    }
                } else if (displayPhonetic.isNotBlank()) {
                    Text(
                        text = "$flagLabel $displayPhonetic",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = entry.translationPl,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isApple) AppleSystemColors.indigoTint() else MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.definitionEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (primaryExample != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = if (isApple) lc.elevated.copy(alpha = if (lc.isDark) 0.55f else 0.50f) else lc.cardTinted,
                        shape = RoundedCornerShape(10.dp),
                        border = if (isApple) null else BorderStroke(1.dp, lc.accentViolet.copy(alpha = 0.22f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 9.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HighlightedContextSentence(
                                sentence = "“${primaryExample.sentence}”",
                                targetTerm = entry.term,
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                highlightColor = if (isApple) AppleSystemColors.blueTint() else lc.accentViolet,
                                baseColor = lc.textPrimary,
                                showBackgroundPill = false,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSpeakSentence(primaryExample.sentence) },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = tr("Odsłuchaj przykład", "Listen to example"),
                                    tint = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
                if (collocsPreview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = collocsPreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (entry.userNote.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "📝 ${entry.userNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isApple) AppleSystemColors.indigoTint() else lc.accentPurple,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EntryTypeBadge(entry.entryType)
                    CefrBadge(entry.cefrLevel)
                    Text(
                        text = entry.registerTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
        }
    }
    if (isApple) {
        AppleCard(cornerRadiusDp = 16, onClick = onClick) { rowContent() }
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
        ) {
            rowContent()
        }
    }
}

@Composable
private fun AddCustomWordDialog(
    defaultCefr: String = "C1",
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String) -> Unit
) {
    var term by rememberSaveable { mutableStateOf("") }
    var pos by rememberSaveable { mutableStateOf("verb") }
    var cefr by rememberSaveable(defaultCefr) { mutableStateOf(defaultCefr) }
    var reg by rememberSaveable { mutableStateOf("Formal") }
    var entryType by rememberSaveable { mutableStateOf(EntryType.WORD) }
    var defEn by rememberSaveable { mutableStateOf("") }
    var pl by rememberSaveable { mutableStateOf("") }
    var ex by rememberSaveable { mutableStateOf("") }
    var nuance by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Dodaj własne hasło", "Add Custom Entry")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = term, onValueChange = { term = it }, label = { Text(tr("Słowo / Idiom / Phrasal", "Word / Idiom / Phrasal")) }, singleLine = true)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        EntryType.WORD to tr("Słowo", "Word"),
                        EntryType.IDIOM to "Idiom",
                        EntryType.PHRASAL_VERB to "Phrasal"
                    ).forEach { (k, label) ->
                        FilterChip(selected = entryType == k, onClick = { entryType = k }, label = { Text(label, maxLines = 1) })
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("B1", "B2", "C1", "C2").forEach { lvl ->
                        FilterChip(selected = cefr == lvl, onClick = { cefr = lvl }, label = { Text(lvl, maxLines = 1) })
                    }
                }
                OutlinedTextField(value = pos, onValueChange = { pos = it }, label = { Text(tr("Część mowy", "Part of speech")) }, singleLine = true)
                OutlinedTextField(value = reg, onValueChange = { reg = it }, label = { Text(tr("Rejestr (Formal/Business/Native)", "Register (Formal/Business/Native)")) }, singleLine = true)
                OutlinedTextField(value = defEn, onValueChange = { defEn = it }, label = { Text(tr("Definicja po angielsku", "English definition")) })
                OutlinedTextField(value = pl, onValueChange = { pl = it }, label = { Text(tr("Tłumaczenie / niuans PL", "Polish translation / nuance")) })
                OutlinedTextField(value = nuance, onValueChange = { nuance = it }, label = { Text(tr("Notatka o niuansie (opcjonalnie)", "Usage nuance note (optional)")) })
                OutlinedTextField(value = ex, onValueChange = { ex = it }, label = { Text(tr("Przykładowe zdanie (opcjonalnie)", "Example sentence (optional)")) })
            }
        },
        confirmButton = {
            com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                onClick = { onSave(term, pos, cefr, reg, entryType, defEn, pl, ex, nuance) },
                enabled = term.isNotBlank() && defEn.isNotBlank()
            ) { Text(tr("Zapisz", "Save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Anuluj", "Cancel")) }
        }
    )
}
