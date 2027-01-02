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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.PracticeMode
import com.engapp.lexiflow.domain.ProgressAnalytics
import com.engapp.lexiflow.domain.ReviewDeckType
import com.engapp.lexiflow.domain.ReviewPlanner
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleChevronRow
import com.engapp.lexiflow.ui.components.AppleInsetDivider
import com.engapp.lexiflow.ui.components.AppleInsetGroupCard
import com.engapp.lexiflow.ui.components.AppleLargeHeader
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.LearningAnalyticsCard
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
import java.time.LocalDate

private enum class QueueFilter(val labelPl: String, val labelEn: String) {
    DUE("Do powtórki", "Due now"),
    LEECHES("Trudne", "Tough"),
    UPCOMING("Nadchodzące", "Upcoming");

    fun label(lang: com.engapp.lexiflow.ui.i18n.AppLang): String = lang.pick(labelPl, labelEn)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewsHubScreen(
    viewModel: LexiViewModel,
    onStartSrs: (modeKey: String, deckKey: String, limit: Int, trackId: String) -> Unit,
    onOpenWord: (Long) -> Unit,
    onOpenCommute: () -> Unit,
    onOpenIdioms: () -> Unit,
    onOpenPhrasals: () -> Unit = {},
    onOpenWriting: () -> Unit = {},
    onOpenRoleplay: () -> Unit = {},
    onOpenQuizArena: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val allEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val globalEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val tracksRaw by viewModel.activeTracksWithProgress.collectAsStateWithLifecycle()
    val studyLogs by viewModel.studyLogs.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current
    val lc = LexiTheme.colors

    val tracks = remember(tracksRaw, settings.profile.focusTrackIds) {
        ProfileCatalog.prioritizeTracks(tracksRaw, settings.profile.focusTrackIds)
    }

    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val nowMillis = remember(allEntries.size, stats.todayReviews, stats.dueNow, resumeTick) {
        System.currentTimeMillis()
    }
    val todayEpoch = remember(nowMillis) { LocalDate.now().toEpochDay() }

    val overview = remember(allEntries, studyLogs, nowMillis, todayEpoch, lang) {
        ReviewPlanner.buildOverview(allEntries, studyLogs, nowMillis, todayEpoch, lang)
    }
    val idiomsOnlyCount = remember(allEntries) {
        allEntries.count { it.entryType == com.engapp.lexiflow.data.local.EntryType.IDIOM }
    }
    val phrasalsOnlyCount = remember(allEntries) {
        allEntries.count { it.entryType == com.engapp.lexiflow.data.local.EntryType.PHRASAL_VERB }
    }
    val idiomsTotal = idiomsOnlyCount + phrasalsOnlyCount
    val analytics by androidx.compose.runtime.produceState<com.engapp.lexiflow.domain.LearningAnalyticsSummary?>(
        initialValue = null,
        globalEntries, studyLogs, todayEpoch, activeBand
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            ProgressAnalytics.compute(globalEntries, studyLogs, todayEpoch, activeBand = activeBand)
        }
    }

