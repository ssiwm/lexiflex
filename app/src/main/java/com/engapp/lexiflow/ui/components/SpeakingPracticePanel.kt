package com.engapp.lexiflow.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.PronunciationEvaluator
import com.engapp.lexiflow.domain.PronunciationResult
import com.engapp.lexiflow.domain.PronunciationVerdict
import com.engapp.lexiflow.domain.TokenMatchStatus
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.theme.RoseError
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

private enum class PendingVoiceAction {
    ASR,
    SHADOWING
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakingPracticePanel(
    entry: VocabEntryEntity,
    sessionId: String,
    viewModel: LexiViewModel,
    exampleSentence: String? = null,
    compactHeader: Boolean = false,
    onCompletedAttempt: (PronunciationResult?) -> Unit = {}
) {
    val speechState by viewModel.speechInputState.collectAsStateWithLifecycle()
    val shadowingState by viewModel.shadowingState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isUsAccent = settings.accent.equals("US", ignoreCase = true)
    val accentCode = if (isUsAccent) "US" else "UK"
    val asrLocale = if (isUsAccent) "en-US" else "en-GB"
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val lc = LexiTheme.colors

    val hasSentence = !exampleSentence.isNullOrBlank()
    var targetMode by remember(sessionId, hasSentence) { mutableIntStateOf(0) } // 0 = term, 1 = sentence
    val activeText = if (targetMode == 1 && hasSentence) exampleSentence!!.trim() else entry.term.trim()
    val ownerKey = "${sessionId}_${targetMode}"

    var handledNonce by remember(sessionId) { mutableLongStateOf(speechState.finalResultNonce) }
    var lastResult by remember(sessionId, targetMode) { mutableStateOf<PronunciationResult?>(null) }
    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<PendingVoiceAction?>(null) }
    var wasRecordingThisTake by remember(ownerKey) { mutableStateOf(false) }

