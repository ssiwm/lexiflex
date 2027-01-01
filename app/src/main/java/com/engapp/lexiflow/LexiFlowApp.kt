package com.engapp.lexiflow

import android.app.Application
import com.engapp.lexiflow.commute.CommuteSessionManager
import com.engapp.lexiflow.data.local.LexiFlowDatabase
import com.engapp.lexiflow.data.local.SeedImporter
import com.engapp.lexiflow.data.local.SettingsStore
import com.engapp.lexiflow.data.remote.AiService
import com.engapp.lexiflow.data.remote.ArticleWebFetcher
import com.engapp.lexiflow.data.remote.FreeDictionaryClient
import com.engapp.lexiflow.domain.BritishAudioPlayer
import com.engapp.lexiflow.domain.LexiRepository
import com.engapp.lexiflow.domain.ShadowingRecorder
import com.engapp.lexiflow.domain.SpeechInputManager
import com.engapp.lexiflow.domain.TtsSpeaker
import com.engapp.lexiflow.reminder.ReminderScheduler
import com.engapp.lexiflow.ui.feedback.FeedbackEngine
import com.engapp.lexiflow.widget.LexiFlowWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.File

private data class ReminderSignature(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int
)

class AppContainer(application: Application) {
    private val backgroundHandler = CoroutineExceptionHandler { _, _ -> }
    private val containerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + backgroundHandler)
    private val reminderSyncMutex = Mutex()
    @Volatile
    private var lastReminderSignature: ReminderSignature? = null
    @Volatile
    private var lastReminderWasReplaced: Boolean = false

    val sharedHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
    val database: LexiFlowDatabase by lazy { LexiFlowDatabase.getInstance(application) }
    val settingsStore: SettingsStore by lazy { SettingsStore(application) }
    val freeDictionaryClient: FreeDictionaryClient by lazy { FreeDictionaryClient(sharedHttpClient) }
    val articleWebFetcher: ArticleWebFetcher by lazy {
        ArticleWebFetcher(baseHttpClient = sharedHttpClient)
    }
    val aiService: AiService by lazy { AiService(sharedHttpClient) }
    val seedImporter: SeedImporter by lazy { SeedImporter(application, database) }
    val repository: LexiRepository by lazy {
        LexiRepository(
            database = database,
            dao = database.dao(),
            seedImporter = seedImporter,
            settingsStore = settingsStore,
            freeDictionaryClient = freeDictionaryClient,
            aiService = aiService,
            onDataMutated = { LexiFlowWidgetProvider.refreshAllWidgets(application) },
            onSettingsUpdated = {
                containerScope.launch {
                    syncReminderAndWidgetsFromLatest(application, replaceExisting = true)
                }
            }
        )
    }

    internal suspend fun syncReminderAndWidgetsFromLatest(
        application: Application,
        replaceExisting: Boolean
    ) {
        reminderSyncMutex.withLock {
            val fresh = settingsStore.readSettingsOrNull() ?: return@withLock
            val sig = ReminderSignature(
                enabled = fresh.reminderEnabled,
                hour = fresh.reminderHour,
                minute = fresh.reminderMinute
            )
            val previousSig = lastReminderSignature
            val shouldSync = previousSig == null ||
                sig != previousSig ||
                (replaceExisting && !lastReminderWasReplaced)
            if (shouldSync) {
                runCatching {
                    ReminderScheduler.syncSchedule(
                        context = application,
                        settings = fresh,
                        replaceExisting = replaceExisting
                    )
                }.onSuccess {
                    lastReminderWasReplaced = if (sig != previousSig) {
                        replaceExisting
                    } else {
                        lastReminderWasReplaced || replaceExisting
                    }
                    lastReminderSignature = sig
                }
            }
        }
        runCatching { LexiFlowWidgetProvider.refreshAllWidgets(application) }
    }

    val ttsSpeaker: TtsSpeaker by lazy { TtsSpeaker(application) }
    val britishAudioPlayer: BritishAudioPlayer by lazy {
        BritishAudioPlayer(
            context = application,
            ttsSpeaker = ttsSpeaker,
            freeDictionaryClient = freeDictionaryClient,
            dao = database.dao(),
            baseHttpClientProvider = { sharedHttpClient }
        )
    }
    val commuteManager: CommuteSessionManager by lazy {
        CommuteSessionManager(
            context = application,
            repository = repository,
            britishAudioPlayer = britishAudioPlayer,
            ttsSpeaker = ttsSpeaker
        ).apply {
            onSessionStarting = {
                shadowingRecorder.stopAll()
                speechInputManager.cancel()
            }
        }
    }
    val speechInputManager: SpeechInputManager by lazy { SpeechInputManager(application) }
    val shadowingRecorder: ShadowingRecorder by lazy {
        ShadowingRecorder(
            context = application,
            britishAudioPlayer = britishAudioPlayer
        )
    }
    val customArtDir: File by lazy { File(application.filesDir, "custom_art") }
    val feedbackEngine: FeedbackEngine by lazy { FeedbackEngine(application) }
    val billingManager: com.engapp.lexiflow.billing.PlayBillingManager by lazy {
        com.engapp.lexiflow.billing.PlayBillingManager(application, settingsStore)
    }
}

class LexiFlowApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + appExceptionHandler)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            try {
                container.settingsStore.ensureTrialStartedAndHeartbeat()
                container.billingManager.startConnection()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep app startup resilient if trial heartbeat or Billing connection encounters a transient error
            }
            try {
                container.syncReminderAndWidgetsFromLatest(this@LexiFlowApp, replaceExisting = false)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep app startup resilient if reminder scheduling encounters a transient error
            }
            try {
                container.repository.ensureSeeded()
                container.ttsSpeaker.warmUpAsync()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep app startup resilient if seeding or TTS warmup encounters a transient error
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            runCatching { com.engapp.lexiflow.ui.components.clearArtworkMemoryCache() }
        }
    }
}
