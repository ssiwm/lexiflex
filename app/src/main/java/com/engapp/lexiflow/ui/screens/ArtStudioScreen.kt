package com.engapp.lexiflow.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.AiProvider
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.GradientPillButton
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandGold
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.theme.RoseError
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArtStudioScreen(
    viewModel: LexiViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val entries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val batchState by viewModel.artBatchState.collectAsStateWithLifecycle()

    val total = entries.size
    val bundledCount = remember(entries) { entries.count { it.artAssetKey.isNotBlank() && it.customImagePath.isBlank() } }
    val customCount = remember(entries) { entries.count { it.customImagePath.isNotBlank() } }
    val uniqueCount = bundledCount + customCount
    val toLearnMissing = remember(entries) {
        entries.count {
            it.knowledgeState == KnowledgeState.TO_LEARN && it.artAssetKey.isBlank() && it.customImagePath.isBlank()
        }
    }

    val imageProviderReady = settings.hasActiveKey() &&
        (settings.activeProvider == AiProvider.GEMINI || settings.activeProvider == AiProvider.OPENAI)

    val latestPreview by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = batchState.lastSavedPath
    ) {
        value = if (batchState.lastSavedPath.isBlank()) null
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val f = File(batchState.lastSavedPath)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
            }.getOrNull()
        }
    }

    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = { Text(tr("Studio grafik 3D", "3D Art Studio"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = tr("Ustawienia AI", "AI Settings"))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Coverage Hero Card
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, (if (isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = (if (isApple) AppleSystemColors.indigoTint() else BrandPurple).copy(alpha = if (lc.isDark) 0.22f else 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Palette, contentDescription = null, tint = lc.accentPurple)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Pokrycie grafikami 3D", "Unique 3D Art Coverage"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                            if (!isApple) {
                                Text(
                                    tr("Każde hasło ma też 1 z 24 spójnych scen 3D", "Every entry also has 1 of 24 cohesive 3D scenes"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "$uniqueCount / $total",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = lc.textPrimary
                        )
                        Text(
                            text = tr(
                                "${if (total > 0) (uniqueCount * 100) / total else 0}% unikalnych 1:1",
                                "${if (total > 0) (uniqueCount * 100) / total else 0}% unique 1:1"
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = lc.accentCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Dual-color progress bar (Bundled + AI Custom)
                    val bundledColor = if (isApple) AppleSystemColors.BlueFill else BrandPurple
                    val customColor = if (isApple) AppleSystemColors.indigoTint() else BrandCyan
                    val coverageDesc = tr(
                        "Pokrycie grafik: wbudowane $bundledCount, wygenerowane $customCount, łącznie $total",
                        "Artwork coverage: bundled $bundledCount, generated $customCount, total $total"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(lc.elevated)
                            .semantics {
                                contentDescription = coverageDesc
                            }
                    ) {
                        val bFrac = if (total > 0) bundledCount.toFloat() / total else 0f
                        val cFrac = if (total > 0) customCount.toFloat() / total else 0f
                        val rFrac = (1f - bFrac - cFrac).coerceAtLeast(0f)
                        if (bFrac > 0f) Box(Modifier.weight(bFrac).height(12.dp).background(bundledColor))
                        if (cFrac > 0f) Box(Modifier.weight(cFrac).height(12.dp).background(customColor))
                        if (rFrac > 0.001f) Box(Modifier.weight(rFrac).height(12.dp))
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("● ${tr("W aplikacji (offline)", "Bundled offline")}: $bundledCount", style = MaterialTheme.typography.labelSmall, color = if (isApple) AppleSystemColors.blueTint() else lc.accentPurple)
                        Text("● ${tr("Wygenerowane na urządzeniu", "Generated on device")}: $customCount", style = MaterialTheme.typography.labelSmall, color = if (isApple) AppleSystemColors.indigoTint() else lc.accentCyan)
                    }
                }
            }

            // Provider Status & Auto-Generate Toggle
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, lc.border)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Auto-generuj grafikę 3D przy otwarciu", "Auto-generate unique 3D art on view"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                            if (!isApple) {
                                Text(
                                    tr(
                                        "Używa Twojego klucza Gemini/OpenAI przy otwarciu karty (zapis jako ~35 KB WebP).",
                                        "Uses each word's bespoke 3D illustration prompt when you open it in Knowledge Map or Word Detail (saved as ~35 KB WebP)."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.autoGenerateArt,
                            onCheckedChange = { enabled -> viewModel.updateSettingsField { it.copy(autoGenerateArt = enabled) } }
                        )
                    }

                    if (!imageProviderReady) {
                        val warnCol = if (isApple) AppleSystemColors.orangeTint() else BrandGold
                        Surface(
                            color = warnCol.copy(alpha = if (lc.isDark) 0.14f else 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, lc.accentGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tr("Wymagany klucz Gemini lub OpenAI", "Gemini or OpenAI Key Needed"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = lc.accentGold)
                                    Text(
                                        if (settings.activeProvider == com.engapp.lexiflow.data.local.AiProvider.CLAUDE) {
                                            tr(
                                                "Aktywny dostawca Claude nie generuje obrazów. Dodaj klucz Gemini lub OpenAI w Ustawieniach.",
                                                "Claude does not support image generation. Add a Gemini or OpenAI API key in Settings."
                                            )
                                        } else {
                                            tr(
                                                "Dodaj klucz Google AI Studio (Gemini) lub OpenAI w Ustawieniach, aby odblokować generowanie grafik 3D na żywo.",
                                                "Add a Google AI Studio (Gemini) or OpenAI API key in Settings to unlock live 3D image generation."
                                            )
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = lc.textSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(onClick = onOpenSettings, shape = RoundedCornerShape(10.dp)) {
                                    Text(tr("Ustawienia", "Settings"), maxLines = 1)
                                }
                            }
                        }
                    } else {
                        Text(
                            tr(
                                "Aktywny silnik: ${settings.activeProvider.displayName} (kompresja 512×512 WebP)",
                                "Active Engine: ${settings.activeProvider.displayName} (compressed 512×512 WebP cache)"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = lc.accentCyan
                        )
                    }
                }
            }

            // Batch Generator Controls
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, lc.border)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(tr("Generator wsadowy w aplikacji", "In-App Batch Generator"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lc.textPrimary)

                    if (batchState.isRunning) {
                        val frac = if (batchState.total > 0) batchState.completed.toFloat() / batchState.total else 0f
                        Text(
                            tr(
                                "Generowanie ${batchState.completed + 1} / ${batchState.total}: ${batchState.currentTerm}",
                                "Generating ${batchState.completed + 1} / ${batchState.total}: ${batchState.currentTerm}"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = lc.accentCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                            color = if (isApple) AppleSystemColors.blueTint() else BrandCyan,
                            trackColor = lc.elevated
                        )
                        Button(
                            onClick = { viewModel.cancelBatchArtGeneration() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isApple) AppleSystemColors.RedFill else Color(0xFFBE123C),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(if (isApple) 999.dp else 14.dp)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Zatrzymaj generowanie", "Stop Batch Generation"), fontWeight = FontWeight.Bold)
                        }
                    } else {
                        val missingTotal = (total - uniqueCount).coerceAtLeast(0)
                        if (missingTotal == 0 && total > 0) {
                            Surface(
                                color = (if (isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, lc.accentCyan.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = lc.accentCyan, modifier = Modifier.size(20.dp))
                                    Text(
                                        tr(
                                            "100% gotowe — wszystkie $total haseł mają własną grafikę 3D!",
                                            "100% Complete — All $total entries have dedicated 3D art!"
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = lc.accentCyan
                                    )
                                }
                            }
                        } else {
                            GradientPillButton(
                                text = tr("Wygeneruj kolejne ${minOf(25, missingTotal)} brakujące", "Generate Next ${minOf(25, missingTotal)} Missing"),
                                onClick = { viewModel.startBatchArtGeneration(onlyToLearn = false, limit = 25) },
                                enabled = imageProviderReady,
                                heightDp = 50
                            )
                            if (toLearnMissing > 0) {
                                OutlinedButton(
                                    onClick = { viewModel.startBatchArtGeneration(onlyToLearn = true, limit = 0) },
                                    enabled = imageProviderReady,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(if (isApple) 999.dp else 14.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(tr("Wygeneruj wszystkie 'Do nauki' ($toLearnMissing)", "Generate All 'To Learn' ($toLearnMissing missing)"))
                                }
                            }
                        }
                    }

                    batchState.error?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = lc.accentGold)
                    }
                    if (!batchState.isRunning && batchState.completed > 0) {
                        Text(
                            tr(
                                "Ostatnia partia zakończona: zapisano ${batchState.completed} / ${batchState.total} unikalnych grafik!",
                                "Last batch finished: ${batchState.completed} / ${batchState.total} unique artworks saved!"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = lc.accentCyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    val previewBmp = latestPreview
                    if (previewBmp != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                bitmap = previewBmp,
                                contentDescription = tr("Ostatnio wygenerowana grafika", "Latest generated art"),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp))
                            )
                            Text(
                                tr(
                                    "Ostatnio zapisana ilustracja 3D\n(512×512 WebP)",
                                    "Latest saved 3D illustration\n(512×512 WebP)"
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Offline PC Baker Script Guide (shown only in Neon/power-user mode)
            if (!isApple) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = lc.cardSubtle),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, lc.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Terminal, contentDescription = null, tint = lc.accentCyan, modifier = Modifier.size(18.dp))
                            Text(tr("Wbuduj wszystkie grafiki offline do APK", "Bake All Artwork Offline into APK"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lc.textPrimary)
                        }
                        Text(
                            tr(
                                "Uruchom lokalny skrypt wsadowy na komputerze, aby uzupełnić wszystkie hasła w app/src/main/assets/art/:",
                                "Run the resumable local batch script on your PC to fill every remaining entry in app/src/main/assets/art/:"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = lc.codeBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "python tools/generate_all_art.py --provider gemini --band 1",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = lc.accentCyan,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