    var selectedMode by androidx.compose.runtime.saveable.rememberSaveable(
        inputs = arrayOf(settings.profile.preferredPracticeMode),
        stateSaver = androidx.compose.runtime.saveable.Saver(
            save = { it.name },
            restore = { PracticeMode.fromKey(it) }
        )
    ) {
        mutableStateOf(PracticeMode.fromKey(settings.profile.preferredPracticeMode))
    }
    var selectedLimit by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(20) }
    var queueFilter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(QueueFilter.DUE) }

    val queueItems = remember(allEntries, queueFilter, nowMillis) {
        when (queueFilter) {
            QueueFilter.DUE -> allEntries
                .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt <= nowMillis }
                .sortedWith(compareByDescending<VocabEntryEntity> { it.srsLapses }.thenBy { it.srsNextReviewAt })
            QueueFilter.LEECHES -> allEntries
                .filter { ReviewPlanner.isLeech(it) }
                .sortedWith(compareByDescending<VocabEntryEntity> { it.srsLapses }.thenBy { it.srsEaseFactor })
            QueueFilter.UPCOMING -> allEntries
                .filter { it.knowledgeState == KnowledgeState.TO_LEARN && it.srsNextReviewAt > nowMillis }
                .sortedBy { it.srsNextReviewAt }
        }.take(30)
    }

    val total7dReviews = remember(overview.activity7Days) {
        overview.activity7Days.sumOf { it.reviewsDone }
    }

    val isApple = LexiTheme.isApple
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(lc.bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (isApple) 0.dp else 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isApple) {
            item {
                AppleLargeHeader(
                    title = tr("Powtórki", "Reviews"),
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
        // 1. Hero Powtórki SRS Card
        item {
            val heroBody: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (!isApple) {
                                Text(
                                    text = tr("Centrum Powtórek SRS", "SRS Review Center"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = lc.accentPurple
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                            Text(
                                text = if (overview.dueNowCount > 0) tr("${overview.dueNowCount} do powtórki", "${overview.dueNowCount} due now")
                                else tr("Wszystko zrobione ✓", "All caught up ✓"),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary
                            )
                        }
                        val statusColor = when {
                            overview.dueNowCount > 0 && isApple -> AppleSystemColors.blueTint()
                            overview.dueNowCount > 0 -> BrandPurple
                            isApple -> AppleSystemColors.greenTint()
                            else -> KnownGreen
                        }
                        Surface(
                            color = statusColor.copy(alpha = if (lc.isDark) 0.18f else 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = if (isApple) null else BorderStroke(1.dp, statusColor)
                        ) {
                            Icon(
                                imageVector = if (overview.dueNowCount > 0) Icons.Default.Replay else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.padding(10.dp).size(24.dp)
                            )
                        }
                    }

                    // 4 compact stat pills (2×2 grid at high font scales for zero truncation)
                    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f
                    if (isLargeFont) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReviewStatMini(tr("Zaległe", "Due"), overview.dueNowCount.toString(), if (isApple) AppleSystemColors.blueTint() else lc.accentPurple, Modifier.weight(1f))
                                ReviewStatMini(tr("W nauce", "Learning"), overview.learningCount.toString(), if (isApple) AppleSystemColors.indigoTint() else lc.accentCyan, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReviewStatMini(tr("Trudne", "Tough"), overview.leechCount.toString(), if (isApple) AppleSystemColors.redTint() else lc.accentRoseText, Modifier.weight(1f))
                                ReviewStatMini(tr("Znam", "Mastered"), overview.masteredCount.toString(), if (isApple) AppleSystemColors.greenTint() else lc.accentGreenText, Modifier.weight(1f))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReviewStatMini(tr("Zaległe", "Due"), overview.dueNowCount.toString(), if (isApple) AppleSystemColors.blueTint() else lc.accentPurple, Modifier.weight(1f))
                            ReviewStatMini(tr("W nauce", "Learning"), overview.learningCount.toString(), if (isApple) AppleSystemColors.indigoTint() else lc.accentCyan, Modifier.weight(1f))
                            ReviewStatMini(tr("Trudne", "Tough"), overview.leechCount.toString(), if (isApple) AppleSystemColors.redTint() else lc.accentRoseText, Modifier.weight(1f))
                            ReviewStatMini(tr("Znam", "Mastered"), overview.masteredCount.toString(), if (isApple) AppleSystemColors.greenTint() else lc.accentGreenText, Modifier.weight(1f))
                        }
                    }

                    // Today's goal progress
                    val goalFrac = if (stats.dailyPointGoal > 0) {
                        (stats.todayPoints.toFloat() / stats.dailyPointGoal).coerceIn(0f, 1f)
                    } else 0f
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { goalFrac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isApple) 6.dp else 8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (isApple) AppleSystemColors.blueTint() else BrandCyan,
                            trackColor = lc.elevated
                        )
                        Text(
                            text = tr(
                                "${stats.todayReviews} powt. · ${stats.todayPoints}/${stats.dailyPointGoal} pkt · ${stats.streakDays} d",
                                "${stats.todayReviews} rev · ${stats.todayPoints}/${stats.dailyPointGoal} pts · ${stats.streakDays}d"
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = lc.textSecondary
                        )
                    }

                    // Mode selector chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PracticeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.label(lang), maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Session size selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isApple) {
                            Text(
                                text = tr("Długość serii:", "Session size:"),
                                style = MaterialTheme.typography.labelSmall,
                                color = lc.textMuted
                            )
                        }
                        listOf(10, 20, 30).forEach { lim ->
                            FilterChip(
                                selected = selectedLimit == lim,
                                onClick = { selectedLimit = lim },
                                label = { Text("$lim", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    GradientPillButton(
                        text = if (overview.dueNowCount > 0) tr("Rozpocznij (${minOf(selectedLimit, overview.dueNowCount)})", "Start (${minOf(selectedLimit, overview.dueNowCount)})")
                        else tr("Ćwicz z wyprzedzeniem", "Review ahead"),
                        onClick = {
                            val deck = if (overview.dueNowCount > 0) ReviewDeckType.DUE_NOW.key else ReviewDeckType.AHEAD_7D.key
                            onStartSrs(selectedMode.name, deck, selectedLimit, "")
                        },
                        heightDp = 50
                    )
                }
            }
            if (isApple) {
                AppleCard(cornerRadiusDp = 22) { heroBody() }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (lc.isDark) lc.cardTinted else lc.card),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, BrandPurple.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) { heroBody() }
            }
        }

        // 2. 7-Day SRS Forecast Chart
        item {
            val forecastBody: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Prognoza (7 dni)", "7-day forecast"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = tr("Ostatnie 7d: $total7dReviews powt.", "Past 7d: $total7dReviews done"),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    val maxForecast = overview.forecast7Days.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 104.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        overview.forecast7Days.forEach { day ->
                            val ratio = (day.count.toFloat() / maxForecast.toFloat()).coerceIn(0f, 1f)
                            val barHeight = (10f + ratio * 56f).dp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${day.count}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (day.isToday && day.count > 0) (if (isApple) AppleSystemColors.blueTint() else lc.accentPurple) else lc.textMuted,
                                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(barHeight)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                        .background(
                                            if (isApple) {
                                                val fill = when {
                                                    day.isToday && day.count > 0 -> AppleSystemColors.BlueFill
                                                    day.count > 0 -> AppleSystemColors.blueTint().copy(alpha = 0.65f)
                                                    else -> lc.elevated
                                                }
                                                Brush.verticalGradient(listOf(fill, fill))
                                            } else {
                                                when {
                                                    day.isToday && day.count > 0 -> Brush.verticalGradient(listOf(BrandPurple, BrandCyan))
                                                    day.count > 0 -> Brush.verticalGradient(listOf(BrandCyan, lc.accentCyan))
                                                    else -> Brush.verticalGradient(listOf(lc.elevated, lc.elevated))
                                                }
                                            }
                                        )
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = day.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (day.isToday) lc.textPrimary else lc.textMuted,
                                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
            if (isApple) {
                AppleCard { forecastBody() }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = lc.card),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, lc.border),
                    modifier = Modifier.fillMaxWidth()
                ) { forecastBody() }
            }
        }

        // 2b. 30-Day Heatmap, CEFR Mastery & Weakest Words
        item {
            analytics?.let { loaded ->
                LearningAnalyticsCard(
                    summary = loaded,
                    activeBand = activeBand,
                    onOpenWord = onOpenWord,
                    showWeakestWords = true
                )
            }
        }

        // 3. Smart Decks Grid (2x3)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr("Inteligentne zestawy", "Smart Decks"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = lc.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartDeckCard(
                        title = ReviewDeckType.LEECHES.title(lang),
                        subtitle = tr("Błędy i niski EF", "Lapses & low EF"),
                        badge = "${overview.leechCount}",
                        icon = Icons.Default.Warning,
                        accent = RoseError,
                        modifier = Modifier.weight(1f),
                        onClick = { onStartSrs(selectedMode.name, ReviewDeckType.LEECHES.key, selectedLimit, "") }
                    )
                    SmartDeckCard(
                        title = ReviewDeckType.QUICK_SPRINT.title(lang),
                        subtitle = tr("Szybki Smart Mix", "Quick Smart Mix"),
                        badge = "5 min",
                        icon = Icons.Default.Bolt,
                        accent = BrandGold,
                        modifier = Modifier.weight(1f),
                        onClick = { onStartSrs(PracticeMode.ADAPTIVE.name, ReviewDeckType.QUICK_SPRINT.key, 10, "") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartDeckCard(
                        title = ReviewDeckType.AHEAD_7D.title(lang),
                        subtitle = tr("Najbliższe 7 dni", "Next 7 days"),
                        badge = "${overview.ahead7dCount}",
                        icon = Icons.Default.FastForward,
                        accent = BrandCyan,
                        modifier = Modifier.weight(1f),
                        onClick = { onStartSrs(selectedMode.name, ReviewDeckType.AHEAD_7D.key, selectedLimit, "") }
                    )
                    SmartDeckCard(
                        title = ReviewDeckType.KNOWN_REFRESH.title(lang),
                        subtitle = tr("Utrwal opanowane", "Reinforce mastered"),
                        badge = "${overview.masteredCount}",
                        icon = Icons.Default.Verified,
                        accent = KnownGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onStartSrs(selectedMode.name, ReviewDeckType.KNOWN_REFRESH.key, selectedLimit, "") }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartDeckCard(
                        title = ReviewDeckType.IDIOMS_PHRASALS.title(lang),
                        subtitle = tr("Powtórka ${activeBand.badge}", "${activeBand.badge} drill"),
                        badge = "$idiomsTotal",
                        icon = Icons.Default.Forum,
                        accent = BrandPurple,
                        modifier = Modifier.weight(1f),
                        onClick = { onStartSrs(selectedMode.name, ReviewDeckType.IDIOMS_PHRASALS.key, selectedLimit, "") }
                    )
                    val isUsCommute = settings.accent.equals("US", ignoreCase = true)
                    SmartDeckCard(
                        title = tr("Tryb Audio", "Audio Commute"),
                        subtitle = if (isUsCommute) tr("Słuchanie bez rąk (US)", "Hands-free US") else tr("Słuchanie bez rąk (UK)", "Hands-free UK"),
                        badge = if (isUsCommute) "US" else "UK",
                        icon = Icons.Default.DirectionsCar,
                        accent = Color(0xFF06B6D4),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenCommute
                    )
                }
                if (isApple) {
                    AppleInsetGroupCard {
                        AppleChevronRow(
                            title = tr("Quiz Arena", "Quiz Arena"),
                            trailingText = tr("Graj", "Play"),
                            leadingIcon = Icons.Default.Bolt,
                            iconTint = AppleSystemColors.orangeTint(),
                            onClick = onOpenQuizArena
                        )
                        AppleInsetDivider(startInsetDp = 58)
                        AppleChevronRow(
                            title = tr("Idiomy", "Idioms"),
                            trailingText = "$idiomsOnlyCount",
                            leadingIcon = Icons.Default.Forum,
                            iconTint = AppleSystemColors.indigoTint(),
                            onClick = onOpenIdioms
                        )
                        AppleInsetDivider(startInsetDp = 58)
                        AppleChevronRow(
                            title = "Phrasal Verbs",
                            trailingText = "$phrasalsOnlyCount",
                            leadingIcon = Icons.Default.Forum,
                            iconTint = AppleSystemColors.greenTint(),
                            onClick = onOpenPhrasals
                        )
                        AppleInsetDivider(startInsetDp = 58)
                        AppleChevronRow(
                            title = tr("Laboratorium pisania", "Writing Lab"),
                            trailingText = tr("Otwórz", "Open"),
                            leadingIcon = Icons.Default.EditNote,
                            iconTint = AppleSystemColors.blueTint(),
                            onClick = onOpenWriting
                        )
                        AppleInsetDivider(startInsetDp = 58)
                        AppleChevronRow(
                            title = "AI Roleplay",
                            trailingText = tr("4 tury", "4 turns"),
                            leadingIcon = Icons.Default.Forum,
                            iconTint = AppleSystemColors.orangeTint(),
                            onClick = onOpenRoleplay
                        )
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenQuizArena),
                        color = lc.cardTinted,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrandPurple.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr(
                                    "Centrum Quizów — Blitz 60s, Grafiki 3D, Pary, ${when (activeBand) { com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> "B2"; com.engapp.lexiflow.data.local.LevelBand.ALL -> "B2–C2"; com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> "CPE" }}",
                                    "Quiz Arena — 60s Blitz, 3D Art, Pairs, ${when (activeBand) { com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> "B2"; com.engapp.lexiflow.data.local.LevelBand.ALL -> "B2–C2"; com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> "CPE" }}"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                tr("Graj →", "Play →"),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.accentGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenIdioms),
                        color = lc.card,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, lc.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr("Idiomy ($idiomsOnlyCount)", "Idioms ($idiomsOnlyCount)"),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.textSecondary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                tr("Otwórz →", "Open →"),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.accentCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenPhrasals),
                        color = lc.card,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, lc.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Phrasal Verbs ($phrasalsOnlyCount)",
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.textSecondary,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                tr("Otwórz →", "Open →"),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.accentCyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenWriting),
                            color = lc.card,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, lc.border)
                        ) {
                            Text(
                                tr("Pisanie (Writing) →", "Writing Lab →"),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.accentPurple,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenRoleplay),
                            color = lc.card,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, lc.border)
                        ) {
                            Text(
                                "AI Roleplay →",
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.accentCyan,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Track Review Chips
        if (tracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr("Powtórka ze ścieżki", "Review by track"),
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
                        tracks.forEach { twp ->
                            Surface(
                                modifier = Modifier.clickable {
                                    onStartSrs(selectedMode.name, ReviewDeckType.DUE_NOW.key, selectedLimit, twp.track.id)
                                },
                                color = lc.card,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, lc.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = twp.track.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = lc.textPrimary,
                                        maxLines = 1
                                    )
                                    Surface(
                                        color = if (twp.learningCount > 0) (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.25f else 0.14f) else lc.elevated,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${twp.learningCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (twp.learningCount > 0) lc.accentPurple else lc.textMuted,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Interactive Queue Filter Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr("Kolejka powtórek", "Review queue"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = lc.textPrimary
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = queueFilter == QueueFilter.DUE,
                        onClick = { queueFilter = QueueFilter.DUE },
                        label = { Text("${QueueFilter.DUE.label(lang)} (${overview.dueNowCount})", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = queueFilter == QueueFilter.LEECHES,
                        onClick = { queueFilter = QueueFilter.LEECHES },
                        label = { Text("${QueueFilter.LEECHES.label(lang)} (${overview.leechCount})", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = queueFilter == QueueFilter.UPCOMING,
                        onClick = { queueFilter = QueueFilter.UPCOMING },
                        label = { Text("${QueueFilter.UPCOMING.label(lang)} (${overview.upcomingCount})", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (queueItems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = lc.card),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, lc.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when (queueFilter) {
                            QueueFilter.DUE -> tr("Brak zaległych kart.", "No cards due.")
                            QueueFilter.LEECHES -> tr("Brak trudnych słów.", "No tough words.")
                            QueueFilter.UPCOMING -> tr("Brak zaplanowanych powtórek.", "No upcoming reviews.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = lc.textMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(queueItems, key = { it.id }) { entry ->
                val strength = ReviewPlanner.computeMemoryStrength(entry, nowMillis)
                val isDue = entry.knowledgeState == KnowledgeState.TO_LEARN && entry.srsNextReviewAt <= nowMillis
                ReviewQueueRow(
                    entry = entry,
                    strength = strength,
                    dueLabel = SrsScheduler.formatDueLabel(entry.srsNextReviewAt, nowMillis, lang),
                    isDue = isDue,
                    onClick = { onOpenWord(entry.id) },
                    onPullToToday = { viewModel.rescheduleWordDueNow(entry.id) }
                )
            }
        }
        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun ReviewStatMini(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    Surface(
        color = if (isApple) lc.elevated.copy(alpha = if (lc.isDark) 0.72f else 0.65f) else lc.pillDark,
        shape = RoundedCornerShape(12.dp),
        border = if (isApple) null else BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = lc.textMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SmartDeckCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val displayAccent = if (isApple) {
        when (accent) {
            BrandGold -> AppleSystemColors.orangeTint()
            KnownGreen -> AppleSystemColors.greenTint()
            BrandCyan, Color(0xFF06B6D4) -> AppleSystemColors.blueTint()
            RoseError -> AppleSystemColors.redTint()
            BrandPurple -> AppleSystemColors.indigoTint()
            else -> accent
        }
    } else {
        when (accent) {
            BrandGold -> lc.accentGoldText
            KnownGreen, BrandCyan, Color(0xFF06B6D4) -> lc.accentCyan
            RoseError -> lc.accentRoseText
            BrandPurple -> lc.accentPurple
            else -> accent
        }
    }
    val deckContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = displayAccent.copy(alpha = if (lc.isDark) 0.18f else 0.12f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = displayAccent,
                        modifier = Modifier.padding(7.dp).size(18.dp)
                    )
                }
                Surface(
                    color = if (isApple) lc.elevated else lc.pillDark,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = displayAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = lc.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isApple) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = lc.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
    if (isApple) {
        AppleCard(modifier = modifier, cornerRadiusDp = 16, onClick = onClick) { deckContent() }
    } else {
        Card(
            modifier = modifier.clickable(onClick = onClick),
            colors = CardDefaults.cardColors(containerColor = lc.card),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, displayAccent.copy(alpha = 0.35f))
        ) { deckContent() }
    }
}

@Composable
private fun ReviewQueueRow(
    entry: VocabEntryEntity,
    strength: Int,
    dueLabel: String,
    isDue: Boolean,
    onClick: () -> Unit,
    onPullToToday: () -> Unit
) {
    val lc = LexiTheme.colors
    val barColor = when {
        strength >= 75 -> if (LexiTheme.isApple) AppleSystemColors.greenTint() else lc.accentGreenText
        strength >= 45 -> if (LexiTheme.isApple) AppleSystemColors.blueTint() else lc.accentCyan
        strength >= 25 -> if (LexiTheme.isApple) AppleSystemColors.orangeTint() else lc.accentGold
        else -> lc.accentRoseText
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = lc.card),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, lc.border)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WordIllustrationImage(
                entry = entry,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.term,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = lc.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.srsLapses > 0) {
                        val errCol = lc.accentRoseText
                        Surface(
                            color = errCol.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = tr("${entry.srsLapses}× błąd", "${entry.srsLapses}× lapse"),
                                style = MaterialTheme.typography.labelSmall,
                                color = errCol,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = entry.translationPl,
                    style = MaterialTheme.typography.bodySmall,
                    color = lc.accentViolet,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { (strength / 100f).coerceIn(0.02f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = barColor,
                        trackColor = lc.elevated
                    )
                    Text(
                        text = "$strength%",
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = if (isDue) (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.22f else 0.12f) else lc.elevated,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isDue) Icons.Default.Replay else Icons.Default.Schedule,
                            contentDescription = null,
                            tint = if (isDue) lc.accentPurple else lc.textMuted,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = if (isDue) tr("Dziś", "Now") else dueLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDue) lc.accentPurple else lc.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (!isDue) {
                    val pullCol = if (LexiTheme.isApple) AppleSystemColors.blueTint() else lc.accentCyan
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onPullToToday),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = pullCol.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, pullCol.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = tr("Teraz", "Pull"),
                                style = MaterialTheme.typography.labelSmall,
                                color = pullCol,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
