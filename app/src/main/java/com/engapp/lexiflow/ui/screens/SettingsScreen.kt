package com.engapp.lexiflow.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.AiProvider
import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.data.local.ProfileCatalog
import com.engapp.lexiflow.data.local.hasUniqueArt
import com.engapp.lexiflow.domain.BackupCodec
import com.engapp.lexiflow.domain.BackupPreview
import com.engapp.lexiflow.domain.CsvVocabCodec
import com.engapp.lexiflow.domain.ReminderPlanner
import com.engapp.lexiflow.domain.VoiceMetadataFormatter
import com.engapp.lexiflow.reminder.ReminderScheduler
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.ExampleSentenceBox
import com.engapp.lexiflow.ui.components.ProfileAvatar
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.ApplePalette
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.theme.TextScalePreset
import com.engapp.lexiflow.ui.theme.UiStyle
import com.engapp.lexiflow.ui.viewmodel.BackupFeedbackState
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel
import com.engapp.lexiflow.widget.LexiFlowWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.ZonedDateTime
import kotlin.math.roundToInt

private enum class ReminderFeedbackKind {
    TEST_SENT,
    DISABLED,
    PERMISSION_DENIED
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: LexiViewModel,
    onBack: () -> Unit,
    onOpenArtStudio: () -> Unit = {},
    onOpenProfile: () -> Unit = {}
) {
    val context = LocalContext.current
    val persisted by viewModel.settings.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    val testState by viewModel.settingsTestState.collectAsStateWithLifecycle()
    val backupFeedback by viewModel.backupFeedback.collectAsStateWithLifecycle()
    val ukVoices by viewModel.availableUkVoices.collectAsStateWithLifecycle()
    val usVoices by viewModel.availableUsVoices.collectAsStateWithLifecycle()
    val plVoices by viewModel.availablePlVoices.collectAsStateWithLifecycle()
    val ttsEnginePkg by viewModel.activeTtsEnginePackage.collectAsStateWithLifecycle()
    val ttsEngineLabel by viewModel.activeTtsEngineLabel.collectAsStateWithLifecycle()
    val lastPlaybackSource by viewModel.lastPlaybackSource.collectAsStateWithLifecycle()
    val audioCacheStats by viewModel.audioCacheStats.collectAsStateWithLifecycle()
    val allEntries by viewModel.allEntries.collectAsStateWithLifecycle()
    val activeEntries by viewModel.activeEntries.collectAsStateWithLifecycle()
    val audioWarmup by viewModel.audioWarmupState.collectAsStateWithLifecycle()
    val uniqueArtCount = remember(allEntries) { allEntries.count { it.hasUniqueArt() } }
    val activeUniqueArtCount = remember(activeEntries) { activeEntries.count { it.hasUniqueArt() } }
    val lang = LocalAppLang.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        viewModel.refreshTtsVoices()
        viewModel.refreshAudioCacheStats()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTtsVoices()
                viewModel.refreshAudioCacheStats()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var draft by remember { mutableStateOf(persisted) }
    var aiDirty by remember { mutableStateOf(false) }
    var dirtyKeyProviders by remember { mutableStateOf(emptySet<AiProvider>()) }
    var aiEditVersion by remember { mutableIntStateOf(0) }
    var pendingSavedAi by remember { mutableStateOf<com.engapp.lexiflow.data.local.AppSettings?>(null) }
    LaunchedEffect(persisted) {
        draft = if (aiDirty || pendingSavedAi != null) {
            persisted.copy(
                activeProvider = draft.activeProvider,
                geminiApiKey = draft.geminiApiKey,
                geminiModel = draft.geminiModel,
                claudeApiKey = draft.claudeApiKey,
                claudeModel = draft.claudeModel,
                openAiApiKey = draft.openAiApiKey,
                openAiModel = draft.openAiModel,
                customBaseUrl = draft.customBaseUrl,
                customApiKey = draft.customApiKey,
                customModel = draft.customModel
            )
        } else {
            persisted
        }
    }
    var showKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showImportDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var pendingImportJson by remember { mutableStateOf<String?>(null) }
    var pendingImportPreview by remember { mutableStateOf<BackupPreview?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var widgetPinMessage by remember { mutableStateOf<String?>(null) }
    var csvFeedback by remember { mutableStateOf<String?>(null) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var voiceSheetAccent by rememberSaveable { mutableStateOf<String?>(null) }
    var ttsSettingsError by rememberSaveable { mutableStateOf<String?>(null) }
    var reminderFeedback by remember { mutableStateOf<ReminderFeedbackKind?>(null) }
    var pendingPermissionAction by remember { mutableStateOf<String?>(null) }

    val createBackupFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isBackupBusy = true
            try {
                val result = viewModel.buildBackupExport()
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error(lang.pick("Nie można otworzyć pliku docelowego.", "Could not open target file."))
                    out.use { stream ->
                        stream.write(result.json.toByteArray(StandardCharsets.UTF_8))
                        stream.flush()
                    }
                }
                viewModel.reportBackupExported(result, viaShare = false)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Throwable) {
                viewModel.reportBackupError(err.message ?: lang.pick("Eksport nie powiódł się.", "Export failed."))
            } finally {
                isBackupBusy = false
            }
        }
    }

    val openBackupFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isBackupBusy = true
            try {
                val rawJson = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error(lang.pick("Nie można otworzyć wybranego pliku.", "Could not open selected file."))
                    input.use { stream ->
                        val buffer = ByteArray(8192)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > BackupCodec.MAX_BACKUP_BYTES) {
                                error(
                                    lang.pick(
                                        "Plik kopii zapasowej przekracza limit 15 MB.",
                                        "Backup file exceeds 15 MB limit."
                                    )
                                )
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toString(StandardCharsets.UTF_8.name())
                    }
                }
                val payload = BackupCodec.parseAndValidate(rawJson).getOrThrow()
                pendingImportJson = rawJson
                pendingImportPreview = BackupCodec.preview(payload)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Throwable) {
                viewModel.reportBackupError(
                    err.message ?: lang.pick("Nie można odczytać pliku kopii zapasowej.", "Could not read backup file.")
                )
            } finally {
                isBackupBusy = false
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            try {
                val (csv, count) = viewModel.exportCsvText(onlyToLearn = true)
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error(lang.pick("Nie można otworzyć pliku docelowego CSV.", "Could not open CSV destination."))
                    out.use { stream ->
                        stream.write(csv.toByteArray(StandardCharsets.UTF_8))
                        stream.flush()
                    }
                }
                viewModel.feedbackEngine.success()
                csvFeedback = lang.pick(
                    "Wyeksportowano $count haseł do CSV (Anki-friendly).",
                    "Exported $count entries to CSV (Anki-friendly)."
                )
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (err: Throwable) {
                viewModel.feedbackEngine.error()
                csvFeedback = err.message ?: lang.pick("Błąd eksportu CSV.", "CSV export failed.")
            }
        }
    }

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error(lang.pick("Nie można otworzyć pliku CSV.", "Could not open CSV file."))
                    val maxBytes = CsvVocabCodec.MAX_CSV_CHARS * 2
                    input.use { stream ->
                        val buffer = ByteArray(8192)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                error(
                                    lang.pick(
                                        "Plik CSV przekracza limit 4 MB.",
                                        "CSV file exceeds 4 MB limit."
                                    )
                                )
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toString(StandardCharsets.UTF_8.name()).also { decoded ->
                            if (decoded.length > CsvVocabCodec.MAX_CSV_CHARS) {
                                error(
                                    lang.pick(
                                        "Plik CSV przekracza limit 2 mln znaków.",
                                        "CSV file exceeds 2M character limit."
                                    )
                                )
                            }
                        }
                    }
                }
            }.onSuccess { raw ->
                viewModel.importCsvText(raw) { summary ->
                    viewModel.feedbackEngine.success()
                    csvFeedback = lang.pick(
                        "Import CSV: dodano ${summary.inserted}, pominięto istniejące ${summary.skippedExisting}.",
                        "CSV import: added ${summary.inserted}, skipped existing ${summary.skippedExisting}."
                    )
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                viewModel.feedbackEngine.error()
                csvFeedback = err.message ?: lang.pick("Błąd odczytu CSV.", "Failed to read CSV.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        if (granted) {
            when (action) {
                "ENABLE" -> {
                    draft = draft.copy(reminderEnabled = true)
                    viewModel.updateSettingsField { it.copy(reminderEnabled = true) }
                    reminderFeedback = null
                }
                "TEST" -> {
                    ReminderScheduler.enqueueTestNotification(context)
                    reminderFeedback = ReminderFeedbackKind.TEST_SENT
                }
            }
        } else {
            reminderFeedback = ReminderFeedbackKind.PERMISSION_DENIED
        }
    }

    fun runWithNotificationPermission(action: String, onGranted: () -> Unit) {
        val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        if (needsRuntimePermission) {
            pendingPermissionAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onGranted()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.clearSettingsTest()
        viewModel.clearBackupFeedback()
    }

    val modelPresets = when (draft.activeProvider) {
        AiProvider.GEMINI -> listOf("gemini-2.5-flash", "gemini-2.5-pro")
        AiProvider.CLAUDE -> listOf("claude-sonnet-4-5", "claude-haiku-4-5")
        AiProvider.OPENAI -> listOf("gpt-4.1-mini", "gpt-4.1")
        AiProvider.CUSTOM -> listOf("gpt-4.1-mini", "llama-3.3-70b-versatile")
    }

    val currentKey = draft.activeApiKey()
    val currentModel = draft.activeModel()

    var showApiHelp by rememberSaveable { mutableStateOf(false) }
    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors
    Scaffold(
        containerColor = lc.bg,
        topBar = {
            TopAppBar(
                title = { Text(tr("Ustawienia", "Settings"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Wstecz", "Back"),
                            tint = if (isApple) AppleSystemColors.blueTint() else lc.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = lc.bg)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Learner Profile Card
            val lvl = ProfileCatalog.levelByKey(persisted.profile.levelTarget)
            val goal = ProfileCatalog.goalByKey(persisted.profile.learningGoal)
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isApple) lc.card else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileAvatar(profile = persisted.profile, sizeDp = 48, onClick = onOpenProfile)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = persisted.profile.displayName.ifBlank { tr("Ustaw swój profil", "Set up your profile") },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeBand.badge} • ${goal.title(lang, activeBand)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onOpenProfile, shape = RoundedCornerShape(10.dp)) {
                        Text(tr("Edytuj", "Edit"))
                    }
                }
            }

            // Vocabulary Level Pack Card (B1–B2 | C1–C2 | B1–C2)
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("Poziom słownictwa", "Vocabulary Level"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    com.engapp.lexiflow.ui.components.LevelBandSelector(
                        activeBand = activeBand,
                        onSelect = { band ->
                            viewModel.feedbackEngine.toggle()
                            viewModel.setActiveLevelBand(band)
                        }
                    )
                }
            }

            // App Language Card (PL / EN)
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("Język aplikacji / App Language", "App Language / Język aplikacji"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val langSegBase = LocalDensity.current
                    val langSegDensity = remember(langSegBase.density, langSegBase.fontScale) {
                        Density(langSegBase.density, langSegBase.fontScale.coerceAtMost(1.15f))
                    }
                    CompositionLocalProvider(LocalDensity provides langSegDensity) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AppLang.entries.forEachIndexed { idx, opt ->
                                SegmentedButton(
                                    selected = lang == opt,
                                    onClick = {
                                        draft = draft.copy(appLanguage = opt.code)
                                        viewModel.setAppLanguage(opt)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, AppLang.entries.size),
                                    icon = {}
                                ) {
                                    Text(
                                        if (opt == AppLang.PL) "🇵🇱 Polski" else "🇬🇧 English",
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

            // Font Size Card (App-wide text scaling + live preview)
            val activeTextPreset = TextScalePreset.nearest(draft.textScale)
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.FormatSize,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                tr("Rozmiar czcionki", "Font Size"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val pillBaseDensity = LocalDensity.current
                        val pillDensity = remember(pillBaseDensity.density, pillBaseDensity.fontScale) {
                            Density(pillBaseDensity.density, pillBaseDensity.fontScale.coerceAtMost(1.10f))
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            CompositionLocalProvider(LocalDensity provides pillDensity) {
                                Text(
                                    text = "${activeTextPreset.label(lang)} · ${activeTextPreset.percentLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                    val cappedDensity = androidx.compose.ui.unit.Density(
                        density = baseDensity.density,
                        fontScale = baseDensity.fontScale.coerceAtMost(1.15f)
                    )
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides cappedDensity) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            TextScalePreset.entries.forEachIndexed { idx, preset ->
                                SegmentedButton(
                                    selected = activeTextPreset == preset,
                                    onClick = {
                                        draft = draft.copy(textScale = preset.scale)
                                        viewModel.setTextScale(preset.scale)
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, TextScalePreset.entries.size),
                                    icon = {}
                                ) {
                                    Text(
                                        text = preset.percentLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val previewHeading = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) {
                            tr("reliable  —  niezawodny", "reliable  —  dependable")
                        } else {
                            tr("ubiquitous  —  wszechobecny", "ubiquitous  —  everywhere")
                        }
                        Text(
                            text = previewHeading,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = LexiTheme.colors.accentViolet
                        )
                        val previewSentence = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) {
                            "She is a reliable colleague who always meets her deadlines."
                        } else {
                            "Smartphones have become ubiquitous in modern classrooms."
                        }
                        val previewTerm = if (activeBand == com.engapp.lexiflow.data.local.LevelBand.B1_B2) "reliable" else "ubiquitous"
                        ExampleSentenceBox(
                            sentence = previewSentence,
                            targetTerm = previewTerm,
                            contextLabel = tr("Podgląd na żywo", "Live preview"),
                            onSpeak = { viewModel.speak(previewSentence, draft.accent) }
                        )
                    }
                }
            }

            // Daily Review Reminder Card (WorkManager)
            val formattedReminderTime = ReminderPlanner.formatTime(draft.reminderHour, draft.reminderMinute)
            val reminderPresets = remember {
                listOf(8 to 0, 12 to 30, 18 to 0, 20 to 0, 21 to 30)
            }
            val nextReminderCaption = remember(draft.reminderHour, draft.reminderMinute, lang) {
                ReminderPlanner.nextScheduleCaption(
                    ReminderPlanner.computeNextReminder(
                        ZonedDateTime.now(),
                        draft.reminderHour,
                        draft.reminderMinute
                    ),
                    lang
                )
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(
                    1.dp,
                    if (draft.reminderEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (draft.reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                            contentDescription = null,
                            tint = if (draft.reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("Codzienne przypomnienie", "Daily Review Reminder"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (draft.reminderEnabled) {
                                Text(
                                    tr(
                                        "Codziennie o $formattedReminderTime",
                                        "Every day at $formattedReminderTime"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = draft.reminderEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    runWithNotificationPermission("ENABLE") {
                                        draft = draft.copy(reminderEnabled = true)
                                        viewModel.updateSettingsField { it.copy(reminderEnabled = true) }
                                        reminderFeedback = null
                                    }
                                } else {
                                    draft = draft.copy(reminderEnabled = false)
                                    viewModel.updateSettingsField { it.copy(reminderEnabled = false) }
                                    reminderFeedback = ReminderFeedbackKind.DISABLED
                                }
                            }
                        )
                    }

                    if (draft.reminderEnabled) {
                        Text(
                            tr("Godzina przypomnienia", "Reminder time"),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            reminderPresets.forEach { (h, m) ->
                                val label = ReminderPlanner.formatTime(h, m)
                                FilterChip(
                                    selected = draft.reminderHour == h && draft.reminderMinute == m,
                                    onClick = {
                                        draft = draft.copy(reminderHour = h, reminderMinute = m)
                                        viewModel.updateSettingsField { it.copy(reminderHour = h, reminderMinute = m) }
                                        reminderFeedback = null
                                    },
                                    label = { Text(label) }
                                )
                            }
                            val isCustomTime = reminderPresets.none {
                                it.first == draft.reminderHour && it.second == draft.reminderMinute
                            }
                            FilterChip(
                                selected = isCustomTime,
                                onClick = { showTimePicker = true },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        if (isCustomTime) formattedReminderTime
                                        else tr("Inna godzina", "Custom time")
                                    )
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tr("Tryb inteligentny", "Smart skip"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    tr(
                                        "Pomiń, gdy cel dnia jest ukończony",
                                        "Skip when today's goal is met"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = draft.reminderSmartMode,
                                onCheckedChange = { smart ->
                                    draft = draft.copy(reminderSmartMode = smart)
                                    viewModel.updateSettingsField { it.copy(reminderSmartMode = smart) }
                                }
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = nextReminderCaption,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runWithNotificationPermission("TEST") {
                                    ReminderScheduler.enqueueTestNotification(context)
                                    reminderFeedback = ReminderFeedbackKind.TEST_SENT
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Wyślij testowe powiadomienie", "Send test notification"))
                        }
                    }

                    reminderFeedback?.let { kind ->
                        val msg = when (kind) {
                            ReminderFeedbackKind.TEST_SENT -> tr(
                                "Wysłano testowe powiadomienie — rozwiń pasek powiadomień.",
                                "Test notification sent — pull down the notification shade."
                            )
                            ReminderFeedbackKind.DISABLED -> tr(
                                "Codzienne przypomnienia wyłączone.",
                                "Daily reminders turned off."
                            )
                            ReminderFeedbackKind.PERMISSION_DENIED -> tr(
                                "Brak zgody na powiadomienia. Włącz je w ustawieniach Androida, aby otrzymywać przypomnienia.",
                                "Notification permission denied. Enable it in Android Settings to receive reminders."
                            )
                        }
                        val color = when (kind) {
                            ReminderFeedbackKind.TEST_SENT -> LexiTheme.colors.accentGreenText
                            ReminderFeedbackKind.DISABLED -> MaterialTheme.colorScheme.onSurfaceVariant
                            ReminderFeedbackKind.PERMISSION_DENIED -> MaterialTheme.colorScheme.error
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = color
                            )
                            if (kind == ReminderFeedbackKind.PERMISSION_DENIED) {
                                TextButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                ) {
                                    Text(tr("Otwórz ustawienia powiadomień", "Open notification settings"))
                                }
                            }
                        }
                    }
                }
            }

            // AI Provider section
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(tr("Dostawca AI Coach (BYOK)", "AI Coach Provider (BYOK)"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    val aiSegDensity = androidx.compose.ui.platform.LocalDensity.current
                    val aiSegCapped = androidx.compose.ui.unit.Density(
                        density = aiSegDensity.density,
                        fontScale = aiSegDensity.fontScale.coerceAtMost(1.15f)
                    )
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides aiSegCapped) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AiProvider.entries.forEachIndexed { idx, provider ->
                                SegmentedButton(
                                    selected = draft.activeProvider == provider,
                                    onClick = {
                                        aiDirty = true; aiEditVersion++
                                        draft = draft.copy(activeProvider = provider)
                                        viewModel.clearSettingsTest()
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, AiProvider.entries.size),
                                    icon = {}
                                ) {
                                    Text(provider.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    if (draft.activeProvider == AiProvider.CUSTOM) {
                        OutlinedTextField(
                            value = draft.customBaseUrl,
                            onValueChange = {
                                aiDirty = true; aiEditVersion++
                                draft = draft.copy(customBaseUrl = it)
                            },
                            label = { Text(tr("Bazowy URL zgodny z OpenAI", "OpenAI-compatible Base URL")) },
                            placeholder = { Text("https://api.openai.com/v1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = currentKey,
                        onValueChange = { newKey ->
                            aiDirty = true; aiEditVersion++
                            dirtyKeyProviders = dirtyKeyProviders + draft.activeProvider
                            draft = when (draft.activeProvider) {
                                AiProvider.GEMINI -> draft.copy(geminiApiKey = newKey)
                                AiProvider.CLAUDE -> draft.copy(claudeApiKey = newKey)
                                AiProvider.OPENAI -> draft.copy(openAiApiKey = newKey)
                                AiProvider.CUSTOM -> draft.copy(customApiKey = newKey)
                            }
                        },
                        label = {
                            Text(
                                tr(
                                    "Klucz API ${draft.activeProvider.displayName} (szyfrowany w Keystore)",
                                    "${draft.activeProvider.displayName} API Key (Keystore encrypted)"
                                )
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = tr("Pokaż lub ukryj klucz", "Toggle key visibility")
                                )
                            }
                        }
                    )

                    OutlinedTextField(
                        value = currentModel,
                        onValueChange = { newModel ->
                            aiDirty = true; aiEditVersion++
                            draft = when (draft.activeProvider) {
                                AiProvider.GEMINI -> draft.copy(geminiModel = newModel)
                                AiProvider.CLAUDE -> draft.copy(claudeModel = newModel)
                                AiProvider.OPENAI -> draft.copy(openAiModel = newModel)
                                AiProvider.CUSTOM -> draft.copy(customModel = newModel)
                            }
                        },
                        label = { Text(tr("ID modelu", "Model ID")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        modelPresets.forEach { preset ->
                            FilterChip(
                                selected = currentModel == preset,
                                onClick = {
                                    aiDirty = true; aiEditVersion++
                                    draft = when (draft.activeProvider) {
                                        AiProvider.GEMINI -> draft.copy(geminiModel = preset)
                                        AiProvider.CLAUDE -> draft.copy(claudeModel = preset)
                                        AiProvider.OPENAI -> draft.copy(openAiModel = preset)
                                        AiProvider.CUSTOM -> draft.copy(customModel = preset)
                                    }
                                },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                pendingSavedAi = draft
                                val snap = draft
                                val savedVer = aiEditVersion
                                viewModel.saveAllAiConfigs(snap, dirtyKeyProviders) { ok ->
                                    if (ok) {
                                        if (aiEditVersion == savedVer) {
                                            aiDirty = false
                                            dirtyKeyProviders = emptySet()
                                            pendingSavedAi = null
                                        }
                                        viewModel.testAiConnection(snap)
                                    } else {
                                        pendingSavedAi = null
                                    }
                                }
                            },
                            enabled = !testState.isTesting,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            if (testState.isTesting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(tr("Testuj", "Test"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SettingsPrimaryButton(
                            onClick = {
                                pendingSavedAi = draft
                                val snap = draft
                                val savedVer = aiEditVersion
                                viewModel.saveAllAiConfigs(snap, dirtyKeyProviders) { ok ->
                                    if (ok && aiEditVersion == savedVer) {
                                        aiDirty = false
                                        dirtyKeyProviders = emptySet()
                                        pendingSavedAi = null
                                    } else if (!ok) {
                                        pendingSavedAi = null
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("Zapisz AI", "Save AI Config"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    testState.message?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testState.isError) MaterialTheme.colorScheme.error else LexiTheme.colors.accentGreenText
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = tr("Jak zdobyć klucz API?", "How to get an API key?"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = lc.textPrimary
                                    )
                                }
                                TextButton(onClick = { showApiHelp = !showApiHelp }) {
                                    Text(if (showApiHelp) tr("Ukryj", "Hide") else tr("Pokaż", "Show"))
                                }
                            }
                            if (showApiHelp) {
                                Text(
                                    text = tr(
                                        "Konsumenckie subskrypcje WWW nie udostępniają OAuth dla aplikacji mobilnych. Użyj klucza API z Google AI Studio (Gemini ma darmowy limit), Anthropic Console lub OpenAI Platform. Klucze są szyfrowane lokalnie w Android Keystore.",
                                        "Consumer web subscriptions do not offer mobile OAuth. Use an API key from Google AI Studio (Gemini free tier), Anthropic Console or OpenAI Platform. Keys are encrypted locally in Android Keystore."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // TTS Pronunciation section
            // Pronunciation & Voices Card (Compact Dropdown + Side-by-Side Listen + Grouped Bottom Sheet)
            val isUsAccent = draft.accent.equals("US", ignoreCase = true)
            val activeVoices = if (isUsAccent) usVoices else ukVoices
            val selectedVoiceName = if (isUsAccent) draft.usVoiceName else draft.ukVoiceName
            val selectedVoiceOption = remember(activeVoices, selectedVoiceName) {
                activeVoices.firstOrNull { it.name == selectedVoiceName }
            }
            val selectedPlOption = remember(plVoices, draft.plVoiceName) {
                plVoices.firstOrNull { it.name == draft.plVoiceName }
            }
            var showMoreVoiceTools by rememberSaveable { mutableStateOf(false) }
            val canRotateUk = remember(ukVoices) {
                val offlineCount = ukVoices.count { it.isOffline }
                offlineCount >= 2 || (offlineCount == 0 && ukVoices.size >= 2)
            }
            val samplePhraseEn = remember(activeBand, isUsAccent) {
                when {
                    activeBand == LevelBand.B1_B2 && isUsAccent -> "Let's practice your everyday American pronunciation."
                    activeBand == LevelBand.B1_B2 -> "Good afternoon — let's practise your British pronunciation."
                    isUsAccent -> "Her pragmatic argument quickly resolved the scheduling bottleneck."
                    else -> "Her cogent argument took the wind out of the proposal's sails."
                }
            }
            val openSystemTtsSettings: () -> Unit = {
                val opened = runCatching {
                    context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                if (!opened) {
                    val fallbackOpened = runCatching {
                        context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.isSuccess
                    ttsSettingsError = if (fallbackOpened) null else lang.pick(
                        "Nie udało się otworzyć systemowych ustawień TTS na tym urządzeniu.",
                        "Could not open system TTS settings on this device."
                    )
                } else {
                    ttsSettingsError = null
                }
            }
            val voiceAccent = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.primary
            val primaryActionBrush = if (isApple) {
                AppleSystemColors.primaryGradientBrush()
            } else {
                androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary)
            }
            val primaryActionBorder = if (isApple) AppleSystemColors.primaryGlassBorder() else null
            val primaryActionIconTint = if (isApple) Color.White else MaterialTheme.colorScheme.onPrimary
            val controlBorder = BorderStroke(1.dp, lc.border.copy(alpha = if (lc.isDark) 0.55f else 0.75f))
            val rateLocale = if (lang == AppLang.PL) java.util.Locale.forLanguageTag("pl-PL") else java.util.Locale.UK
            val voiceTitle = when {
                !isUsAccent && draft.randomizeUkVoice && draft.ukVoiceName.isBlank() ->
                    tr("Losowy głos UK", "Random UK voice")
                selectedVoiceOption != null -> selectedVoiceOption.localizedDisplayName(lang)
                isUsAccent -> tr("Auto (najlepszy US)", "Auto Best US")
                else -> tr("Auto (najlepszy UK)", "Auto Best UK")
            }
            val voiceSubtitle = when {
                !isUsAccent && draft.randomizeUkVoice && draft.ukVoiceName.isBlank() -> {
                    val offlineCnt = ukVoices.count { it.isOffline }.takeIf { it > 0 } ?: ukVoices.size
                    tr("Rotacja $offlineCnt głosów", "Rotating $offlineCnt voices")
                }
                selectedVoiceOption != null -> selectedVoiceOption.subtitle(lang)
                activeVoices.isNotEmpty() -> tr("Automatyczny wybór offline HD", "Auto offline HD selection")
                else -> tr("Brak głosów — otwórz „Więcej”", "No voices — open 'More'")
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 22.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Header: Title + Engine + Accent Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                tr("Wymowa i lektorzy", "Pronunciation & Voices"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary
                            )
                            val displayEngineLabel = VoiceMetadataFormatter.formatEngineLabel(ttsEnginePkg, lang)
                            Text(
                                tr("Silnik: $displayEngineLabel", "Engine: $displayEngineLabel"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = voiceAccent.copy(alpha = if (lc.isDark) 0.16f else 0.10f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.5.dp, voiceAccent.copy(alpha = 0.34f))
                        ) {
                            Text(
                                text = if (isUsAccent) "US · en-US" else "UK · en-GB",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = voiceAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (VoiceMetadataFormatter.isSamsungEngine(ttsEnginePkg)) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = tr(
                                    "Wskazówka: wykryto Samsung TTS. Dla naturalnych głosów brytyjskich HD przełącz silnik na „Usługi mowy Google” w Więcej → Ustawienia Androida.",
                                    "Tip: Samsung TTS detected. For natural HD British voices, switch to Google Speech Services in More → Android settings."
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Apple-style 2-segment Accent Switch
                    val segBaseDensity = LocalDensity.current
                    Surface(
                        color = if (isApple) lc.elevated else lc.card,
                        shape = RoundedCornerShape(12.dp),
                        border = if (isApple) BorderStroke(0.5.dp, lc.border.copy(alpha = 0.5f)) else BorderStroke(1.dp, lc.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                "UK" to tr("🇬🇧 Brytyjski (UK)", "🇬🇧 British (UK)"),
                                "US" to tr("🇺🇸 Amerykański (US)", "🇺🇸 American (US)")
                            ).forEach { (code, label) ->
                                val sel = draft.accent.equals(code, ignoreCase = true)
                                Surface(
                                    color = if (sel) {
                                        if (isApple) lc.card else MaterialTheme.colorScheme.primary
                                    } else Color.Transparent,
                                    shape = RoundedCornerShape(9.dp),
                                    border = if (sel && isApple) {
                                        BorderStroke(0.8.dp, voiceAccent.copy(alpha = if (lc.isDark) 0.45f else 0.35f))
                                    } else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .selectable(
                                            selected = sel,
                                            role = Role.RadioButton,
                                            onClick = {
                                                draft = draft.copy(accent = code)
                                                viewModel.updateSettingsField { it.copy(accent = code) }
                                            }
                                        )
                                ) {
                                    CompositionLocalProvider(
                                        LocalDensity provides Density(
                                            density = segBaseDensity.density,
                                            fontScale = segBaseDensity.fontScale.coerceAtMost(1.20f)
                                        )
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            color = when {
                                                sel && isApple -> lc.textPrimary
                                                sel -> MaterialTheme.colorScheme.onPrimary
                                                else -> lc.textMuted
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp, horizontal = 8.dp),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // CORE: Dropdown Trigger + Side-by-Side Listen (▶) + Slow (0.7×)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr("Głos lektora", "Narrator voice"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!lastPlaybackSource.isNullOrBlank()) {
                                val localizedSource = lastPlaybackSource.orEmpty().let { raw ->
                                    if (lang == AppLang.PL) {
                                        raw.replace("UK Native MP3", "Oryginalne MP3 UK")
                                            .replace("UK Voice ", "Głos UK ")
                                            .replace("US Voice ", "Głos US ")
                                            .replace("PL Voice ", "Głos PL ")
                                            .replace(Regex("(\\d+)\\.(\\d+)×"), "$1,$2×")
                                    } else raw
                                }
                                Text(
                                    text = localizedSource,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = voiceAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Dropdown Trigger
                            Surface(
                                color = if (isApple) lc.elevated else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                                border = controlBorder,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { voiceSheetAccent = if (isUsAccent) "US" else "UK" }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = voiceTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = lc.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = voiceSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = tr("Rozwiń listę głosów", "Open voice list"),
                                        tint = lc.textMuted
                                    )
                                }
                            }

                            // Primary Side-by-Side Listen Button (▶)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(48.dp)
                                    .fillMaxHeight()
                                    .heightIn(min = 56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(primaryActionBrush)
                                    .then(
                                        if (primaryActionBorder != null) {
                                            Modifier.border(primaryActionBorder, RoundedCornerShape(16.dp))
                                        } else Modifier
                                    )
                                    .clickable {
                                        val accentCode = if (isUsAccent) "US" else "UK"
                                        val voice = if (isUsAccent) draft.usVoiceName else draft.ukVoiceName
                                        viewModel.speak(
                                            text = samplePhraseEn,
                                            accentOverride = accentCode,
                                            speechRateOverride = draft.speechRate,
                                            voiceOverride = voice.takeIf { it.isNotBlank() || isUsAccent || !draft.randomizeUkVoice },
                                            randomizeOverride = !isUsAccent && draft.randomizeUkVoice && draft.ukVoiceName.isBlank()
                                        )
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = if (isUsAccent) tr("Odsłuchaj próbkę US", "Preview US voice") else tr("Odsłuchaj próbkę UK", "Preview UK voice"),
                                    tint = primaryActionIconTint,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            // Compact Slow Preview Button (0.7×)
                            val slowDesc = tr("Odsłuchaj wolno 0.7×", "Preview slowly at 0.7×")
                            Surface(
                                color = if (isApple) lc.elevated else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                                border = controlBorder,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .heightIn(min = 56.dp)
                                    .semantics { contentDescription = slowDesc }
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        val accentCode = if (isUsAccent) "US" else "UK"
                                        val voice = if (isUsAccent) draft.usVoiceName else draft.ukVoiceName
                                        viewModel.speak(
                                            text = samplePhraseEn,
                                            accentOverride = accentCode,
                                            slow = true,
                                            speechRateOverride = draft.speechRate,
                                            voiceOverride = voice.takeIf { it.isNotBlank() || isUsAccent || !draft.randomizeUkVoice },
                                            randomizeOverride = !isUsAccent && draft.randomizeUkVoice && draft.ukVoiceName.isBlank()
                                        )
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    CompositionLocalProvider(
                                        LocalDensity provides Density(
                                            density = segBaseDensity.density,
                                            fontScale = segBaseDensity.fontScale.coerceAtMost(1.15f)
                                        )
                                    ) {
                                        Text(
                                            text = "0.7×",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = lc.textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (activeVoices.isEmpty()) {
                            Text(
                                text = tr(
                                    "Nie wykryto głosów ${if (isUsAccent) "en-US" else "en-GB"}. Rozwiń „Więcej” poniżej, aby pobrać darmowe dane głosowe.",
                                    "No ${if (isUsAccent) "en-US" else "en-GB"} voices detected. Open 'More' below to install free voice data."
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Compact Speech Rate Slider
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tr("Tempo mowy", "Speech rate"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "${String.format(rateLocale, "%.2f", draft.speechRate)}×",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = lc.textPrimary
                            )
                        }
                        Slider(
                            value = draft.speechRate,
                            onValueChange = { draft = draft.copy(speechRate = it) },
                            onValueChangeFinished = {
                                val rate = draft.speechRate
                                viewModel.updateSettingsField { it.copy(speechRate = rate) }
                            },
                            valueRange = 0.70f..1.25f
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    // Apple-style Inset Toggle Rows
                    val cacheMb = String.format(rateLocale, "%.2f", audioCacheStats.totalBytes / (1024.0 * 1024.0))
                    if (!isUsAccent) {
                        if (canRotateUk) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        tr("Losuj lektora UK", "Rotate UK voice"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = lc.textPrimary
                                    )
                                    Text(
                                        tr("Zmienia głos między kartami", "Varies British accents across cards"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = draft.randomizeUkVoice,
                                    onCheckedChange = { enabled ->
                                        draft = draft.copy(
                                            randomizeUkVoice = enabled,
                                            ukVoiceName = if (enabled) "" else draft.ukVoiceName
                                        )
                                        viewModel.updateSettingsField {
                                            it.copy(
                                                randomizeUkVoice = enabled,
                                                ukVoiceName = if (enabled) "" else it.ukVoiceName
                                            )
                                        }
                                    }
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    tr("Oryginalne MP3 UK", "Native UK MP3"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = lc.textPrimary
                                )
                                Text(
                                    tr(
                                        "Pojedyncze słowa · ${audioCacheStats.fileCount} MP3 ($cacheMb MB)",
                                        "Single words · ${audioCacheStats.fileCount} MP3 ($cacheMb MB)"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.preferNativeUkAudio,
                                onCheckedChange = { enabled ->
                                    draft = draft.copy(preferNativeUkAudio = enabled)
                                    viewModel.updateSettingsField { it.copy(preferNativeUkAudio = enabled) }
                                }
                            )
                        }
                    } else {
                        Surface(
                            color = if (isApple) lc.elevated else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                tr(
                                    "W trybie US wszystkie słowa i zdania używają wybranego głosu TTS (nagrania MP3 są tylko dla UK).",
                                    "US mode uses your selected TTS voice for all words and sentences (MP3 recordings are UK-only)."
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    // Polish Voice Compact Dropdown + Side-by-Side Listen (Audio Commute)
                    if (plVoices.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                tr("Polski lektor (Audio Commute)", "Polish voice (Audio Commute)"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (isApple) lc.elevated else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(13.dp),
                                    border = controlBorder,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .clickable { voiceSheetAccent = "PL" }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = selectedPlOption?.localizedDisplayName(lang) ?: tr("Auto (najlepszy PL)", "Auto Best PL"),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = lc.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = tr("Wybierz polski głos", "Choose Polish voice"),
                                            tint = lc.textMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = if (isApple) lc.elevated else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(13.dp),
                                    border = controlBorder,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .clickable {
                                            viewModel.speak(
                                                text = "To brzmi jak naturalny polski lektor w trybie Audio Commute.",
                                                accentOverride = "PL",
                                                speechRateOverride = draft.speechRate,
                                                voiceOverride = draft.plVoiceName,
                                                randomizeOverride = false
                                            )
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = tr("Odsłuchaj polski głos", "Preview Polish voice"),
                                            tint = voiceAccent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                    // Collapsed Advanced Disclosure ("Więcej: Cache MP3 i głosy Androida")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showMoreVoiceTools = !showMoreVoiceTools }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr("Więcej: Cache MP3 i głosy Androida", "More: MP3 cache & Android voices"),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (showMoreVoiceTools) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = lc.textMuted
                        )
                    }

                    ttsSettingsError?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }

                    if (showMoreVoiceTools) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isUsAccent) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { viewModel.warmUpBritishAudio(limit = 40, onlyToLearn = false) },
                                        enabled = !audioWarmup.isRunning,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (audioWarmup.isRunning && audioWarmup.mode == "TOP") {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            if (audioWarmup.isRunning && audioWarmup.mode == "TOP") {
                                                "${audioWarmup.processed}/${audioWarmup.total}"
                                            } else {
                                                tr("Pobierz Top 40", "Cache Top 40")
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.warmUpBritishAudio(limit = 60, onlyToLearn = true) },
                                        enabled = !audioWarmup.isRunning,
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (audioWarmup.isRunning && audioWarmup.mode == "TO_LEARN") {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            if (audioWarmup.isRunning && audioWarmup.mode == "TO_LEARN") {
                                                "${audioWarmup.processed}/${audioWarmup.total}"
                                            } else {
                                                tr("„Do nauki”", "To Learn")
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = openSystemTtsSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(tr("Ustawienia TTS", "Android TTS"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.refreshTtsVoices() },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(tr("Odśwież", "Refresh"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (!isUsAccent && audioCacheStats.fileCount > 0) {
                                TextButton(
                                    onClick = { viewModel.clearUkAudioCache() },
                                    enabled = !audioWarmup.isRunning,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        tr(
                                            "Wyczyść cache (${audioCacheStats.fileCount} MP3 · $cacheMb MB)",
                                            "Clear cache (${audioCacheStats.fileCount} MP3 · $cacheMb MB)"
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            audioWarmup.message?.let { msg ->
                                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }

            // 3D Art Studio Section
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            tr(
                                "Studio grafik 3D ($activeUniqueArtCount / ${activeEntries.size})",
                                "3D Art Studio ($activeUniqueArtCount / ${activeEntries.size})"
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Auto-generuj grafikę 3D przy otwarciu", "Auto-generate unique 3D art on view"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                        Switch(
                            checked = draft.autoGenerateArt,
                            onCheckedChange = { enabled ->
                                draft = draft.copy(autoGenerateArt = enabled)
                                viewModel.updateSettingsField { it.copy(autoGenerateArt = enabled) }
                            }
                        )
                    }
                    SettingsPrimaryButton(
                        onClick = onOpenArtStudio,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("Otwórz 3D Art Studio →", "Open 3D Art Studio →"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Home Screen Widget Section
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(tr("Widget na ekranie głównym", "Home Screen Widget"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    SettingsPrimaryButton(
                        onClick = {
                            val ok = LexiFlowWidgetProvider.requestPinWidget(context)
                            LexiFlowWidgetProvider.refreshAllWidgets(context)
                            widgetPinMessage = if (ok) lang.pick("Prośba wysłana! Potwierdź na ekranie głównym.", "Widget pin request sent! Confirm on your home screen.")
                            else lang.pick("Przytrzymaj pulpit → Widżety → LexiFlow Słowo dnia.", "Long-press your home screen → Widgets → LexiFlow Word of the Day.")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("Dodaj widget na pulpit", "Add Widget to Home Screen"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    widgetPinMessage?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            // Appearance & Daily Goal
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Wygląd i cele", "Appearance & Goals"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val themes = listOf(
                        "SYSTEM" to tr("System", "System"),
                        "DARK" to tr("Ciemny", "Dark"),
                        "LIGHT" to tr("Jasny", "Light")
                    )
                    val segDensity = androidx.compose.ui.platform.LocalDensity.current
                    val cappedSegDensity = remember(segDensity.density, segDensity.fontScale) {
                        androidx.compose.ui.unit.Density(segDensity.density, segDensity.fontScale.coerceAtMost(1.15f))
                    }
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides cappedSegDensity
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            themes.forEachIndexed { idx, (key, label) ->
                                SegmentedButton(
                                    selected = draft.themeMode == key,
                                    onClick = {
                                        draft = draft.copy(themeMode = key)
                                        viewModel.updateSettingsField { it.copy(themeMode = key) }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, themes.size),
                                    icon = {}
                                ) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        tr("Styl interfejsu", "UI Style"),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val uiStyles = listOf(
                        UiStyle.APPLE_GLASS to tr("Glass Minimal", "Glass Minimal"),
                        UiStyle.NEON to tr("Neon Pulse", "Neon Pulse")
                    )
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides cappedSegDensity
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            uiStyles.forEachIndexed { idx, (style, label) ->
                                SegmentedButton(
                                    selected = UiStyle.fromKey(draft.uiStyle) == style,
                                    onClick = {
                                        viewModel.feedbackEngine.toggle()
                                        draft = draft.copy(uiStyle = style.key)
                                        viewModel.updateSettingsField { it.copy(uiStyle = style.key) }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, uiStyles.size),
                                    icon = {}
                                ) {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    if (UiStyle.fromKey(draft.uiStyle) == UiStyle.APPLE_GLASS) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            tr("Paleta kolorów", "Color Palette"),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val applePalettes = listOf(
                            ApplePalette.NEON_CRIMSON to tr("Neon", "Neon"),
                            ApplePalette.CLASSIC_BLUE to tr("Blue", "Blue")
                        )
                        CompositionLocalProvider(LocalDensity provides cappedSegDensity) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                applePalettes.forEachIndexed { idx, (palette, label) ->
                                SegmentedButton(
                                    selected = ApplePalette.fromKey(draft.applePalette) == palette,
                                    onClick = {
                                        viewModel.feedbackEngine.toggle()
                                        draft = draft.copy(applePalette = palette.key)
                                        viewModel.updateSettingsField { it.copy(applePalette = palette.key) }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, applePalettes.size),
                                    icon = {}
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (palette == ApplePalette.NEON_CRIMSON) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF5CA8))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFC084FC))
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFFFF2D55))
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF409CFF))
                                            )
                                        }
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                    Text(
                        tr("Dzienny cel powtórek: ${draft.dailyGoal} kart", "Daily review goal: ${draft.dailyGoal} cards"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = draft.dailyGoal.toFloat(),
                        onValueChange = { draft = draft.copy(dailyGoal = it.roundToInt()) },
                        onValueChangeFinished = {
                            val goal = draft.dailyGoal
                            viewModel.updateSettingsField { it.copy(dailyGoal = goal) }
                        },
                        valueRange = 5f..50f,
                        steps = 8
                    )
                }
            }

            // AAA Haptics & Sound Effects Card
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("Haptyka i dźwięki", "Haptics & Sound"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Wibracje haptyczne", "Haptic feedback"), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = draft.hapticsEnabled,
                            onCheckedChange = { enabled ->
                                draft = draft.copy(hapticsEnabled = enabled)
                                viewModel.feedbackEngine.hapticsEnabled = enabled
                                viewModel.updateSettingsField { it.copy(hapticsEnabled = enabled) }
                                if (enabled) viewModel.feedbackEngine.toggle()
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Efekty dźwiękowe UI", "UI sound effects"), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = draft.soundEffectsEnabled,
                            onCheckedChange = { enabled ->
                                draft = draft.copy(soundEffectsEnabled = enabled)
                                viewModel.feedbackEngine.soundEffectsEnabled = enabled
                                viewModel.updateSettingsField { it.copy(soundEffectsEnabled = enabled) }
                                if (enabled) viewModel.feedbackEngine.success()
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.feedbackEngine.success() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(tr("Test: Sukces", "Test: Success"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { viewModel.feedbackEngine.levelUp() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(tr("Test: Fanfary", "Test: Level Up"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // Anki / CSV Export & Import Card
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("Anki / CSV", "Anki / CSV"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsPrimaryButton(
                            onClick = { createCsvLauncher.launch(CsvVocabCodec.buildExportFilename()) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("Eksport CSV", "Export CSV"), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { openCsvLauncher.launch(arrayOf("text/csv", "text/tab-separated-values", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(tr("Import CSV", "Import CSV"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    csvFeedback?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = LexiTheme.colors.accentCyan)
                    }
                }
            }

            // Backup & Restore (SAF + FileProvider, compact v4)
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Dane i kopia zapasowa", "Data & Backup"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Plik .json bez kluczy API.", ".json file without API keys."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsPrimaryButton(
                            onClick = {
                                createBackupFileLauncher.launch(BackupCodec.buildExportFilename())
                            },
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isBackupBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = androidx.compose.material3.LocalContentColor.current
                                )
                            } else {
                                Icon(
                                    Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = androidx.compose.material3.LocalContentColor.current
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                tr("Zapisz .json", "Save .json"),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                openBackupFileLauncher.launch(
                                    arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")
                                )
                            },
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                tr("Importuj .json", "Import .json"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    isBackupBusy = true
                                    runCatching {
                                        val result = viewModel.buildBackupExport()
                                        val uri = withContext(Dispatchers.IO) {
                                            val dir = File(context.cacheDir, "backups").apply { mkdirs() }
                                            dir.listFiles()?.forEach { old -> runCatching { old.delete() } }
                                            val file = File(dir, BackupCodec.buildExportFilename())
                                            file.writeBytes(result.json.toByteArray(StandardCharsets.UTF_8))
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                        }
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_SUBJECT, "LexiFlow B1-C2 Backup")
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(
                                                share,
                                                lang.pick("Udostępnij plik kopii JSON", "Share backup JSON file")
                                            )
                                        )
                                        result
                                    }.onSuccess { result ->
                                        viewModel.reportBackupExported(result, viaShare = true)
                                    }.onFailure { err ->
                                        if (err is kotlinx.coroutines.CancellationException) throw err
                                        viewModel.reportBackupError(err.message ?: lang.pick("Udostępnianie nie powiodło się.", "Share failed."))
                                    }
                                    isBackupBusy = false
                                }
                            },
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                tr("Udostępnij", "Share"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { showImportDialog = true },
                            enabled = !isBackupBusy,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                tr("Wklej JSON", "Paste JSON"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    backupFeedback?.let { fb ->
                        val (text, color) = when (fb) {
                            is BackupFeedbackState.Exported -> {
                                val prefix = if (fb.viaShare) {
                                    tr("Przygotowano plik do udostępnienia", "Backup file ready to share")
                                } else {
                                    tr("Zapisano kopię zapasową", "Backup saved")
                                }
                                "$prefix (${fb.sizeKb} KB): ${
                                    tr(
                                        "${fb.trackedWords} słów SRS, ${fb.customWords} własnych, ${fb.studyDays} dni historii.",
                                        "${fb.trackedWords} SRS words, ${fb.customWords} custom, ${fb.studyDays} study days."
                                    )
                                }" to LexiTheme.colors.accentGreenText
                            }
                            is BackupFeedbackState.Restored -> {
                                val s = fb.summary
                                val settingsNote = if (s.settingsRestored) {
                                    tr(" + ustawienia", " + settings")
                                } else ""
                                tr(
                                    "Przywrócono kopię v${s.version}: ${s.progressRestored} słów SRS, ${s.customWordsRestored} własnych, ${s.studyDaysRestored} dni historii, ${s.writingRestored} wpisów pisania$settingsNote.",
                                    "Restored v${s.version} backup: ${s.progressRestored} SRS words, ${s.customWordsRestored} custom, ${s.studyDaysRestored} study days, ${s.writingRestored} writing entries$settingsNote."
                                ) to LexiTheme.colors.accentGreenText
                            }
                            is BackupFeedbackState.Error -> {
                                tr(
                                    "Błąd kopii zapasowej: ${fb.detail}",
                                    "Backup error: ${fb.detail}"
                                ) to MaterialTheme.colorScheme.error
                            }
                        }
                        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
                    }
                }
            }

            // About / Version Card
            Card(
                colors = CardDefaults.cardColors(containerColor = lc.card),
                shape = RoundedCornerShape(if (isApple) 20.dp else 18.dp),
                border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            tr("O aplikacji", "About LexiFlow"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val pkgInfo = remember(context) {
                        runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
                    }
                    val verName = pkgInfo?.versionName ?: "1.47.0"
                    val verCode = pkgInfo?.let {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode.toLong()
                    } ?: 50L
                    Text(
                        text = "LexiFlow B1–C2  v$verName (build $verCode)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = LexiTheme.colors.accentCyan
                    )
                    Text(
                        text = tr(
                            "Katalog: ${allEntries.size} haseł • Grafiki 3D 1:1: $uniqueArtCount / ${allEntries.size}",
                            "Catalog: ${allEntries.size} entries • 1:1 3D Art: $uniqueArtCount / ${allEntries.size}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val resolvedStyle = UiStyle.fromKey(draft.uiStyle)
                    val styleLabel = if (resolvedStyle == UiStyle.APPLE_GLASS) {
                        "${resolvedStyle.label(lang)} (${ApplePalette.fromKey(draft.applePalette).label(lang)})"
                    } else {
                        resolvedStyle.label(lang)
                    }
                    Text(
                        text = tr(
                            "Styl: $styleLabel • Czcionka: ${activeTextPreset.label(lang)} (${activeTextPreset.percentLabel}) • Kopia: v${BackupCodec.CURRENT_BACKUP_VERSION}",
                            "Style: $styleLabel • Font: ${activeTextPreset.label(lang)} (${activeTextPreset.percentLabel}) • Backup: v${BackupCodec.CURRENT_BACKUP_VERSION}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                    )
                    Text(
                        text = tr(
                            "Twoje postępy, fiszki i nagrania shadowing pozostają lokalnie na urządzeniu (bez reklam i analityki). Zapytania AI (BYOK) wysyłane są wyłącznie na Twoje żądanie do skonfigurowanego dostawcy.",
                            "Your progress, flashcards, and shadowing recordings stay locally on your device (no ads or analytics). AI requests (BYOK) are sent only on demand to your configured provider."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                runCatching {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://ssiwm.github.io/lexiflex/privacy-policy.html")
                                    )
                                    context.startActivity(intent)
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Polityka prywatności", "Privacy Policy"),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "https://ssiwm.github.io/lexiflex/privacy-policy.html",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = tr("Otwórz w przeglądarce", "Open in browser"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        var pasteError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(tr("Wklej kopię JSON", "Paste Backup JSON")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = {
                            jsonInput = it
                            pasteError = null
                        },
                        placeholder = { Text(tr("Wklej tutaj wyeksportowany JSON...", "Paste exported LexiFlow JSON here...")) },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                    pasteError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                SettingsPrimaryButton(
                    onClick = {
                        BackupCodec.parseAndValidate(jsonInput)
                            .onSuccess { payload ->
                                pendingImportJson = jsonInput
                                pendingImportPreview = BackupCodec.preview(payload)
                                showImportDialog = false
                            }
                            .onFailure { err ->
                                pasteError = err.message ?: lang.pick("Nieprawidłowy JSON.", "Invalid JSON.")
                            }
                    },
                    enabled = jsonInput.isNotBlank()
                ) { Text(tr("Dalej", "Next")) }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(tr("Anuluj", "Cancel")) }
            }
        )
    }

    val previewToConfirm = pendingImportPreview
    val rawToConfirm = pendingImportJson
    if (previewToConfirm != null && rawToConfirm != null) {
        AlertDialog(
            onDismissRequest = {
                pendingImportPreview = null
                pendingImportJson = null
            },
            title = {
                Text(tr("Przywrócić kopię v${previewToConfirm.version}?", "Restore v${previewToConfirm.version} backup?"))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        tr(
                            "Postępy SRS: ${previewToConfirm.trackedWordsCount} haseł",
                            "SRS progress: ${previewToConfirm.trackedWordsCount} entries"
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        tr(
                            "Własne słówka: ${previewToConfirm.customWordsCount}",
                            "Custom words: ${previewToConfirm.customWordsCount}"
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        tr(
                            "Własne ścieżki: ${previewToConfirm.customTracksCount}",
                            "Custom tracks: ${previewToConfirm.customTracksCount}"
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        tr(
                            "Historia nauki: ${previewToConfirm.studyDaysCount} dni • Pisanie: ${previewToConfirm.writingCount}",
                            "Study history: ${previewToConfirm.studyDaysCount} days • Writing: ${previewToConfirm.writingCount}"
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (previewToConfirm.hasSettings) {
                        Text(
                            tr(
                                "Ustawienia: tak (profil, język, cele, przypomnienia, rekordy quizów).",
                                "Settings: yes (profile, language, goals, reminders, quiz records)."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        tr(
                            "Twoje klucze API pozostaną bez zmian.",
                            "Your API keys will remain unchanged."
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = LexiTheme.colors.accentGreenText
                    )
                }
            },
            confirmButton = {
                SettingsPrimaryButton(
                    onClick = {
                        viewModel.importBackup(rawToConfirm)
                        pendingImportPreview = null
                        pendingImportJson = null
                    }
                ) {
                    Text(tr("Przywróć", "Restore"))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingImportPreview = null
                        pendingImportJson = null
                    }
                ) {
                    Text(tr("Anuluj", "Cancel"))
                }
            }
        )
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = draft.reminderHour,
            initialMinute = draft.reminderMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(tr("Wybierz godzinę przypomnienia", "Choose reminder time")) },
            text = {
                val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                val pickerDensity = androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale.coerceAtMost(1.15f)
                )
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides pickerDensity) {
                        TimePicker(state = pickerState)
                    }
                }
            },
            confirmButton = {
                SettingsPrimaryButton(
                    onClick = {
                        val h = pickerState.hour
                        val m = pickerState.minute
                        draft = draft.copy(reminderHour = h, reminderMinute = m)
                        viewModel.updateSettingsField { it.copy(reminderHour = h, reminderMinute = m) }
                        reminderFeedback = null
                        showTimePicker = false
                    }
                ) {
                    Text(tr("Zapisz", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(tr("Anuluj", "Cancel"))
                }
            }
        )
    }

    val sheetAccent = voiceSheetAccent
    if (sheetAccent != null) {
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
        val selectSheetVoice: (String) -> Unit = { chosenName ->
            when (sheetAccent) {
                "US" -> {
                    draft = draft.copy(usVoiceName = chosenName)
                    viewModel.updateSettingsField { it.copy(usVoiceName = chosenName) }
                }
                "PL" -> {
                    draft = draft.copy(plVoiceName = chosenName)
                    viewModel.updateSettingsField { it.copy(plVoiceName = chosenName) }
                }
                else -> {
                    draft = draft.copy(ukVoiceName = chosenName, randomizeUkVoice = false)
                    viewModel.updateSettingsField { it.copy(ukVoiceName = chosenName, randomizeUkVoice = false) }
                }
            }
        }
        val previewSheetVoice: (String) -> Unit = { chosenName ->
            viewModel.speak(
                text = sheetSampleText,
                accentOverride = sheetAccent,
                speechRateOverride = draft.speechRate,
                voiceOverride = chosenName,
                randomizeOverride = false
            )
        }

        ModalBottomSheet(
            onDismissRequest = { voiceSheetAccent = null },
            sheetState = sheetState,
            containerColor = lc.card,
            contentColor = lc.textPrimary,
            dragHandle = {
                androidx.compose.material3.BottomSheetDefaults.DragHandle(
                    color = lc.textMuted.copy(alpha = 0.45f)
                )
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
                        .heightIn(max = 420.dp)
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
                            onSelect = { selectSheetVoice("") },
                            onPreview = { previewSheetVoice("") }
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
                                    onSelect = {
                                        draft = draft.copy(randomizeUkVoice = true, ukVoiceName = "")
                                        viewModel.updateSettingsField { it.copy(randomizeUkVoice = true, ukVoiceName = "") }
                                    },
                                    onPreview = {
                                        viewModel.speak(
                                            text = sheetSampleText,
                                            accentOverride = "UK",
                                            speechRateOverride = draft.speechRate,
                                            voiceOverride = "",
                                            randomizeOverride = true
                                        )
                                    }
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
                                onSelect = { selectSheetVoice(voice.name) },
                                onPreview = { previewSheetVoice(voice.name) }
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
                                onSelect = { selectSheetVoice(voice.name) },
                                onPreview = { previewSheetVoice(voice.name) }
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
                                            voiceSheetAccent = null
                                            val opened = runCatching {
                                                context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }.isSuccess
                                            if (!opened) {
                                                val fallbackOpened = runCatching {
                                                    context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                }.isSuccess
                                                if (!fallbackOpened) {
                                                    ttsSettingsError = lang.pick(
                                                        "Nie udało się otworzyć systemowych ustawień TTS na tym urządzeniu.",
                                                        "Could not open system TTS settings on this device."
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

                SettingsPrimaryButton(
                    onClick = { voiceSheetAccent = null },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(tr("Gotowe", "Done"))
                }
            }
        }
    }
}

@Composable
private fun VoicePickerRow(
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

@Composable
private fun SettingsPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    com.engapp.lexiflow.ui.components.ApplePrimaryButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = content
    )
}
