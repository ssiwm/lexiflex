package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.theme.LexiTheme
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
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.ui.components.EmptyStateCard
import com.engapp.lexiflow.ui.components.SpeakerPill
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.TrackLocalization
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackDetailScreen(
    trackId: String,
    viewModel: LexiViewModel,
    onBack: () -> Unit,
    onOpenWord: (Long) -> Unit
) {
    val track by viewModel.observeTrackById(trackId).collectAsStateWithLifecycle(initialValue = null)
    val words by viewModel.observeEntriesForTrack(trackId).collectAsStateWithLifecycle(initialValue = emptyList())
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val accentCode = if (settings.accent.equals("US", ignoreCase = true)) "US" else "UK"
    val lang = LocalAppLang.current

    var showBulkDialog by androidx.compose.runtime.saveable.rememberSaveable(trackId) { mutableStateOf(false) }
    var showMiniLesson by androidx.compose.runtime.saveable.rememberSaveable(trackId) { mutableStateOf(false) }
    var showDeleteConfirm by androidx.compose.runtime.saveable.rememberSaveable(trackId) { mutableStateOf(false) }
    var lessonMessage by remember { mutableStateOf<String?>(null) }

    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = { Text(track?.title ?: tr("Ścieżka", "Track"), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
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
                    if (track?.isBuiltIn == false) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = tr("Usuń listę", "Delete list"))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (!isApple) {
                    Text(
                        text = track?.let { TrackLocalization.localizedDescription(it, lang) }.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isApple) {
                        GradientPillButton(
                            text = tr("Lekcja 5 słów", "5-Word Lesson"),
                            enabled = words.isNotEmpty(),
                            onClick = { showMiniLesson = true },
                            modifier = Modifier.weight(1f),
                            heightDp = 48
                        )
                        OutlinedButton(
                            onClick = { showBulkDialog = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Import", "Import"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Button(
                            onClick = { showMiniLesson = true },
                            enabled = words.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Lekcja 5 słów", "5-Word Lesson"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { showBulkDialog = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Import masowy", "Bulk Import"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                lessonMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }

            if (words.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = tr("Ta lista jest pusta", "This list is empty"),
                        message = tr(
                            "Użyj importu masowego, aby wkleić słowa z artykułu, lub przypisuj hasła z ich karty.",
                            "Use Bulk Import to paste words from an article, or assign words from their detail screen."
                        )
                    )
                }
            } else {
                items(words, key = { it.id }) { entry ->
                    VocabListRow(
                        entry = entry,
                        onSpeak = { viewModel.speak(entry.term, accentCode, entry = entry) },
                        onSpeakSentence = { sentence -> viewModel.speak(sentence, accentCode) },
                        accentCode = accentCode,
                        onToggleKnowledge = {
                            viewModel.setKnowledgeState(entry.id, KnowledgeState.nextCycle(entry.knowledgeState))
                        },
                        onClick = { onOpenWord(entry.id) }
                    )
                }
            }
        }
    }

    if (showBulkDialog) {
        var rawText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
        var autoFetch by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
        var importing by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!importing) showBulkDialog = false },
            title = { Text(tr("Import masowy słów", "Bulk Import Words")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        tr(
                            "Wklej słowa lub zwroty oddzielone przecinkami lub enterem:",
                            "Paste words or phrases separated by commas or new lines:"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val bulkPlaceholder = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) {
                        "reliable\ncompromise\nreluctant"
                    } else {
                        "perspicacious\nintransigent\nrelegate"
                    }
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        placeholder = { Text(bulkPlaceholder) },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = autoFetch, onCheckedChange = { autoFetch = it })
                        Text(tr("Automatycznie pobieraj definicje (Free Dictionary API)", "Auto-fetch definitions (Free Dictionary API)"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                    onClick = {
                        importing = true
                        viewModel.bulkImportToTrack(trackId, rawText, autoFetch) { count ->
                            importing = false
                            showBulkDialog = false
                            val itemPl = com.engapp.lexiflow.ui.i18n.plPlural(count, "pozycję", "pozycje", "pozycji")
                            val itemEn = if (count == 1) "item" else "items"
                            lessonMessage = lang.pick(
                                "Zaimportowano $count $itemPl do tej listy.",
                                "Imported $count $itemEn into this list."
                            )
                        }
                    },
                    enabled = rawText.isNotBlank() && !importing,
                    isLoading = importing
                ) {
                    Text(tr("Importuj", "Import"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDialog = false }, enabled = !importing) { Text(tr("Anuluj", "Cancel")) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(tr("Usunąć własną listę?", "Delete custom track?")) },
            text = {
                Text(
                    tr(
                        "Lista „${track?.title.orEmpty()}” zostanie usunięta. Same słówka i postępy SRS zostaną zachowane.",
                        "Track “${track?.title.orEmpty()}” will be removed. Entries and SRS progress will be kept."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteCustomTrack(trackId)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(if (com.engapp.lexiflow.ui.theme.LexiTheme.isApple) 999.dp else 12.dp)
                ) { Text(tr("Usuń", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(tr("Anuluj", "Cancel")) }
            }
        )
    }

    if (showMiniLesson) {
        val mutableIds = androidx.compose.runtime.saveable.rememberSaveable(
            trackId,
            saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Long>, Long>(
                save = { it.toList() },
                restore = { list -> androidx.compose.runtime.mutableStateListOf<Long>().apply { addAll(list) } }
            )
        ) {
            androidx.compose.runtime.mutableStateListOf<Long>().apply {
                if (words.isNotEmpty()) {
                    addAll(
                        words.sortedBy {
                            when (it.knowledgeState) {
                                KnowledgeState.TO_LEARN -> 0
                                KnowledgeState.UNSEEN -> 1
                                else -> 2
                            }
                        }.take(5).map { it.id }
                    )
                }
            }
        }
        androidx.compose.runtime.LaunchedEffect(words, showMiniLesson) {
            if (mutableIds.isEmpty() && words.isNotEmpty()) {
                mutableIds.addAll(
                    words.sortedBy {
                        when (it.knowledgeState) {
                            KnowledgeState.TO_LEARN -> 0
                            KnowledgeState.UNSEEN -> 1
                            else -> 2
                        }
                    }.take(5).map { it.id }
                )
            }
        }
        val wordsById = remember(words) { words.associateBy { it.id } }
        val lessonBatch = remember(mutableIds.toList(), wordsById) {
            mutableIds.mapNotNull { wordsById[it] }
        }
        var step by androidx.compose.runtime.saveable.rememberSaveable(trackId) { mutableIntStateOf(0) }
        val activeWord = lessonBatch.getOrNull(step)
        val isLoadingBatch = words.isEmpty() || mutableIds.isEmpty()

        AlertDialog(
            onDismissRequest = { showMiniLesson = false },
            title = {
                Text(
                    when {
                        isLoadingBatch -> tr("Ładowanie lekcji...", "Loading lesson...")
                        activeWord != null -> tr("Mini lekcja (${step + 1}/${lessonBatch.size})", "Mini Lesson (${step + 1}/${lessonBatch.size})")
                        else -> tr("Lekcja ukończona", "Lesson Complete")
                    }
                )
            },
            text = {
                if (isLoadingBatch) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator()
                    }
                } else if (activeWord == null) {
                    Text(
                        tr(
                            "Ukończono sesję! Nieznane słowa trafiły do kolejki SRS.",
                            "You finished this focused session! Unknowns have been queued for SRS."
                        )
                    )
                } else {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(activeWord.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            SpeakerPill(
                                label = accentCode,
                                phonetic = if (accentCode == "US") activeWord.phoneticUs.ifBlank { activeWord.phoneticUk } else activeWord.phoneticUk,
                                onClick = { viewModel.speak(activeWord.term, entry = activeWord) }
                            )
                            Text(activeWord.definitionEn, style = MaterialTheme.typography.bodyMedium)
                            Text("PL: ${activeWord.translationPl}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                            activeWord.examples().firstOrNull()?.let { ex ->
                                Text("“${ex.sentence}”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (activeWord != null) {
                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(onClick = {
                        viewModel.setKnowledgeState(activeWord.id, KnowledgeState.TO_LEARN)
                        step++
                    }) { Text(tr("Dodaj do SRS i dalej", "Queue for SRS & Next")) }
                } else if (!isLoadingBatch) {
                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(onClick = { showMiniLesson = false }) { Text(tr("Gotowe", "Done")) }
                }
            },
            dismissButton = {
                if (activeWord != null) {
                    TextButton(onClick = {
                        viewModel.setKnowledgeState(activeWord.id, KnowledgeState.KNOWN)
                        step++
                    }) { Text(tr("Już znam", "Already Know")) }
                }
            }
        )
    }
}
