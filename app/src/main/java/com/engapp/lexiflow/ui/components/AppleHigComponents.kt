package com.engapp.lexiflow.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import com.engapp.lexiflow.ui.feedback.LocalFeedbackEngine
import com.engapp.lexiflow.ui.i18n.plPlural
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.ApplePalette
import com.engapp.lexiflow.ui.theme.LexiTheme

/**
 * WCAG AA-compliant Apple system colors supporting Neon Crimson (default) and Classic Blue palettes.
 */
object AppleSystemColors {
    val BlueFill: Color
        @Composable get() = when (LexiTheme.applePalette) {
            ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFFD91B60) else Color(0xFFB81862)
            ApplePalette.CLASSIC_BLUE -> Color(0xFF0055B8)
        }

    val GreenFill: Color
        @Composable get() = when (LexiTheme.applePalette) {
            ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFF7E22CE) else Color(0xFF6D28D9)
            ApplePalette.CLASSIC_BLUE -> Color(0xFF146C2E)
        }

    val RedFill: Color
        @Composable get() = when (LexiTheme.applePalette) {
            ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFFC8193B) else Color(0xFFB91C3C)
            ApplePalette.CLASSIC_BLUE -> Color(0xFFB81D2B)
        }

    @Composable
    fun primaryGradientBrush(): Brush = when (LexiTheme.applePalette) {
        ApplePalette.NEON_CRIMSON -> Brush.linearGradient(
            colors = if (LexiTheme.colors.isDark) {
                listOf(Color(0xFFE11D68), Color(0xFFB91C3C))
            } else {
                listOf(Color(0xFFC81E6E), Color(0xFFA61439))
            }
        )
        ApplePalette.CLASSIC_BLUE -> Brush.linearGradient(
            colors = listOf(Color(0xFF0055B8), Color(0xFF0055B8))
        )
    }

    @Composable
    fun primaryGlassBorder(): BorderStroke? =
        if (LexiTheme.isAppleNeon) {
            BorderStroke(1.dp, Color.White.copy(alpha = if (LexiTheme.colors.isDark) 0.14f else 0.18f))
        } else null

    @Composable
    fun primaryGlowColor(): Color =
        if (LexiTheme.isAppleNeon) {
            if (LexiTheme.colors.isDark) Color(0xFFE11D68) else Color(0xFFC81E6E)
        } else Color(0xFF0055B8)

    @Composable
    fun blueTint(): Color = when (LexiTheme.applePalette) {
        ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFFFF5CA8) else Color(0xFFB81862)
        ApplePalette.CLASSIC_BLUE -> if (LexiTheme.colors.isDark) Color(0xFF409CFF) else Color(0xFF0055B8)
    }

    @Composable
    fun greenTint(): Color = when (LexiTheme.applePalette) {
        ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFFC084FC) else Color(0xFF6D28D9)
        ApplePalette.CLASSIC_BLUE -> if (LexiTheme.colors.isDark) Color(0xFF30D158) else Color(0xFF146C2E)
    }

    @Composable
    fun orangeTint(): Color = when (LexiTheme.applePalette) {
        ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFFFF7AB6) else Color(0xFF9D174D)
        ApplePalette.CLASSIC_BLUE -> if (LexiTheme.colors.isDark) Color(0xFFFF9F0A) else Color(0xFF8A4700)
    }

    @Composable
    fun redTint(): Color = when (LexiTheme.applePalette) {
        ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFFFF5A78) else Color(0xFFB91C3C)
        ApplePalette.CLASSIC_BLUE -> if (LexiTheme.colors.isDark) Color(0xFFFF6961) else Color(0xFFB81D2B)
    }

    @Composable
    fun indigoTint(): Color = when (LexiTheme.applePalette) {
        ApplePalette.NEON_CRIMSON -> if (LexiTheme.colors.isDark) Color(0xFFC084FC) else Color(0xFF6D28D9)
        ApplePalette.CLASSIC_BLUE -> if (LexiTheme.colors.isDark) Color(0xFF9D9BFF) else Color(0xFF4B48C4)
    }

    @Composable
    fun subtleCardBorder(): BorderStroke? =
        if (LexiTheme.colors.isDark) {
            if (LexiTheme.isAppleNeon) BorderStroke(0.5.dp, Color(0x26FF5CA8))
            else BorderStroke(0.5.dp, Color.White.copy(alpha = 0.09f))
        } else null
}

