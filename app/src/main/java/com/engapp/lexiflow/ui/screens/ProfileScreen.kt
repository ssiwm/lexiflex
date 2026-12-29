package com.engapp.lexiflow.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.domain.PracticeMode
import com.engapp.lexiflow.domain.ProgressAnalytics
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.components.LearningAnalyticsCard
import com.engapp.lexiflow.ui.components.LevelBandSelector
import com.engapp.lexiflow.ui.components.ProfileAvatar
import com.engapp.lexiflow.ui.components.profileAvatarIcon
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel
import com.engapp.lexiflow.widget.LexiFlowWidgetProvider

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: LexiViewModel,
    isOnboarding: Boolean,
    onFinished: () -> Unit,
    onReplayOnboarding: () -> Unit = {},
    onOpenWord: (Long) -> Unit = {}
) {
    val persistedSettings by viewModel.persistedSettings.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val tracks by viewModel.tracksWithProgress.collectAsStateWithLifecycle()
    val allEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val studyLogs by viewModel.studyLogs.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current
    val context = LocalContext.current
    val lc = LexiTheme.colors

    var seededFromStore by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(persistedSettings != null) }
    val initProfile = persistedSettings?.profile ?: com.engapp.lexiflow.data.local.UserProfile()
    var draftDisplayName by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.displayName) }
    var draftAvatarId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.avatarId) }
    var draftAvatarColor by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.avatarColorKey) }
    var draftLevelTarget by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.levelTarget) }
    var draftLevelBand by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.activeLevelBand) }
    var draftLearningGoal by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.learningGoal) }
    var draftFocusTrackIds by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.focusTrackIds.joinToString(",")) }
    var draftPreferredMode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.preferredPracticeMode) }
    var draftOnboardingCompleted by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initProfile.onboardingCompleted) }
    var draftProfile by remember {
        mutableStateOf(
            com.engapp.lexiflow.data.local.UserProfile(
                displayName = draftDisplayName,
                avatarId = draftAvatarId,
                avatarColorKey = draftAvatarColor,
                levelTarget = draftLevelTarget,
                activeLevelBand = draftLevelBand,
                learningGoal = draftLearningGoal,
                focusTrackIds = draftFocusTrackIds.split(",").filter { it.isNotBlank() },
                preferredPracticeMode = draftPreferredMode,
                onboardingCompleted = draftOnboardingCompleted
            )
        )
    }
    var draftAccent by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(persistedSettings?.accent ?: "UK") }
    var draftPointGoal by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(persistedSettings?.dailyPointGoal ?: 150) }
    var step by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(1) }
    var savedBanner by remember { mutableStateOf(false) }

    LaunchedEffect(draftProfile) {
        draftDisplayName = draftProfile.displayName
        draftAvatarId = draftProfile.avatarId
        draftAvatarColor = draftProfile.avatarColorKey
        draftLevelTarget = draftProfile.levelTarget
        draftLevelBand = draftProfile.activeLevelBand
        draftLearningGoal = draftProfile.learningGoal
        draftFocusTrackIds = draftProfile.focusTrackIds.joinToString(",")
        draftPreferredMode = draftProfile.preferredPracticeMode
        draftOnboardingCompleted = draftProfile.onboardingCompleted
    }

    LaunchedEffect(persistedSettings) {
        val loaded = persistedSettings ?: return@LaunchedEffect
        if (!seededFromStore) {
            draftProfile = loaded.profile
            draftAccent = loaded.accent
            draftPointGoal = loaded.dailyPointGoal
            seededFromStore = true
        }
    }

    fun toggleTrack(trackId: String) {
        val allowedIds = tracks
            .filter { draftProfile.resolvedLevelBand().matchesTrack(it.track) }
            .map { it.track.id }
            .toSet()
        val current = draftProfile.focusTrackIds.filter { it in allowedIds }.toMutableList()
        if (trackId in current) {
            current.remove(trackId)
        } else if (current.size < ProfileCatalog.MAX_FOCUS_TRACKS) {
            current.add(trackId)
        }
        draftProfile = draftProfile.copy(focusTrackIds = current)
        savedBanner = false
    }

    BackHandler(enabled = isOnboarding && step > 1) {
        step--
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(lc.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Header
            if (isOnboarding) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Krok $step z 3", "Step $step of 3"),
                            style = MaterialTheme.typography.labelLarge,
                            color = lc.accentCyan,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            enabled = seededFromStore,
                            onClick = {
                                viewModel.saveProfile(
                                    profile = draftProfile.copy(onboardingCompleted = true),
                                    accent = draftAccent,
                                    dailyPointGoal = draftPointGoal
                                )
                                onFinished()
                            }
                        ) {
                            Text(tr("Pomiń", "Skip"), color = lc.textMuted)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { step / 3f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (LexiTheme.isApple) AppleSystemColors.BlueFill else BrandCyan,
                        trackColor = lc.elevated
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onFinished) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (LexiTheme.isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                    Text(
                        text = tr("Twój profil", "Your profile"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = lc.textPrimary
                    )
                }
            }

            // Scrollable Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!isOnboarding) {
                    val goal = ProfileCatalog.goalByKey(draftProfile.learningGoal)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = lc.card),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ProfileAvatar(profile = draftProfile, sizeDp = 64)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = draftProfile.displayName.ifBlank { tr("Uczeń LexiFlow", "LexiFlow Learner") },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = lc.textPrimary
                                )
                                Text(
                                    text = "${draftProfile.resolvedLevelBand().badge} • ${goal.title(lang, draftProfile.resolvedLevelBand())}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = lc.accentCyan,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = tr(
                                        "${stats.known + stats.toLearn} odkrytych • ${stats.streakDays}d serii • ${stats.totalPoints} pkt",
                                        "${stats.known + stats.toLearn} uncovered • ${stats.streakDays}d streak • ${stats.totalPoints} pts"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = lc.textMuted
                                )
                            }
                        }
                    }

                    val activeBand = draftProfile.resolvedLevelBand()
                    val analytics = remember(allEntries, studyLogs, activeBand) {
                        ProgressAnalytics.compute(allEntries, studyLogs, activeBand = activeBand)
                    }
                    LearningAnalyticsCard(
                        summary = analytics,
                        activeBand = activeBand,
                        onOpenWord = onOpenWord,
                        showWeakestWords = true
                    )
                }

                // SECTION 1: Language, Name, Avatar & Color
                if (!isOnboarding || step == 1) {
                    if (isOnboarding) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = tr("Stwórz swój profil", "Create your profile"),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = lc.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            if (!LexiTheme.isApple) {
                                Text(
                                    text = tr(
                                        "Wybierz język aplikacji, imię i awatar — wszystko zmienisz później jednym kliknięciem.",
                                        "Choose your app language, name and avatar — you can edit everything anytime."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = lc.textMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            ProfileAvatar(profile = draftProfile, sizeDp = 82)
                        }
                    }

                    // Prominent Instant Language Picker (PL / EN)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = tr("Język aplikacji / App language", "App language / Język aplikacji"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppLang.entries.forEach { opt ->
                                val selected = lang == opt
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            viewModel.setAppLanguage(opt)
                                        },
                                    color = if (selected) (if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.28f else 0.12f) else lc.card,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) lc.accentCyan else lc.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (opt == AppLang.PL) "🇵🇱 Polski" else "🇬🇧 English",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) lc.textPrimary else lc.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draftProfile.displayName,
                        onValueChange = {
                            draftProfile = draftProfile.copy(displayName = it.take(ProfileCatalog.MAX_NAME_LENGTH))
                            savedBanner = false
                        },
                        label = { Text(tr("Twoje imię lub nick", "Your name or nickname")) },
                        placeholder = { Text(tr("np. Michał", "e.g. Alex")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("Kolor awatara", "Avatar color"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfileCatalog.avatarPalettes.forEach { pal ->
                                val selected = draftProfile.avatarColorKey == pal.key
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(Color(pal.startHex), Color(pal.endHex))))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) lc.textPrimary else lc.borderStrong,
                                            shape = CircleShape
                                        )
                                        .selectable(
                                            selected = selected,
                                            role = Role.RadioButton,
                                            onClick = {
                                                draftProfile = draftProfile.copy(avatarColorKey = pal.key)
                                                savedBanner = false
                                            }
                                        )
                                        .semantics {
                                            contentDescription = pal.label(lang)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("Styl awatara", "Avatar style"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileCatalog.avatarOptions.forEach { opt ->
                                val selected = draftProfile.avatarId == opt.id
                                val icon = profileAvatarIcon(opt.id)
                                Surface(
                                    modifier = Modifier.clickable {
                                        draftProfile = draftProfile.copy(avatarId = opt.id)
                                        savedBanner = false
                                    },
                                    color = if (selected) (if (LexiTheme.isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.28f else 0.12f) else lc.card,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) lc.accentCyan else lc.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (icon != null) {
                                            Icon(icon, contentDescription = null, tint = if (selected) lc.accentCyan else lc.textPrimary, modifier = Modifier.size(18.dp))
                                        } else {
                                            Text(
                                                text = ProfileCatalog.monogramFor(draftProfile.displayName),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (selected) lc.accentCyan else lc.textPrimary
                                            )
                                        }
                                        Text(opt.label(lang), style = MaterialTheme.typography.labelMedium, color = lc.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                // SECTION 2: Learning Goal & Priority Tracks (shown as Step 3 in onboarding, after Level selection)
                if (!isOnboarding || step == 3) {
                    if (isOnboarding) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = tr("Twój główny cel", "Your main goal"),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = lc.textPrimary
                            )
                            if (!LexiTheme.isApple) {
                                Text(
                                    text = tr(
                                        "Priorytetowe ścieżki pojawią się jako pierwsze na ekranie głównym i w powtórkach.",
                                        "Priority tracks appear first on the home screen and in Reviews."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = lc.textMuted
                                )
                            }
                        }
                    } else {
                        Text(
                            text = tr("Cel nauki", "Learning goal"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileCatalog.goalOptions.forEach { goal ->
                            val selected = draftProfile.learningGoal == goal.key
                            val selAccent = if (LexiTheme.isApple) AppleSystemColors.blueTint() else lc.accentCyan
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        val band = draftProfile.resolvedLevelBand()
                                        draftProfile = draftProfile.copy(
                                            learningGoal = goal.key,
                                            focusTrackIds = ProfileCatalog.suggestedTrackIdsFor(goal.key, band)
                                        )
                                        savedBanner = false
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) selAccent.copy(alpha = if (lc.isDark) 0.16f else 0.10f) else lc.card
                                ),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) selAccent else lc.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val draftBand = draftProfile.resolvedLevelBand()
                                        Text(goal.title(lang, draftBand), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                                        Text(goal.subtitle(lang, draftBand), style = MaterialTheme.typography.bodySmall, color = lc.textMuted)
                                    }
                                    if (selected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = lc.accentCyan)
                                    }
                                }
                            }
                        }
                    }

                    if (tracks.isNotEmpty()) {
                        val bandFilteredTracks = remember(tracks, draftProfile.activeLevelBand, draftProfile.levelTarget) {
                            val b = draftProfile.resolvedLevelBand()
                            tracks.filter { b.matchesTrack(it.track) }
                        }
                        val validFocusCount = remember(draftProfile.focusTrackIds, bandFilteredTracks) {
                            val allowed = bandFilteredTracks.map { it.track.id }.toSet()
                            draftProfile.focusTrackIds.count { it in allowed }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = tr(
                                    "Ścieżki priorytetowe ($validFocusCount/${ProfileCatalog.MAX_FOCUS_TRACKS})",
                                    "Priority tracks ($validFocusCount/${ProfileCatalog.MAX_FOCUS_TRACKS})"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                bandFilteredTracks.forEach { twp ->
                                    val selected = twp.track.id in draftProfile.focusTrackIds
                                    FilterChip(
                                        selected = selected,
                                        onClick = { toggleTrack(twp.track.id) },
                                        label = { Text(twp.track.title, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                // SECTION 3: Level Target, Accent, Daily Goal & Default Review Mode (shown as Step 2 in onboarding)
                if (!isOnboarding || step == 2) {
                    if (isOnboarding) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = tr("Poziom i tempo nauki", "Level & study pace"),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = lc.textPrimary
                            )
                            if (!LexiTheme.isApple) {
                                Text(
                                    text = tr(
                                        "Wybierz cel dzienny, preferowany akcent i domyślny tryb powtórek SRS.",
                                        "Choose your daily goal, preferred accent and default SRS review mode."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = lc.textMuted
                                )
                            }
                        }
                    } else {
                        Text(
                            text = tr("Poziom docelowy", "Target level"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileCatalog.levelOptions.forEach { lvl ->
                            val selected = draftProfile.levelTarget == lvl.key
                            val lvlAccent = if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        val prevBand = draftProfile.resolvedLevelBand()
                                        val newBand = LevelBand.defaultForLevelTarget(lvl.key)
                                        val prevSuggested = ProfileCatalog.suggestedTrackIdsFor(draftProfile.learningGoal, prevBand)
                                        val nextTracks = if (draftProfile.focusTrackIds.isEmpty() || draftProfile.focusTrackIds == prevSuggested) {
                                            ProfileCatalog.suggestedTrackIdsFor(draftProfile.learningGoal, newBand)
                                        } else {
                                            draftProfile.focusTrackIds.filter { tid ->
                                                tracks.any { it.track.id == tid && newBand.matchesTrack(it.track) }
                                            }.ifEmpty { ProfileCatalog.suggestedTrackIdsFor(draftProfile.learningGoal, newBand) }
                                        }
                                        draftProfile = draftProfile.copy(
                                            levelTarget = lvl.key,
                                            activeLevelBand = newBand.key,
                                            focusTrackIds = nextTracks
                                        )
                                        savedBanner = false
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) lvlAccent.copy(alpha = if (lc.isDark) 0.16f else 0.10f) else lc.card
                                ),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) lvlAccent else lc.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = if (selected) (if (LexiTheme.isApple) AppleSystemColors.BlueFill else Color(0xFF0E7490)) else lc.elevated,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = lvl.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (selected) Color.White else lc.textPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(lvl.title(lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                                        Text(lvl.subtitle(lang), style = MaterialTheme.typography.bodySmall, color = lc.textMuted)
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Aktywny zakres katalogu", "Active catalog level"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                        LevelBandSelector(
                            activeBand = draftProfile.resolvedLevelBand(),
                            onSelect = { newBand ->
                                draftProfile = draftProfile.copy(
                                    activeLevelBand = newBand.key,
                                    focusTrackIds = ProfileCatalog.suggestedTrackIdsFor(draftProfile.learningGoal, newBand)
                                )
                                savedBanner = false
                            }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Preferowany akcent", "Preferred accent"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = draftAccent == "UK",
                                onClick = { draftAccent = "UK"; savedBanner = false },
                                label = { Text(tr("🇬🇧 Brytyjski (UK)", "🇬🇧 British (UK)")) }
                            )
                            FilterChip(
                                selected = draftAccent == "US",
                                onClick = { draftAccent = "US"; savedBanner = false },
                                label = { Text(tr("🇺🇸 Amerykański (US)", "🇺🇸 American (US)")) }
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Dzienny cel punktów", "Daily point goal"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                100 to tr("Spokojny (100)", "Steady (100)"),
                                150 to tr("Standard (150)", "Regular (150)"),
                                250 to tr("Ambitny (250)", "Intense (250)")
                            ).forEach { (pts, lbl) ->
                                FilterChip(
                                    selected = draftPointGoal == pts,
                                    onClick = { draftPointGoal = pts; savedBanner = false },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Domyślny tryb powtórek", "Default review mode"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PracticeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draftProfile.preferredPracticeMode == mode.name,
                                    onClick = {
                                        draftProfile = draftProfile.copy(preferredPracticeMode = mode.name)
                                        savedBanner = false
                                    },
                                    label = { Text(mode.label(lang), style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                if (savedBanner) {
                    val okCol = if (LexiTheme.isApple) AppleSystemColors.greenTint() else KnownGreen
                    Surface(
                        color = okCol.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, okCol.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = tr("Profil zapisany!", "Profile saved!"),
                            color = lc.accentGreenText,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!isOnboarding) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onReplayOnboarding,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(tr("Uruchom ponownie kreator powitalny", "Replay welcome setup"))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Bottom Action Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isOnboarding) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (step > 1) {
                            OutlinedButton(
                                onClick = { step-- },
                                modifier = Modifier.heightIn(min = 52.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(tr("Wstecz", "Back"))
                            }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            GradientPillButton(
                                text = if (step < 3) tr("Dalej", "Next") else tr("Rozpocznij naukę", "Start learning"),
                                enabled = step < 3 || seededFromStore,
                                onClick = {
                                    if (step < 3) {
                                        step++
                                    } else {
                                        val finalBand = draftProfile.resolvedLevelBand()
                                        val sanitizedFocus = draftProfile.focusTrackIds
                                            .filter { tid -> tracks.isEmpty() || tracks.any { it.track.id == tid && finalBand.matchesTrack(it.track) } }
                                            .ifEmpty { ProfileCatalog.suggestedTrackIdsFor(draftProfile.learningGoal, finalBand) }
                                        viewModel.saveProfile(
                                            profile = draftProfile.copy(
                                                focusTrackIds = sanitizedFocus,
                                                onboardingCompleted = true
                                            ),
                                            accent = draftAccent,
                                            dailyPointGoal = draftPointGoal
                                        )
                                        onFinished()
                                    }
                                },
                                heightDp = 52
                            )
                        }
                    }
                } else {
                    GradientPillButton(
                        text = tr("Zapisz zmiany", "Save changes"),
                        enabled = seededFromStore,
                        onClick = {
                            viewModel.saveProfile(
                                profile = draftProfile.copy(onboardingCompleted = true),
                                accent = draftAccent,
                                dailyPointGoal = draftPointGoal
                            )
                            onFinished()
                        },
                        heightDp = 52
                    )
                }
            }
        }
    }
}
