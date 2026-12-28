package com.engapp.lexiflow.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class ArtPalette(
    val bgStart: Color,
    val bgEnd: Color,
    val accent: Color,
    val highlight: Color
)

private val palettes = listOf(
    ArtPalette(Color(0xFF1E1B4B), Color(0xFF312E81), Color(0xFF2DD4BF), Color(0xFFC4B5FD)),
    ArtPalette(Color(0xFF0F172A), Color(0xFF1E3A5F), Color(0xFF38BDF8), Color(0xFFFDE68A)),
    ArtPalette(Color(0xFF1F1635), Color(0xFF4C1D95), Color(0xFFFBBF24), Color(0xFFDDD6FE)),
    ArtPalette(Color(0xFF062E2A), Color(0xFF0F766E), Color(0xFF5EEAD4), Color(0xFFFEF08A)),
    ArtPalette(Color(0xFF2A1429), Color(0xFF6B214A), Color(0xFFFB7185), Color(0xFFFDE68A)),
    ArtPalette(Color(0xFF182230), Color(0xFF334155), Color(0xFF818CF8), Color(0xFF67E8F9)),
    ArtPalette(Color(0xFF231F20), Color(0xFF3E2C59), Color(0xFF34D399), Color(0xFFE9D5FF)),
    ArtPalette(Color(0xFF172554), Color(0xFF1E40AF), Color(0xFF67E8F9), Color(0xFFFCD34D)),
)

private val knownScenes = listOf(
    "radar", "mist", "balance", "compass", "lens", "prism", "shield", "sword",
    "hourglass", "bridge", "spark", "quill", "chess", "wave", "mountain", "key",
    "gears", "mask", "knot", "seed", "anchor", "tightrope", "lantern", "megaphone"
)

private fun resolveScene(scene: String, term: String): String {
    val clean = scene.trim().lowercase()
    return if (clean in knownScenes) clean else knownScenes[abs(term.hashCode()) % knownScenes.size]
}

private fun resolvePalette(term: String): ArtPalette =
    palettes[abs(term.lowercase().hashCode()) % palettes.size]

@Composable
fun WordVisualBanner(
    term: String,
    visualScene: String,
    visualMetaphor: String,
    cefrLevel: String,
    registerTag: String,
    entryType: String,
    modifier: Modifier = Modifier,
    height: Dp = 166.dp
) {
    val palette = resolvePalette(term)
    val scene = resolveScene(visualScene, term)
    val seed = abs(term.lowercase().hashCode())

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(palette.bgStart, palette.bgEnd)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawEditorialBackdrop(palette, seed)
            drawSceneSymbol(
                scene = scene,
                cx = size.width * 0.50f,
                cy = size.height * 0.45f,
                unit = size.minDimension * 0.34f,
                accent = palette.accent,
                highlight = palette.highlight
            )
        }

        // Top tags
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.28f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = scene.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.highlight,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = palette.accent.copy(alpha = 0.24f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = cefrLevel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = registerTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Bottom metaphor caption
        if (visualMetaphor.isNotBlank()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                color = Color.Black.copy(alpha = 0.36f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = visualMetaphor,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.94f),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
fun WordVisualThumbnail(
    term: String,
    visualScene: String,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    val palette = resolvePalette(term)
    val scene = resolveScene(visualScene, term)
    val seed = abs(term.lowercase().hashCode())

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(palette.bgStart, palette.bgEnd)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = palette.accent.copy(alpha = 0.14f),
                radius = this.size.minDimension * 0.45f,
                center = Offset(
                    x = this.size.width * (0.28f + (seed % 5) * 0.1f),
                    y = this.size.height * 0.28f
                )
            )
            drawSceneSymbol(
                scene = scene,
                cx = this.size.width * 0.5f,
                cy = this.size.height * 0.5f,
                unit = this.size.minDimension * 0.31f,
                accent = palette.accent,
                highlight = palette.highlight
            )
        }
    }
}