/**
 * Authentic iOS Large Title top bar without eyebrows or helper subtitles.
 */
@Composable
fun AppleLargeHeader(
    title: String,
    modifier: Modifier = Modifier,
    horizontalPaddingDp: Int = 16,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val lc = LexiTheme.colors
    val headerBaseDensity = LocalDensity.current
    val headerTitleDensity = remember(headerBaseDensity) {
        Density(headerBaseDensity.density, headerBaseDensity.fontScale.coerceAtMost(1.2f))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = horizontalPaddingDp.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalDensity provides headerTitleDensity) {
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 28.sp,
                lineHeight = 34.sp,
                letterSpacing = (-0.5).sp
            ),
            fontWeight = FontWeight.Bold,
            color = lc.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp)
        )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = actions
        )
    }
}

/**
 * Left-aligned Apple section header with optional trailing blue text action.
 */
@Composable
fun AppleSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val lc = LexiTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = lc.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = AppleSystemColors.blueTint(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Uppercase iOS grouped-list header label.
 */
@Composable
fun AppleSubHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
        fontWeight = FontWeight.SemiBold,
        color = LexiTheme.colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
    )
}

/**
 * Elevated Apple HIG card with subtle dark hairline or soft light ambient shadow.
 */
@Composable
fun AppleCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadiusDp: Int = 20,
    content: @Composable ColumnScope.() -> Unit
) {
    val lc = LexiTheme.colors
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    val interaction = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
    } else {
        Modifier
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.bounceClick(pressedScale = 0.98f, interactionSource = interaction) else Modifier)
            .then(
                if (!lc.isDark) Modifier.shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.05f),
                    spotColor = Color.Black.copy(alpha = 0.05f)
                ) else Modifier
            )
            .then(clickMod),
        color = lc.card,
        shape = shape,
        border = AppleSystemColors.subtleCardBorder()
    ) {
        Column(content = content)
    }
}

/**
 * Monochrome elevated Apple capsule chip with tinted icon.
 */
@Composable
fun ApplePillChip(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    val shape = RoundedCornerShape(999.dp)
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .heightIn(min = 44.dp)
            .bounceClick(pressedScale = 0.96f, interactionSource = interaction)
            .then(
                if (!lc.isDark) Modifier.shadow(
                    elevation = 6.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.06f),
                    spotColor = Color.Black.copy(alpha = 0.06f)
                ) else Modifier
            )
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            ),
        color = lc.card,
        shape = shape,
        border = AppleSystemColors.subtleCardBorder()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = lc.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Authentic iOS list row with optional tinted icon square, trailing tabular text, and chevron.
 */
