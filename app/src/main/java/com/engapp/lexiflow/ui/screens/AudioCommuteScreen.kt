package com.engapp.lexiflow.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.commute.CommutePlaylistMode
import com.engapp.lexiflow.commute.CommuteStage
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.components.WordIllustrationImage
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.theme.RoseError
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioCommuteScreen(
    viewModel: LexiViewModel,
    onBack: () -> Unit,
    onOpenWord: (Long) -> Unit
) {
    val state by viewModel.commuteState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val tracks by viewModel.activeTracksWithProgress.collectAsStateWithLifecycle()
    var showModeMenu by remember { mutableStateOf(false) }
    var showTrackMenu by remember { mutableStateOf(false) }
    val lang = LocalAppLang.current
    val context = LocalContext.current
    var askedNotifPerm by remember { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.commuteTogglePlayPause()
    }

    LaunchedEffect(activeEntries.size) {
        if (activeEntries.isNotEmpty() && state.playlist.isEmpty()) {
            viewModel.commuteSetPlaylist(state.config.playlistMode)
        }
    }

    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val accentCode = if (isUsAccent) "US" else "UK"
    val entry = state.currentEntry
    val isActive = state.isPlaying && !state.isPaused
    val hideMeaning = state.config.hideMeaningDuringRecall &&
        (state.stage == CommuteStage.SPEAKING_TERM || state.stage == CommuteStage.RECALL_PAUSE)
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val stageColor = when (state.stage) {
        CommuteStage.SPEAKING_TERM -> if (isApple) AppleSystemColors.blueTint() else lc.accentCyan
        CommuteStage.RECALL_PAUSE -> if (isApple) AppleSystemColors.orangeTint() else lc.accentGold
        CommuteStage.SPEAKING_MEANING -> if (isApple) AppleSystemColors.indigoTint() else lc.accentPurple
        CommuteStage.SPEAKING_EXAMPLE -> if (isApple) AppleSystemColors.greenTint() else lc.accentGreenText
        else -> lc.textMuted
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header + Playlist Picker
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
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        color = lc.elevated,
                        shape = CircleShape
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = tr("Wstecz", "Back"), tint = lc.textPrimary)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("Tryb Audio", "Audio Commute"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = lc.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (state.playlist.isNotEmpty()) {
                                "${state.currentIndex + 1} / ${state.playlist.size} • +${state.completedCount * 5} ${tr("pkt", "pts")}"
                            } else {
                                tr("Słuchanie bez rąk ($accentCode)", "Hands-free $accentCode listening")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = lc.accentCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showModeMenu = true },
                        color = lc.elevated,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                state.config.playlistMode.label(lang),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = lc.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }) {
                        CommutePlaylistMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label(lang)) },
                                onClick = {
                                    showModeMenu = false
                                    viewModel.feedbackEngine.tick()
                                    val defaultTrack = if (mode == CommutePlaylistMode.BY_TRACK) {
                                        state.config.selectedTrackId ?: tracks.firstOrNull()?.track?.id
                                    } else null
                                    viewModel.commuteSetPlaylist(mode, defaultTrack)
                                }
                            )
                        }
                    }
                }
            }

            if (state.config.playlistMode == CommutePlaylistMode.BY_TRACK && tracks.isNotEmpty()) {
                val activeTrackTitle = tracks.firstOrNull { it.track.id == state.config.selectedTrackId }?.track?.title
                    ?: tracks.first().track.title
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTrackMenu = true },
                        color = lc.card,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, lc.accentCyan.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Ścieżka: $activeTrackTitle", "Track: $activeTrackTitle"),
                                style = MaterialTheme.typography.labelMedium,
                                color = lc.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = lc.accentCyan)
                        }
                    }
                    DropdownMenu(expanded = showTrackMenu, onDismissRequest = { showTrackMenu = false }) {
                        tracks.forEach { tp ->
                            DropdownMenuItem(
                                text = { Text("${tp.track.title} (${tp.totalCount})") },
                                onClick = {
                                    showTrackMenu = false
                                    viewModel.feedbackEngine.tick()
                                    viewModel.commuteSetPlaylist(CommutePlaylistMode.BY_TRACK, tp.track.id)
                                }
                            )
                        }
                    }
                }
            }

            if (state.sleepTimerRemainingMs > 0L) {
                val sec = (state.sleepTimerRemainingMs / 1000L).toInt()
                val sleepCol = if (isApple) AppleSystemColors.indigoTint() else lc.accentPurple
                Surface(
                    color = sleepCol.copy(alpha = if (lc.isDark) 0.18f else 0.12f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, sleepCol.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = buildString {
                            append("🌙 ${sec / 60}:${"%02d".format(sec % 60)}")
                            if (!isActive) append(tr(" (pauza)", " (paused)"))
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = sleepCol,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            if (state.lastActionBadge.isNotBlank()) {
                val isKnown = state.lastActionBadge.startsWith("KNOWN:")
                val termLabel = state.lastActionBadge.substringAfter(":")
                val errTint = if (isApple) AppleSystemColors.redTint() else lc.accentRoseText
                val okTint = if (isApple) AppleSystemColors.greenTint() else lc.accentCyan
                Surface(
                    color = (if (isKnown) okTint else errTint).copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (isKnown) {
                            tr("Oznaczono jako ZNAM: $termLabel", "Marked KNOWN: $termLabel")
                        } else {
                            tr("Oznaczono jako TRUDNE (SRS): $termLabel", "Marked HARD (SRS): $termLabel")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isKnown) okTint else errTint,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            // Now-Playing Showcase Card
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, stageColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (entry != null) {
                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onOpenWord(entry.id) }
                        ) {
                            WordIllustrationImage(
                                entry = entry,
                                blurred = hideMeaning,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "${entry.cefrLevel} • ${entry.partOfSpeech}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Live Stage Badge
                        Surface(
                            color = stageColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, stageColor.copy(alpha = 0.5f))
                        ) {
                            val secLeft = ((state.pauseRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
                            val label = if (state.stage == CommuteStage.RECALL_PAUSE) {
                                tr("PAUZA NA PRZYPOMNIENIE • ${secLeft}s", "RECALL PAUSE • ${secLeft}s")
                            } else if (state.isPaused) {
                                tr("PAUZA", "PAUSED")
                            } else {
                                state.stage.label(lang, settings.accent).uppercase()
                            }
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Headphones, contentDescription = null, tint = stageColor, modifier = Modifier.size(14.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = stageColor)
                            }
                        }

                        if (state.stage == CommuteStage.RECALL_PAUSE && state.pauseTotalMs > 0L) {
                            val frac = (state.pauseRemainingMs.toFloat() / state.pauseTotalMs.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = stageColor,
                                trackColor = lc.elevated
                            )
                        }

                        Text(
                            text = entry.term,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = lc.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (isUsAccent) entry.phoneticUs.ifBlank { entry.phoneticUk } else entry.phoneticUk,
                            style = MaterialTheme.typography.titleMedium,
                            color = lc.accentCyan
                        )

                        if (!hideMeaning) {
                            Text(
                                text = entry.translationPl,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.accentViolet,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = entry.definitionEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = lc.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            val commuteEx = remember(entry.examplesJson) {
                                entry.examples().firstOrNull { it.sentence.isNotBlank() }
                            }
                            if (commuteEx != null) {
                                ExampleSentenceBox(
                                    sentence = commuteEx.sentence,
                                    targetTerm = entry.term,
                                    contextLabel = commuteEx.contextLabel,
                                    onSpeak = { viewModel.speak(commuteEx.sentence, accentCode) }
                                )
                            }
                        } else {
                            Text(
                                text = tr("Przypomnij sobie znaczenie i tłumaczenie...", "Think of the meaning & Polish translation..."),
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = lc.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                tr("Brak słów w tej playliście", "No words in this playlist"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                tr(
                                    "Wszystkie hasła zostały ukończone lub wybrany filtr jest pusty.",
                                    "All entries are complete or this filter is empty."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = lc.textMuted,
                                textAlign = TextAlign.Center
                            )
                            com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                                onClick = {
                                    viewModel.commuteSetPlaylist(CommutePlaylistMode.ALL_SHUFFLE)
                                }
                            ) {
                                Text(tr("Przełącz na Wszystkie (losowo)", "Switch to All Shuffle"))
                            }
                        }
                    }
                }
            }

            // Big Car/Walking Transport Controls
            val controlsEnabled = entry != null
            val ctrlAlpha = if (controlsEnabled) 1f else 0.4f
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .clickable(enabled = controlsEnabled) {
                            viewModel.feedbackEngine.click()
                            viewModel.commutePrevious()
                        },
                    color = lc.elevated.copy(alpha = ctrlAlpha),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, lc.borderStrong.copy(alpha = ctrlAlpha))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = tr("Poprzednie", "Previous"), tint = lc.textPrimary.copy(alpha = ctrlAlpha), modifier = Modifier.size(30.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(
                            if (isApple) AppleSystemColors.primaryGradientBrush()
                            else Brush.linearGradient(listOf(BrandPurple, BrandCyan))
                        )
                        .clickable(enabled = controlsEnabled) {
                            viewModel.feedbackEngine.click()
                            if (!isActive && !askedNotifPerm &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                askedNotifPerm = true
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.commuteTogglePlayPause()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isActive) tr("Pauza", "Pause") else tr("Start bez rąk", "Start hands-free"),
                        tint = Color.White.copy(alpha = ctrlAlpha),
                        modifier = Modifier.size(44.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .clickable(enabled = controlsEnabled) {
                            viewModel.feedbackEngine.click()
                            viewModel.commuteNext()
                        },
                    color = lc.elevated.copy(alpha = ctrlAlpha),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, lc.borderStrong.copy(alpha = ctrlAlpha))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.SkipNext, contentDescription = tr("Następne", "Next"), tint = lc.textPrimary.copy(alpha = ctrlAlpha), modifier = Modifier.size(30.dp))
                    }
                }
            }

            if (state.isPlaying) {
                val stopTint = if (isApple) AppleSystemColors.redTint() else lc.accentRoseText
                OutlinedButton(
                    onClick = { viewModel.commuteStop() },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, tint = stopTint, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("Zatrzymaj sesję w tle", "Stop Background Session"), color = stopTint)
                }
            }

            // Quick Actions for Current Word
            if (entry != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.feedbackEngine.error()
                            viewModel.commuteMarkCurrentHard()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C), contentColor = Color.White),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(tr("Trudne !", "Hard !"), fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = {
                            viewModel.feedbackEngine.success()
                            viewModel.commuteMarkCurrentKnown()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (isApple) AppleSystemColors.GreenFill else Color(0xFF0E7490), contentColor = Color.White),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(tr("Znam ✓", "Known ✓"), fontWeight = FontWeight.Bold, maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onOpenWord(entry.id) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(if (isApple) 999.dp else 12.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(tr("Karta", "Card"), maxLines = 2, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Hands-Free Configuration Card
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, lc.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Ustawienia trybu bez rąk", "Hands-Free Settings"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)

                    Text(tr("Pauza na przypomnienie", "Recall pause"), style = MaterialTheme.typography.labelSmall, color = lc.textMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 5).forEach { sec ->
                            FilterChip(
                                selected = state.config.recallPauseSec == sec,
                                onClick = {
                                    viewModel.feedbackEngine.tick()
                                    viewModel.commuteUpdateConfig { it.copy(recallPauseSec = sec) }
                                },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    Text(tr("Prędkość głosu $accentCode", "$accentCode voice speed"), style = MaterialTheme.typography.labelSmall, color = lc.textMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.80f to "0.8×", 0.95f to "0.95×", 1.10f to "1.1×").forEach { (rate, lbl) ->
                            FilterChip(
                                selected = kotlin.math.abs(state.config.speechRate - rate) < 0.03f,
                                onClick = {
                                    viewModel.feedbackEngine.tick()
                                    viewModel.commuteUpdateConfig { it.copy(speechRate = rate) }
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Text(tr("Wyłącznik czasowy", "Sleep Timer"), style = MaterialTheme.typography.labelSmall, color = lc.textMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to tr("Wył.", "Off"), 10 to "10m", 20 to "20m", 30 to "30m").forEach { (mins, lbl) ->
                            FilterChip(
                                selected = state.config.sleepTimerMinutes == mins,
                                onClick = {
                                    viewModel.feedbackEngine.toggle()
                                    viewModel.commuteSetSleepTimer(mins)
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    CommuteSwitchRow(tr("Powtórz hasło $accentCode 2×", "Repeat $accentCode term 2×"), state.config.repeatTermTwice) { v ->
                        viewModel.commuteUpdateConfig { it.copy(repeatTermTwice = v) }
                    }
                    CommuteSwitchRow(tr("Czytaj polskie znaczenie (jeśli jest głos)", "Speak Polish meaning (if voice installed)"), state.config.speakPolish) { v ->
                        viewModel.commuteUpdateConfig { it.copy(speakPolish = v) }
                    }
                    CommuteSwitchRow(tr("Czytaj przykładowe zdanie", "Read context example sentence"), state.config.speakExample) { v ->
                        viewModel.commuteUpdateConfig { it.copy(speakExample = v) }
                    }
                    CommuteSwitchRow(tr("Ukryj obrazek i znaczenie podczas pauzy", "Blur image & hide meaning during pause"), state.config.hideMeaningDuringRecall) { v ->
                        viewModel.commuteUpdateConfig { it.copy(hideMeaningDuringRecall = v) }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun CommuteSwitchRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = LexiTheme.colors.textSecondary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
