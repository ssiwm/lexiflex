package com.engapp.lexiflow.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.domain.ProAccessState
import com.engapp.lexiflow.domain.TrialAndProPolicy
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.ApplePrimaryButton
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.plPlural
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.BrandPurple
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProUnlockScreen(
    viewModel: LexiViewModel,
    onBack: () -> Unit
) {
    val proState by viewModel.proAccessState.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val lang = LocalAppLang.current
    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        if (!billingState.isPurchasing && !billingState.isRestoring) {
            viewModel.clearBillingMessage()
        }
    }

    DisposableEffect(lifecycleOwner) {
        viewModel.refreshBillingState()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBillingState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val priceLabel = billingState.formattedPrice.ifBlank {
        lang.pick(TrialAndProPolicy.DEFAULT_PRICE_LABEL_PL, TrialAndProPolicy.DEFAULT_PRICE_LABEL_EN)
    }

    val statusBadge: Triple<String, String, Color> = when (val s = proState) {
        is ProAccessState.ProUnlocked -> Triple(
            tr("LexiFlow Pro aktywne na zawsze ✓", "LexiFlow Pro Unlocked Forever ✓"),
            tr("Masz pełny dostęp do wszystkich funkcji bez żadnych ograniczeń.", "You have full lifetime access to every feature with zero limits."),
            if (isApple) AppleSystemColors.greenTint() else lc.accentGreenText
        )
        is ProAccessState.TrialActive -> {
            val dayWordPl = plPlural(s.daysRemaining, "dzień", "dni", "dni")
            val verbPl = plPlural(s.daysRemaining, "pozostał", "pozostały", "pozostało")
            val dayWordEn = if (s.daysRemaining == 1) "day" else "days"
            Triple(
                tr("Okres próbny: $verbPl ${s.daysRemaining} $dayWordPl", "Free Trial: ${s.daysRemaining} $dayWordEn left"),
                tr("Korzystasz ze wszystkich funkcji za darmo przez 7 dni. Potem jednorazowy zakup bez abonamentu.", "Enjoy every feature free for 7 days. Afterwards, one-time unlock with zero subscriptions."),
                if (isApple) AppleSystemColors.blueTint() else lc.accentCyan
            )
        }
        is ProAccessState.TrialExpired -> Triple(
            tr("7-dniowy okres próbny dobiegł końca", "Your 7-day free trial has ended"),
            tr("Odblokuj LexiFlow Pro raz na zawsze, aby kontynuować powtórki SRS, quizy, Audio Commute i trening AI. Twój słownik i eksport kopii zapasowej pozostają zawsze darmowe.", "Unlock LexiFlow Pro once forever to continue SRS reviews, quizzes, Audio Commute & AI coaching. Dictionary lookup & backup export remain free forever."),
            if (isApple) AppleSystemColors.orangeTint() else lc.accentGold
        )
    }

    val perks = listOf(
        Triple(
            Icons.AutoMirrored.Filled.MenuBook,
            tr("2 000 haseł B1–C2 + 20 ścieżek", "2,000 B1-C2 entries + 20 tracks"),
            tr("Pełne pakiety B1–B2 i C1–C2, idiomy, phrasal verbs i pułapki PL.", "Full B1-B2 and C1-C2 packs, idioms, phrasal verbs & Polish traps.")
        ),
        Triple(
            Icons.Default.Palette,
            tr("1 604 grafiki 3D offline", "1,604 offline 3D artworks"),
            tr("Unikalne ilustracje WebP zapisane w aplikacji dla trwałej pamięci wzrokowej.", "Bespoke WebP illustrations bundled offline for instant visual recall.")
        ),
        Triple(
            Icons.Default.Quiz,
            tr("SRS, Quiz Arena i Upgrade B2→C2", "SRS, Quiz Arena & B2→C2 Upgrade"),
            tr("Adaptacyjne powtórki SM-2, Wyzwanie Dnia i tryby egzaminacyjne.", "Adaptive SM-2 spaced repetition, Daily Challenge & exam modes.")
        ),
        Triple(
            Icons.Default.Headphones,
            tr("Audio Commute i lokalny Shadowing", "Audio Commute & local Shadowing"),
            tr("Nauka bez rąk w tle z kontrolą z ekranu blokady i porównaniem wymowy UK/US.", "Hands-free background audio & side-by-side UK/US pronunciation drills.")
        ),
        Triple(
            Icons.Default.AutoAwesome,
            tr("Czytnik artykułów, Writing Lab i Roleplay", "Article Reader, Writing Lab & Roleplay"),
            tr("Płynna analiza tekstów oraz opcjonalny coaching AI na własnym kluczu BYOK.", "Instant vocabulary extraction plus optional BYOK AI coaching.")
        ),
        Triple(
            Icons.Default.Shield,
            tr("Jednorazowy zakup · zero reklam", "One-time purchase · zero ads"),
            tr("Brak kont, abonamentów i śledzenia. Twoje dane zostają lokalnie na urządzeniu.", "No accounts, subscriptions, or tracking. Everything stays local.")
        )
    )

    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = { Text("LexiFlow Pro", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg)
            )
        },
        bottomBar = {
            if (proState !is ProAccessState.ProUnlocked) {
                Surface(
                    color = lc.bg,
                    tonalElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(thickness = 0.5.dp, color = lc.border)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ApplePrimaryButton(
                                onClick = {
                                    context.findActivity()?.let { viewModel.launchProPurchase(it) }
                                },
                                enabled = !billingState.isPendingPurchase,
                                isLoading = billingState.isPurchasing,
                                modifier = Modifier.fillMaxWidth(),
                                minHeightDp = 52
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (billingState.isPendingPurchase) {
                                        tr("Płatność oczekuje...", "Payment pending...")
                                    } else {
                                        tr("Odblokuj na zawsze · $priceLabel", "Unlock Forever · $priceLabel")
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.feedbackEngine.tick()
                                    viewModel.restoreProPurchases()
                                },
                                enabled = !billingState.isRestoring && !billingState.isPurchasing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(if (isApple) 999.dp else 14.dp)
                            ) {
                                if (billingState.isRestoring) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = tr("Przywróć zakup", "Restore Purchase"),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Status Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = lc.card,
                border = BorderStroke(1.dp, statusBadge.third.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    statusBadge.third.copy(alpha = if (lc.isDark) 0.22f else 0.12f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(statusBadge.third.copy(alpha = if (lc.isDark) 0.25f else 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (proState is ProAccessState.ProUnlocked) Icons.Default.CheckCircle else Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = statusBadge.third,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = statusBadge.first,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = lc.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = statusBadge.second,
                        style = MaterialTheme.typography.bodyMedium,
                        color = lc.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Feature Perks List
            val perksContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = tr("Co otrzymujesz w LexiFlow Pro", "Included in LexiFlow Pro"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = lc.textPrimary
                    )
                    perks.forEach { (icon, title, subtitle) ->
                        PerkRow(icon = icon, title = title, subtitle = subtitle)
                    }
                }
            }
            if (isApple) {
                AppleCard(cornerRadiusDp = 20) { perksContent() }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = lc.card),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, lc.border)
                ) { perksContent() }
            }

            // Billing Status / Feedback Banner
            billingState.statusMessage?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = (if (billingState.isError) MaterialTheme.colorScheme.error else if (isApple) AppleSystemColors.blueTint() else BrandPurple).copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        (if (billingState.isError) MaterialTheme.colorScheme.error else if (isApple) AppleSystemColors.blueTint() else BrandPurple).copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (billingState.isError) MaterialTheme.colorScheme.error else lc.textPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Text(
                text = tr(
                    "Płatność jednorazowa realizowana bezpiecznie przez Google Play (bez automatycznego odnawiania i bez subskrypcji). Po zakończeniu okresu próbnego dostęp do Słownika, Ustawień oraz eksportu kopii zapasowej JSON pozostaje zawsze bezpłatny.",
                    "One-time payment handled securely by Google Play (no auto-renewal or subscriptions). Dictionary lookup, Settings, and JSON backup export stay free forever even after the trial ends."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = lc.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PerkRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val lc = LexiTheme.colors
    val tint = if (LexiTheme.isApple) AppleSystemColors.blueTint() else lc.accentPurple
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = tint.copy(alpha = if (lc.isDark) 0.18f else 0.12f),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.padding(8.dp).size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = lc.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = lc.textSecondary
            )
        }
    }
}
