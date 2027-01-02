package com.engapp.lexiflow.ui.screens

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import com.engapp.lexiflow.ui.components.AppleSystemColors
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.domain.ArticleAnalyzer
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.KnowledgeChip
import com.engapp.lexiflow.ui.components.SpeakerPill
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

private data class SheetSelection(
    val clickedWord: String,
    val matchedEntryId: Long?,
    val contextSentence: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArticleReaderScreen(
    viewModel: LexiViewModel,
    initialText: String? = null,
    initialUrl: String? = null,
    onInitialConsumed: () -> Unit = {},
    onBack: () -> Unit,
    onOpenWord: (Long) -> Unit
) {
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val activeEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val savedArticles by viewModel.savedArticles.collectAsStateWithLifecycle()
    val audioState by viewModel.articleAudioState.collectAsStateWithLifecycle()
    val fetchState by viewModel.articleFetchState.collectAsStateWithLifecycle()
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val lc = LexiTheme.colors

    var draftUrl by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialUrl.orEmpty()) }
    var draftText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialText.orEmpty()) }
    var articleTitle by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var activeArticleSource by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var activeArticleUrl by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialUrl.orEmpty()) }
    var activeText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialText.orEmpty()) }
    var showInputPanel by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialText.isNullOrBlank()) }
    var activeTab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) } // 0 = Read Article, 1 = Detected Vocab
    var bannerMessage by remember { mutableStateOf<String?>(null) }
    var sheetSelection by remember { mutableStateOf<SheetSelection?>(null) }

    val paragraphs = remember(activeText) { ArticleAnalyzer.splitParagraphs(activeText) }
    val savedMatch = remember(savedArticles, activeText) {
        val clean = activeText.trim()
        if (clean.isEmpty()) null else savedArticles.firstOrNull { it.body.trim() == clean }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopArticleNarration()
        }
    }

    var consumedInitialUrl by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var consumedInitialText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }

    // Auto-fetch if launched via ACTION_SEND URL (allow re-sharing same URL after consumption)
    LaunchedEffect(initialUrl) {
        if (initialUrl.isNullOrBlank()) {
            consumedInitialUrl = null
        } else if (consumedInitialUrl != initialUrl) {
            consumedInitialUrl = initialUrl
            draftUrl = initialUrl
            viewModel.fetchArticleFromUrl(initialUrl)
            onInitialConsumed()
        }
    }

    // Apply fetched article text
    LaunchedEffect(fetchState.fetchedBody) {
        if (fetchState.fetchedBody.isNotBlank()) {
            articleTitle = fetchState.fetchedTitle
            activeArticleSource = fetchState.sourceUrl.substringAfter("://").substringBefore("/").removePrefix("www.")
            activeArticleUrl = fetchState.sourceUrl
            draftText = fetchState.fetchedBody
            activeText = fetchState.fetchedBody
            showInputPanel = false
            activeTab = 0
            bannerMessage = lang.pick("Załadowano artykuł z URL!", "Loaded article from URL!")
            viewModel.clearArticleFetchState()
        }
    }

    // Auto-load incoming initial text (allow re-sharing same text after consumption)
    LaunchedEffect(initialText) {
        if (initialText.isNullOrBlank()) {
            consumedInitialText = null
        } else if (consumedInitialText != initialText) {
            consumedInitialText = initialText
            activeText = initialText
            draftText = initialText
            articleTitle = lang.pick("Udostępniony fragment", "Shared Selection")
            showInputPanel = false
            onInitialConsumed()
        }
    }

    val catalogIdSignature = remember(activeEntries, activeBand) {
        Triple(activeBand.key, activeEntries.size, activeEntries.fold(0) { acc, e -> acc * 31 + e.id.hashCode() })
    }
    val entryStateSignature = remember(activeEntries, activeBand) {
        Triple(activeBand.key, activeEntries.size, activeEntries.fold(0) { acc, e ->
            acc * 31 + (e.id.hashCode() * 31 + e.knowledgeState.hashCode())
        })
    }

    val combinedAnalysis by androidx.compose.runtime.produceState<Pair<com.engapp.lexiflow.domain.ArticleAnalysisResult?, List<List<com.engapp.lexiflow.domain.ArticleTokenSpan>>>>(
        initialValue = null to emptyList(),
        key1 = paragraphs,
        key2 = entryStateSignature
    ) {
        value = if (paragraphs.isEmpty() || activeEntries.isEmpty()) {
            null to emptyList()
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val allMatches = mutableListOf<com.engapp.lexiflow.domain.ArticleWordMatch>()
                val spans = mutableListOf<List<com.engapp.lexiflow.domain.ArticleTokenSpan>>()
                val sentenceByWordId = LinkedHashMap<Long, String>()
                val uniqueById = LinkedHashMap<Long, com.engapp.lexiflow.data.local.VocabEntryEntity>()
                var searchFrom = 0
                for (paraText in paragraphs) {
                    val foundIdx = activeText.indexOf(paraText, searchFrom)
                    val offset = if (foundIdx >= 0) foundIdx else searchFrom
                    if (foundIdx >= 0) searchFrom = foundIdx + paraText.length
                    val pAnalysis = ArticleAnalyzer.analyzeArticle(paraText, activeEntries)
                    spans.add(ArticleAnalyzer.tokenizeForDisplay(paraText, pAnalysis.matches))
                    allMatches.addAll(
                        pAnalysis.matches.map { m ->
                            m.copy(start = m.start + offset, endExclusive = m.endExclusive + offset)
                        }
                    )
                    pAnalysis.uniqueMatchedEntries.forEach { uniqueById.putIfAbsent(it.id, it) }
                    pAnalysis.sentenceByWordId.forEach { (id, sent) -> sentenceByWordId.putIfAbsent(id, sent) }
                }
                val merged = com.engapp.lexiflow.domain.ArticleAnalysisResult(
                    originalText = activeText,
                    matches = allMatches,
                    uniqueMatchedEntries = uniqueById.values.toList(),
                    sentenceByWordId = sentenceByWordId
                )
                merged to spans
            }
        }
    }
    val analysis = combinedAnalysis.first
    val paragraphSpans = combinedAnalysis.second

    val savedArticleCounts by androidx.compose.runtime.produceState<Map<Long, Int>>(
        initialValue = emptyMap(),
        key1 = showInputPanel,
        key2 = savedArticles,
        key3 = catalogIdSignature
    ) {
        value = if (!showInputPanel || savedArticles.isEmpty() || activeEntries.isEmpty()) emptyMap()
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            savedArticles.associate { art ->
                art.id to ArticleAnalyzer.analyzeArticle(art.body, activeEntries).uniqueMatchedEntries.size
            }
        }
    }

    val matchedEntries = analysis?.uniqueMatchedEntries.orEmpty()
    val unseenMatched = remember(matchedEntries) { matchedEntries.filter { it.knowledgeState == KnowledgeState.UNSEEN } }
    val learningMatched = remember(matchedEntries) { matchedEntries.filter { it.knowledgeState == KnowledgeState.TO_LEARN } }
    val knownMatched = remember(matchedEntries) { matchedEntries.filter { it.knowledgeState == KnowledgeState.KNOWN } }

    val isApple = LexiTheme.isApple
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (showInputPanel || articleTitle.isBlank()) tr("Czytnik", "Reader") else articleTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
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
                    if (!showInputPanel && activeText.isNotBlank()) {
                        IconButton(onClick = {
                            if (savedMatch != null) {
                                bannerMessage = lang.pick("Artykuł jest już zapisany w Mojej Czytelni ✓", "Article is already in your Reading Library ✓")
                            } else {
                                viewModel.saveArticleToLibrary(
                                    title = articleTitle.ifBlank { lang.pick("Zapisany artykuł", "Saved Article") },
                                    source = activeArticleSource,
                                    sourceUrl = activeArticleUrl,
                                    body = activeText
                                ) {
                                    bannerMessage = lang.pick("Zapisano w Mojej Czytelni ✓", "Saved to Reading Library ✓")
                                }
                            }
                        }) {
                            Icon(
                                if (savedMatch != null) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = tr("Zapisz w Czytelni", "Save to Library"),
                                tint = if (savedMatch != null) lc.accentGold else lc.textSecondary
                            )
                        }
                        IconButton(onClick = {
                            if (audioState.isPlaying) {
                                viewModel.stopArticleNarration()
                            } else {
                                viewModel.startArticleNarration(paragraphs, startIndex = 0)
                            }
                        }) {
                            Icon(
                                if (audioState.isPlaying) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (audioState.isPlaying) tr("Zatrzymaj lektora", "Stop narrator") else {
                                    val ac = if (isUsAccent) "US" else "UK"
                                    tr("Czytaj na głos ($ac)", "Read aloud $ac")
                                },
                                tint = if (audioState.isPlaying) (if (LexiTheme.isApple) AppleSystemColors.redTint() else com.engapp.lexiflow.ui.theme.RoseError) else lc.accentCyan
                            )
                        }
                        IconButton(onClick = {
                            viewModel.stopArticleNarration()
                            showInputPanel = true
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = tr("Biblioteka / nowy artykuł", "Library / new article"))
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            if (showInputPanel) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (savedArticles.isNotEmpty()) {
                        Text(
                            text = tr("Moja Czytelnia (${savedArticles.size})", "My Reading Library (${savedArticles.size})"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            savedArticles.forEach { saved ->
                                val detectedCount = savedArticleCounts[saved.id] ?: 0
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = lc.card),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (saved.isRead) (if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = 0.45f) else lc.accentCyan.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.feedbackEngine.click()
                                            viewModel.stopArticleNarration()
                                            articleTitle = saved.title
                                            activeArticleSource = saved.source
                                            activeArticleUrl = saved.sourceUrl
                                            draftText = saved.body
                                            activeText = saved.body
                                            showInputPanel = false
                                            activeTab = 0
                                            bannerMessage = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                if (saved.source.isNotBlank()) {
                                                    Text(
                                                        saved.source.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = lc.accentCyan,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (detectedCount > 0) {
                                                    Surface(
                                                        color = (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.22f else 0.12f),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        val wordNoun = com.engapp.lexiflow.ui.i18n.plPlural(detectedCount, "słowo", "słowa", "słów")
                                                        Text(
                                                            tr("$detectedCount $wordNoun", "$detectedCount hits"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = lc.accentPurple,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (saved.isRead) {
                                                    Surface(
                                                        color = (if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen).copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Text(
                                                            tr("Przeczytany ✓", "Read ✓"),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = lc.accentGreenText,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                saved.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = lc.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.toggleArticleRead(saved.id, !saved.isRead) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = tr("Oznacz przeczytany", "Toggle read"),
                                                tint = if (saved.isRead) lc.accentGreenText else lc.textMuted,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { viewModel.deleteSavedArticle(saved.id) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = tr("Usuń artykuł", "Delete article"),
                                                tint = lc.textMuted,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val visibleSamples = remember(activeBand) {
                        ArticleAnalyzer.sampleArticlesForBand(activeBand)
                    }
                    Text(
                        text = tr(
                            "Biblioteka mikro-artykułów (${visibleSamples.size} offline)",
                            "Offline Reading Library (${visibleSamples.size} articles)"
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = lc.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visibleSamples.forEach { sample ->
                            Surface(
                                modifier = Modifier.clickable {
                                    viewModel.stopArticleNarration()
                                    articleTitle = sample.title
                                    activeArticleSource = sample.source
                                    activeArticleUrl = ""
                                    draftText = sample.body
                                    activeText = sample.body
                                    showInputPanel = false
                                    activeTab = 0
                                    bannerMessage = lang.pick("Załadowano przykład: ${sample.source}", "Sample loaded: ${sample.source}")
                                },
                                color = if (isApple) lc.card else BrandPurple.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                                shape = RoundedCornerShape(if (isApple) 16.dp else 14.dp),
                                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, BrandPurple.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(228.dp)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            sample.source.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = lc.accentCyan,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        com.engapp.lexiflow.ui.components.CefrBadge(sample.levelBand)
                                    }
                                    Text(
                                        sample.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = lc.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Fetch from URL
                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.card),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, lc.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, tint = lc.accentCyan, modifier = Modifier.size(18.dp))
                                Text(tr("Importuj z adresu URL", "Import from Article URL"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                            }
                            val isLargeUrlFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f
                            val urlField: @Composable (Modifier) -> Unit = { fieldMod ->
                                OutlinedTextField(
                                    value = draftUrl,
                                    onValueChange = {
                                        draftUrl = it
                                        if (fetchState.error != null) viewModel.clearArticleFetchState()
                                    },
                                    placeholder = { Text("https://example.com/article") },
                                    singleLine = true,
                                    trailingIcon = if (draftUrl.isNotEmpty()) {
                                        {
                                            IconButton(onClick = {
                                                draftUrl = ""
                                                viewModel.clearArticleFetchState()
                                            }) {
                                                Icon(Icons.Default.Close, contentDescription = tr("Wyczyść", "Clear"))
                                            }
                                        }
                                    } else null,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                                        imeAction = androidx.compose.ui.text.input.ImeAction.Go
                                    ),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                        onGo = { if (draftUrl.isNotBlank()) viewModel.fetchArticleFromUrl(draftUrl) }
                                    ),
                                    modifier = fieldMod,
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                            val fetchBtn: @Composable (Modifier) -> Unit = { btnMod ->
                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                    onClick = { viewModel.fetchArticleFromUrl(draftUrl) },
                                    enabled = draftUrl.isNotBlank(),
                                    isLoading = fetchState.isLoading,
                                    modifier = btnMod,
                                    minHeightDp = 52
                                ) {
                                    Text(tr("Pobierz", "Fetch"), fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            if (isLargeUrlFont) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    urlField(Modifier.fillMaxWidth())
                                    fetchBtn(Modifier.fillMaxWidth())
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    urlField(Modifier.weight(1f))
                                    fetchBtn(Modifier)
                                }
                            }
                            fetchState.error?.let { err ->
                                Text(err, style = MaterialTheme.typography.labelSmall, color = lc.accentRoseText)
                            }
                        }
                    }

                    // Paste Article Text
                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.card),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, lc.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, tint = lc.accentPurple, modifier = Modifier.size(18.dp))
                                    Text(
                                        tr("Wklej angielski artykuł", "Paste English Article"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }
                                            ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        if (clip.isNotBlank()) draftText = clip
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(tr("Schowek", "Clipboard"), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { draftText = it },
                                placeholder = { Text(tr("Wklej tekst z artykułu prasowego, eseju lub książki...", "Paste text from a news article, essay, or book...")) },
                                minLines = 6,
                                maxLines = 12,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            GradientPillButton(
                                text = tr("Analizuj słownictwo ${activeBand.badge}", "Analyze ${activeBand.badge} Vocabulary"),
                                enabled = draftText.trim().length >= 20,
                                onClick = {
                                    activeText = draftText.trim()
                                    activeArticleSource = ""
                                    activeArticleUrl = ""
                                    if (articleTitle.isBlank()) articleTitle = lang.pick("Wklejony artykuł", "Pasted Article")
                                    showInputPanel = false
                                    activeTab = 0
                                    bannerMessage = null
                                },
                                heightDp = 50
                            )
                        }
                    }

                    Surface(
                        color = lc.cardInfo,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, lc.accentCyan.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tr(
                                "Wskazówka: zaznacz dowolne słowo w Chrome, Gmailu lub PDF i kliknij „LexiFlow” w menu Androida — albo udostępnij link do artykułu prosto do Czytnika!",
                                "Tip: Select any word in Chrome, Gmail, or PDF apps and tap “LexiFlow” in Android's popup menu — or Share any article link straight to LexiFlow Reader!"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = lc.accentGreenText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            } else {
                // Active Reading View
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Discovery Summary Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryStatPill(tr("${matchedEntries.size} znaleziono", "${matchedEntries.size} found"), lc.textPrimary, lc.elevated)
                        SummaryStatPill(tr("${unseenMatched.size} nowych", "${unseenMatched.size} unseen"), lc.accentPurple, (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.22f else 0.12f))
                        SummaryStatPill(tr("${learningMatched.size} w nauce", "${learningMatched.size} learning"), if (LexiTheme.isApple) AppleSystemColors.orangeTint() else lc.accentGold, (if (LexiTheme.isApple) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = 0.16f))
                        SummaryStatPill(tr("${knownMatched.size} znanych", "${knownMatched.size} known"), if (LexiTheme.isApple) AppleSystemColors.greenTint() else lc.accentCyan, (if (LexiTheme.isApple) AppleSystemColors.greenTint() else BrandCyan).copy(alpha = 0.16f))
                    }

                    if (unseenMatched.isNotEmpty()) {
                        com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                            onClick = {
                                viewModel.addAllArticleMatchesToSrs(
                                    matches = analysis?.matches.orEmpty(),
                                    sentenceByWordId = analysis?.sentenceByWordId.orEmpty()
                                ) { count ->
                                    val wPl = com.engapp.lexiflow.ui.i18n.plPlural(count, "nowe słowo", "nowe słowa", "nowych słów")
                                    val wEn = if (count == 1) "unseen word" else "unseen words"
                                    bannerMessage = lang.pick(
                                        "Dodano $count $wPl do SRS z kontekstem z artykułu!",
                                        "Added $count $wEn to SRS with article context!"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minHeightDp = 48
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Dodaj wszystkie nowe (${unseenMatched.size}) do SRS", "Add All Unseen (${unseenMatched.size}) to SRS"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    bannerMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelMedium, color = lc.accentCyan, fontWeight = FontWeight.SemiBold)
                    }

                    val segDensity = androidx.compose.ui.platform.LocalDensity.current
                    val cappedSegDensity = remember(segDensity.density, segDensity.fontScale) {
                        androidx.compose.ui.unit.Density(segDensity.density, segDensity.fontScale.coerceAtMost(1.15f))
                    }
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides cappedSegDensity
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                icon = {}
                            ) { Text(tr("Czytaj artykuł", "Read Article"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            SegmentedButton(
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                icon = {}
                            ) { Text(tr("Wykryte (${matchedEntries.size})", "Detected (${matchedEntries.size})"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }

                    if (activeTab == 0) {
                        // UK Paragraph Narrator Control Strip
                        if (paragraphs.isNotEmpty()) {
                            val speedLabel = when {
                                audioState.speed <= 0.88f -> "0.85×"
                                audioState.speed >= 1.12f -> "1.15×"
                                else -> "1.0×"
                            }
                            val nextSpeed = when {
                                audioState.speed <= 0.88f -> 1.0f
                                audioState.speed >= 1.12f -> 0.85f
                                else -> 1.15f
                            }
                            val narratorAccent = if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan
                            Surface(
                                color = if (audioState.isPlaying) narratorAccent.copy(alpha = if (lc.isDark) 0.16f else 0.10f) else lc.card,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (audioState.isPlaying) narratorAccent.copy(alpha = 0.55f) else lc.border
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (audioState.isPlaying) {
                                        Icon(Icons.Default.Headphones, contentDescription = null, tint = lc.accentCyan, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = tr(
                                                "Akapit ${audioState.activeParagraphIndex + 1} / ${paragraphs.size}",
                                                "Paragraph ${audioState.activeParagraphIndex + 1} / ${paragraphs.size}"
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = lc.accentCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                val prev = (audioState.activeParagraphIndex - 1).coerceAtLeast(0)
                                                viewModel.startArticleNarration(paragraphs, prev)
                                            },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.Default.SkipPrevious, contentDescription = tr("Poprzedni akapit", "Previous"), tint = lc.textPrimary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { viewModel.stopArticleNarration() },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.Default.Stop, contentDescription = tr("Zatrzymaj", "Stop"), tint = if (LexiTheme.isApple) AppleSystemColors.redTint() else com.engapp.lexiflow.ui.theme.RoseError, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                val next = (audioState.activeParagraphIndex + 1).coerceAtMost(paragraphs.lastIndex)
                                                viewModel.startArticleNarration(paragraphs, next)
                                            },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.Default.SkipNext, contentDescription = tr("Następny akapit", "Next"), tint = lc.textPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { viewModel.startArticleNarration(paragraphs, 0) }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.Headphones, contentDescription = null, tint = lc.accentCyan, modifier = Modifier.size(18.dp))
                                            val ac = if (isUsAccent) "US" else "UK"
                                            val paraWordPl = com.engapp.lexiflow.ui.i18n.plPlural(paragraphs.size, "akapit", "akapity", "akapitów")
                                            val paraWordEn = if (paragraphs.size == 1) "paragraph" else "paragraphs"
                                            Text(
                                                text = tr(
                                                    "Czytaj artykuł na głos ($ac) • ${paragraphs.size} $paraWordPl",
                                                    "Read article aloud ($ac) • ${paragraphs.size} $paraWordEn"
                                                ),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = lc.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { viewModel.setArticleNarrationSpeed(paragraphs, nextSpeed) },
                                        color = lc.elevated,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = speedLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = lc.accentPurple,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val readerListState = androidx.compose.foundation.lazy.rememberLazyListState()
                        LaunchedEffect(audioState.isPlaying, audioState.activeParagraphIndex) {
                            if (audioState.isPlaying && audioState.activeParagraphIndex in paragraphs.indices) {
                                readerListState.animateScrollToItem(audioState.activeParagraphIndex + 1)
                            }
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = lc.card),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, lc.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(bottom = 12.dp)
                        ) {
                            LazyColumn(
                                state = readerListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "reader_tip") {
                                    Text(
                                        text = tr(
                                            "Dotknij podświetlonego słowa ${activeBand.badge} (lub dowolnego nieznanego słowa), aby sprawdzić i zapisać z kontekstem.",
                                            "Tap any highlighted ${activeBand.badge} word (or any unknown word) to inspect & save with context."
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = lc.textMuted
                                    )
                                }
                                itemsIndexed(paragraphs, key = { idx, _ -> "p_$idx" }) { paraIdx, paraText ->
                                    val isReadingThis = audioState.isPlaying && audioState.activeParagraphIndex == paraIdx
                                    val paraSpans = paragraphSpans.getOrNull(paraIdx)
                                        ?: listOf(com.engapp.lexiflow.domain.ArticleTokenSpan(0, paraText.length, paraText, null))
                                    val paraAccent = if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan
                                    Surface(
                                        color = if (isReadingThis) paraAccent.copy(alpha = if (lc.isDark) 0.14f else 0.08f) else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp),
                                        border = if (isReadingThis) BorderStroke(1.dp, paraAccent.copy(alpha = 0.55f)) else null,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = if (isReadingThis) 10.dp else 4.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            val isAppleReader = LexiTheme.isApple
                                            val isNeonReaderDark = isAppleReader && LexiTheme.isAppleNeon && lc.isDark
                                            val knownFg = if (isNeonReaderDark) lc.accentGreenText else lc.accentCyan
                                            val toLearnFg = if (isNeonReaderDark) Color(0xFFFFB340) else lc.accentGold
                                            val toLearnBg = (if (isNeonReaderDark) Color(0xFFFFB340) else if (isAppleReader) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = 0.16f)
                                            val unseenBg = (if (isAppleReader) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = 0.14f)
                                            val annotated = remember(paraSpans, lc, paraIdx, paraText, knownFg, toLearnFg, toLearnBg, unseenBg) {
                                                buildAnnotatedString {
                                                    paraSpans.forEach { span ->
                                                        val match = span.match
                                                        if (match != null) {
                                                            val style = when (match.entry.knowledgeState) {
                                                                KnowledgeState.KNOWN -> SpanStyle(
                                                                    color = knownFg,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                                KnowledgeState.TO_LEARN -> SpanStyle(
                                                                    color = toLearnFg,
                                                                    fontWeight = FontWeight.Bold,
                                                                    background = toLearnBg
                                                                )
                                                                else -> SpanStyle(
                                                                    color = lc.accentPurple,
                                                                    fontWeight = FontWeight.Bold,
                                                                    background = unseenBg
                                                                )
                                                            }
                                                            val link = LinkAnnotation.Clickable(
                                                                tag = "m_${paraIdx}_${match.entry.id}_${span.start}",
                                                                styles = TextLinkStyles(style = style)
                                                            ) {
                                                                val sentence = ArticleAnalyzer.extractSentenceAt(
                                                                    paraText, span.start, span.endExclusive
                                                                )
                                                                sheetSelection = SheetSelection(
                                                                    clickedWord = span.text,
                                                                    matchedEntryId = match.entry.id,
                                                                    contextSentence = sentence
                                                                )
                                                            }
                                                            withLink(link) { append(span.text) }
                                                        } else if (span.isTappableUnknownWord) {
                                                            val link = LinkAnnotation.Clickable(
                                                                tag = "u_${paraIdx}_${span.start}",
                                                                styles = TextLinkStyles(
                                                                    style = SpanStyle(color = lc.textPrimary)
                                                                )
                                                            ) {
                                                                val sentence = ArticleAnalyzer.extractSentenceAt(
                                                                    paraText, span.start, span.endExclusive
                                                                )
                                                                viewModel.clearLookupState()
                                                                sheetSelection = SheetSelection(
                                                                    clickedWord = ArticleAnalyzer.cleanSelection(span.text),
                                                                    matchedEntryId = null,
                                                                    contextSentence = sentence
                                                                )
                                                            }
                                                            withLink(link) { append(span.text) }
                                                        } else {
                                                            append(span.text)
                                                        }
                                                    }
                                                }
                                            }
                                            Text(
                                                text = annotated,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 17.sp,
                                                    lineHeight = 29.sp
                                                ),
                                                color = lc.textPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { viewModel.startArticleNarration(paragraphs, paraIdx) },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = tr("Czytaj od tego akapitu", "Read from this paragraph"),
                                                    tint = if (isReadingThis) lc.accentCyan else lc.textMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (savedMatch != null) {
                                    item(key = "mark_read") {
                                        OutlinedButton(
                                            onClick = { viewModel.toggleArticleRead(savedMatch.id, !savedMatch.isRead) },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (savedMatch.isRead) lc.accentGreenText else lc.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                if (savedMatch.isRead) tr("Przeczytany ✓ (cofnij)", "Marked Read ✓ (undo)")
                                                else tr("Oznacz jako przeczytany", "Mark as Read"),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(matchedEntries, key = { it.id }) { entry ->
                                VocabListRow(
                                    entry = entry,
                                    onSpeak = { viewModel.speak(entry.term, entry = entry) },
                                    onSpeakSentence = { sentence -> viewModel.speak(sentence) },
                                    onToggleFavorite = { viewModel.toggleFavorite(entry.id) },
                                    onToggleKnowledge = {
                                        viewModel.setKnowledgeState(entry.id, KnowledgeState.nextCycle(entry.knowledgeState))
                                    },
                                    onClick = { onOpenWord(entry.id) },
                                    accentCode = if (isUsAccent) "US" else "UK"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet for tapped word (local C1–C2 match or unknown dictionary lookup)
    val selection = sheetSelection
    if (selection != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val matched = selection.matchedEntryId?.let { id -> allEntries.firstOrNull { it.id == id } }
        var sentenceSaved by remember(selection) { mutableStateOf(false) }
        var unknownPolish by remember(selection) { mutableStateOf("") }
        var unknownSaved by remember(selection) { mutableStateOf(false) }

        LaunchedEffect(selection.clickedWord, matched?.id) {
            if (matched == null && selection.clickedWord.isNotBlank()) {
                viewModel.lookupOnline(selection.clickedWord)
            }
        }

        ModalBottomSheet(
            onDismissRequest = { sheetSelection = null },
            sheetState = sheetState,
            containerColor = lc.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (matched != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .clip(RoundedCornerShape(16.dp))
                    ) {
                        WordIllustrationImage(entry = matched, modifier = Modifier.fillMaxSize())
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, lc.card)
                                    )
                                )
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.58f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                        ) {
                            Text(
                                "${matched.cefrLevel} • ${matched.registerTag}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            matched.term,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        KnowledgeChip(
                            state = matched.knowledgeState,
                            onClick = {
                                viewModel.setKnowledgeState(matched.id, KnowledgeState.nextCycle(matched.knowledgeState))
                            }
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeakerPill(
                            label = if (isUsAccent) "🇺🇸 US" else "🇬🇧 UK",
                            phonetic = if (isUsAccent) matched.phoneticUs.ifBlank { matched.phoneticUk } else matched.phoneticUk,
                            onClick = { viewModel.speak(matched.term, entry = matched) }
                        )
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.speak(matched.term, entry = matched, slow = true) },
                            color = (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.2f else 0.12f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.SlowMotionVideo, contentDescription = null, tint = lc.accentPurple, modifier = Modifier.size(15.dp))
                                Text("0.7×", style = MaterialTheme.typography.labelMedium, color = lc.accentPurple)
                            }
                        }
                    }

                    Text(matched.definitionEn, style = MaterialTheme.typography.bodyLarge, color = lc.textPrimary)
                    Text(matched.translationPl, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.accentViolet)

                    if (matched.polishTrap.isNotBlank()) {
                        Surface(
                            color = (if (LexiTheme.isApple) AppleSystemColors.orangeTint() else BrandGold).copy(alpha = if (lc.isDark) 0.14f else 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.4f))
                        ) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = lc.accentGold, modifier = Modifier.size(16.dp))
                                Text(matched.polishTrap, style = MaterialTheme.typography.labelSmall, color = lc.accentGoldText)
                            }
                        }
                    }

                    val collocs = remember(matched.collocationsJson) { matched.collocations().take(3) }
                    if (collocs.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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

                    // Context sentence from this article
                    if (selection.contextSentence.isNotBlank()) {
                        Surface(
                            color = lc.elevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tr("Z TEGO ARTYKUŁU", "FROM THIS ARTICLE"), style = MaterialTheme.typography.labelSmall, color = lc.accentCyan, fontWeight = FontWeight.Bold)
                                Text(
                                    "“${selection.contextSentence}”",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                    color = lc.textSecondary
                                )
                                OutlinedButton(
                                    onClick = {
                                        viewModel.appendArticleSentenceToWord(matched.id, selection.contextSentence) { saved ->
                                            if (saved) sentenceSaved = true
                                        }
                                    },
                                    enabled = !sentenceSaved,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (sentenceSaved) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (sentenceSaved) tr("Zdanie zapisane!", "Sentence Saved!") else tr("Zapisz zdanie do słowa", "Save Sentence to Word"))
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (LexiTheme.isApple) {
                            com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                onClick = { viewModel.setKnowledgeState(matched.id, KnowledgeState.TO_LEARN) },
                                modifier = Modifier.weight(1f),
                                minHeightDp = 48
                            ) {
                                Text(if (matched.knowledgeState == KnowledgeState.TO_LEARN) tr("W SRS ✓", "In SRS ✓") else tr("Dodaj do SRS", "Add to SRS"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            Button(
                                onClick = { viewModel.setKnowledgeState(matched.id, KnowledgeState.TO_LEARN) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPurple, contentColor = Color.White)
                            ) {
                                Text(if (matched.knowledgeState == KnowledgeState.TO_LEARN) tr("W SRS ✓", "In SRS ✓") else tr("Dodaj do SRS", "Add to SRS"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Button(
                            onClick = { viewModel.setKnowledgeState(matched.id, KnowledgeState.KNOWN) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (LexiTheme.isApple) AppleSystemColors.GreenFill else Color(0xFF0E7490),
                                contentColor = Color.White
                            )
                        ) {
                            Text(if (matched.knowledgeState == KnowledgeState.KNOWN) tr("Znam ✓", "Known ✓") else tr("Już znam", "Already Knew"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val id = matched.id
                            sheetSelection = null
                            onOpenWord(id)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(tr("Otwórz pełną kartę słowa", "Open Full Word Card"))
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                } else {
                    // Unknown non-catalog word lookup + save with article sentence
                    Text(selection.clickedWord, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                    if (selection.contextSentence.isNotBlank()) {
                        Surface(
                            color = lc.elevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(tr("Z TEGO ARTYKUŁU", "FROM THIS ARTICLE"), style = MaterialTheme.typography.labelSmall, color = lc.accentCyan, fontWeight = FontWeight.Bold)
                                Text(
                                    "“${selection.contextSentence}”",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                    color = lc.textSecondary
                                )
                            }
                        }
                    }
                    if (lookupState.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = lc.accentCyan)
                            Text(tr("Wyszukiwanie online...", "Looking up online..."), color = lc.textMuted)
                        }
                    }
                    lookupState.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = lc.accentGold) }

                    lookupState.aiResult?.let { ai ->
                        val aiPhon = if (isUsAccent) ai.phoneticUs.ifBlank { ai.phoneticUk } else ai.phoneticUk
                        Text("${ai.partOfSpeech} • ${ai.cefrLevel} • $aiPhon", style = MaterialTheme.typography.labelMedium, color = lc.accentCyan)
                        Text(ai.definitionEn, style = MaterialTheme.typography.bodyLarge, color = lc.textPrimary)
                        Text(ai.translationPl, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.accentViolet)
                        GradientPillButton(
                            text = if (unknownSaved) tr("Zapisano w SRS ✓", "Saved to SRS ✓") else tr("Zapisz wpis AI + zdanie", "Save AI Entry + Sentence"),
                            enabled = !unknownSaved,
                            onClick = {
                                viewModel.saveAiEnrichment(
                                    ai,
                                    extraExample = ExampleSentence("Article", selection.contextSentence)
                                ) { unknownSaved = true }
                            },
                            heightDp = 48
                        )
                    } ?: lookupState.dictResult?.let { dict ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpeakerPill(
                                label = if (isUsAccent) "🇺🇸 US" else "🇬🇧 UK",
                                phonetic = dict.phonetic,
                                onClick = { viewModel.speak(dict.term) }
                            )
                            Text(dict.partOfSpeech, style = MaterialTheme.typography.labelMedium, color = lc.accentCyan)
                        }
                        Text(dict.definitionEn, style = MaterialTheme.typography.bodyLarge, color = lc.textPrimary)
                        OutlinedTextField(
                            value = unknownPolish,
                            onValueChange = { unknownPolish = it },
                            label = { Text(tr("Polskie tłumaczenie (opcjonalnie)", "Polish translation (optional)")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { viewModel.enrichWithAi(selection.clickedWord) },
                                modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tr("Wpis AI", "AI Entry"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (LexiTheme.isApple && !unknownSaved) {
                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                    onClick = {
                                        viewModel.saveCustomWordWithArticleContext(
                                            term = dict.term,
                                            defEn = dict.definitionEn,
                                            translationPl = unknownPolish,
                                            phoneticUk = dict.phonetic,
                                            partOfSpeech = dict.partOfSpeech,
                                            audioUkUrl = dict.audioUkUrl,
                                            articleSentence = selection.contextSentence
                                        ) { unknownSaved = true }
                                    },
                                    modifier = Modifier.weight(1.2f),
                                    minHeightDp = 48
                                ) {
                                    Text(tr("Zapisz do SRS", "Save to SRS"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Button(
                                    enabled = !unknownSaved,
                                    onClick = {
                                        viewModel.saveCustomWordWithArticleContext(
                                            term = dict.term,
                                            defEn = dict.definitionEn,
                                            translationPl = unknownPolish,
                                            phoneticUk = dict.phonetic,
                                            partOfSpeech = dict.partOfSpeech,
                                            audioUkUrl = dict.audioUkUrl,
                                            articleSentence = selection.contextSentence
                                        ) { unknownSaved = true }
                                    },
                                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(if (LexiTheme.isApple) 999.dp else 12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (unknownSaved) {
                                            if (LexiTheme.isApple) AppleSystemColors.GreenFill else Color(0xFF0E7490)
                                        } else {
                                            BrandPurple
                                        },
                                        contentColor = Color.White,
                                        disabledContainerColor = if (LexiTheme.isApple) AppleSystemColors.GreenFill.copy(alpha = 0.22f) else Color(0xFF0E7490).copy(alpha = 0.24f),
                                        disabledContentColor = if (LexiTheme.isApple) AppleSystemColors.greenTint() else lc.accentCyan
                                    )
                                ) {
                                    Text(if (unknownSaved) tr("Zapisano ✓", "Saved ✓") else tr("Zapisz do SRS", "Save to SRS"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } ?: if (!lookupState.isLoading) {
                        OutlinedTextField(
                            value = unknownPolish,
                            onValueChange = { unknownPolish = it },
                            label = { Text(tr("Polskie tłumaczenie / notatka", "Polish translation / note")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                    enabled = !unknownSaved,
                                    onClick = {
                                        viewModel.saveCustomWordWithArticleContext(
                                            term = selection.clickedWord,
                                            defEn = lang.pick("Zapisano z Czytnika artykułów.", "Saved from Article Reader."),
                                            translationPl = unknownPolish,
                                            phoneticUk = "",
                                            partOfSpeech = "word",
                                            audioUkUrl = "",
                                            articleSentence = selection.contextSentence
                                        ) { unknownSaved = true }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    minHeightDp = 48
                                ) {
                                    Text(if (unknownSaved) tr("Zapisano ✓", "Saved ✓") else tr("Szybki zapis", "Quick Save"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.enrichWithAi(selection.clickedWord) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(tr("Wpis AI", "AI Entry"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { viewModel.enrichWithAi(selection.clickedWord) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(tr("Wpis AI", "AI Entry"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                    enabled = !unknownSaved,
                                    onClick = {
                                        viewModel.saveCustomWordWithArticleContext(
                                            term = selection.clickedWord,
                                            defEn = lang.pick("Zapisano z Czytnika artykułów.", "Saved from Article Reader."),
                                            translationPl = unknownPolish,
                                            phoneticUk = "",
                                            partOfSpeech = "word",
                                            audioUkUrl = "",
                                            articleSentence = selection.contextSentence
                                        ) { unknownSaved = true }
                                    },
                                    modifier = Modifier.weight(1.2f),
                                    minHeightDp = 48
                                ) {
                                    Text(if (unknownSaved) tr("Zapisano ✓", "Saved ✓") else tr("Szybki zapis", "Quick Save"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    } else Unit
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun SummaryStatPill(text: String, textColor: Color, bgColor: Color) {
    Surface(color = bgColor, shape = RoundedCornerShape(999.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
