package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.domain.PolishTrapsQuizEngine
import com.engapp.lexiflow.domain.TrapQuizCategory
import com.engapp.lexiflow.ui.components.EmptyStateCard
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.SpeakerPill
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PolishTrapsQuizScreen(
    viewModel: LexiViewModel,
    onBack: () -> Unit,
    onOpenWord: (Long) -> Unit
) {
    val allEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val totalTraps = remember(allEntries) { allEntries.count { it.polishTrap.isNotBlank() } }
    val lang = LocalAppLang.current
    val lc = LexiTheme.colors

    var selectedCategory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(TrapQuizCategory.ALL) }
    var roundSeed by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(1) }

    val accentCode = if (isUsAccent) "US" else "UK"
    var showExitConfirm by remember { mutableStateOf(false) }
    val catalogLoaded by viewModel.catalogLoaded.collectAsStateWithLifecycle()
    val questionsOrNull by androidx.compose.runtime.produceState<List<com.engapp.lexiflow.domain.PolishTrapQuestion>?>(
        initialValue = null,
        catalogLoaded, allEntries.size, activeBand, selectedCategory, roundSeed, lang, accentCode
    ) {
        if (!catalogLoaded) return@produceState
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            PolishTrapsQuizEngine.generateSession(
                entries = allEntries,
                category = selectedCategory,
                count = 10,
                seed = roundSeed,
                lang = lang,
                accent = accentCode
            )
        }
    }
    val questions = questionsOrNull.orEmpty()

    var index by androidx.compose.runtime.saveable.rememberSaveable(activeBand.key, selectedCategory, roundSeed) { mutableIntStateOf(0) }
    var selectedOption by androidx.compose.runtime.saveable.rememberSaveable(activeBand.key, selectedCategory, roundSeed) { mutableStateOf<String?>(null) }
    var score by androidx.compose.runtime.saveable.rememberSaveable(activeBand.key, selectedCategory, roundSeed) { mutableIntStateOf(0) }
    var streak by androidx.compose.runtime.saveable.rememberSaveable(activeBand.key, selectedCategory, roundSeed) { mutableIntStateOf(0) }
    val missedIds = androidx.compose.runtime.saveable.rememberSaveable(
        activeBand.key,
        selectedCategory,
        roundSeed,
        saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Long>, Long>(
            save = { it.toList() },
            restore = { list -> mutableStateListOf<Long>().apply { addAll(list) } }
        )
    ) { mutableStateListOf<Long>() }

    val current = questions.getOrNull(index)
    val inProgress = questionsOrNull != null && current != null && (index > 0 || selectedOption != null)
    val requestExit: () -> Unit = { if (inProgress) showExitConfirm = true else onBack() }
    androidx.activity.compose.BackHandler(onBack = requestExit)

    val isApple = LexiTheme.isApple
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        tr("Pułapki dla Polaków", "Polish Learner Traps"),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg),
                actions = {
                    Surface(
                        color = (if (LexiTheme.isApple) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        val trapNoun = com.engapp.lexiflow.ui.i18n.plPlural(totalTraps, "pułapka", "pułapki", "pułapek")
                        Text(
                            text = tr("$totalTraps $trapNoun", "$totalTraps traps"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = lc.accentGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Category chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrapQuizCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            viewModel.feedbackEngine.tick()
                            selectedCategory = cat
                        },
                        label = { Text(cat.label(lang, accentCode), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (questionsOrNull == null) {
                EmptyStateCard(
                    title = tr("Przygotowuję quiz pułapek", "Preparing Polish Traps quiz"),
                    message = if (isUsAccent) {
                        tr(
                            "Ładuję ostrzeżenia o fałszywych przyjaciołach, przyimkach i idiomach...",
                            "Loading false friends, prepositions, and idiom warnings..."
                        )
                    } else {
                        tr(
                            "Ładuję ostrzeżenia o fałszywych przyjaciołach, przyimkach i brytyjskich idiomach...",
                            "Loading false friends, prepositions, and UK idiom warnings..."
                        )
                    }
                )
            } else if (questions.isEmpty()) {
                EmptyStateCard(
                    title = tr("Brak pytań w tej kategorii", "No questions in this category"),
                    message = tr("Wybierz inną kategorię lub wróć do menu.", "Pick another category or return to the menu.")
                )
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(tr("Wróć", "Back"))
                }
            } else if (current == null) {
                val pct = if (questions.isNotEmpty()) (score * 100) / questions.size else 0
                Card(
                    colors = CardDefaults.cardColors(containerColor = lc.card),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = lc.accentGold, modifier = Modifier.size(46.dp))
                        Text(
                            text = tr("Koniec rundy: $score / ${questions.size} ($pct%)", "Round Complete: $score / ${questions.size} ($pct%)"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = lc.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (missedIds.isEmpty()) {
                                tr(
                                    "Bez błędów! Omijasz klasyczne pułapki jak native speaker.",
                                    "Flawless! You dodged every classic trap like a native speaker."
                                )
                            } else {
                                val missedNoun = com.engapp.lexiflow.ui.i18n.plPlural(missedIds.size, "pułapka", "pułapki", "pułapek")
                                val missedEn = if (missedIds.size == 1) "trap" else "traps"
                                tr(
                                    "Błędnych odpowiedzi: ${missedIds.size} ($missedNoun) — wrzuć je do kolejki SRS na powtórkę.",
                                    "You missed ${missedIds.size} $missedEn — add them to your SRS queue for review."
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = lc.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (missedIds.isNotEmpty()) {
                            com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                onClick = {
                                    viewModel.queueMissedForSrs(missedIds.toList())
                                    onBack()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minHeightDp = 48
                            ) {
                                Text(
                                    text = tr("Dodaj błędne pułapki (${missedIds.size}) do SRS", "Add Missed Traps (${missedIds.size}) to SRS"),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        GradientPillButton(
                            text = tr("Nowa runda (10 pytań)", "New 10-Question Round"),
                            onClick = { roundSeed++ },
                            heightDp = 52
                        )
                    }
                }
            } else {
                val answered = selectedOption != null
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("Pytanie ${index + 1} / ${questions.size}", "Question ${index + 1} / ${questions.size}"),
                        style = MaterialTheme.typography.labelMedium,
                        color = lc.textSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (streak > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = lc.accentGold, modifier = Modifier.size(16.dp))
                                Text("$streak", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = lc.accentGold)
                            }
                        }
                        Text(tr("Wynik: $score", "Score: $score"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = lc.accentCyan)
                    }
                }

                LinearProgressIndicator(
                    progress = { (index.toFloat() / questions.size).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                    color = if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandGold,
                    trackColor = lc.elevated
                )

                // Question Hero Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = lc.card),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(155.dp)
                                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        ) {
                            WordIllustrationImage(
                                entry = current.target,
                                blurred = current.blurArtworkBeforeAnswer && !answered,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, lc.card)))
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.align(Alignment.TopStart).padding(12.dp)
                            ) {
                                Text(
                                    text = current.style.badge(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (LexiTheme.isAppleNeon) Color(0xFFFFC2DC) else Color(0xFFFFD54F),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = current.promptTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.accentCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = current.promptBody,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }

                // 4 Option Buttons
                current.options.forEach { opt ->
                    val isCorrect = opt == current.correctOption
                    val isChosen = opt == selectedOption
                    val okColor = if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                    val errColor = if (LexiTheme.isApple) AppleSystemColors.redTint() else RoseError
                    val bg = when {
                        !answered -> lc.card
                        isCorrect -> okColor.copy(alpha = if (lc.isDark) 0.22f else 0.14f)
                        isChosen -> errColor.copy(alpha = if (lc.isDark) 0.24f else 0.14f)
                        else -> lc.cardSubtle
                    }
                    val borderCol = when {
                        !answered -> lc.borderStrong
                        isCorrect -> okColor
                        isChosen -> errColor
                        else -> lc.border
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = !answered) {
                                selectedOption = opt
                                if (isCorrect) {
                                    viewModel.feedbackEngine.success()
                                    score++
                                    streak++
                                } else {
                                    viewModel.feedbackEngine.error()
                                    streak = 0
                                    missedIds.add(current.target.id)
                                }
                            },
                        color = bg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, borderCol)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (answered && isCorrect) FontWeight.Bold else FontWeight.Medium,
                                color = lc.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (answered && isCorrect) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = tr("Poprawna", "Correct"),
                                    tint = if (LexiTheme.isApple) okColor else lc.accentGreenText,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else if (answered && isChosen) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = tr("Błędna", "Incorrect"),
                                    tint = if (LexiTheme.isApple) errColor else lc.accentRoseText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Full Polish Trap Reveal Card
                if (answered) {
                    Surface(
                        color = (if (LexiTheme.isApple) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr("UWAGA NA PUŁAPKĘ! (${current.target.term})", "WATCH OUT FOR THE TRAP! (${current.target.term})"),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = lc.accentGold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = current.target.cefrLevel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lc.accentCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(current.target.polishTrap, style = MaterialTheme.typography.bodyMedium, color = lc.accentGoldText)
                            Text("PL: ${current.target.translationPl}", style = MaterialTheme.typography.bodySmall, color = lc.accentViolet, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SpeakerPill(
                                    label = if (isUsAccent) "🇺🇸 US" else "🇬🇧 UK",
                                    phonetic = if (isUsAccent) current.target.phoneticUs.ifBlank { current.target.phoneticUk } else current.target.phoneticUk,
                                    onClick = { viewModel.speak(current.target.term, entry = current.target) }
                                )
                                OutlinedButton(
                                    onClick = { onOpenWord(current.target.id) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(tr("Pełna karta", "Full Card"), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    GradientPillButton(
                        text = if (index + 1 < questions.size) tr("Następne pytanie", "Next Question") else tr("Zobacz wynik", "See Results"),
                        onClick = {
                            if (index + 1 >= questions.size) {
                                viewModel.awardQuizPoints(score * 6 + 15)
                            }
                            selectedOption = null
                            index++
                        },
                        heightDp = 52
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showExitConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text(tr("Zakończyć quiz?", "End quiz?")) },
            text = {
                Text(
                    tr(
                        "Masz rozpoczęty quiz pułapek (${index + 1}/${questions.size}). Czy na pewno chcesz wyjść?",
                        "You have an active traps quiz (${index + 1}/${questions.size}). Are you sure you want to leave?"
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
