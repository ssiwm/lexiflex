package com.engapp.lexiflow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engapp.lexiflow.domain.CefrProgress
import com.engapp.lexiflow.domain.LearningAnalyticsSummary
import com.engapp.lexiflow.ui.i18n.plPlural
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.theme.RoseError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearningAnalyticsCard(
    summary: LearningAnalyticsSummary,
    modifier: Modifier = Modifier,
    activeBand: LevelBand = LevelBand.ALL,
    onOpenWord: ((Long) -> Unit)? = null,
    showWeakestWords: Boolean = true
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val cardContent: @Composable () -> Unit = {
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
                    text = if (isApple) tr("Postępy", "Progress") else tr("Statystyki i postępy", "Progress & Analytics"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = lc.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Surface(
                    color = (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.18f else 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    CappedFontScale(maxScale = 1.15f) {
                        Text(
                            text = summary.retentionPercent?.let {
                                "$it% ${tr("skuteczność", "retention")}"
                            } ?: "${summary.masteryPercent}% ${tr("opanowane", "mastered")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isApple) AppleSystemColors.blueTint() else lc.accentCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // 30-day activity heatmap (5 rows x 6 cols)
            val reviewsWordPl = plPlural(summary.totalReviewsLast30, "powtórka", "powtórki", "powtórek")
            val reviewsWordEn = if (summary.totalReviewsLast30 == 1) "review" else "reviews"
            val summaryText = tr(
                "${summary.activeDaysLast30}/30 dni • ${summary.totalReviewsLast30} $reviewsWordPl • ${summary.totalPointsLast30} pkt",
                "${summary.activeDaysLast30}/30 days • ${summary.totalReviewsLast30} $reviewsWordEn • ${summary.totalPointsLast30} pts"
            )
            val activityDesc = tr("Aktywność 30 dni: $summaryText", "30-day activity: $summaryText")
            Column(
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = activityDesc
                },
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tr("Aktywność (30 dni)", "Activity (30 days)"),
                    style = MaterialTheme.typography.labelSmall,
                    color = lc.textMuted
                )
                CappedFontScale(maxScale = 1.15f) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (row in 0 until 5) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (col in 0 until 6) {
                                    val cell = summary.heatmap30Days.getOrNull(row * 6 + col)
                                    val cellColor = if (isApple) {
                                        if (LexiTheme.isAppleNeon) {
                                            when (cell?.intensity ?: 0) {
                                                4 -> Color(0xFFD61F74)
                                                3 -> Color(0xFF7E22CE)
                                                2 -> Color(0xFFFF5CA8).copy(alpha = if (lc.isDark) 0.42f else 0.30f)
                                                1 -> Color(0xFFC084FC).copy(alpha = if (lc.isDark) 0.24f else 0.18f)
                                                else -> lc.matrixEmpty
                                            }
                                        } else {
                                            when (cell?.intensity ?: 0) {
                                                4 -> AppleSystemColors.BlueFill
                                                3 -> AppleSystemColors.BlueFill.copy(alpha = if (lc.isDark) 0.90f else 0.88f)
                                                2 -> AppleSystemColors.blueTint().copy(alpha = if (lc.isDark) 0.45f else 0.35f)
                                                1 -> AppleSystemColors.blueTint().copy(alpha = if (lc.isDark) 0.24f else 0.18f)
                                                else -> lc.matrixEmpty
                                            }
                                        }
                                    } else {
                                        when (cell?.intensity ?: 0) {
                                            4 -> Color(0xFF0E7490)
                                            3 -> Color(0xFF0C667E)
                                            2 -> BrandPurple.copy(alpha = if (lc.isDark) 0.58f else 0.45f)
                                            1 -> BrandPurple.copy(alpha = if (lc.isDark) 0.30f else 0.22f)
                                            else -> lc.matrixEmpty
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(cellColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (cell != null && cell.intensity > 0) {
                                            Text(
                                                text = "${cell.dayOfMonth}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = if (cell.intensity >= 3) Color.White else lc.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = lc.textSecondary
                )
            }

            // CEFR progress bars (4 distinct WCAG-safe colors per palette)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val bands = if (isApple && LexiTheme.isAppleNeon) {
                    if (lc.isDark) {
                        listOf(
                            summary.b1 to Color(0xFF34D399),
                            summary.b2 to Color(0xFFFF5CA8),
                            summary.c1 to Color(0xFFC084FC),
                            summary.c2 to Color(0xFFFFB340)
                        )
                    } else {
                        listOf(
                            summary.b1 to Color(0xFF047857),
                            summary.b2 to Color(0xFFB81862),
                            summary.c1 to Color(0xFF6D28D9),
                            summary.c2 to Color(0xFF9A3412)
                        )
                    }
                } else if (isApple) {
                    listOf(
                        summary.b1 to AppleSystemColors.greenTint(),
                        summary.b2 to AppleSystemColors.blueTint(),
                        summary.c1 to AppleSystemColors.indigoTint(),
                        summary.c2 to AppleSystemColors.orangeTint()
                    )
                } else if (lc.isDark) {
                    listOf(
                        summary.b1 to Color(0xFF10B981),
                        summary.b2 to BrandCyan,
                        summary.c1 to Color(0xFF818CF8),
                        summary.c2 to BrandPurple
                    )
                } else {
                    listOf(
                        summary.b1 to Color(0xFF047857),
                        summary.b2 to Color(0xFF0B637A),
                        summary.c1 to Color(0xFF4338CA),
                        summary.c2 to Color(0xFF6D28D9)
                    )
                }.filter { (prog, _) ->
                    prog.total > 0 && activeBand.matchesCefr(prog.level)
                }
                bands.forEach { (progress, color) ->
                    CefrMasteryRow(progress, color)
                }
            }

            // Weakest words
            if (showWeakestWords && summary.weakestWords.isNotEmpty()) {
                val weakColor = if (isApple) AppleSystemColors.redTint() else lc.accentRoseText
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Najsłabsze słowa", "Weakest words"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = weakColor
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        summary.weakestWords.forEach { w ->
                            Surface(
                                modifier = if (onOpenWord != null) {
                                    Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).clickable { onOpenWord(w.id) }
                                } else Modifier,
                                color = weakColor.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                                shape = RoundedCornerShape(10.dp),
                                border = if (isApple) null else BorderStroke(1.dp, RoseError.copy(alpha = 0.42f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${w.term} · ${w.srsLapses}×",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = weakColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (isApple) {
        AppleCard(modifier = modifier) { cardContent() }
    } else {
        Card(
            colors = CardDefaults.cardColors(containerColor = lc.card),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, lc.border),
            modifier = modifier.fillMaxWidth()
        ) {
            cardContent()
        }
    }
}

@Composable
private fun CefrMasteryRow(progress: CefrProgress, barColor: Color) {
    val lc = LexiTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = progress.level,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = lc.textPrimary,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = tr(
                    "Opanowane: ${progress.known} • W nauce: ${progress.learning} / ${progress.total}",
                    "Mastered: ${progress.known} • Learning: ${progress.learning} / ${progress.total}"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = lc.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LinearProgressIndicator(
            progress = { progress.uncoveredFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = barColor,
            trackColor = lc.elevated
        )
    }
}