@Composable
fun AppleChevronRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    leadingIcon: ImageVector? = null,
    iconTint: Color = AppleSystemColors.blueTint()
) {
    val lc = LexiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leadingIcon != null) {
            Surface(
                color = iconTint.copy(alpha = if (lc.isDark) 0.18f else 0.12f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = lc.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = lc.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = lc.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = lc.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Authentic Apple Fitness-style Activity Rings card for daily English study progress.
 * Outer ring (red): daily points; Middle ring (green): daily reviews; Inner ring (blue): uncovered words.
 */
@Composable
fun AppleActivityRingsCard(
    todayPoints: Int,
    dailyPointGoal: Int,
    todayReviews: Int,
    dailyReviewGoal: Int,
    streakDays: Int,
    dueCount: Int,
    learningCount: Int,
    knownCount: Int,
    totalCount: Int,
    onLearnClick: () -> Unit,
    onStartedClick: () -> Unit,
    onKnownClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    val isAppleNeon = LexiTheme.isAppleNeon
    val red = if (isAppleNeon) {
        if (lc.isDark) Color(0xFFFF2D55) else Color(0xFFD1193E)
    } else {
        if (lc.isDark) Color(0xFFFF453A) else Color(0xFFD70015)
    }
    val green = if (isAppleNeon) {
        if (lc.isDark) Color(0xFFFF5CA8) else Color(0xFFB81862)
    } else {
        if (lc.isDark) Color(0xFF30D158) else Color(0xFF146C2E)
    }
    val blue = if (isAppleNeon) {
        if (lc.isDark) Color(0xFFC084FC) else Color(0xFF6D28D9)
    } else {
        if (lc.isDark) Color(0xFF409CFF) else Color(0xFF0055B8)
    }
    val trackColor = if (lc.isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF000000).copy(alpha = 0.08f)

    val ptsFrac by animateFloatAsState(
        targetValue = (todayPoints.toFloat() / dailyPointGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "ringPts"
    )
    val revFrac by animateFloatAsState(
        targetValue = (todayReviews.toFloat() / dailyReviewGoal.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "ringRev"
    )
    val covFrac by animateFloatAsState(
        targetValue = ((knownCount + learningCount).toFloat() / totalCount.coerceAtLeast(1)).coerceIn(0.03f, 1f),
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "ringCov"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!lc.isDark) Modifier.shadow(10.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
                else Modifier
            ),
        color = lc.card,
        shape = RoundedCornerShape(22.dp),
        border = AppleSystemColors.subtleCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Canvas(modifier = Modifier.size(96.dp)) {
                    val stroke = 9.dp.toPx()
                    val gap = 4.dp.toPx()

                    fun drawRing(inset: Float, fraction: Float, color: Color) {
                        val diameter = size.minDimension - inset * 2f
                        if (diameter <= 0f) return
                        val tl = Offset(inset, inset)
                        val sz = Size(diameter, diameter)
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = tl,
                            size = sz,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        if (fraction > 0.005f) {
                            drawArc(
                                color = color,
                                startAngle = -90f,
                                sweepAngle = 360f * fraction.coerceIn(0.02f, 1f),
                                useCenter = false,
                                topLeft = tl,
                                size = sz,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                    }

                    drawRing(stroke / 2f, ptsFrac, red)
                    drawRing(stroke * 1.5f + gap, revFrac, green)
                    drawRing(stroke * 2.5f + gap * 2f, covFrac, blue)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val streakDaysWordPl = plPlural(streakDays, "dzień", "dni", "dni")
                    val streakDaysWordEn = if (streakDays == 1) "day" else "days"
                    CappedFontScale(maxScale = 1.20f) {
                        RingMetricRow(
                            label = tr("Punkty", "Points"),
                            value = "$todayPoints",
                            target = "/ $dailyPointGoal",
                            accent = red
                        )
                    }
                    CappedFontScale(maxScale = 1.20f) {
                        RingMetricRow(
                            label = tr("Powtórki", "Reviews"),
                            value = "$todayReviews",
                            target = "/ $dailyReviewGoal",
                            accent = green
                        )
                    }
                    CappedFontScale(maxScale = 1.20f) {
                        RingMetricRow(
                            label = tr("Seria", "Streak"),
                            value = tr("$streakDays d", "${streakDays}d"),
                            target = "· ${knownCount + learningCount}/$totalCount",
                            accent = blue,
                            semanticOverride = tr(
                                "Seria $streakDays $streakDaysWordPl, odkryto ${knownCount + learningCount} z $totalCount haseł",
                                "Streak $streakDays $streakDaysWordEn, uncovered ${knownCount + learningCount} of $totalCount entries"
                            )
                        )
                    }
                }
            }

            AppleInsetDivider(startInsetDp = 0)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppleStatPill(
                    label = tr("Ucz się", "Learn"),
                    count = dueCount.coerceAtLeast(if (totalCount > 0) 5 else 0),
                    tint = if (isAppleNeon) green else blue,
                    onClick = onLearnClick,
                    modifier = Modifier.weight(1f)
                )
                AppleStatPill(
                    label = tr("W nauce", "Started"),
                    count = learningCount,
                    tint = if (isAppleNeon) (if (lc.isDark) Color(0xFFFF5A78) else Color(0xFFB91C3C)) else lc.accentPurple,
                    onClick = onStartedClick,
                    modifier = Modifier.weight(1f)
                )
                AppleStatPill(
                    label = tr("Znam", "Known"),
                    count = knownCount,
                    tint = if (isAppleNeon) blue else green,
                    onClick = onKnownClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RingMetricRow(
    label: String,
    value: String,
    target: String,
    accent: Color,
    semanticOverride: String? = null
) {
    val lc = LexiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (semanticOverride != null) Modifier.clearAndSetSemantics {
                    contentDescription = semanticOverride
                } else Modifier
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp)
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = lc.textPrimary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = target,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = lc.textMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AppleStatPill(
    label: String,
    count: Int,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pillShape = RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .bounceClick(pressedScale = 0.96f, interactionSource = interaction)
            .clip(pillShape)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            ),
        color = lc.elevated.copy(alpha = if (lc.isDark) 0.75f else 0.70f),
        shape = pillShape
    ) {
        CappedFontScale(maxScale = 1.20f) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = tint,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = lc.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean iOS Inset Grouped List container with subtle 20dp squircle corners.
 */
@Composable
fun AppleInsetGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val lc = LexiTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (!lc.isDark) Modifier.shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = 0.05f), spotColor = Color.Black.copy(alpha = 0.05f))
                else Modifier
            ),
        color = lc.card,
        shape = RoundedCornerShape(20.dp),
        border = AppleSystemColors.subtleCardBorder()
    ) {
        Column(content = content)
    }
}

@Composable
fun AppleInsetDivider(startInsetDp: Int = 16) {
    val lc = LexiTheme.colors
    HorizontalDivider(
        modifier = Modifier.padding(start = startInsetDp.dp),
        thickness = 0.5.dp,
        color = lc.border.copy(alpha = if (lc.isDark) 0.75f else 0.85f)
    )
}

@Composable
fun ApplePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    minHeightDp: Int = 48,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val isApple = LexiTheme.isApple
    val isAppleNeon = LexiTheme.isAppleNeon
    val lc = LexiTheme.colors
    val feedback = LocalFeedbackEngine.current
    val effectiveEnabled = enabled && !isLoading
    val keepActiveVisual = enabled || isLoading
    if (!isApple) {
        androidx.compose.material3.Button(
            onClick = {
                feedback?.click()
                onClick()
            },
            enabled = effectiveEnabled,
            modifier = modifier.heightIn(min = minHeightDp.dp),
            shape = RoundedCornerShape(12.dp),
            content = {
                if (isLoading) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = androidx.compose.material3.LocalContentColor.current
                    )
                } else {
                    content()
                }
            }
        )
        return
    }
    val shape = RoundedCornerShape(999.dp)
    val bgBrush = if (keepActiveVisual) {
        AppleSystemColors.primaryGradientBrush()
    } else {
        Brush.linearGradient(
            if (lc.isDark) listOf(lc.elevated, lc.elevated)
            else listOf(Color(0xFFD1D1D6), Color(0xFFD1D1D6))
        )
    }
    val borderMod = if (isAppleNeon && keepActiveVisual) {
        Modifier.border(1.dp, Color.White.copy(alpha = if (lc.isDark) 0.14f else 0.18f), shape)
    } else Modifier
    val fgColor = when {
        keepActiveVisual -> Color.White
        !lc.isDark -> Color(0xFF505056)
        else -> lc.textMuted
    }
    val interaction = remember { MutableInteractionSource() }
    CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides fgColor,
        androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.labelLarge
    ) {
        Row(
            modifier = modifier
                .heightIn(min = minHeightDp.dp)
                .bounceClick(pressedScale = 0.96f, interactionSource = interaction)
                .clip(shape)
                .background(bgBrush)
                .then(borderMod)
                .clickable(
                    enabled = effectiveEnabled,
                    role = androidx.compose.ui.semantics.Role.Button,
                    interactionSource = interaction,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = {
                        feedback?.click()
                        onClick()
                    }
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            } else {
                content()
            }
        }
    }
}

