package com.engapp.lexiflow

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.engapp.lexiflow.ui.navigation.LexiNavHost
import com.engapp.lexiflow.ui.theme.LexiFlowTheme
import com.engapp.lexiflow.ui.viewmodel.IncomingIntentEvent
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

class MainActivity : ComponentActivity() {

    private var lexiViewModel: LexiViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        val app = application as LexiFlowApp
        val vm = ViewModelProvider(this, LexiViewModel.Factory(app.container))[LexiViewModel::class.java]
        lexiViewModel = vm
        if (savedInstanceState == null) {
            handleIncomingIntent(intent, vm)
        }

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val isDark = when (settings.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }
            DisposableEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            LexiFlowTheme(
                themeMode = settings.themeMode,
                uiStyle = settings.uiStyle,
                textScale = settings.textScale,
                applePalette = settings.applePalette
            ) {
                LexiNavHost(viewModel = vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val container = (application as? LexiFlowApp)?.container ?: return
        container.repository.refreshTimeDependentStats()
        val currentLang = lexiViewModel?.settings?.value?.resolvedLang()
            ?: com.engapp.lexiflow.ui.i18n.AppLang.PL
        if (container.billingManager.hasPendingAckRetry()) {
            container.billingManager.refreshPurchases(userInitiated = false, lang = currentLang)
        }
        lifecycleScope.launch(Dispatchers.IO) {
            container.settingsStore.ensureTrialStartedAndHeartbeat()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        lexiViewModel?.let { handleIncomingIntent(intent, it) }
    }

    private fun handleIncomingIntent(intent: Intent?, vm: LexiViewModel) {
        if (intent == null) return
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return

        val readerTextExtra = intent.getStringExtra(EXTRA_READER_TEXT)
        if (!readerTextExtra.isNullOrBlank()) {
            vm.dispatchIncomingEvent(IncomingIntentEvent(readerText = readerTextExtra.take(24_000)))
            intent.removeExtra(EXTRA_READER_TEXT)
            return
        }

        val openWordId = intent.getLongExtra(EXTRA_OPEN_WORD_ID, -1L)
        if (openWordId > 0L) {
            vm.dispatchIncomingEvent(IncomingIntentEvent(openWordId = openWordId))
            intent.removeExtra(EXTRA_OPEN_WORD_ID)
            return
        }

        val startRoute = intent.getStringExtra(EXTRA_START_ROUTE)
        if (!startRoute.isNullOrBlank()) {
            vm.dispatchIncomingEvent(IncomingIntentEvent(startRoute = startRoute))
            intent.removeExtra(EXTRA_START_ROUTE)
            return
        }

        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/plain", ignoreCase = true) == true) {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            if (shared.isNotEmpty()) {
                val extractedUrl = extractPrimaryUrl(shared)
                if (extractedUrl != null) {
                    vm.dispatchIncomingEvent(IncomingIntentEvent(readerUrl = extractedUrl))
                } else {
                    vm.dispatchIncomingEvent(IncomingIntentEvent(readerText = shared.take(24_000)))
                }
            }
            intent.removeExtra(Intent.EXTRA_TEXT)
        }
    }

    private fun extractPrimaryUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            val firstLine = trimmed.lineSequence().first().trim()
            if (!firstLine.contains(' ')) return firstLine
        }
        val match = Regex("https?://\\S+").find(trimmed) ?: return null
        val url = match.value.trimEnd('.', ',', ')', ';', '"')
        val withoutUrl = trimmed.replace(match.value, "").trim()
        // Treat as URL share if the accompanying text is just a short article headline
        return if (withoutUrl.length < 140) url else null
    }

    companion object {
        const val EXTRA_READER_TEXT = "com.engapp.lexiflow.EXTRA_READER_TEXT"
        const val EXTRA_OPEN_WORD_ID = "com.engapp.lexiflow.EXTRA_OPEN_WORD_ID"
        const val EXTRA_START_ROUTE = "com.engapp.lexiflow.EXTRA_START_ROUTE"
    }
}
