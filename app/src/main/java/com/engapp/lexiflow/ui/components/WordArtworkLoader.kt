package com.engapp.lexiflow.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object ArtworkBitmapCache {
    private val maxKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 8L)
        .toInt()
        .coerceIn(8 * 1024, 24 * 1024)

    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val kb = value.asAndroidBitmap().allocationByteCount / 1024
            return kb.coerceAtLeast(1)
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
    fun evict(key: String) {
        cache.remove(key)
    }
    fun clearAll() {
        cache.evictAll()
    }
}

fun clearArtworkMemoryCache() {
    ArtworkBitmapCache.clearAll()
}

private fun rgb565Options(): BitmapFactory.Options = BitmapFactory.Options().apply {
    inPreferredConfig = Bitmap.Config.RGB_565
}

private suspend fun loadEntryBitmap(
    context: Context,
    customImagePath: String,
    artAssetKey: String,
    visualScene: String
): ImageBitmap? = withContext(Dispatchers.IO) {
    // 1. Custom user / AI-generated image on disk
    if (customImagePath.isNotBlank()) {
        val f = File(customImagePath)
        if (f.exists() && f.length() > 100L) {
            val cacheKey = "file:$customImagePath:${f.lastModified()}"
            ArtworkBitmapCache.get(cacheKey)?.let { return@withContext it }
            val decoded = runCatching { BitmapFactory.decodeFile(customImagePath, rgb565Options())?.asImageBitmap() }.getOrNull()
            if (decoded != null) {
                ArtworkBitmapCache.put(cacheKey, decoded)
                return@withContext decoded
            }
        }
    }

    // 2. Per-word flagship bundled WebP artwork
    if (artAssetKey.isNotBlank()) {
        val key = "asset:$artAssetKey"
        ArtworkBitmapCache.get(key)?.let { return@withContext it }
        val decoded = runCatching {
            context.assets.open("art/$artAssetKey.webp").use {
                BitmapFactory.decodeStream(it, null, rgb565Options())?.asImageBitmap()
            }
        }.getOrNull()
        if (decoded != null) {
            ArtworkBitmapCache.put(key, decoded)
            return@withContext decoded
        }
    }

    // 3. Semantic scene bundled WebP artwork (24 cohesive Pixar 3D scenes)
    val sceneKey = visualScene.trim().lowercase().ifBlank { "prism" }
    val key = "asset:$sceneKey"
    ArtworkBitmapCache.get(key)?.let { return@withContext it }
    val decoded = runCatching {
        context.assets.open("art/$sceneKey.webp").use {
            BitmapFactory.decodeStream(it, null, rgb565Options())?.asImageBitmap()
        }
    }.getOrNull()
    if (decoded != null) {
        ArtworkBitmapCache.put(key, decoded)
        return@withContext decoded
    }

    null
}

@Composable
fun WordIllustrationImage(
    entry: VocabEntryEntity,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    blurred: Boolean = false,
    contentDescription: String? = null
) {
    WordIllustrationImage(
        term = entry.term,
        visualScene = entry.visualScene,
        artAssetKey = entry.artAssetKey,
        customImagePath = entry.customImagePath,
        modifier = modifier,
        contentScale = contentScale,
        blurred = blurred,
        contentDescription = contentDescription
    )
}

