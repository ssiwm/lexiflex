package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.theme.LexiTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.ui.components.CefrBadge
import com.engapp.lexiflow.ui.components.EmptyStateCard
import com.engapp.lexiflow.ui.components.EntryTypeBadge
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.RoseError
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

private data class QuizQuestion(
    val target: VocabEntryEntity,
    val prompt: String,
    val options: List<String>,
    val correctOption: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdiomQuizScreen(
    viewModel: LexiViewModel,
    filterType: String = "IDIOM",
    onBack: () -> Unit
) {
    val allItems by viewModel.idiomsAndPhrasals.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val feedbackEngine = com.engapp.lexiflow.ui.feedback.LocalFeedbackEngine.current
    val normalizedType = remember(filterType) { filterType.trim().uppercase() }
    val items = remember(allItems, activeBand, normalizedType) {
        val bandFiltered = allItems.filter { activeBand.matchesEntry(it) }.ifEmpty { allItems }
        val typed = when (normalizedType) {
            "IDIOM" -> bandFiltered.filter { it.entryType == com.engapp.lexiflow.data.local.EntryType.IDIOM }
            "PHRASAL_VERB" -> bandFiltered.filter { it.entryType == com.engapp.lexiflow.data.local.EntryType.PHRASAL_VERB }
            else -> bandFiltered
        }
        if (typed.size >= 4) typed else bandFiltered
    }

    var roundSeed by androidx.compose.runtime.saveable.rememberSaveable(normalizedType, activeBand.key) {
        mutableIntStateOf(kotlin.random.Random.nextInt())
    }
    val questions = remember(items.size, activeBand, normalizedType, roundSeed) {
        if (items.size < 4) emptyList()
        else {
            val rng = kotlin.random.Random(roundSeed)
            items.shuffled(rng).take(8).map { target ->
                val distractors = items
                    .filter { it.id != target.id && !it.definitionEn.equals(target.definitionEn, ignoreCase = true) }
                    .map { it.definitionEn }
                    .distinctBy { it.lowercase() }
                    .shuffled(rng)
                    .take(3)
                val opts = (distractors + target.definitionEn).shuffled(rng)
                QuizQuestion(
                    target = target,
                    prompt = target.term,
                    options = opts,
                    correctOption = target.definitionEn
                )
            }
        }
    }

    var index by androidx.compose.runtime.saveable.rememberSaveable(normalizedType, activeBand.key, roundSeed) { mutableIntStateOf(0) }
    var selected by androidx.compose.runtime.saveable.rememberSaveable(normalizedType, activeBand.key, roundSeed) { mutableStateOf<String?>(null) }
    var score by androidx.compose.runtime.saveable.rememberSaveable(normalizedType, activeBand.key, roundSeed) { mutableIntStateOf(0) }
    val missed = androidx.compose.runtime.saveable.rememberSaveable(
        normalizedType,
        activeBand.key,
        roundSeed,
        saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Long>, Long>(
            save = { it.toList() },
            restore = { list -> mutableStateListOf<Long>().apply { addAll(list) } }
        )
    ) { mutableStateListOf<Long>() }

    val current = questions.getOrNull(index)

    var showExitConfirm by remember { mutableStateOf(false) }
    val inProgress = questions.isNotEmpty() && current != null && (index > 0 || selected != null)
    val requestExit: () -> Unit = { if (inProgress) showExitConfirm = true else onBack() }
    androidx.activity.compose.BackHandler(onBack = requestExit)

    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (normalizedType) {
                            "IDIOM" -> tr("Quiz: Idiomy", "Idioms Quiz")
                            "PHRASAL_VERB" -> tr("Quiz: Phrasal Verbs", "Phrasal Verbs Quiz")
                            else -> tr("Quiz: Idiomy i phrasale", "Idioms & Phrasals Quiz")
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = requestExit, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (questions.isEmpty()) {
                EmptyStateCard(
                    title = tr("Za mało wyrażeń w bazie", "Not enough expressions yet"),
                    message = tr("Poczekaj, aż baza słownictwa się załaduje.", "Wait for the vocabulary dataset to finish loading.")
                )
            } else if (current == null) {
                EmptyStateCard(
                    title = tr("Wynik quizu: $score / ${questions.size}", "Quiz Score: $score / ${questions.size}"),
                    message = if (missed.isEmpty()) {
                        tr(
                            "Bezbłędna intuicja! Każde wyrażenie dopasowane idealnie.",
                            "Flawless intuition! Every expression matched accurately."
                        )
                    } else {
                        val noun = com.engapp.lexiflow.ui.i18n.plPlural(missed.size, "wyrażenie", "wyrażenia", "wyrażeń")
                        tr(
                            "Błędnych odpowiedzi: ${missed.size} ($noun). Dodaj je do kolejki SRS na aktywną powtórkę.",
                            "Incorrect answers: ${missed.size}. Add them to your SRS queue for active recall."
                        )
                    }
                )
                if (missed.isNotEmpty()) {
                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                        onClick = {
                            viewModel.queueMissedForSrs(missed.toList())
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("Dodaj błędne do SRS", "Add Missed Items to SRS"))
                    }
                }
                OutlinedButton(
                    onClick = { roundSeed++ },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(tr("Zagraj ponownie", "Play Again"))
                }
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        when (normalizedType) {
                            "IDIOM" -> tr("Wróć do idiomów", "Back to Idioms")
                            "PHRASAL_VERB" -> tr("Wróć do Phrasal Verbs", "Back to Phrasal Verbs")
                            else -> tr("Wróć", "Back")
                        }
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(tr("Pytanie ${index + 1} / ${questions.size}", "Question ${index + 1} / ${questions.size}"), style = MaterialTheme.typography.labelMedium)
                    Text(tr("Wynik: $score", "Score: $score"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(
                    progress = { (index.toFloat() / questions.size).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EntryTypeBadge(current.target.entryType)
                            CefrBadge(current.target.cefrLevel)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = current.prompt,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val isUsIdiom = settings.accent.equals("US", ignoreCase = true)
                        com.engapp.lexiflow.ui.components.SpeakerPill(
                            label = if (isUsIdiom) "🇺🇸 US" else "🇬🇧 UK",
                            phonetic = if (isUsIdiom) current.target.phoneticUs.ifBlank { current.target.phoneticUk } else current.target.phoneticUk,
                            onClick = { viewModel.speak(current.target.term, entry = current.target) }
                        )
                        if (!isApple) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = tr("Wybierz najprecyzyjniejsze znaczenie:", "Select the most precise meaning:"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                current.options.forEach { option ->
                    val isAnswered = selected != null
                    val isCorrect = option == current.correctOption
                    val isChosen = option == selected
                    val okColor = if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                    val errColor = if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                    val bgColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.surface
                        isCorrect -> okColor.copy(alpha = 0.16f)
                        isChosen -> errColor.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val borderColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                        isCorrect -> okColor
                        isChosen -> errColor
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !isAnswered) {
                                selected = option
                                if (isCorrect) {
                                    score++
                                    feedbackEngine?.success()
                                } else {
                                    missed.add(current.target.id)
                                    feedbackEngine?.error()
                                }
                            },
                        color = bgColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (isAnswered && isCorrect) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = tr("Poprawna", "Correct"),
                                    tint = if (LexiTheme.isApple) okColor else LexiTheme.colors.accentGreenText,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else if (isAnswered && isChosen) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = tr("Błędna", "Incorrect"),
                                    tint = if (LexiTheme.isApple) errColor else LexiTheme.colors.accentRoseText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (selected != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "PL: ${current.target.translationPl}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (current.target.nuanceNote.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(current.target.nuanceNote, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    val idiomEx = remember(current.target.examplesJson) {
                        current.target.examples().firstOrNull { it.sentence.isNotBlank() }
                    }
                    if (idiomEx != null) {
                        ExampleSentenceBox(
                            sentence = idiomEx.sentence,
                            targetTerm = current.target.term,
                            contextLabel = idiomEx.contextLabel,
                            onSpeak = { viewModel.speak(idiomEx.sentence) }
                        )
                    }
                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                        onClick = {
                            if (index + 1 >= questions.size) {
                                viewModel.awardQuizPoints(score * 5 + 10)
                            }
                            selected = null
                            index++
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minHeightDp = 52
                    ) {
                        Text(if (index + 1 < questions.size) tr("Następne pytanie", "Next Question") else tr("Zobacz wynik", "See Results"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text(tr("Zakończyć quiz?", "End quiz?")) },
            text = {
                Text(
                    tr(
                        "Masz rozpoczęty quiz (${index + 1}/${questions.size}). Czy na pewno chcesz wyjść?",
                        "You have an active quiz (${index + 1}/${questions.size}). Are you sure you want to leave?"
                    )
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showExitConfirm = false
                        onBack()
                    }
                ) {
                    Text(tr("Zakończ i wyjdź", "End & Exit"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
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