data class GlassNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val isLocked: Boolean = false
)

/**
 * Floating iOS 26 Liquid Glass capsule bottom navigation bar.
 */
@Composable
fun LiquidGlassBottomBar(
    items: List<GlassNavItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    val isAppleNeon = LexiTheme.isAppleNeon
    val glassBg = if (lc.isDark) Color(0xE01C1C20) else Color(0xEBF9F9FC)
    val borderBrush = remember(lc.isDark, isAppleNeon) {
        Brush.verticalGradient(
            colors = if (lc.isDark) {
                if (isAppleNeon) listOf(Color(0x57FF5CA8), Color(0x28C084FC))
                else listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))
            } else {
                listOf(Color.White.copy(alpha = 0.96f), Color.Black.copy(alpha = 0.09f))
            }
        )
    }
    val activeAccent = AppleSystemColors.blueTint()
    val activePillBg = activeAccent.copy(alpha = if (lc.isDark) 0.18f else 0.11f)
    val baseDensity = LocalDensity.current
    val cappedDensity = remember(baseDensity) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale.coerceAtMost(1.15f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (lc.isDark) 18.dp else 14.dp,
                    shape = RoundedCornerShape(999.dp),
                    ambientColor = Color.Black.copy(alpha = if (lc.isDark) 0.55f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (lc.isDark) 0.55f else 0.14f)
                ),
            shape = RoundedCornerShape(999.dp),
            color = glassBg,
            border = BorderStroke(1.dp, borderBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = selectedRoute == item.route
                    val tint = when {
                        selected -> activeAccent
                        item.isLocked -> lc.textMuted
                        else -> lc.textMuted
                    }
                    val interaction = remember { MutableInteractionSource() }
                    val statusDesc = when {
                        item.isLocked -> com.engapp.lexiflow.ui.i18n.tr("Pro, zablokowane", "Pro, locked")
                        item.badgeCount > 0 -> com.engapp.lexiflow.ui.i18n.tr(
                            "${item.badgeCount} do powtórki",
                            "${item.badgeCount} due"
                        )
                        else -> null
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) activePillBg else Color.Transparent)
                            .then(
                                if (statusDesc != null) {
                                    Modifier.semantics {
                                        stateDescription = statusDesc
                                    }
                                } else Modifier
                            )
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                interactionSource = interaction,
                                indication = androidx.compose.foundation.LocalIndication.current,
                                onClick = { onSelect(item.route) }
                            )
                            .padding(vertical = 7.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CompositionLocalProvider(LocalDensity provides cappedDensity) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (item.isLocked) {
                                    BadgedBox(
                                        badge = {
                                            Box(
                                                modifier = Modifier
                                                    .clearAndSetSemantics {}
                                                    .size(13.dp)
                                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                                    .background(lc.elevated),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = null,
                                                    tint = activeAccent,
                                                    modifier = Modifier.size(9.dp)
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                } else if (item.badgeCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(modifier = Modifier.clearAndSetSemantics {}) {
                                                Text(
                                                    text = if (item.badgeCount > 99) "99+" else "${item.badgeCount}",
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Text(
                                    text = item.label,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