@Composable
fun WordIllustrationImage(
    term: String,
    visualScene: String,
    modifier: Modifier = Modifier,
    artAssetKey: String = "",
    customImagePath: String = "",
    contentScale: ContentScale = ContentScale.Crop,
    blurred: Boolean = false,
    contentDescription: String? = null
) {
    val context = LocalContext.current
    val sceneKey = visualScene.trim().lowercase().ifBlank { "prism" }
    val exactCached = androidx.compose.runtime.remember(customImagePath, artAssetKey, sceneKey) {
        if (customImagePath.isBlank()) {
            if (artAssetKey.isNotBlank()) {
                ArtworkBitmapCache.get("asset:$artAssetKey")
            } else {
                ArtworkBitmapCache.get("asset:$sceneKey")
            }
        } else {
            null
        }
    }
    val scenePlaceholder = androidx.compose.runtime.remember(customImagePath, artAssetKey, sceneKey) {
        if (customImagePath.isBlank() && artAssetKey.isNotBlank() && exactCached == null) {
            ArtworkBitmapCache.get("asset:$sceneKey")
        } else {
            null
        }
    }
    val bitmap by produceState<ImageBitmap?>(
        initialValue = exactCached ?: scenePlaceholder,
        key1 = customImagePath,
        key2 = artAssetKey,
        key3 = sceneKey
    ) {
        value = exactCached ?: scenePlaceholder
        if (exactCached == null || customImagePath.isNotBlank()) {
            value = loadEntryBitmap(context, customImagePath, artAssetKey, sceneKey)
        }
    }

    val blurRadius by animateDpAsState(
        targetValue = if (blurred) 22.dp else 0.dp,
        animationSpec = tween(durationMillis = 320),
        label = "art_blur"
    )
    val loadedAlpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "art_fade"
    )
    val veilAlpha by animateFloatAsState(
        targetValue = if (blurred) 0.42f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "art_veil"
    )

    val lc = LexiTheme.colors
    Box(modifier = modifier.background(lc.elevated)) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(loadedAlpha)
                    .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
            )
            if (veilAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF141020).copy(alpha = veilAlpha))
                )
            }
        } else {
            WordVisualThumbnail(
                term = term,
                visualScene = visualScene,
                size = 64.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurred) Modifier.blur(18.dp) else Modifier)
            )
        }
    }
}

@Composable
fun PointsToastOverlay(
    delta: Int?,
    modifier: Modifier = Modifier
) {
    val lc = LexiTheme.colors
    var lastPositiveDelta by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(delta) {
        if (delta != null && delta > 0) {
            lastPositiveDelta = delta
        }
    }
    AnimatedVisibility(
        visible = delta != null && delta > 0,
        enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
        exit = fadeOut(tween(260)) + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        Surface(
            color = lc.card.copy(alpha = 0.96f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.7f)),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DiamondCoinIcon(modifier = Modifier.size(18.dp))
                val shownDelta = delta?.takeIf { it > 0 } ?: lastPositiveDelta
                Text(
                    text = tr("+$shownDelta pkt", "+$shownDelta pts"),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = lc.accentGold
                )
            }
        }
    }
}

@Composable
fun GradientPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    heightDp: Int = 54
) {
    val feedback = com.engapp.lexiflow.ui.feedback.LocalFeedbackEngine.current
    val interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isApple = LexiTheme.isApple
    val isAppleNeon = LexiTheme.isAppleNeon
    val lc = LexiTheme.colors
    val isDark = lc.isDark
    val shape = if (isApple) RoundedCornerShape(999.dp) else RoundedCornerShape(16.dp)
    val disabledBg = if (!isDark) lc.elevated else Color(0xFF3A3A4A)
    val disabledText = if (!isDark) lc.textSecondary else Color.White.copy(alpha = 0.55f)
    val glowColor = AppleSystemColors.primaryGlowColor()
    val shadowModifier = if (isApple && enabled) {
        Modifier.shadow(
            elevation = if (isDark) 10.dp else 6.dp,
            shape = shape,
            ambientColor = glowColor.copy(alpha = if (isDark) 0.42f else 0.24f),
            spotColor = glowColor.copy(alpha = if (isDark) 0.42f else 0.24f)
        )
    } else Modifier
    val borderModifier = if (isAppleNeon && enabled) {
        Modifier.border(1.dp, Color.White.copy(alpha = if (isDark) 0.14f else 0.18f), shape)
    } else Modifier
    val bgModifier = when {
        !enabled -> Modifier.background(disabledBg)
        isApple -> Modifier.background(AppleSystemColors.primaryGradientBrush())
        else -> Modifier.background(Brush.horizontalGradient(colors = listOf(Color(0xFF7C3AED), Color(0xFF5B3FD9), Color(0xFF0E7490))))
    }
    Box(
        modifier = modifier
            .bounceClick(pressedScale = 0.96f, interactionSource = interactionSource)
            .fillMaxWidth()
            .heightIn(min = heightDp.dp)
            .then(shadowModifier)
            .clip(shape)
            .then(bgModifier)
            .then(borderModifier)
            .clickable(
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Button,
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = {
                    feedback?.click()
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color.White else disabledText,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
fun DiamondCoinIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = BrandGold, radius = r, center = c)
        drawCircle(color = Color(0xFFF59E0B), radius = r * 0.78f, center = c)
        val gem = Path().apply {
            moveTo(c.x - r * 0.34f, c.y - r * 0.24f)
            lineTo(c.x + r * 0.34f, c.y - r * 0.24f)
            lineTo(c.x + r * 0.5f, c.y - r * 0.02f)
            lineTo(c.x, c.y + r * 0.46f)
            lineTo(c.x - r * 0.5f, c.y - r * 0.02f)
            close()
        }
        drawPath(gem, color = Color(0xFFFFF2B2))
    }
}

@Composable
fun DiamondPointsBadge(
    points: Int,
    modifier: Modifier = Modifier,
    darkPill: Boolean = false
) {
    val lc = LexiTheme.colors
    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
    val badgeDensity = androidx.compose.runtime.remember(baseDensity) {
        androidx.compose.ui.unit.Density(baseDensity.density, baseDensity.fontScale.coerceAtMost(1.15f))
    }
    val ptsPl = com.engapp.lexiflow.ui.i18n.plPlural(points, "punkt", "punkty", "punktów")
    val ptsEn = if (points == 1) "point" else "points"
    val pointsLabel = com.engapp.lexiflow.ui.i18n.tr("$points $ptsPl", "$points $ptsEn")
    Surface(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = pointsLabel
        },
        color = if (darkPill) lc.elevated else Color.Black.copy(alpha = 0.26f),
        shape = RoundedCornerShape(999.dp)
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides badgeDensity) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                DiamondCoinIcon(modifier = Modifier.size(18.dp))
                Text(
                    text = points.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (darkPill) lc.textPrimary else Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun PolishFlagBadge(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = com.engapp.lexiflow.ui.i18n.tr("Pokaż polskie tłumaczenie", "Toggle Polish translation")
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(
                role = androidx.compose.ui.semantics.Role.Switch,
                onClickLabel = label,
                onClick = onClick
            )
            .semantics {
                this.contentDescription = label
                this.toggleableState = if (active) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .alpha(if (active) 1f else 0.42f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = Color.White)
                drawRect(
                    color = Color(0xFFDC143C),
                    topLeft = Offset(0f, size.height / 2f),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height / 2f)
                )
            }
        }
    }
}

