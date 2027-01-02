package com.engapp.lexiflow.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme

@Composable
fun CappedFontScale(
    maxScale: Float = 1.15f,
    content: @Composable () -> Unit
) {
    val baseDensity = LocalDensity.current
    val cappedDensity = remember(baseDensity, maxScale) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale.coerceAtMost(maxScale)
        )
    }
    CompositionLocalProvider(LocalDensity provides cappedDensity, content = content)
}

@Composable
fun PillTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun CefrBadge(level: String, modifier: Modifier = Modifier) {
    val lc = LexiTheme.colors
    val isDark = lc.isDark
    val isAppleNeon = LexiTheme.isApple && LexiTheme.applePalette == com.engapp.lexiflow.ui.theme.ApplePalette.NEON_CRIMSON
    val (bg, fg) = when {
        level.contains("C2") -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        level.contains("C1") -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        level.contains("B2") -> {
            val fgColor = if (isAppleNeon) lc.accentViolet else if (isDark) Color(0xFF7DD3FC) else Color(0xFF075985)
            fgColor.copy(alpha = if (isDark) 0.18f else 0.12f) to fgColor
        }
        level.contains("B1") -> {
            val fgColor = if (isAppleNeon) lc.accentGoldText else if (isDark) Color(0xFF6EE7B7) else Color(0xFF065F46)
            fgColor.copy(alpha = if (isDark) 0.18f else 0.12f) to fgColor
        }
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    PillTag(
        text = level,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier
    )
}

@Composable
fun LevelBandSelector(
    activeBand: com.engapp.lexiflow.data.local.LevelBand,
    onSelect: (com.engapp.lexiflow.data.local.LevelBand) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val bands = com.engapp.lexiflow.data.local.LevelBand.entries
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (isApple) lc.elevated else lc.card,
        shape = RoundedCornerShape(12.dp),
        border = if (isApple) BorderStroke(0.5.dp, lc.border.copy(alpha = 0.5f)) else BorderStroke(1.dp, lc.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            bands.forEach { band ->
                val selected = band == activeBand
                val accent = when {
                    isApple -> AppleSystemColors.blueTint()
                    lc.isDark -> Color(0xFF7C3AED)
                    else -> lc.accentPurple
                }
                val bgColor = when {
                    selected && isApple -> lc.card
                    selected -> accent
                    else -> Color.Transparent
                }
                val fgColor = when {
                    selected && isApple -> lc.textPrimary
                    selected -> Color.White
                    else -> lc.textMuted
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onSelect(band) }
                        ),
                    color = bgColor,
                    shape = RoundedCornerShape(9.dp),
                    border = if (selected && isApple) BorderStroke(0.5.dp, lc.borderStrong.copy(alpha = 0.45f)) else null
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CappedFontScale(maxScale = 1.20f) {
                            Text(
                                text = when (band) {
                                    com.engapp.lexiflow.data.local.LevelBand.B1_B2 -> "B1–B2"
                                    com.engapp.lexiflow.data.local.LevelBand.C1_C2 -> "C1–C2"
                                    com.engapp.lexiflow.data.local.LevelBand.ALL -> tr("B1–C2", "All B1–C2")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = fgColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EntryTypeBadge(entryType: String, modifier: Modifier = Modifier) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val (label, bg, fg) = when (entryType) {
        EntryType.IDIOM -> {
            val fgColor = if (isApple) AppleSystemColors.orangeTint() else lc.accentGoldText
            Triple(tr("Idiom", "Idiom"), fgColor.copy(alpha = if (lc.isDark) 0.16f else 0.12f), fgColor)
        }
        EntryType.PHRASAL_VERB -> {
            val fgColor = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan
            Triple(tr("Phrasal", "Phrasal"), fgColor.copy(alpha = if (lc.isDark) 0.16f else 0.12f), fgColor)
        }
        else -> Triple(tr("Słowo", "Word"), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PillTag(text = label, containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun KnowledgeChip(
    state: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val (label, icon, tint) = when (state) {
        KnowledgeState.KNOWN -> Triple(
            tr("Znam", "Known"),
            Icons.Default.CheckCircle,
            if (isApple) AppleSystemColors.greenTint() else lc.accentGreenText
        )
        KnowledgeState.TO_LEARN -> Triple(
            tr("W nauce", "Learning"),
            Icons.Default.Bookmark,
            if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.primary
        )
        else -> Triple(tr("Nowe", "Unseen"), Icons.Default.RadioButtonUnchecked, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(999.dp)).clickable(onClick = onClick) else Modifier
        ),
        color = tint.copy(alpha = if (isApple) 0.12f else 0.14f),
        contentColor = tint,
        shape = RoundedCornerShape(999.dp),
        border = if (isApple) null else BorderStroke(1.dp, tint.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SpeakerPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    phonetic: String = ""
) {
    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    val accent = if (isApple) AppleSystemColors.blueTint() else lc.accentPurple
    val shape = if (isApple) RoundedCornerShape(999.dp) else RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier.heightIn(min = 44.dp).clip(shape).clickable(onClick = onClick),
        color = if (isApple) lc.elevated else MaterialTheme.colorScheme.surfaceVariant,
        shape = shape,
        border = if (isApple) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (isApple) 12.dp else 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1
            )
            if (phonetic.isNotBlank()) {
                Text(
                    text = phonetic,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ScoreGaugePill(label: String, score: Int, modifier: Modifier = Modifier) {
    val lc = LexiTheme.colors
    val tint = when {
        score >= 8 -> lc.accentGreenText
        score >= 6 -> lc.accentGoldText
        else -> lc.accentRoseText
    }
    val curDensity = androidx.compose.ui.platform.LocalDensity.current
    val cappedDensity = remember(curDensity.density, curDensity.fontScale) {
        androidx.compose.ui.unit.Density(curDensity.density, curDensity.fontScale.coerceAtMost(1.15f))
    }
    Surface(
        modifier = modifier,
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.3f))
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides cappedDensity
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$score/10",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tint,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = lc.textPrimary.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun KnowledgeSegmentedBar(
    known: Int,
    learning: Int,
    unseen: Int,
    modifier: Modifier = Modifier
) {
    val total = (known + learning + unseen).coerceAtLeast(1)
    val knownFrac = known.toFloat() / total
    val learnFrac = learning.toFloat() / total
    val unseenFrac = (unseen.toFloat() / total).coerceAtLeast(0f)
    val isApple = LexiTheme.isApple
    val knownColor = if (isApple) AppleSystemColors.greenTint() else KnownGreen
    val learningColor = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.primary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (knownFrac > 0f) {
            Box(
                modifier = Modifier
                    .weight(knownFrac)
                    .height(10.dp)
                    .background(knownColor)
            )
        }
        if (learnFrac > 0f) {
            Box(
                modifier = Modifier
                    .weight(learnFrac)
                    .height(10.dp)
                    .background(learningColor)
            )
        }
        if (unseenFrac > 0f) {
            Box(
                modifier = Modifier
                    .weight(unseenFrac)
                    .height(10.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    if (LexiTheme.isApple) {
        AppleCard(modifier = modifier) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                if (message.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun LegendDot(color: Color, label: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "$label ($count)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun Modifier.bounceClick(
    pressedScale: Float = 0.96f,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bounceScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