private fun DrawScope.drawEditorialBackdrop(palette: ArtPalette, seed: Int) {
    val glowX = size.width * (0.2f + (seed % 7) * 0.1f)
    val glowY = size.height * (0.25f + (seed % 3) * 0.2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.accent.copy(alpha = 0.24f), Color.Transparent),
            center = Offset(glowX, glowY),
            radius = size.minDimension * 0.95f
        ),
        radius = size.minDimension * 0.95f,
        center = Offset(glowX, glowY)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.highlight.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.2f),
            radius = size.minDimension * 0.7f
        ),
        radius = size.minDimension * 0.7f,
        center = Offset(size.width * 0.85f, size.height * 0.2f)
    )
    // Subtle decorative dot grid
    val step = size.minDimension * 0.16f
    var x = step
    while (x < size.width - step * 0.5f) {
        drawLine(
            color = Color.White.copy(alpha = 0.045f),
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1f
        )
        x += step
    }
    // Orbit ring unique per word
    drawCircle(
        color = palette.highlight.copy(alpha = 0.12f),
        radius = size.minDimension * (0.34f + (seed % 4) * 0.06f),
        center = Offset(size.width * 0.5f, size.height * 0.45f),
        style = Stroke(width = 1.6f)
    )
}

private fun DrawScope.drawSceneSymbol(
    scene: String,
    cx: Float,
    cy: Float,
    unit: Float,
    accent: Color,
    highlight: Color
) {
    val strokeW = (unit * 0.14f).coerceAtLeast(2.2f)
    val fineW = (unit * 0.09f).coerceAtLeast(1.5f)
    when (scene) {
        "radar" -> {
            listOf(0.35f, 0.68f, 1.0f).forEachIndexed { idx, f ->
                drawCircle(accent.copy(alpha = 0.9f - idx * 0.22f), unit * f, Offset(cx, cy), style = Stroke(fineW))
            }
            drawLine(highlight, Offset(cx, cy), Offset(cx + unit * 0.72f, cy - unit * 0.62f), strokeW, StrokeCap.Round)
            drawCircle(highlight, unit * 0.14f, Offset(cx, cy))
            drawCircle(highlight, unit * 0.09f, Offset(cx + unit * 0.42f, cy + unit * 0.35f))
        }
        "mist" -> {
            listOf(-0.45f, -0.1f, 0.25f, 0.58f).forEachIndexed { idx, dy ->
                val span = unit * (0.95f - (idx % 2) * 0.22f)
                val shift = if (idx % 2 == 0) -unit * 0.12f else unit * 0.15f
                drawLine(
                    (if (idx % 2 == 0) accent else highlight).copy(alpha = 0.85f - idx * 0.12f),
                    Offset(cx - span + shift, cy + unit * dy),
                    Offset(cx + span + shift, cy + unit * dy),
                    strokeW * 1.15f,
                    StrokeCap.Round
                )
            }
        }
        "balance" -> {
            drawLine(highlight, Offset(cx, cy - unit * 0.85f), Offset(cx, cy + unit * 0.82f), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(cx - unit * 0.95f, cy - unit * 0.48f), Offset(cx + unit * 0.95f, cy - unit * 0.48f), strokeW, StrokeCap.Round)
            drawLine(highlight, Offset(cx - unit * 0.45f, cy + unit * 0.82f), Offset(cx + unit * 0.45f, cy + unit * 0.82f), strokeW, StrokeCap.Round)
            drawLine(accent.copy(alpha = 0.8f), Offset(cx - unit * 0.85f, cy - unit * 0.48f), Offset(cx - unit * 0.85f, cy + unit * 0.18f), fineW)
            drawLine(accent.copy(alpha = 0.8f), Offset(cx + unit * 0.85f, cy - unit * 0.48f), Offset(cx + unit * 0.85f, cy + unit * 0.18f), fineW)
            drawCircle(highlight, unit * 0.2f, Offset(cx - unit * 0.85f, cy + unit * 0.28f), style = Stroke(fineW))
            drawCircle(highlight, unit * 0.2f, Offset(cx + unit * 0.85f, cy + unit * 0.28f), style = Stroke(fineW))
        }
        "compass" -> {
            drawCircle(accent, unit * 0.92f, Offset(cx, cy), style = Stroke(strokeW))
            val path = Path().apply {
                moveTo(cx, cy - unit * 0.72f)
                lineTo(cx + unit * 0.24f, cy)
                lineTo(cx, cy + unit * 0.72f)
                lineTo(cx - unit * 0.24f, cy)
                close()
            }
            drawPath(path, highlight.copy(alpha = 0.92f))
            drawCircle(accent, unit * 0.14f, Offset(cx, cy))
        }
        "lens" -> {
            drawCircle(accent, unit * 0.65f, Offset(cx - unit * 0.14f, cy - unit * 0.14f), style = Stroke(strokeW * 1.15f))
            drawCircle(highlight.copy(alpha = 0.25f), unit * 0.56f, Offset(cx - unit * 0.14f, cy - unit * 0.14f))
            drawLine(highlight, Offset(cx + unit * 0.34f, cy + unit * 0.34f), Offset(cx + unit * 0.86f, cy + unit * 0.86f), strokeW * 1.4f, StrokeCap.Round)
        }
        "prism" -> {
            val tri = Path().apply {
                moveTo(cx, cy - unit * 0.88f)
                lineTo(cx + unit * 0.92f, cy + unit * 0.74f)
                lineTo(cx - unit * 0.92f, cy + unit * 0.74f)
                close()
            }
            drawPath(tri, accent.copy(alpha = 0.22f))
            drawPath(tri, accent, style = Stroke(strokeW))
            drawLine(highlight, Offset(cx - unit * 1.1f, cy + unit * 0.1f), Offset(cx - unit * 0.2f, cy + unit * 0.05f), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(cx + unit * 0.2f, cy), Offset(cx + unit * 1.1f, cy - unit * 0.35f), fineW, StrokeCap.Round)
            drawLine(highlight, Offset(cx + unit * 0.2f, cy + unit * 0.14f), Offset(cx + unit * 1.1f, cy + unit * 0.2f), fineW, StrokeCap.Round)
        }
        "shield" -> {
            val p = Path().apply {
                moveTo(cx, cy - unit * 0.92f)
                lineTo(cx + unit * 0.78f, cy - unit * 0.52f)
                lineTo(cx + unit * 0.65f, cy + unit * 0.28f)
                lineTo(cx, cy + unit * 0.92f)
                lineTo(cx - unit * 0.65f, cy + unit * 0.28f)
                lineTo(cx - unit * 0.78f, cy - unit * 0.52f)
                close()
            }
            drawPath(p, accent.copy(alpha = 0.26f))
            drawPath(p, accent, style = Stroke(strokeW))
            drawLine(highlight, Offset(cx, cy - unit * 0.55f), Offset(cx, cy + unit * 0.58f), fineW, StrokeCap.Round)
        }
        "sword" -> {
            drawLine(highlight, Offset(cx - unit * 0.78f, cy + unit * 0.78f), Offset(cx + unit * 0.85f, cy - unit * 0.85f), strokeW * 1.2f, StrokeCap.Round)
            drawLine(accent, Offset(cx - unit * 0.62f, cy + unit * 0.16f), Offset(cx - unit * 0.16f, cy + unit * 0.62f), strokeW * 1.2f, StrokeCap.Round)
            drawCircle(accent, unit * 0.14f, Offset(cx - unit * 0.82f, cy + unit * 0.82f))
        }
        "hourglass" -> {
            val top = Path().apply {
                moveTo(cx - unit * 0.68f, cy - unit * 0.86f)
                lineTo(cx + unit * 0.68f, cy - unit * 0.86f)
                lineTo(cx, cy)
                close()
            }
            val bot = Path().apply {
                moveTo(cx, cy)
                lineTo(cx + unit * 0.68f, cy + unit * 0.86f)
                lineTo(cx - unit * 0.68f, cy + unit * 0.86f)
                close()
            }
            drawPath(top, highlight.copy(alpha = 0.35f))
            drawPath(top, accent, style = Stroke(strokeW))
            drawPath(bot, accent.copy(alpha = 0.25f))
            drawPath(bot, accent, style = Stroke(strokeW))
            drawCircle(highlight, unit * 0.1f, Offset(cx, cy + unit * 0.42f))
        }
        "bridge" -> {
            drawLine(highlight, Offset(cx - unit * 1.05f, cy + unit * 0.06f), Offset(cx + unit * 1.05f, cy + unit * 0.06f), strokeW * 1.1f, StrokeCap.Round)
            val arch = Path().apply {
                moveTo(cx - unit * 0.85f, cy + unit * 0.68f)
                quadraticTo(cx, cy - unit * 0.85f, cx + unit * 0.85f, cy + unit * 0.68f)
            }
            drawPath(arch, accent, style = Stroke(strokeW))
            drawLine(accent.copy(alpha = 0.7f), Offset(cx - unit * 0.4f, cy - unit * 0.25f), Offset(cx - unit * 0.4f, cy + unit * 0.06f), fineW)
            drawLine(accent.copy(alpha = 0.7f), Offset(cx + unit * 0.4f, cy - unit * 0.25f), Offset(cx + unit * 0.4f, cy + unit * 0.06f), fineW)
        }
        "spark" -> {
            val star = Path().apply {
                moveTo(cx, cy - unit * 0.98f)
                lineTo(cx + unit * 0.22f, cy - unit * 0.22f)
                lineTo(cx + unit * 0.98f, cy)
                lineTo(cx + unit * 0.22f, cy + unit * 0.22f)
                lineTo(cx, cy + unit * 0.98f)
                lineTo(cx - unit * 0.22f, cy + unit * 0.22f)
                lineTo(cx - unit * 0.98f, cy)
                lineTo(cx - unit * 0.22f, cy - unit * 0.22f)
                close()
            }
            drawPath(star, highlight)
            drawCircle(accent, unit * 0.16f, Offset(cx, cy))
        }
        "quill" -> {
            val feather = Path().apply {
                moveTo(cx - unit * 0.65f, cy + unit * 0.78f)
                quadraticTo(cx - unit * 0.45f, cy - unit * 0.55f, cx + unit * 0.78f, cy - unit * 0.85f)
                quadraticTo(cx + unit * 0.58f, cy + unit * 0.15f, cx - unit * 0.32f, cy + unit * 0.55f)
                close()
            }
            drawPath(feather, accent.copy(alpha = 0.38f))
            drawPath(feather, accent, style = Stroke(strokeW))
            drawLine(highlight, Offset(cx - unit * 0.78f, cy + unit * 0.9f), Offset(cx + unit * 0.65f, cy - unit * 0.68f), fineW, StrokeCap.Round)
        }
        "chess" -> {
            drawRoundRect(accent.copy(alpha = 0.32f), Offset(cx - unit * 0.68f, cy - unit * 0.15f), Size(unit * 1.36f, unit * 0.92f), CornerRadius(6f, 6f))
            drawRoundRect(accent, Offset(cx - unit * 0.68f, cy - unit * 0.15f), Size(unit * 1.36f, unit * 0.92f), CornerRadius(6f, 6f), style = Stroke(strokeW))
            drawCircle(highlight, unit * 0.34f, Offset(cx, cy - unit * 0.48f))
        }
        "wave" -> {
            listOf(-0.36f, 0f, 0.36f).forEachIndexed { idx, offset ->
                val p = Path()
                for (i in 0..24) {
                    val t = i / 24f
                    val x = cx - unit * 1.0f + t * unit * 2.0f
                    val y = cy + unit * offset + sin(t * 2f * PI.toFloat() + idx * 0.9f) * unit * 0.22f
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                drawPath(p, (if (idx == 1) highlight else accent).copy(alpha = 0.9f - idx * 0.15f), style = Stroke(strokeW, cap = StrokeCap.Round))
            }
        }
        "mountain" -> {
            val m1 = Path().apply {
                moveTo(cx - unit * 1.05f, cy + unit * 0.76f)
                lineTo(cx - unit * 0.16f, cy - unit * 0.85f)
                lineTo(cx + unit * 0.62f, cy + unit * 0.76f)
                close()
            }
            val m2 = Path().apply {
                moveTo(cx - unit * 0.08f, cy + unit * 0.76f)
                lineTo(cx + unit * 0.56f, cy - unit * 0.42f)
                lineTo(cx + unit * 1.12f, cy + unit * 0.76f)
                close()
            }
            drawPath(m1, accent.copy(alpha = 0.35f))
            drawPath(m1, accent, style = Stroke(strokeW))
            drawPath(m2, highlight.copy(alpha = 0.42f))
            drawPath(m2, highlight, style = Stroke(fineW))
        }
        "key" -> {
            drawCircle(highlight, unit * 0.42f, Offset(cx - unit * 0.45f, cy), style = Stroke(strokeW * 1.1f))
            drawLine(accent, Offset(cx - unit * 0.02f, cy), Offset(cx + unit * 0.92f, cy), strokeW * 1.1f, StrokeCap.Round)
            drawLine(accent, Offset(cx + unit * 0.58f, cy), Offset(cx + unit * 0.58f, cy + unit * 0.36f), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(cx + unit * 0.84f, cy), Offset(cx + unit * 0.84f, cy + unit * 0.28f), strokeW, StrokeCap.Round)
        }
        "gears" -> {
            val r = unit * 0.64f
            drawCircle(accent, r, Offset(cx, cy), style = Stroke(strokeW * 1.1f))
            drawCircle(highlight, unit * 0.24f, Offset(cx, cy))
            for (i in 0 until 8) {
                val angle = i * (PI / 4.0)
                drawLine(
                    accent,
                    Offset(cx + (cos(angle) * r * 1.05).toFloat(), cy + (sin(angle) * r * 1.05).toFloat()),
                    Offset(cx + (cos(angle) * r * 1.42).toFloat(), cy + (sin(angle) * r * 1.42).toFloat()),
                    strokeW * 1.2f,
                    StrokeCap.Round
                )
            }
        }
        "mask" -> {
            drawCircle(accent.copy(alpha = 0.28f), unit * 0.78f, Offset(cx, cy))
            drawCircle(accent, unit * 0.78f, Offset(cx, cy), style = Stroke(strokeW))
            drawCircle(highlight, unit * 0.14f, Offset(cx - unit * 0.28f, cy - unit * 0.16f))
            drawCircle(highlight, unit * 0.14f, Offset(cx + unit * 0.28f, cy - unit * 0.16f))
            val smile = Path().apply {
                moveTo(cx - unit * 0.34f, cy + unit * 0.28f)
                quadraticTo(cx, cy + unit * 0.55f, cx + unit * 0.34f, cy + unit * 0.28f)
            }
            drawPath(smile, highlight, style = Stroke(fineW, cap = StrokeCap.Round))
        }
        "knot" -> {
            drawCircle(accent, unit * 0.52f, Offset(cx - unit * 0.32f, cy), style = Stroke(strokeW))
            drawCircle(highlight, unit * 0.52f, Offset(cx + unit * 0.32f, cy), style = Stroke(strokeW))
            drawCircle(accent, unit * 0.14f, Offset(cx, cy))
        }
        "seed" -> {
            drawLine(accent, Offset(cx, cy + unit * 0.85f), Offset(cx, cy - unit * 0.32f), strokeW, StrokeCap.Round)
            val l1 = Path().apply {
                moveTo(cx, cy + unit * 0.1f)
                quadraticTo(cx - unit * 0.88f, cy - unit * 0.05f, cx - unit * 0.65f, cy - unit * 0.68f)
                quadraticTo(cx - unit * 0.1f, cy - unit * 0.5f, cx, cy + unit * 0.1f)
            }
            val l2 = Path().apply {
                moveTo(cx, cy - unit * 0.12f)
                quadraticTo(cx + unit * 0.85f, cy - unit * 0.24f, cx + unit * 0.66f, cy - unit * 0.85f)
                quadraticTo(cx + unit * 0.12f, cy - unit * 0.62f, cx, cy - unit * 0.12f)
            }
            drawPath(l1, highlight.copy(alpha = 0.85f))
            drawPath(l2, accent.copy(alpha = 0.9f))
        }
        "anchor" -> {
            drawCircle(highlight, unit * 0.2f, Offset(cx, cy - unit * 0.7f), style = Stroke(strokeW))
            drawLine(accent, Offset(cx, cy - unit * 0.5f), Offset(cx, cy + unit * 0.72f), strokeW * 1.1f, StrokeCap.Round)
            drawLine(accent, Offset(cx - unit * 0.42f, cy - unit * 0.16f), Offset(cx + unit * 0.42f, cy - unit * 0.16f), strokeW, StrokeCap.Round)
            val curve = Path().apply {
                moveTo(cx - unit * 0.75f, cy + unit * 0.32f)
                quadraticTo(cx, cy + unit * 1.05f, cx + unit * 0.75f, cy + unit * 0.32f)
            }
            drawPath(curve, highlight, style = Stroke(strokeW, cap = StrokeCap.Round))
        }
        "tightrope" -> {
            drawLine(accent, Offset(cx - unit * 1.1f, cy + unit * 0.32f), Offset(cx + unit * 1.1f, cy + unit * 0.32f), strokeW, StrokeCap.Round)
            drawCircle(highlight, unit * 0.28f, Offset(cx, cy - unit * 0.28f))
            drawLine(highlight, Offset(cx - unit * 0.82f, cy - unit * 0.16f), Offset(cx + unit * 0.82f, cy + unit * 0.02f), fineW, StrokeCap.Round)
        }
        "lantern" -> {
            drawCircle(highlight.copy(alpha = 0.22f), unit * 0.82f, Offset(cx, cy))
            drawRoundRect(accent.copy(alpha = 0.38f), Offset(cx - unit * 0.42f, cy - unit * 0.52f), Size(unit * 0.84f, unit * 1.04f), CornerRadius(12f, 12f))
            drawRoundRect(highlight, Offset(cx - unit * 0.42f, cy - unit * 0.52f), Size(unit * 0.84f, unit * 1.04f), CornerRadius(12f, 12f), style = Stroke(strokeW))
            drawCircle(highlight, unit * 0.2f, Offset(cx, cy))
        }
        else -> { // megaphone
            val cone = Path().apply {
                moveTo(cx - unit * 0.62f, cy - unit * 0.22f)
                lineTo(cx + unit * 0.46f, cy - unit * 0.78f)
                lineTo(cx + unit * 0.46f, cy + unit * 0.78f)
                lineTo(cx - unit * 0.62f, cy + unit * 0.22f)
                close()
            }
            drawPath(cone, accent.copy(alpha = 0.35f))
            drawPath(cone, accent, style = Stroke(strokeW))
            drawLine(highlight, Offset(cx + unit * 0.72f, cy - unit * 0.36f), Offset(cx + unit * 0.98f, cy - unit * 0.52f), fineW, StrokeCap.Round)
            drawLine(highlight, Offset(cx + unit * 0.76f, cy), Offset(cx + unit * 1.04f, cy), fineW, StrokeCap.Round)
            drawLine(highlight, Offset(cx + unit * 0.72f, cy + unit * 0.36f), Offset(cx + unit * 0.98f, cy + unit * 0.52f), fineW, StrokeCap.Round)
        }
    }
}