@Composable
fun DailyGoalCelebrationOverlay(
    pointsEarned: Int,
    dailyGoal: Int,
    onContinue: () -> Unit,
    levelBadge: String = "B1–C2"
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    val isAppleNeon = LexiTheme.isAppleNeon
    val ribbonColor = if (isApple) AppleSystemColors.BlueFill.copy(alpha = 0.78f) else Color(0xFF7DD3FC).copy(alpha = 0.88f)
    val celebrationScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(lc.bg.copy(alpha = 0.98f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(onClick = onContinue) {
                Icon(Icons.Default.Close, contentDescription = tr("Zamknij", "Close"), tint = lc.textPrimary)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(celebrationScroll),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Celebratory diamond coin with ribbons & sparkles
            Canvas(modifier = Modifier.size(210.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = size.minDimension * 0.27f

                // Confetti ribbons (cyan & purple)
                val ribbonLeft = Path().apply {
                    moveTo(cx - r * 1.15f, cy - r * 0.6f)
                    cubicTo(cx - r * 1.5f, cy - r * 1.25f, cx - r * 0.95f, cy - r * 1.35f, cx - r * 0.9f, cy - r * 1.55f)
                }
                val ribbonRight = Path().apply {
                    moveTo(cx + r * 0.9f, cy - r * 0.8f)
                    cubicTo(cx + r * 1.35f, cy - r * 1.2f, cx + r * 1.15f, cy - r * 1.45f, cx + r * 1.45f, cy - r * 1.55f)
                }
                val ribbonBotL = Path().apply {
                    moveTo(cx - r * 1.0f, cy + r * 0.65f)
                    cubicTo(cx - r * 1.6f, cy + r * 0.9f, cx - r * 1.3f, cy + r * 1.45f, cx - r * 0.7f, cy + r * 1.35f)
                }
                val ribbonBotR = Path().apply {
                    moveTo(cx + r * 0.95f, cy + r * 0.72f)
                    cubicTo(cx + r * 1.6f, cy + r * 1.0f, cx + r * 1.25f, cy + r * 1.5f, cx + r * 0.75f, cy + r * 1.25f)
                }
                listOf(ribbonLeft, ribbonRight, ribbonBotL, ribbonBotR).forEach { p ->
                    drawPath(
                        p,
                        color = ribbonColor,
                        style = Stroke(width = 10f, cap = StrokeCap.Round)
                    )
                }

                // Purple 4-point sparkles & dots
                val sparkles = listOf(
                    Offset(cx - r * 0.45f, cy - r * 1.38f) to 22f,
                    Offset(cx + r * 1.28f, cy - r * 0.1f) to 20f,
                    Offset(cx - r * 1.25f, cy + r * 0.08f) to 18f
                )
                sparkles.forEach { (pos, s) ->
                    val star = Path().apply {
                        moveTo(pos.x, pos.y - s)
                        lineTo(pos.x + s * 0.28f, pos.y - s * 0.28f)
                        lineTo(pos.x + s, pos.y)
                        lineTo(pos.x + s * 0.28f, pos.y + s * 0.28f)
                        lineTo(pos.x, pos.y + s)
                        lineTo(pos.x - s * 0.28f, pos.y + s * 0.28f)
                        lineTo(pos.x - s, pos.y)
                        lineTo(pos.x - s * 0.28f, pos.y - s * 0.28f)
                        close()
                    }
                    drawPath(star, color = when {
                        isAppleNeon -> Color(0xFFFF5CA8)
                        isApple -> Color(0xFF409CFF)
                        else -> Color(0xFFC084FC)
                    })
                }
                listOf(
                    Offset(cx + r * 0.55f, cy - r * 1.22f) to when {
                        isAppleNeon -> Color(0xFFC084FC)
                        isApple -> Color(0xFF9D9BFF)
                        else -> Color(0xFFC084FC)
                    },
                    Offset(cx - r * 1.1f, cy - r * 0.22f) to when {
                        isAppleNeon -> Color(0xFFFF2D55)
                        isApple -> Color(0xFF409CFF)
                        else -> Color(0xFFF472B6)
                    },
                    Offset(cx + r * 1.15f, cy + r * 0.65f) to when {
                        isAppleNeon -> Color(0xFFFF5CA8)
                        isApple -> Color(0xFF30D158)
                        else -> Color(0xFFC084FC)
                    },
                    Offset(cx - r * 0.35f, cy + r * 1.35f) to when {
                        isAppleNeon -> Color(0xFFFF5A78)
                        isApple -> Color(0xFFFFB340)
                        else -> Color(0xFFF472B6)
                    }
                ).forEach { (pos, col) ->
                    drawCircle(col, radius = 9f, center = pos)
                }

                // Golden medallion
                drawCircle(color = Color(0xFFFDE047), radius = r, center = Offset(cx, cy))
                drawCircle(color = BrandGold, radius = r * 0.78f, center = Offset(cx, cy))
                val gem = Path().apply {
                    moveTo(cx - r * 0.36f, cy - r * 0.26f)
                    lineTo(cx + r * 0.36f, cy - r * 0.26f)
                    lineTo(cx + r * 0.52f, cy - r * 0.02f)
                    lineTo(cx, cy + r * 0.48f)
                    lineTo(cx - r * 0.52f, cy - r * 0.02f)
                    close()
                }
                drawPath(gem, color = Color(0xFFFFF3B0))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Golden progress bar with diamond end-cap
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(lc.elevated)
                ) {
                    val frac = (pointsEarned.toFloat() / dailyGoal.coerceAtLeast(1)).coerceIn(0.1f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .height(14.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (LexiTheme.isAppleNeon) com.engapp.lexiflow.ui.components.AppleSystemColors.primaryGradientBrush()
                                else if (LexiTheme.isApple) Brush.horizontalGradient(listOf(AppleSystemColors.blueTint(), AppleSystemColors.blueTint()))
                                else Brush.horizontalGradient(listOf(Color(0xFFFFA726), Color(0xFFFFA726)))
                            )
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                DiamondCoinIcon(modifier = Modifier.size(38.dp))
            }

            Spacer(modifier = Modifier.height(34.dp))
            Text(
                text = tr("Zdobyto $pointsEarned pkt dzisiaj!", "You earned $pointsEarned points today!"),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = lc.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = tr(
                    "Gratulacje!\nDzienny cel osiągnięty.",
                    "Congratulations!\nYou have reached your daily goal."
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = lc.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 24.sp
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GradientPillButton(
                text = tr("Kontynuuj", "Continue"),
                onClick = onContinue,
                heightDp = 56
            )
            if (!LexiTheme.isApple) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = tr(
                        "Ćwicz dalej, aby utrwalić słownictwo $levelBadge",
                        "Keep practicing to strengthen $levelBadge recall"
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = lc.textMuted
                )
            }
        }
    }
}