    val isAsrActiveHere = speechState.activeSessionId == sessionId && speechState.isListening
    val isAsrErrorHere = speechState.activeSessionId == sessionId && !speechState.errorMessage.isNullOrBlank()
    val isRecordingHere = shadowingState.isRecording && shadowingState.recordingOwnerKey == ownerKey
    val hasTakeHere = shadowingState.hasRecording && shadowingState.recordingOwnerKey == ownerKey
    val isPlayingHere = shadowingState.isPlayingUser && shadowingState.recordingOwnerKey == ownerKey
    val isComparingHere = shadowingState.isComparing && shadowingState.recordingOwnerKey == ownerKey

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAction
        pendingAction = null
        if (granted) {
            permissionDeniedMsg = null
            when (action) {
                PendingVoiceAction.ASR -> viewModel.startSpeechListening(sessionId, localeTag = asrLocale)
                PendingVoiceAction.SHADOWING -> viewModel.toggleShadowingRecording(ownerKey)
                null -> Unit
            }
        } else {
            permissionDeniedMsg = lang.pick(
                "Wymagane jest uprawnienie do mikrofonu, aby sprawdzać wymowę i nagrywać Shadowing.",
                "Microphone permission is required for pronunciation check and Shadowing recording."
            )
        }
    }

    fun launchWithMicPermission(action: PendingVoiceAction) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            permissionDeniedMsg = null
            when (action) {
                PendingVoiceAction.ASR -> {
                    if (isAsrActiveHere) viewModel.stopSpeechListening()
                    else viewModel.startSpeechListening(sessionId, localeTag = asrLocale)
                }
                PendingVoiceAction.SHADOWING -> viewModel.toggleShadowingRecording(ownerKey)
            }
        } else {
            pendingAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val currentOnCompletedAttempt by rememberUpdatedState(onCompletedAttempt)
    LaunchedEffect(speechState.finalResultNonce, speechState.activeSessionId, targetMode) {
        if (speechState.activeSessionId == sessionId &&
            speechState.finalResultNonce > handledNonce &&
            speechState.finalHypotheses.isNotEmpty()
        ) {
            handledNonce = speechState.finalResultNonce
            val eval = PronunciationEvaluator.evaluate(
                expectedText = activeText,
                hypotheses = speechState.finalHypotheses,
                targetTerm = entry.term
            )
            lastResult = eval
            currentOnCompletedAttempt(eval)
        }
    }

    LaunchedEffect(isRecordingHere, hasTakeHere) {
        if (isRecordingHere) {
            wasRecordingThisTake = true
        } else if (wasRecordingThisTake && hasTakeHere) {
            wasRecordingThisTake = false
            currentOnCompletedAttempt(null)
        } else if (wasRecordingThisTake && !isRecordingHere && !hasTakeHere) {
            wasRecordingThisTake = false
        }
    }

    DisposableEffect(sessionId) {
        onDispose {
            viewModel.stopVoiceSession()
        }
    }

    val isApple = LexiTheme.isApple
    val panelContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!compactHeader) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = lc.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr("MÓWIENIE & SHADOWING ($accentCode)", "SPEAKING & SHADOWING ($accentCode)"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = lc.accentCyan
                    )
                }
            }

            if (hasSentence) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = targetMode == 0,
                        onClick = {
                            if (targetMode != 0) {
                                viewModel.stopVoiceSession()
                                viewModel.clearSpeechResult()
                                lastResult = null
                                targetMode = 0
                            }
                        },
                        label = { Text(tr("Słowo / zwrot", "Word / phrase"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    FilterChip(
                        selected = targetMode == 1,
                        onClick = {
                            if (targetMode != 1) {
                                viewModel.stopVoiceSession()
                                viewModel.clearSpeechResult()
                                lastResult = null
                                targetMode = 1
                            }
                        },
                        label = { Text(tr("Zdanie", "Sentence"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }

            Surface(
                color = lc.card,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, lc.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (targetMode == 1) "“$activeText”" else activeText,
                    style = if (targetMode == 1) {
                        MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    fontWeight = if (targetMode == 1) FontWeight.Medium else FontWeight.Bold,
                    color = lc.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            // Primary ASR Pronunciation Check Button
            if (isApple && !isAsrActiveHere) {
                ApplePrimaryButton(
                    onClick = { launchWithMicPermission(PendingVoiceAction.ASR) },
                    modifier = Modifier.fillMaxWidth(),
                    minHeightDp = 48
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tr("Powiedz na głos (sprawdź $asrLocale)", "Speak aloud (check $asrLocale)"),
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Button(
                    onClick = { launchWithMicPermission(PendingVoiceAction.ASR) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(if (isApple) 999.dp else 14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            isAsrActiveHere -> if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C)
                            else -> BrandPurple
                        },
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = if (isAsrActiveHere) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isAsrActiveHere) {
                            tr("Słucham… dotknij, aby zatrzymać", "Listening… tap to stop")
                        } else {
                            tr("Powiedz na głos (sprawdź $asrLocale)", "Speak aloud (check $asrLocale)")
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isAsrActiveHere) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoiceLevelBar(
                        level = speechState.rmsDb.coerceIn(0.06f, 1f),
                        color = if (isApple) AppleSystemColors.blueTint() else BrandCyan
                    )
                    if (speechState.partialText.isNotBlank()) {
                        Text(
                            text = "“${speechState.partialText}”",
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = lc.accentCyan
                        )
                    }
                }
            }

            permissionDeniedMsg?.let { msg ->
                val warnCol = if (isApple) AppleSystemColors.orangeTint() else BrandGold
                Surface(
                    color = warnCol.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, warnCol.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isApple) warnCol else lc.accentGoldText
                        )
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val intent = android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.fromParts("package", context.packageName, null)
                                ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
                                runCatching { context.startActivity(intent) }
                            }
                        ) {
                            Text(
                                text = tr("Otwórz ustawienia aplikacji", "Open App Settings"),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan
                            )
                        }
                    }
                }
            }

            if (isAsrErrorHere) {
                val errCol = if (isApple) AppleSystemColors.redTint() else RoseError
                Surface(
                    color = errCol.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, errCol.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = speechState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isApple) errCol else lc.accentRoseText,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Pronunciation Evaluation Result
            lastResult?.let { res ->
                val accent = if (isApple) {
                    when (res.verdict) {
                        PronunciationVerdict.EXCELLENT -> AppleSystemColors.greenTint()
                        PronunciationVerdict.GOOD -> AppleSystemColors.blueTint()
                        PronunciationVerdict.ALMOST -> AppleSystemColors.orangeTint()
                        PronunciationVerdict.RETRY -> AppleSystemColors.redTint()
                    }
                } else {
                    when (res.verdict) {
                        PronunciationVerdict.EXCELLENT -> KnownGreen
                        PronunciationVerdict.GOOD -> BrandCyan
                        PronunciationVerdict.ALMOST -> BrandGold
                        PronunciationVerdict.RETRY -> RoseError
                    }
                }
                val textAccent = if (isApple) accent else when (res.verdict) {
                    PronunciationVerdict.EXCELLENT -> lc.accentGreenText
                    PronunciationVerdict.GOOD -> lc.accentCyan
                    PronunciationVerdict.ALMOST -> lc.accentGoldText
                    PronunciationVerdict.RETRY -> lc.accentRoseText
                }
                Surface(
                    color = accent.copy(alpha = if (lc.isDark) 0.16f else 0.11f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${res.scorePercent}% • ${res.verdict.label(lang)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = textAccent,
                                modifier = Modifier.weight(1f)
                            )
                            if (targetMode == 1 && res.matchedTargetTerm) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = lc.accentGreenText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (res.bestTranscript.isNotBlank()) {
                            Text(
                                text = tr(
                                    "Usłyszano: „${res.bestTranscript}”",
                                    "Heard: “${res.bestTranscript}”"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = lc.textSecondary
                            )
                        }
                        if (res.tokenFeedback.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                res.tokenFeedback.forEach { tf ->
                                    val chipColor = if (isApple) {
                                        when (tf.status) {
                                            TokenMatchStatus.EXACT -> AppleSystemColors.greenTint()
                                            TokenMatchStatus.CLOSE -> AppleSystemColors.orangeTint()
                                            TokenMatchStatus.MISSED -> AppleSystemColors.redTint()
                                        }
                                    } else {
                                        when (tf.status) {
                                            TokenMatchStatus.EXACT -> KnownGreen
                                            TokenMatchStatus.CLOSE -> BrandGold
                                            TokenMatchStatus.MISSED -> RoseError
                                        }
                                    }
                                    val chipTextColor = when (tf.status) {
                                        TokenMatchStatus.EXACT -> lc.accentGreenText
                                        TokenMatchStatus.CLOSE -> lc.accentGoldText
                                        TokenMatchStatus.MISSED -> lc.accentRoseText
                                    }
                                    val statusPrefix = when (tf.status) {
                                        TokenMatchStatus.EXACT -> "✓ "
                                        TokenMatchStatus.CLOSE -> "~ "
                                        TokenMatchStatus.MISSED -> "✗ "
                                    }
                                    Surface(
                                        color = if (lc.isDark) lc.elevated else lc.card,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, chipColor.copy(alpha = if (lc.isDark) 0.55f else 0.45f))
                                    ) {
                                        Text(
                                            text = "$statusPrefix${tf.expected}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = chipTextColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (targetMode == 1) {
                            Text(
                                text = if (res.matchedTargetTerm) {
                                    tr("✓ Wyrażenie „${entry.term}” zostało dobrze wypowiedziane.", "✓ Target “${entry.term}” was clearly recognised.")
                                } else {
                                    tr("Skup się na wyraźnym wypowiedzeniu: „${entry.term}”.", "Focus on pronouncing “${entry.term}” clearly.")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (res.matchedTargetTerm) lc.accentGreenText else lc.accentGoldText
                            )
                        }
                    }
                }
            }

            // Offline Shadowing Studio Controls
            Text(
                text = tr("STUDIO SHADOWING (100% OFFLINE)", "SHADOWING STUDIO (100% OFFLINE)"),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = lc.textMuted
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShadowingActionPill(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = if (isUsAccent) tr("Wzorzec US", "Native US") else tr("Wzorzec UK", "Native UK"),
                    accent = lc.accentCyan,
                    enabled = !isRecordingHere,
                    onClick = {
                        viewModel.stopVoiceSession()
                        viewModel.speak(
                            text = activeText,
                            accentOverride = accentCode,
                            entry = if (targetMode == 0) entry else null,
                            slow = false
                        )
                    }
                )
                ShadowingActionPill(
                    icon = Icons.Default.SlowMotionVideo,
                    label = "0.7×",
                    accent = lc.accentPurple,
                    enabled = !isRecordingHere,
                    onClick = {
                        viewModel.stopVoiceSession()
                        viewModel.speak(
                            text = activeText,
                            accentOverride = accentCode,
                            entry = if (targetMode == 0) entry else null,
                            slow = true
                        )
                    }
                )
                ShadowingActionPill(
                    icon = if (isRecordingHere) Icons.Default.Stop else Icons.Default.Mic,
                    label = if (isRecordingHere) {
                        val secs = shadowingState.elapsedMs / 1000.0
                        String.format(java.util.Locale.getDefault(), "Stop (%.1fs / 12s)", secs)
                    } else {
                        tr("Nagraj siebie", "Record")
                    },
                    accent = if (isRecordingHere) (if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C)) else lc.accentGold,
                    filled = isRecordingHere,
                    enabled = true,
                    onClick = {
                        viewModel.feedbackEngine.click()
                        launchWithMicPermission(PendingVoiceAction.SHADOWING)
                    }
                )
                ShadowingActionPill(
                    icon = if (isPlayingHere && !isComparingHere) Icons.Default.Stop else Icons.Default.PlayArrow,
                    label = if (isPlayingHere && !isComparingHere) tr("Stop", "Stop") else tr("Moje", "My Take"),
                    accent = if (isPlayingHere && !isComparingHere) (if (isApple) AppleSystemColors.GreenFill else Color(0xFF047857)) else lc.accentGreenText,
                    filled = isPlayingHere && !isComparingHere,
                    enabled = hasTakeHere && !isRecordingHere,
                    onClick = {
                        viewModel.feedbackEngine.click()
                        if (isPlayingHere && !isComparingHere) viewModel.stopVoiceSession()
                        else viewModel.playShadowingUserRecording(ownerKey)
                    }
                )
                ShadowingActionPill(
                    icon = if (isComparingHere) Icons.Default.Stop else Icons.AutoMirrored.Filled.CompareArrows,
                    label = if (isComparingHere) tr("Zatrzymaj", "Stop") else tr("$accentCode → Ty", "$accentCode → You"),
                    accent = if (isComparingHere) (if (isApple) AppleSystemColors.BlueFill else Color(0xFF0E7490)) else (if (isApple) AppleSystemColors.blueTint() else lc.accentCyan),
                    filled = isComparingHere,
                    enabled = hasTakeHere && !isRecordingHere,
                    onClick = {
                        viewModel.feedbackEngine.click()
                        if (isComparingHere) {
                            viewModel.stopVoiceSession()
                        } else {
                            viewModel.compareShadowingWithNative(
                                ownerKey = ownerKey,
                                entry = if (targetMode == 0) entry else null,
                                text = activeText,
                                slow = false
                            )
                        }
                    }
                )
            }

            if (isRecordingHere) {
                VoiceLevelBar(
                    level = shadowingState.amplitude.coerceIn(0.06f, 1f),
                    color = if (isApple) AppleSystemColors.redTint() else RoseError
                )
            }

            if (!shadowingState.errorMessage.isNullOrBlank() && shadowingState.recordingOwnerKey == ownerKey) {
                Text(
                    text = shadowingState.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = lc.accentRoseText
                )
            }
        }
    }
    if (isApple) {
        AppleCard(cornerRadiusDp = 16) { panelContent() }
    } else {
        Surface(
            color = lc.cardSubtle,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            panelContent()
        }
    }
}

@Composable
private fun VoiceLevelBar(level: Float, color: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(LexiTheme.colors.elevated)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(level.coerceIn(0.04f, 1f))
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(color)
        )
    }
}

@Composable
private fun ShadowingActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    enabled: Boolean,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    val lc = LexiTheme.colors
    val alpha = if (enabled) 1f else 0.42f
    val bg = when {
        filled -> accent
        else -> accent.copy(alpha = (if (lc.isDark) 0.18f else 0.11f) * alpha)
    }
    val fg = when {
        filled -> Color.White
        else -> accent.copy(alpha = alpha)
    }
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = (if (filled) 0.9f else 0.42f) * alpha))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
