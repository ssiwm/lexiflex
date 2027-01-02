package com.engapp.lexiflow.ui.screens

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.domain.VoiceOption
import com.engapp.lexiflow.ui.components.ApplePrimaryButton
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.LexiTheme

internal val SPEED_DOT_REGEX = Regex("(\\d+)\\.(\\d+)×")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoicePickerBottomSheet(
    sheetAccent: String,
    draft: AppSettings,
    activeBand: LevelBand,
    ukVoices: List<VoiceOption>,
    usVoices: List<VoiceOption>,
    plVoices: List<VoiceOption>,
    lang: AppLang,
    isApple: Boolean,
    context: Context,
    onSelectVoice: (String) -> Unit,
    onSelectRandomUk: () -> Unit,
    onPreviewVoice: (text: String, voiceName: String, randomize: Boolean) -> Unit,
    onTtsSettingsError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val lc = LexiTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetVoices = when (sheetAccent) {
        "US" -> usVoices
        "PL" -> plVoices
        else -> ukVoices
    }
    val offlineSheetVoices = remember(sheetVoices) { sheetVoices.filter { it.isOffline } }
    val onlineSheetVoices = remember(sheetVoices) { sheetVoices.filterNot { it.isOffline } }
    val currentSheetSelectedName = when (sheetAccent) {
        "US" -> draft.usVoiceName
        "PL" -> draft.plVoiceName
        else -> draft.ukVoiceName
    }
    val sheetSampleText = when (sheetAccent) {
        "PL" -> "To brzmi jak naturalny polski lektor w trybie Audio Commute."
        "US" -> if (activeBand == LevelBand.B1_B2) {
            "Let's practice your everyday American pronunciation."
        } else {
            "Her pragmatic argument quickly resolved the scheduling bottleneck."
        }
        else -> if (activeBand == LevelBand.B1_B2) {
            "Good afternoon — let's practise your British pronunciation."
        } else {
            "Her cogent argument took the wind out of the proposal's sails."
        }
    }
    val sheetTitle = when (sheetAccent) {
        "US" -> tr("Wybierz głos amerykański (en-US)", "Choose American voice (en-US)")
        "PL" -> tr("Wybierz polski głos (pl-PL)", "Choose Polish voice (pl-PL)")
        else -> tr("Wybierz głos brytyjski (en-GB)", "Choose British voice (en-GB)")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = lc.card,
        contentColor = lc.textPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = lc.textMuted.copy(alpha = 0.45f))
        },
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = sheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = lc.textPrimary
                )
                Text(
                    text = tr("Dotknij ▶, aby odsłuchać bez zamykania listy", "Tap ▶ to preview without closing the list"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item(key = "header_auto") {
                    Text(
                        text = tr("AUTOMATYCZNIE", "AUTOMATIC"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                item(key = "voice_auto") {
                    val isAutoSel = currentSheetSelectedName.isBlank() &&
                        (sheetAccent != "UK" || !draft.randomizeUkVoice)
                    VoicePickerRow(
                        title = when (sheetAccent) {
                            "US" -> tr("Auto (najlepszy US)", "Auto Best US")
                            "PL" -> tr("Auto (najlepszy PL)", "Auto Best PL")
                            else -> tr("Auto (najlepszy UK)", "Auto Best UK")
                        },
                        subtitle = tr("Offline HD · automatyczny wybór", "Offline HD · automatic selection"),
                        selected = isAutoSel,
                        isApple = isApple,
                        onSelect = { onSelectVoice("") },
                        onPreview = { onPreviewVoice(sheetSampleText, "", false) }
                    )
                }
                if (sheetAccent == "UK") {
                    val offlineUkCount = ukVoices.count { it.isOffline }
                    val canRotateInSheet = offlineUkCount >= 2 || (offlineUkCount == 0 && ukVoices.size >= 2)
                    if (canRotateInSheet) {
                        item(key = "voice_random_uk") {
                            val rotCount = offlineUkCount.takeIf { it > 0 } ?: ukVoices.size
                            VoicePickerRow(
                                title = tr("Losowy głos UK", "Random UK voice"),
                                subtitle = tr("Rotacja $rotCount głosów między kartami", "Rotates $rotCount voices across cards"),
                                selected = draft.randomizeUkVoice && currentSheetSelectedName.isBlank(),
                                isApple = isApple,
                                onSelect = onSelectRandomUk,
                                onPreview = { onPreviewVoice(sheetSampleText, "", true) }
                            )
                        }
                    }
                }

                if (offlineSheetVoices.isNotEmpty()) {
                    item(key = "header_offline") {
                        Text(
                            text = tr("OFFLINE (ZALECANE)", "OFFLINE (RECOMMENDED)"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(offlineSheetVoices, key = { "off_${it.name}" }) { voice ->
                        val isSel = currentSheetSelectedName == voice.name &&
                            (sheetAccent != "UK" || !draft.randomizeUkVoice)
                        VoicePickerRow(
                            title = voice.localizedDisplayName(lang),
                            subtitle = voice.subtitle(lang),
                            selected = isSel,
                            isApple = isApple,
                            onSelect = { onSelectVoice(voice.name) },
                            onPreview = { onPreviewVoice(sheetSampleText, voice.name, false) }
                        )
                    }
                }

                if (onlineSheetVoices.isNotEmpty()) {
                    item(key = "header_online") {
                        Text(
                            text = tr("ONLINE (WYMAGA SIECI)", "ONLINE (REQUIRES NETWORK)"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(onlineSheetVoices, key = { "on_${it.name}" }) { voice ->
                        val isSel = currentSheetSelectedName == voice.name &&
                            (sheetAccent != "UK" || !draft.randomizeUkVoice)
                        VoicePickerRow(
                            title = voice.localizedDisplayName(lang),
                            subtitle = voice.subtitle(lang),
                            selected = isSel,
                            isApple = isApple,
                            onSelect = { onSelectVoice(voice.name) },
                            onPreview = { onPreviewVoice(sheetSampleText, voice.name, false) }
                        )
                    }
                }

                if (sheetVoices.isEmpty()) {
                    item(key = "empty_voices") {
                        Surface(
                            color = lc.elevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = tr(
                                        "Nie wykryto jeszcze zainstalowanych głosów dla tego języka.",
                                        "No installed voices detected for this language yet."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        val opened = runCatching {
                                            context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }.isSuccess
                                        if (!opened) {
                                            val fallbackOpened = runCatching {
                                                context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }.isSuccess
                                            if (!fallbackOpened) {
                                                onTtsSettingsError(
                                                    lang.pick(
                                                        "Nie udało się otworzyć systemowych ustawień TTS na tym urządzeniu.",
                                                        "Could not open system TTS settings on this device."
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(tr("Zainstaluj głosy w Androidzie", "Install voices in Android"))
                                }
                            }
                        }
                    }
                }
            }

            ApplePrimaryButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(tr("Gotowe", "Done"))
            }
        }
    }
}

@Composable
internal fun VoicePickerRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    isApple: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    val lc = LexiTheme.colors
    val accent = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.primary
    val rowBg = if (selected) {
        accent.copy(alpha = if (lc.isDark) 0.16f else 0.09f)
    } else if (isApple) {
        lc.elevated.copy(alpha = if (lc.isDark) 0.55f else 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val rowBorder = if (selected) {
        BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    } else {
        BorderStroke(0.5.dp, lc.border.copy(alpha = if (lc.isDark) 0.30f else 0.60f))
    }

    Surface(
        color = rowBg,
        shape = RoundedCornerShape(14.dp),
        border = rowBorder,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = onSelect
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = accent,
                        unselectedColor = lc.textMuted
                    )
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = lc.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (selected && isApple) {
                val playBorder = AppleSystemColors.primaryGlassBorder()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPreview)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AppleSystemColors.primaryGradientBrush())
                            .then(if (playBorder != null) Modifier.border(playBorder, CircleShape) else Modifier)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = tr("Odsłuchaj $title", "Preview $title"),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPreview)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = tr("Odsłuchaj $title", "Preview $title"),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPreview)
                ) {
                    Surface(
                        color = lc.elevated,
                        shape = CircleShape,
                        border = BorderStroke(0.5.dp, lc.border.copy(alpha = if (lc.isDark) 0.55f else 0.75f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = tr("Odsłuchaj $title", "Preview $title"),
                                tint = lc.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
