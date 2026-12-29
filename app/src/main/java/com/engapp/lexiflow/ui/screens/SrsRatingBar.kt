package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engapp.lexiflow.domain.ReviewQuality
import com.engapp.lexiflow.domain.SrsScheduler
import com.engapp.lexiflow.domain.SrsState
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme

@Composable
internal fun SrsRatingBar(
    srsState: SrsState,
    lang: AppLang,
    onSelectQuality: (ReviewQuality) -> Unit,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    val ratingColors = if (LexiTheme.isApple) {
        if (LexiTheme.isAppleNeon) {
            if (lc.isDark) {
                listOf(
                    ReviewQuality.AGAIN to Color(0xFFC8193B),
                    ReviewQuality.HARD to Color(0xFF9D174D),
                    ReviewQuality.GOOD to Color(0xFFD91B60),
                    ReviewQuality.EASY to Color(0xFF7E22CE)
                )
            } else {
                listOf(
                    ReviewQuality.AGAIN to Color(0xFFB91C3C),
                    ReviewQuality.HARD to Color(0xFF831843),
                    ReviewQuality.GOOD to Color(0xFFB81862),
                    ReviewQuality.EASY to Color(0xFF6D28D9)
                )
            }
        } else if (lc.isDark) {
            listOf(
                ReviewQuality.AGAIN to Color(0xFFB81D2B),
                ReviewQuality.HARD to Color(0xFFB45309),
                ReviewQuality.GOOD to Color(0xFF0055B8),
                ReviewQuality.EASY to Color(0xFF146C2E)
            )
        } else {
            listOf(
                ReviewQuality.AGAIN to Color(0xFFC82333),
                ReviewQuality.HARD to Color(0xFFA65900),
                ReviewQuality.GOOD to Color(0xFF0055B8),
                ReviewQuality.EASY to Color(0xFF1A7F37)
            )
        }
    } else {
        listOf(
            ReviewQuality.AGAIN to Color(0xFFBE123C),
            ReviewQuality.HARD to Color(0xFFB45309),
            ReviewQuality.GOOD to BrandPurple,
            ReviewQuality.EASY to Color(0xFF0E7490)
        )
    }

    @Composable
    fun RatingButton(quality: ReviewQuality, accent: Color, btnModifier: Modifier) {
        val interval = SrsScheduler.previewIntervalLabel(srsState, quality, lang)
        Button(
            onClick = { onSelectQuality(quality) },
            modifier = btnModifier.heightIn(min = 58.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    quality.label(lang),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    interval,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // Switch to a 2x2 grid at large font scales (>125%) so Polish labels never clip.
    if (LocalDensity.current.fontScale > 1.25f) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RatingButton(ratingColors[0].first, ratingColors[0].second, Modifier.weight(1f))
                RatingButton(ratingColors[1].first, ratingColors[1].second, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RatingButton(ratingColors[2].first, ratingColors[2].second, Modifier.weight(1f))
                RatingButton(ratingColors[3].first, ratingColors[3].second, Modifier.weight(1f))
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ratingColors.forEach { (quality, accent) ->
                RatingButton(quality, accent, Modifier.weight(1f))
            }
        }
    }
}
