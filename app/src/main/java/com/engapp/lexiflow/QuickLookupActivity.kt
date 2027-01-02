package com.engapp.lexiflow

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.domain.ArticleAnalyzer
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.SpeakerPill
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiFlowTheme
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.QuickLookupViewModel

class QuickLookupActivity : ComponentActivity() {

    private var rawSelectionState by mutableStateOf("")
    private var selectionNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        rawSelectionState = extractSelection(intent)

        val app = application as LexiFlowApp
        lifecycleScope.launch(Dispatchers.IO) {
            app.container.settingsStore.ensureTrialStartedAndHeartbeat()
        }
        setContent {
            val viewModel: QuickLookupViewModel = viewModel(
                factory = QuickLookupViewModel.Factory(app.container)
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val appLang = settings.resolvedLang()
            val isDark = when (settings.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }
            DisposableEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            LaunchedEffect(selectionNonce) {
                if (selectionNonce > 0) viewModel.clearLookupState()
            }
            CompositionLocalProvider(
                LocalAppLang provides appLang,
                com.engapp.lexiflow.ui.feedback.LocalFeedbackEngine provides app.container.feedbackEngine
            ) {
                LexiFlowTheme(
                    themeMode = settings.themeMode,
                    uiStyle = settings.uiStyle,
                    textScale = settings.textScale,
                    applePalette = settings.applePalette
                ) {
                    QuickLookupOverlay(
                        rawSelection = rawSelectionState,
                        viewModel = viewModel,
                        onOpenFullCard = { wordId ->
                            startActivity(
                                Intent(this, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(MainActivity.EXTRA_OPEN_WORD_ID, wordId)
                                }
                            )
                            finish()
                        },
                        onOpenReader = { text ->
                            startActivity(
                                Intent(this, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra(MainActivity.EXTRA_READER_TEXT, text)
                                }
                            )
                            finish()
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val next = extractSelection(intent)
        if (next != rawSelectionState) {
            selectionNonce++
        }
        rawSelectionState = next
    }

    private fun extractSelection(intent: Intent?): String =
        (intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            ?: intent?.getStringExtra(Intent.EXTRA_TEXT)
            ?: "").take(24_000)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLookupOverlay(
    rawSelection: String,
    viewModel: QuickLookupViewModel,
    onOpenFullCard: (Long) -> Unit,
    onOpenReader: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val allEntriesOrNull by viewModel.allEntriesOrNull.collectAsStateWithLifecycle()
    val allEntries = allEntriesOrNull.orEmpty()
    val catalogLoaded = allEntriesOrNull != null
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val proState by viewModel.proAccessState.collectAsStateWithLifecycle()
    val isProExpired = proState is com.engapp.lexiflow.domain.ProAccessState.TrialExpired
    val accentCode = if (settings.accent.equals("US", ignoreCase = true)) "US" else "UK"
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple

    val cleaned = remember(rawSelection) { ArticleAnalyzer.cleanSelection(rawSelection) }
    val wordCount = remember(cleaned) { cleaned.split(Regex("\\s+")).count { it.isNotBlank() } }
    val isLongSelection = wordCount > 6 || cleaned.length > 60

    val localMatch = remember(cleaned, allEntriesOrNull) {
        if (cleaned.isBlank() || isLongSelection || allEntriesOrNull.isNullOrEmpty()) null
        else ArticleAnalyzer.findBestLocalMatch(cleaned, allEntries)
    }

    val articleAnalysis by produceState<com.engapp.lexiflow.domain.ArticleAnalysisResult?>(
        initialValue = null,
        key1 = rawSelection,
        key2 = allEntriesOrNull?.size,
        key3 = isLongSelection
    ) {
        value = if (isLongSelection && !allEntriesOrNull.isNullOrEmpty()) {
            withContext(Dispatchers.Default) {
                ArticleAnalyzer.analyzeArticle(rawSelection, allEntries)
            }
        } else null
    }

    var customPolish by rememberSaveable(cleaned) { mutableStateOf("") }
    var savedFeedback by rememberSaveable(cleaned) { mutableStateOf<String?>(null) }

    LaunchedEffect(cleaned, catalogLoaded, localMatch?.id, isLongSelection) {
        val alreadyLookedUp = lookupState.dictResult?.term.equals(cleaned, ignoreCase = true) ||
            lookupState.aiResult?.term.equals(cleaned, ignoreCase = true)
        if (catalogLoaded && cleaned.isNotBlank() && !isLongSelection && localMatch == null && !alreadyLookedUp) {
            viewModel.lookupOnline(cleaned)
        }
    }

    val dismissDescription = tr("Zamknij szybki podgląd", "Close quick lookup")
    val dismissClickLabel = tr("Zamknij podgląd", "Close quick lookup")

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .semantics { contentDescription = dismissDescription }
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClickLabel = dismissClickLabel,
                    onClick = onDismiss
                )
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .pointerInput(Unit) { detectTapGestures { } },
            color = lc.card,
            shape = RoundedCornerShape(26.dp),
            border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, BrandPurple.copy(alpha = 0.55f)),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    cleaned.isBlank() -> {
                        HeaderRow(title = tr("LexiFlow • Szybki podgląd", "LexiFlow Quick Lookup"), onDismiss = onDismiss)
                        Text(
                            tr("Nie zaznaczono żadnego tekstu.", "No text was selected."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                    }

                    !catalogLoaded -> {
                        HeaderRow(title = tr("LexiFlow • Szybki podgląd", "LexiFlow Quick Lookup"), onDismiss = onDismiss)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    // Case 1: Long passage -> Open directly in Article Reader
                    isLongSelection -> {
                        HeaderRow(title = tr("Analiza zaznaczenia", "Analyze Selection"), onDismiss = onDismiss)
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = lc.elevated,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "“${cleaned.take(180)}${if (cleaned.length > 180) "…" else ""}”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = lc.textSecondary,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }

                            val matched = articleAnalysis?.uniqueMatchedEntries.orEmpty()
                            val entriesWordPl = com.engapp.lexiflow.ui.i18n.plPlural(matched.size, "hasło", "hasła", "haseł")
                            val entriesWordEn = if (matched.size == 1) "item" else "items"
                            Text(
                                text = tr(
                                    "Znaleziono ${matched.size} $entriesWordPl w katalogu LexiFlow",
                                    "Found ${matched.size} $entriesWordEn in your LexiFlow catalog"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.accentCyan
                            )
                            if (matched.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    matched.take(8).forEach { entry ->
                                        val chipAccent = if (isApple) AppleSystemColors.indigoTint() else BrandPurple
                                        Surface(
                                            color = chipAccent.copy(alpha = if (lc.isDark) 0.22f else 0.12f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                text = entry.term,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = lc.textPrimary,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            GradientPillButton(
                                text = if (isProExpired) {
                                    tr("Otwórz w Czytniku (Pro) 🔒", "Open in Article Reader (Pro) 🔒")
                                } else {
                                    tr("Otwórz w Czytniku artykułów →", "Open in Article Reader →")
                                },
                                onClick = { onOpenReader(rawSelection) },
                                heightDp = 50
                            )
                        }
                    }

                    // Case 2: Matched local C1–C2 entry (instant offline!)
                    localMatch != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                        ) {
                            WordIllustrationImage(
                                entry = localMatch,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, lc.card)
                                        )
                                    )
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "${localMatch.cefrLevel} • ${localMatch.registerTag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(44.dp)
                                    .clickable(onClick = onDismiss),
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = localMatch.term,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.textPrimary
                                    )
                                    if (!cleaned.equals(localMatch.term, ignoreCase = true)) {
                                        Text(
                                            text = tr("dopasowano z „$cleaned”", "matched from “$cleaned”"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentCyan
                                        )
                                    }
                                }
                                Text(
                                    text = localMatch.partOfSpeech,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = lc.textMuted
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val isUs = accentCode == "US"
                                SpeakerPill(
                                    label = if (isUs) "🇺🇸 US" else "🇬🇧 UK",
                                    phonetic = if (isUs) localMatch.phoneticUs.ifBlank { localMatch.phoneticUk } else localMatch.phoneticUk,
                                    onClick = { viewModel.speak(localMatch.term, accentCode, entry = localMatch) }
                                )
                                Surface(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            viewModel.speak(localMatch.term, accentCode, entry = localMatch, slow = true)
                                        },
                                    color = (if (isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.2f else 0.12f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.SlowMotionVideo, contentDescription = null, tint = lc.accentPurple, modifier = Modifier.size(15.dp))
                                        Text("0.7×", style = MaterialTheme.typography.labelMedium, color = lc.accentPurple)
                                    }
                                }
                            }

                            Text(
                                text = localMatch.definitionEn,
                                style = MaterialTheme.typography.bodyLarge,
                                color = lc.textPrimary
                            )
                            Text(
                                text = localMatch.translationPl,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.accentViolet
                            )

                            val localExamples = remember(localMatch.examplesJson) {
                                localMatch.examples().filter { it.sentence.isNotBlank() }
                            }
                            var exampleIdx by rememberSaveable(localMatch.id) { mutableIntStateOf(0) }
                            if (localExamples.isNotEmpty()) {
                                val safeIdx = exampleIdx % localExamples.size
                                val activeEx = localExamples[safeIdx]
                                ExampleSentenceBox(
                                    sentence = activeEx.sentence,
                                    targetTerm = localMatch.term,
                                    contextLabel = activeEx.contextLabel,
                                    exampleIndex = safeIdx,
                                    exampleCount = localExamples.size,
                                    onNextExample = { exampleIdx = (safeIdx + 1) % localExamples.size },
                                    onSpeak = { viewModel.speak(activeEx.sentence) }
                                )
                            }

                            if (localMatch.polishTrap.isNotBlank()) {
                                Surface(
                                    color = (if (isApple) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = lc.accentGold, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = localMatch.polishTrap,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentGoldText,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            val collocs = remember(localMatch.collocationsJson) { localMatch.collocations().take(3) }
                            if (collocs.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val inSrs = localMatch.knowledgeState == KnowledgeState.TO_LEARN
                                val isKnown = localMatch.knowledgeState == KnowledgeState.KNOWN
                                if (isApple && !inSrs) {
                                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                        onClick = { viewModel.setKnowledgeState(localMatch.id, KnowledgeState.TO_LEARN) },
                                        modifier = Modifier.weight(1f),
                                        minHeightDp = 48
                                    ) {
                                        Text(tr("Dodaj do SRS", "Add to SRS"), fontWeight = FontWeight.Bold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                    }
                                } else {
                                    Button(
                                        onClick = { viewModel.setKnowledgeState(localMatch.id, KnowledgeState.TO_LEARN) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isApple) AppleSystemColors.GreenFill else if (inSrs) Color(0xFF0E7490) else BrandPurple,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        if (inSrs) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (inSrs) tr("W SRS", "In SRS") else tr("Dodaj do SRS", "Add to SRS"), fontWeight = FontWeight.Bold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                    }
                                }
                                Button(
                                    onClick = { viewModel.setKnowledgeState(localMatch.id, KnowledgeState.KNOWN) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isApple) {
                                            if (isKnown) AppleSystemColors.GreenFill else lc.elevated
                                        } else {
                                            if (isKnown) Color(0xFF0E7490) else lc.elevated
                                        },
                                        contentColor = if (isKnown) Color.White else lc.textPrimary
                                    )
                                ) {
                                    Text(if (isKnown) tr("Znam ✓", "Known ✓") else tr("Już znam", "Already Knew"), fontWeight = FontWeight.Bold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                            OutlinedButton(
                                onClick = { onOpenFullCard(localMatch.id) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(tr("Pełna karta w LexiFlow", "Full Card in LexiFlow"))
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Case 3: Not in local catalog -> Online Free Dictionary + optional AI enrich
                    else -> {
                        HeaderRow(title = cleaned, onDismiss = onDismiss)
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (lookupState.isLoading) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(vertical = 12.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = lc.accentCyan)
                                    Text(tr("Wyszukiwanie „$cleaned”...", "Looking up “$cleaned”..."), style = MaterialTheme.typography.bodyMedium, color = lc.textMuted)
                                }
                            }

                            lookupState.error?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = lc.accentGold)
                            }

                            lookupState.aiResult?.let { ai ->
                                val aiPhon = if (accentCode == "US") ai.phoneticUs.ifBlank { ai.phoneticUk } else ai.phoneticUk
                                Text(
                                    "${ai.partOfSpeech} • ${ai.cefrLevel} • $aiPhon",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = lc.accentCyan
                                )
                                Text(ai.definitionEn, style = MaterialTheme.typography.bodyLarge, color = lc.textPrimary)
                                Text(ai.translationPl, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.accentViolet)
                                val aiEx = ai.examples.firstOrNull { it.sentence.isNotBlank() }
                                if (aiEx != null) {
                                    ExampleSentenceBox(
                                        sentence = aiEx.sentence,
                                        targetTerm = ai.term,
                                        contextLabel = aiEx.contextLabel,
                                        onSpeak = { viewModel.speak(aiEx.sentence) }
                                    )
                                }
                                GradientPillButton(
                                    text = savedFeedback ?: tr("Zapisz wpis AI do SRS", "Save AI Entry to SRS"),
                                    enabled = savedFeedback == null,
                                    onClick = {
                                        viewModel.saveAiEnrichment(ai) {
                                            savedFeedback = lang.pick("Zapisano w LexiFlow SRS ✓", "Saved to LexiFlow SRS ✓")
                                        }
                                    },
                                    heightDp = 48
                                )
                            } ?: lookupState.dictResult?.let { dict ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SpeakerPill(
                                        label = tr("Wymowa", "Pronounce"),
                                        phonetic = dict.phonetic,
                                        onClick = { viewModel.speak(dict.term) }
                                    )
                                    Text(dict.partOfSpeech, style = MaterialTheme.typography.labelMedium, color = lc.accentCyan)
                                }
                                Text(dict.definitionEn, style = MaterialTheme.typography.bodyLarge, color = lc.textPrimary)
                                val dictEx = dict.examples.firstOrNull { it.sentence.isNotBlank() }
                                if (dictEx != null) {
                                    ExampleSentenceBox(
                                        sentence = dictEx.sentence,
                                        targetTerm = dict.term,
                                        contextLabel = dictEx.contextLabel,
                                        onSpeak = { viewModel.speak(dictEx.sentence) }
                                    )
                                }
                                OutlinedTextField(
                                    value = customPolish,
                                    onValueChange = { customPolish = it },
                                    label = { Text(tr("Polskie tłumaczenie (opcjonalnie)", "Polish translation (optional)")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.enrichWithAi(cleaned) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr("Wzbogać AI", "AI Enrich"), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (isApple && savedFeedback == null) {
                                        com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                            onClick = {
                                                viewModel.saveDictionaryResult(dict, customPolish) {
                                                    savedFeedback = lang.pick("Zapisano w LexiFlow SRS ✓", "Saved to LexiFlow SRS ✓")
                                                }
                                            },
                                            modifier = Modifier.weight(1.2f),
                                            minHeightDp = 48
                                        ) {
                                            Text(tr("Zapisz do SRS", "Save to SRS"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    } else {
                                        Button(
                                            enabled = savedFeedback == null,
                                            onClick = {
                                                viewModel.saveDictionaryResult(dict, customPolish) {
                                                    savedFeedback = lang.pick("Zapisano w LexiFlow SRS ✓", "Saved to LexiFlow SRS ✓")
                                                }
                                            },
                                            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isApple) {
                                                    AppleSystemColors.GreenFill
                                                } else {
                                                    if (savedFeedback != null) Color(0xFF0E7490) else Color(0xFF7C3AED)
                                                },
                                                contentColor = Color.White,
                                                disabledContainerColor = if (isApple) AppleSystemColors.GreenFill.copy(alpha = 0.22f) else Color(0xFF0E7490).copy(alpha = 0.24f),
                                                disabledContentColor = if (isApple) AppleSystemColors.greenTint() else lc.accentCyan
                                            )
                                        ) {
                                            Text(savedFeedback ?: tr("Zapisz do SRS", "Save to SRS"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            } ?: if (!lookupState.isLoading) {
                                OutlinedTextField(
                                    value = customPolish,
                                    onValueChange = { customPolish = it },
                                    label = { Text(tr("Polskie znaczenie / notatka", "Polish meaning / note")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { viewModel.enrichWithAi(cleaned) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr("Wzbogać AI", "AI Enrich"), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                        enabled = savedFeedback == null,
                                        onClick = {
                                            viewModel.saveCustomWordWithArticleContext(
                                                term = cleaned,
                                                defEn = lang.pick("Zapisano z zaznaczenia w Androidzie.", "Saved from Android selection."),
                                                translationPl = customPolish,
                                                phoneticUk = "",
                                                partOfSpeech = "word",
                                                audioUkUrl = "",
                                                articleSentence = ""
                                            ) { savedFeedback = lang.pick("Zapisano ✓", "Saved ✓") }
                                        },
                                        modifier = Modifier.weight(1f),
                                        minHeightDp = 48
                                    ) { Text(savedFeedback ?: tr("Szybki zapis", "Quick Save"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                }
                            } else Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(title: String, onDismiss: () -> Unit) {
    val lc = LexiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, top = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = lc.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss),
            color = lc.elevated,
            shape = CircleShape
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = lc.textPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
