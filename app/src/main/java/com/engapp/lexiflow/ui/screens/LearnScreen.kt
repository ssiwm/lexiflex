package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.hasUniqueArt
import com.engapp.lexiflow.domain.ProAccessState
import com.engapp.lexiflow.domain.TrialAndProPolicy
import com.engapp.lexiflow.ui.components.AppleActivityRingsCard
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleChevronRow
import com.engapp.lexiflow.ui.components.AppleInsetDivider
import com.engapp.lexiflow.ui.components.AppleInsetGroupCard
import com.engapp.lexiflow.ui.components.AppleLargeHeader
import com.engapp.lexiflow.ui.components.ApplePillChip
import com.engapp.lexiflow.ui.components.AppleSectionHeader
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.CappedFontScale
import com.engapp.lexiflow.ui.components.DiamondPointsBadge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.HighlightedContextSentence
import com.engapp.lexiflow.ui.components.ProfileAvatar
import com.engapp.lexiflow.ui.components.SpeakerPill
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.components.bounceClick
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.plPlural
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnScreen(
    viewModel: LexiViewModel,
    onStartSrs: (String) -> Unit,
    onStartTriage: (Long?) -> Unit,
    onOpenWord: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenTrack: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenArtStudio: () -> Unit,
    onOpenReader: () -> Unit,
    onOpenCommute: () -> Unit,
    onOpenPolishTraps: () -> Unit,
    onOpenRoleplay: () -> Unit,
    onOpenReviews: () -> Unit,
    onOpenPhrasals: () -> Unit = {},
    onOpenWriting: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenQuizArena: () -> Unit,
    onOpenDailyChallenge: () -> Unit = onOpenQuizArena,
    onOpenProUnlock: () -> Unit = {}
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val proAccessState by viewModel.proAccessState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val entries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val tracksRaw by viewModel.activeTracksWithProgress.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val commuteState by viewModel.commuteState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current
    val lc = LexiTheme.colors

    val tracks = remember(tracksRaw, settings.profile.focusTrackIds) {
        ProfileCatalog.prioritizeTracks(tracksRaw, settings.profile.focusTrackIds)
    }
    val levelBadge = remember(activeBand) { activeBand.badge }

    val uncoveredCount = stats.known + stats.toLearn
    val knownFrac = if (stats.total > 0) stats.known.toFloat() / stats.total else 0f
    val startedFrac = if (stats.total > 0) stats.toLearn.toFloat() / stats.total else 0f
    val uniqueArtCount = remember(entries) { entries.count { it.hasUniqueArt() } }

    // Order preview cards by frequencyRank ASC, prioritizing unseen entries with unique 1:1 3D art
    val previewWords = remember(entries, activeBand) {
        val ranked = entries.sortedWith(compareBy<com.engapp.lexiflow.data.local.VocabEntryEntity> { it.frequencyRank }.thenBy { it.id })
        if (activeBand == com.engapp.lexiflow.data.local.LevelBand.ALL) {
            val bUnseen = ranked.filter { it.cefrLevel.contains("B", ignoreCase = true) && it.knowledgeState == KnowledgeState.UNSEEN }
            val bAny = ranked.filter { it.cefrLevel.contains("B", ignoreCase = true) }
            val cUnseenArt = ranked.filter { it.cefrLevel.contains("C", ignoreCase = true) && it.knowledgeState == KnowledgeState.UNSEEN && it.hasUniqueArt() }
            val cArt = ranked.filter { it.cefrLevel.contains("C", ignoreCase = true) && it.hasUniqueArt() }
            val bPick = (bUnseen + bAny).distinctBy { it.id }
            val cPick = (cUnseenArt + cArt + ranked).distinctBy { it.id }
            (listOfNotNull(bPick.getOrNull(0), cPick.firstOrNull { it.id != bPick.getOrNull(0)?.id }, bPick.getOrNull(1)) + ranked)
                .distinctBy { it.id }
                .take(3)
        } else {
            val unseenUnique = ranked.filter { it.knowledgeState == KnowledgeState.UNSEEN && it.hasUniqueArt() }
            val anyUnique = ranked.filter { it.hasUniqueArt() }
            (unseenUnique + anyUnique + ranked).distinctBy { it.id }.take(3)
        }
    }

    var spotlightOffset by rememberSaveable { mutableIntStateOf(0) }
    val spotlight = remember(entries, spotlightOffset) {
        com.engapp.lexiflow.commute.CommuteSessionManager.pickWidgetWord(
            allEntries = entries,
            offset = spotlightOffset,
            dayOfYear = LocalDate.now().dayOfYear
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header: Apple Today Large Title (NO greeting/eyebrow!) + Activity Rings vs Signature WordUp Gradient
        item {
            if (LexiTheme.isApple) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppleLargeHeader(title = tr("Nauka", "Today")) {
                        IconButton(onClick = onOpenSearch, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Search, contentDescription = tr("Szukaj", "Search"), tint = AppleSystemColors.blueTint(), modifier = Modifier.size(21.dp))
                        }
                        DiamondPointsBadge(points = stats.totalPoints, darkPill = true)
                        IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = tr("Ustawienia", "Settings"), tint = AppleSystemColors.blueTint(), modifier = Modifier.size(21.dp))
                        }
                        ProfileAvatar(
                            profile = settings.profile,
                            sizeDp = 34,
                            onClick = onOpenProfile
                        )
                    }

                    AppleActivityRingsCard(
                        todayPoints = stats.todayPoints,
                        dailyPointGoal = stats.dailyPointGoal,
                        todayReviews = stats.todayReviews,
                        dailyReviewGoal = settings.dailyGoal,
                        streakDays = stats.streakDays,
                        dueCount = stats.dueNow,
                        learningCount = stats.toLearn,
                        knownCount = stats.known,
                        totalCount = stats.total,
                        onLearnClick = { onStartSrs("ADAPTIVE") },
                        onStartedClick = onOpenReviews,
                        onKnownClick = { onStartTriage(null) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF7E22CE), Color(0xFF5B3FD9), Color(0xFF0E7490))
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Text(
                                text = "LexiFlow",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.26f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = levelBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = onOpenSearch, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Default.Search, contentDescription = tr("Szukaj", "Search"), tint = Color.White)
                            }
                            DiamondPointsBadge(points = stats.totalPoints)
                            IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Default.Settings, contentDescription = tr("Ustawienia", "Settings"), tint = Color.White)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenProfile)
                        ) {
                            ProfileAvatar(
                                profile = settings.profile,
                                sizeDp = 56,
                                onClick = onOpenProfile
                            )
                            Column {
                                if (settings.profile.displayName.isNotBlank()) {
                                    Text(
                                        text = tr("Cześć, ${settings.profile.displayName}!", "Hi, ${settings.profile.displayName}!"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.95f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (settings.profile.displayName.isNotBlank()) tr("Odkryte słowa", "Uncovered Words")
                                    else tr("Odkryte\nsłowa", "Uncovered\nWords"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    lineHeight = 20.sp
                                )
                                Text(
                                    text = tr(
                                        "${stats.streakDays}d serii • ${stats.todayPoints}/${stats.dailyPointGoal} pkt",
                                        "${stats.streakDays}d streak • ${stats.todayPoints}/${stats.dailyPointGoal} pts"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.86f)
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "$uncoveredCount",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.22f))
                    ) {
                        if (knownFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(knownFrac.coerceAtLeast(0.02f))
                                    .height(10.dp)
                                    .background(Color(0xFF3CE0D0))
                            )
                        }
                        if (startedFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(startedFrac.coerceAtLeast(0.02f))
                                    .height(10.dp)
                                    .background(Color(0xFFD946EF))
                            )
                        }
                        val rest = (1f - knownFrac - startedFrac).coerceAtLeast(0.02f)
                        Box(modifier = Modifier.weight(rest).height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeaderStatPill(
                            text = tr("Ucz się ${stats.dueNow.coerceAtLeast(if (stats.total > 0) 5 else 0)}", "Learn ${stats.dueNow.coerceAtLeast(if (stats.total > 0) 5 else 0)}"),
                            onClick = { onStartSrs("ADAPTIVE") },
                            modifier = Modifier.weight(1f)
                        )
                        HeaderStatPill(
                            text = tr("W trakcie ${stats.toLearn}", "Started ${stats.toLearn}"),
                            onClick = onOpenReviews,
                            modifier = Modifier.weight(1f)
                        )
                        HeaderStatPill(
                            text = tr("Znam ${stats.known}", "Knew ${stats.known}"),
                            onClick = { onStartTriage(null) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            }
        }

        // Compact Trial Reminder / Expired Banner (hidden on days 1–4 and when Pro is unlocked)
        val showTrialBanner = proAccessState is ProAccessState.TrialExpired ||
            (proAccessState is ProAccessState.TrialActive && (proAccessState as ProAccessState.TrialActive).daysRemaining <= 3)
        if (showTrialBanner) {
            item(key = "trial_banner") {
                val isExpired = proAccessState is ProAccessState.TrialExpired
                val daysLeft = (proAccessState as? ProAccessState.TrialActive)?.daysRemaining ?: 0
                val accent = if (isExpired) {
                    MaterialTheme.colorScheme.error
                } else if (LexiTheme.isApple) {
                    AppleSystemColors.blueTint()
                } else {
                    lc.accentCyan
                }
                val title = if (isExpired) {
                    tr("Okres próbny zakończony", "Free trial ended")
                } else {
                    val wordPl = plPlural(daysLeft, "dzień", "dni", "dni")
                    val verbPl = plPlural(daysLeft, "Pozostał", "Pozostały", "Pozostało")
                    val wordEn = if (daysLeft == 1) "day" else "days"
                    tr(
                        "$verbPl $daysLeft $wordPl testu",
                        "$daysLeft $wordEn left in trial"
                    )
                }
                val trialPrice = billingState.formattedPrice.ifBlank {
                    lang.pick(TrialAndProPolicy.DEFAULT_PRICE_LABEL_PL, TrialAndProPolicy.DEFAULT_PRICE_LABEL_EN)
                }
                val subtitle = if (isExpired) {
                    tr(
                        "Odblokuj pełną wersję jednorazowo · $trialPrice",
                        "Unlock full version once · $trialPrice"
                    )
                } else {
                    tr(
                        "Jednorazowy zakup bez subskrypcji · $trialPrice",
                        "One-time unlock, no subscription · $trialPrice"
                    )
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            viewModel.feedbackEngine.click()
                            onOpenProUnlock()
                        },
                    color = if (isExpired) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
                    } else {
                        accent.copy(alpha = if (lc.isDark) 0.16f else 0.10f)
                    },
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.18f),
                            shape = CircleShape
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.padding(8.dp).size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = lc.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Daily Challenge (5 questions / 90s / +50 pt bonus) Banner Card
        item {
            val todayEpoch = LocalDate.now().toEpochDay()
            val dailyDone = settings.lastDailyChallengeDay >= todayEpoch
            if (LexiTheme.isApple) {
                AppleCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClick = {
                        viewModel.feedbackEngine.click()
                        onOpenDailyChallenge()
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = tr("Wyzwanie Dnia", "Daily Challenge"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (dailyDone) {
                                    tr("Ukończone ✓", "Completed ✓")
                                } else {
                                    tr("5 pytań · 90 s · +50 pkt", "5 questions · 90s · +50 pts")
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (dailyDone) AppleSystemColors.greenTint() else lc.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val dailyCircleBrush = if (dailyDone) {
                            Brush.linearGradient(listOf(AppleSystemColors.GreenFill, AppleSystemColors.GreenFill))
                        } else {
                            AppleSystemColors.primaryGradientBrush()
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(dailyCircleBrush)
                                .then(
                                    if (!dailyDone && LexiTheme.isAppleNeon) {
                                        Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (dailyDone) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
            val dailyShape = RoundedCornerShape(18.dp)
            val dailyInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .bounceClick(pressedScale = 0.97f, interactionSource = dailyInteraction)
                    .clip(dailyShape)
                    .clickable(
                        interactionSource = dailyInteraction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = {
                            viewModel.feedbackEngine.click()
                            onOpenDailyChallenge()
                        }
                    ),
                color = if (dailyDone) lc.card else Color.Transparent,
                shape = dailyShape,
                border = BorderStroke(
                    1.dp,
                    if (dailyDone) Color(0xFF10B981).copy(alpha = 0.55f)
                    else BrandCyan.copy(alpha = 0.55f)
                )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (dailyDone) Brush.horizontalGradient(
                                listOf(Color(0xFF10B981).copy(alpha = 0.14f), Color(0xFF10B981).copy(alpha = 0.06f))
                            )
                            else Brush.horizontalGradient(
                                listOf(BrandPurple.copy(alpha = if (lc.isDark) 0.24f else 0.14f), BrandCyan.copy(alpha = if (lc.isDark) 0.18f else 0.10f))
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (dailyDone) {
                                    tr("WYZWANIE DNIA • UKOŃCZONE ✓", "DAILY CHALLENGE • COMPLETED ✓")
                                } else {
                                    tr("WYZWANIE DNIA • +50 PKT BONUS", "DAILY CHALLENGE • +50 PT BONUS")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (dailyDone) lc.accentGreenText else lc.accentCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (dailyDone) {
                                    tr("Świetna robota! Możesz zagrać ponownie dla treningu.", "Great work! Replay anytime for extra practice.")
                                } else {
                                    val upgradeTag = when (activeBand) {
                                        com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> "A2→B2"
                                        com.engapp.lexiflow.data.local.LevelBand.ALL -> "A2→C2"
                                        com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> "B2→C2"
                                    }
                                    tr("5 mieszanych pytań w 90 s: pułapka, 3D, Cloze, synonim, $upgradeTag", "5 mixed questions in 90s: trap, 3D, Cloze, synonym, $upgradeTag")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = lc.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (dailyDone) Color(0xFF047857) else BrandPurple,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (dailyDone) tr("Powtórz", "Replay") else tr("Start →", "Start →"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            }
        }

        // Quick Active Practice Modes Row
        item {
            val isProExpired = proAccessState is ProAccessState.TrialExpired
            val lockIconIfExpired: @Composable (ImageVector) -> ImageVector = { defaultIcon ->
                if (isProExpired) Icons.Default.Lock else defaultIcon
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (LexiTheme.isApple) {
                    ApplePillChip(tr("Powtórki (${stats.dueNow})", "Reviews (${stats.dueNow})"), lockIconIfExpired(Icons.Default.Replay), AppleSystemColors.blueTint(), onOpenReviews)
                    ApplePillChip(tr("Quiz Arena", "Quiz Arena"), lockIconIfExpired(Icons.Default.Quiz), AppleSystemColors.indigoTint(), onOpenQuizArena)
                    ApplePillChip("Phrasal Verbs", lockIconIfExpired(Icons.Default.Link), AppleSystemColors.greenTint(), onOpenPhrasals)
                    ApplePillChip(tr("Pisanie", "Writing"), lockIconIfExpired(Icons.Default.EditNote), AppleSystemColors.orangeTint(), onOpenWriting)
                    ApplePillChip("Roleplay", lockIconIfExpired(Icons.Default.Forum), AppleSystemColors.indigoTint(), onOpenRoleplay)
                    ApplePillChip(tr("Pułapki PL", "Polish Traps"), lockIconIfExpired(Icons.Default.Warning), AppleSystemColors.redTint(), onOpenPolishTraps)
                    ApplePillChip("Audio", lockIconIfExpired(Icons.Default.DirectionsCar), AppleSystemColors.blueTint(), onOpenCommute)
                    ApplePillChip(tr("Czytnik", "Reader"), lockIconIfExpired(Icons.AutoMirrored.Filled.Article), AppleSystemColors.greenTint(), onOpenReader)
                    ApplePillChip("Smart Mix", lockIconIfExpired(Icons.Default.AutoAwesome), AppleSystemColors.blueTint(), onClick = { onStartSrs("ADAPTIVE") })
                    ApplePillChip("Cloze", lockIconIfExpired(Icons.Default.Quiz), AppleSystemColors.indigoTint(), onClick = { onStartSrs("CLOZE") })
                    ApplePillChip(tr("Kolokacje", "Collocations"), lockIconIfExpired(Icons.Default.Link), AppleSystemColors.greenTint(), onClick = { onStartSrs("COLLOCATION") })
                    ApplePillChip(tr("Dyktando", "Listening"), lockIconIfExpired(Icons.Default.Headphones), AppleSystemColors.orangeTint(), onClick = { onStartSrs("LISTENING") })
                } else {
                    PracticeModePill(tr("Powtórki (${stats.dueNow})", "Reviews (${stats.dueNow})"), lockIconIfExpired(Icons.Default.Replay), BrandPurple) { onOpenReviews() }
                    PracticeModePill(tr("Quiz Arena", "Quiz Arena"), lockIconIfExpired(Icons.Default.Quiz), BrandCyan) { onOpenQuizArena() }
                    PracticeModePill("Phrasal Verbs", lockIconIfExpired(Icons.Default.Link), Color(0xFF10B981)) { onOpenPhrasals() }
                    PracticeModePill(tr("Pisanie (Writing)", "Writing Lab"), lockIconIfExpired(Icons.Default.EditNote), Color(0xFF8B5CF6)) { onOpenWriting() }
                    PracticeModePill(tr("AI Roleplay", "AI Roleplay"), lockIconIfExpired(Icons.Default.Forum), Color(0xFFA855F7)) { onOpenRoleplay() }
                    PracticeModePill(tr("Polskie pułapki", "Polish Traps"), lockIconIfExpired(Icons.Default.Warning), Color(0xFFFFB830)) { onOpenPolishTraps() }
                    PracticeModePill(tr("Audio Commute", "Audio Commute"), lockIconIfExpired(Icons.Default.DirectionsCar), Color(0xFF06B6D4)) { onOpenCommute() }
                    PracticeModePill(tr("Czytnik artykułów", "Article Reader"), lockIconIfExpired(Icons.AutoMirrored.Filled.Article), Color(0xFFEC4899)) { onOpenReader() }
                    PracticeModePill("Smart Mix", lockIconIfExpired(Icons.Default.AutoAwesome), BrandPurple) { onStartSrs("ADAPTIVE") }
                    PracticeModePill(tr("Luki (Cloze)", "Cloze Drill"), lockIconIfExpired(Icons.Default.Quiz), BrandCyan) { onStartSrs("CLOZE") }
                    PracticeModePill(tr("Kolokacje", "Collocations"), lockIconIfExpired(Icons.Default.Link), Color(0xFF10B981)) { onStartSrs("COLLOCATION") }
                    val isUsLearn = settings.accent.equals("US", ignoreCase = true)
                    PracticeModePill(if (isUsLearn) tr("Dyktando US", "US Listening") else tr("Dyktando UK", "UK Listening"), lockIconIfExpired(Icons.Default.Headphones), Color(0xFFF59E0B)) { onStartSrs("LISTENING") }
                }
            }
        }

        // Live Audio Commute Mini-Bar when running in background
        if (commuteState.isPlaying && commuteState.currentEntry != null) {
            item {
                val activeWord = commuteState.currentEntry!!
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onOpenCommute() },
                    color = lc.cardInfo,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, lc.accentCyan.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("TRYB AUDIO • ${commuteState.stage.label(lang).uppercase()}", "AUDIO COMMUTE • ${commuteState.stage.label(lang).uppercase()}"), style = MaterialTheme.typography.labelSmall, color = lc.accentCyan, fontWeight = FontWeight.Bold)
                            val activeWordPhonetic = if (settings.accent.equals("US", ignoreCase = true)) activeWord.phoneticUs.ifBlank { activeWord.phoneticUk } else activeWord.phoneticUk
                            Text("${activeWord.term} ($activeWordPhonetic)", style = MaterialTheme.typography.bodyMedium, color = lc.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { viewModel.commuteTogglePlayPause() }) {
                            Icon(
                                if (commuteState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = tr("Przełącz tryb audio", "Toggle commute"),
                                tint = lc.accentCyan
                            )
                        }
                    }
                }
            }
        }

        // Knowledge Map Showcase Card (3-column 3D Pixar preview grid with clean 2-line captions)
        item {
            if (LexiTheme.isApple) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppleSectionHeader(title = tr("Mapa wiedzy", "Knowledge Map"))
                    AppleCard(cornerRadiusDp = 22) {
                        Column(
                            modifier = Modifier.padding(top = 14.dp, start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                previewWords.forEach { w ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(lc.elevated.copy(alpha = if (lc.isDark) 0.72f else 0.55f))
                                            .clickable { onStartTriage(w.id) }
                                    ) {
                                        WordIllustrationImage(
                                            entry = w,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 42.dp)
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = w.term,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = lc.textPrimary,
                                                maxLines = 2,
                                                lineHeight = 15.sp,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            GradientPillButton(
                                text = tr("Kontynuuj", "Continue"),
                                onClick = { onStartTriage(null) },
                                heightDp = 50
                            )
                        }
                        AppleInsetDivider(startInsetDp = 0)
                        AppleChevronRow(
                            title = tr("Grafiki 3D", "3D Art"),
                            trailingText = "$uniqueArtCount / ${stats.total}",
                            leadingIcon = Icons.Default.Palette,
                            iconTint = AppleSystemColors.blueTint(),
                            onClick = onOpenArtStudio
                        )
                    }
                }
            } else {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = tr("Mapa wiedzy", "Knowledge Map"),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tr("Odkryj, czego warto się nauczyć dalej.", "Discover what you need to learn next."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            previewWords.forEach { w ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { onStartTriage(w.id) }
                                ) {
                                    WordIllustrationImage(
                                        entry = w,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = w.term,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            lineHeight = 15.sp,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        GradientPillButton(
                            text = tr("Kontynuuj", "Continue"),
                            onClick = { onStartTriage(null) },
                            heightDp = 52
                        )

                        Text(
                            text = tr(
                                "Zakres ${activeBand.badge} • ${stats.total} haseł • ${stats.unseen} nowych",
                                "${activeBand.badge} Range • ${stats.total} curated items • ${stats.unseen} unseen"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Sleek 3D Art Coverage & Studio Banner Pill
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenArtStudio),
                            color = BrandPurple.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BrandPurple.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Palette, contentDescription = null, tint = lc.accentPurple, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = tr("Unikalne grafiki 3D: $uniqueArtCount / ${stats.total}", "Unique 3D Art: $uniqueArtCount / ${stats.total}"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = lc.textPrimary
                                    )
                                }
                                Text(
                                    text = tr("Studio 3D →", "Art Studio →"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = lc.accentCyan
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        // Daily Spotlight Card
        if (spotlight != null) {
            item {
                val isApple = LexiTheme.isApple
                val spotlightBody: @Composable () -> Unit = {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            WordIllustrationImage(entry = spotlight, modifier = Modifier.fillMaxSize())
                            Surface(
                                color = Color.Black.copy(alpha = 0.68f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = if (isApple) {
                                        tr("Słowo dnia · ${spotlight.cefrLevel}", "Spotlight · ${spotlight.cefrLevel}")
                                    } else {
                                        tr("✨ SŁOWO DNIA • ${spotlight.cefrLevel}", "✨ SPOTLIGHT • ${spotlight.cefrLevel}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.56f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        viewModel.feedbackEngine.tick()
                                        spotlightOffset++
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = tr("Inne", "Next"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = spotlight.term,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = if (isApple) tr("Więcej", "More") else tr("Pełna karta →", "Full card →"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan,
                                maxLines = 1
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isUsSpot = settings.accent.equals("US", ignoreCase = true)
                            SpeakerPill(
                                label = if (isUsSpot) "🇺🇸 US" else "🇬🇧 UK",
                                phonetic = if (isUsSpot) spotlight.phoneticUs.ifBlank { spotlight.phoneticUk } else spotlight.phoneticUk,
                                onClick = { viewModel.speak(spotlight.term, entry = spotlight) }
                            )
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(if (isApple) 999.dp else 12.dp))
                                    .clickable {
                                        viewModel.speak(spotlight.term, entry = spotlight, slow = true)
                                    },
                                color = if (isApple) lc.elevated else BrandPurple.copy(alpha = if (lc.isDark) 0.2f else 0.12f),
                                shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val slowTint = if (isApple) AppleSystemColors.blueTint() else lc.accentPurple
                                    Icon(Icons.Default.SlowMotionVideo, contentDescription = null, tint = slowTint, modifier = Modifier.size(15.dp))
                                    Text("0.7×", style = MaterialTheme.typography.labelMedium, color = slowTint)
                                }
                            }
                        }

                        Text(
                            text = spotlight.translationPl,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isApple) AppleSystemColors.indigoTint() else lc.accentViolet,
                            fontWeight = FontWeight.SemiBold
                        )

                        val collocs = remember(spotlight.collocationsJson) { spotlight.collocations().take(3) }
                        if (collocs.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                collocs.forEach { c ->
                                    Surface(
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(if (isApple) 999.dp else 10.dp))
                                            .clickable { viewModel.speak(c) },
                                        color = lc.elevated.copy(alpha = if (isApple) 0.72f else 1f),
                                        shape = RoundedCornerShape(if (isApple) 999.dp else 10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = null,
                                                tint = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(c, style = MaterialTheme.typography.labelSmall, color = lc.textPrimary)
                                        }
                                    }
                                }
                            }
                        }

                        val spotlightEx = remember(spotlight.examplesJson) { spotlight.examples().firstOrNull() }
                        spotlightEx?.let { ex ->
                            if (isApple) {
                                AppleInsetDivider(startInsetDp = 0)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    HighlightedContextSentence(
                                        sentence = "“${ex.sentence}”",
                                        targetTerm = spotlight.term,
                                        style = MaterialTheme.typography.bodyMedium,
                                        highlightColor = AppleSystemColors.blueTint(),
                                        baseColor = lc.textSecondary,
                                        showBackgroundPill = false,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { viewModel.speak(ex.sentence) },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Posłuchaj", "Listen"), tint = AppleSystemColors.blueTint(), modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                        HighlightedContextSentence(
                                            sentence = "“${ex.sentence}”",
                                            targetTerm = spotlight.term,
                                            style = MaterialTheme.typography.bodyMedium,
                                            highlightColor = lc.accentViolet,
                                            baseColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            showBackgroundPill = false,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { viewModel.speak(ex.sentence) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = tr("Posłuchaj", "Listen"), tint = lc.accentCyan, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (isApple) {
                    AppleCard(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        cornerRadiusDp = 22,
                        onClick = { onOpenWord(spotlight.id) }
                    ) { spotlightBody() }
                } else {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { onOpenWord(spotlight.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) { spotlightBody() }
                }
            }
        }

        // Word Lists Section
        item {
            if (LexiTheme.isApple) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppleSectionHeader(
                        title = tr("Listy słówek", "Word Lists"),
                        actionLabel = tr("Wszystkie", "See All"),
                        onAction = onOpenTracks
                    )
                    AppleInsetGroupCard {
                        tracks.take(4).forEachIndexed { idx, twp ->
                            if (idx > 0) AppleInsetDivider(startInsetDp = 16)
                            val frac = if (twp.totalCount > 0) twp.knownCount.toFloat() / twp.totalCount else 0f
                            val isPriority = twp.track.id in settings.profile.focusTrackIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenTrack(twp.track.id) }
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        ) {
                                            Text(
                                                twp.track.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = lc.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isPriority) {
                                                Surface(
                                                    color = AppleSystemColors.blueTint().copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Text(
                                                        text = "★",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AppleSystemColors.blueTint(),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${twp.knownCount}/${twp.totalCount}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = lc.textMuted,
                                            maxLines = 1
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = AppleSystemColors.blueTint(),
                                        trackColor = lc.elevated
                                    )
                                }
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = lc.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            } else {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = tr("Listy słówek", "Word Lists"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tr("Skup się na tematach, które są dziś najważniejsze.", "Focus on specific topics you need to master today."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tracks.take(4).forEach { twp ->
                        val frac = if (twp.totalCount > 0) twp.knownCount.toFloat() / twp.totalCount else 0f
                        val isPriority = twp.track.id in settings.profile.focusTrackIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTrack(twp.track.id) },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isPriority) BrandCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            twp.track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isPriority) {
                                            Surface(
                                                color = BrandCyan.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = tr("Priorytet", "Priority"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = lc.accentCyan,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        tr("${twp.totalCount} haseł • ${twp.knownCount} znanych", "${twp.totalCount} items • ${twp.knownCount} known"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                                        color = BrandCyan,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = lc.accentCyan)
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenTracks),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tr("Zobacz wszystkie listy (${tracks.size}) →", "View all ${tracks.size} lists →"),
                            style = MaterialTheme.typography.labelMedium,
                            color = lc.accentCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun PracticeModePill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val lc = LexiTheme.colors
    val iconTint = if (!lc.isDark) {
        when (accent) {
            Color(0xFFFFB830), Color(0xFFF59E0B) -> Color(0xFF92400E)
            Color(0xFF06B6D4), BrandCyan -> Color(0xFF0B637A)
            Color(0xFF10B981) -> Color(0xFF047857)
            Color(0xFFEC4899) -> Color(0xFFBE185D)
            Color(0xFF8B5CF6), Color(0xFFA855F7), BrandPurple -> Color(0xFF6D28D9)
            else -> accent
        }
    } else accent
    Surface(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = iconTint.copy(alpha = if (lc.isDark) 0.16f else 0.12f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, iconTint.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = lc.textPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun HeaderStatPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = Color.Black.copy(alpha = 0.26f),
        shape = RoundedCornerShape(12.dp)
    ) {
        CappedFontScale(maxScale = 1.20f) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                )
            }
        }
    }
}
