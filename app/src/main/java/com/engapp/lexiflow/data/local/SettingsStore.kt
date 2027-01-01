package com.engapp.lexiflow.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.engapp.lexiflow.ui.i18n.AppLang
import com.engapp.lexiflow.ui.theme.ApplePalette
import com.engapp.lexiflow.ui.theme.DEFAULT_TEXT_SCALE
import com.engapp.lexiflow.ui.theme.TextScalePreset
import com.engapp.lexiflow.ui.theme.UiStyle
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val sharedGson = Gson()
private val quizScoresMapType = object : TypeToken<Map<String, Int>>() {}.type

class KeystoreEncryptionException(message: String) : IllegalStateException(message)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lexiflow_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

enum class AiProvider(val displayName: String, val defaultModel: String) {
    GEMINI("Gemini", "gemini-2.5-flash"),
    CLAUDE("Claude", "claude-sonnet-4-5"),
    OPENAI("OpenAI", "gpt-4.1-mini"),
    CUSTOM("Custom", "gpt-4.1-mini")
}

data class AppSettings(
    val activeProvider: AiProvider = AiProvider.GEMINI,
    val geminiApiKey: String = "",
    val geminiModel: String = AiProvider.GEMINI.defaultModel,
    val claudeApiKey: String = "",
    val claudeModel: String = AiProvider.CLAUDE.defaultModel,
    val openAiApiKey: String = "",
    val openAiModel: String = AiProvider.OPENAI.defaultModel,
    val customBaseUrl: String = "https://api.openai.com/v1",
    val customApiKey: String = "",
    val customModel: String = AiProvider.CUSTOM.defaultModel,
    val accent: String = "UK",
    val speechRate: Float = 0.95f,
    val ukVoiceName: String = "",
    val usVoiceName: String = "",
    val plVoiceName: String = "",
    val randomizeUkVoice: Boolean = false,
    val preferNativeUkAudio: Boolean = true,
    val themeMode: String = "DARK",
    val uiStyle: String = UiStyle.APPLE_GLASS.key,
    val applePalette: String = ApplePalette.NEON_CRIMSON.key,
    val dailyGoal: Int = 15,
    val dailyPointGoal: Int = 150,
    val autoGenerateArt: Boolean = false,
    val autoSpeakOnSwipe: Boolean = false,
    val profile: UserProfile = UserProfile(),
    val quizBestScoresJson: String = "{}",
    val totalQuizzesCompleted: Int = 0,
    val appLanguage: String = "PL",
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderSmartMode: Boolean = true,
    val textScale: Float = DEFAULT_TEXT_SCALE,
    val hapticsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
    val syncQuizToSrs: Boolean = false,
    val lastDailyChallengeDay: Long = 0L,
    val trialStartedAtMs: Long = 0L,
    val trialLastSeenAtMs: Long = 0L,
    val proUnlocked: Boolean = false
) {
    fun resolvedLang(): AppLang = AppLang.fromCode(appLanguage)

    fun quizBestScoresMap(): Map<String, Int> = runCatching {
        sharedGson.fromJson<Map<String, Int>>(quizBestScoresJson, quizScoresMapType) ?: emptyMap()
    }.getOrDefault(emptyMap())

    fun bestScoreFor(modeKey: String): Int = quizBestScoresMap()[modeKey] ?: 0
    fun rawApiKey(provider: AiProvider = activeProvider): String = when (provider) {
        AiProvider.GEMINI -> geminiApiKey
        AiProvider.CLAUDE -> claudeApiKey
        AiProvider.OPENAI -> openAiApiKey
        AiProvider.CUSTOM -> customApiKey
    }

    fun rawModel(provider: AiProvider = activeProvider): String = when (provider) {
        AiProvider.GEMINI -> geminiModel
        AiProvider.CLAUDE -> claudeModel
        AiProvider.OPENAI -> openAiModel
        AiProvider.CUSTOM -> customModel
    }

    fun activeApiKey(): String = rawApiKey(activeProvider).trim()

    fun activeModel(): String = rawModel(activeProvider).ifBlank { activeProvider.defaultModel }.trim()

    fun hasActiveKey(): Boolean = activeApiKey().isNotBlank()
}

private object KeystoreCipher {
    private const val KEY_ALIAS = "lexiflow_api_keys_aes"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "enc:"

    @Volatile
    private var cachedKey: SecretKey? = null
    private val decryptedCache = ConcurrentHashMap<String, String>()
    private val failedDecryptRetryAt = ConcurrentHashMap<String, Long>()
    private val failedDecryptPermanent = ConcurrentHashMap<String, Boolean>()

    fun hasPendingTransientDecryptRetry(nowMs: Long = System.currentTimeMillis()): Boolean =
        failedDecryptRetryAt.any { (stored, retryAt) ->
            failedDecryptPermanent[stored] != true && nowMs >= retryAt
        }

    fun isLegacyPlaintext(stored: String?): Boolean =
        !stored.isNullOrEmpty() && !stored.startsWith(PREFIX)

    @Synchronized
    private fun invalidateMemoryCache() {
        cachedKey = null
        decryptedCache.clear()
        failedDecryptRetryAt.clear()
        failedDecryptPermanent.clear()
    }

    @Synchronized
    private fun getOrCreateKey(forceRegenerate: Boolean = false): SecretKey? {
        if (!forceRegenerate) {
            cachedKey?.let { return it }
        }
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (forceRegenerate) {
                runCatching { ks.deleteEntry(KEY_ALIAS) }
                invalidateMemoryCache()
            } else {
                val existing = try {
                    ks.getKey(KEY_ALIAS, null) as? SecretKey
                } catch (_: UnrecoverableKeyException) {
                    // Never destroy KEY_ALIAS on transient Keystore hiccups during read/decrypt
                    cachedKey = null
                    return@runCatching null
                } catch (_: KeyPermanentlyInvalidatedException) {
                    runCatching { ks.deleteEntry(KEY_ALIAS) }
                    decryptedCache.clear()
                    null
                }
                if (existing != null) {
                    cachedKey = existing
                    return@runCatching existing
                }
            }

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey().also { cachedKey = it }
        }.getOrNull()
    }

    /**
     * Encrypts [plain] using Android Keystore AES/GCM.
     * Attempt 0 uses cached key; attempt 1 reloads existing key from Keystore without
     * destroying other stored ciphertexts; attempt 2 regenerates only if permanently invalidated.
     */
    fun encryptOrNull(plain: String): String? {
        if (plain.isEmpty()) return ""
        var forceRegen = false
        for (attempt in 0 until 3) {
            val key = getOrCreateKey(forceRegenerate = forceRegen) ?: return null
            var shouldRegenerate = false
            var shouldReload = false
            val result = try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
                val combined = ByteArray(1 + iv.size + encrypted.size)
                combined[0] = iv.size.toByte()
                System.arraycopy(iv, 0, combined, 1, iv.size)
                System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
                val encoded = PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
                if (decryptedCache.size > 16) decryptedCache.clear()
                decryptedCache[encoded] = plain
                encoded
            } catch (_: KeyPermanentlyInvalidatedException) {
                shouldRegenerate = true
                null
            } catch (_: UnrecoverableKeyException) {
                shouldReload = attempt == 0
                null
            } catch (_: InvalidKeyException) {
                shouldReload = attempt == 0
                null
            } catch (_: ProviderException) {
                shouldReload = attempt == 0
                null
            } catch (_: Throwable) {
                return null
            }
            if (result != null) return result
            if (shouldRegenerate) {
                forceRegen = true
                invalidateMemoryCache()
            } else if (shouldReload) {
                forceRegen = false
                invalidateMemoryCache()
            } else {
                return null
            }
        }
        return null
    }

    fun decrypt(stored: String): String {
        if (stored.isEmpty()) return ""
        if (!stored.startsWith(PREFIX)) return stored
        decryptedCache[stored]?.let { return it }
        val retryAt = failedDecryptRetryAt[stored]
        if (retryAt != null && System.currentTimeMillis() < retryAt) return ""
        var permanentFailure = false
        repeat(2) { attempt ->
            val key = getOrCreateKey(forceRegenerate = false) ?: run {
                failedDecryptRetryAt[stored] = System.currentTimeMillis() + 15_000L
                return ""
            }
            val plain = try {
                val combined = Base64.decode(stored.removePrefix(PREFIX), Base64.NO_WRAP)
                val ivLen = combined[0].toInt() and 0xFF
                val iv = combined.copyOfRange(1, 1 + ivLen)
                val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
            } catch (_: javax.crypto.AEADBadTagException) {
                permanentFailure = true
                null
            } catch (_: IllegalArgumentException) {
                permanentFailure = true
                null
            } catch (_: ArrayIndexOutOfBoundsException) {
                permanentFailure = true
                null
            } catch (_: Throwable) {
                null
            }
            if (plain != null) {
                if (decryptedCache.size > 16) decryptedCache.clear()
                decryptedCache[stored] = plain
                failedDecryptRetryAt.remove(stored)
                failedDecryptPermanent.remove(stored)
                return plain
            }
            if (attempt == 0) {
                synchronized(this) { cachedKey = null }
            }
        }
        if (failedDecryptRetryAt.size > 16) {
            failedDecryptRetryAt.clear()
            failedDecryptPermanent.clear()
        }
        val cooldownMs = if (permanentFailure) 5 * 60_000L else 15_000L
        failedDecryptRetryAt[stored] = System.currentTimeMillis() + cooldownMs
        failedDecryptPermanent[stored] = permanentFailure
        return ""
    }
}

class SettingsStore(private val context: Context) {

    private val writeMutex = Mutex()

    private object Keys {
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val GEMINI_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val CLAUDE_KEY = stringPreferencesKey("claude_api_key")
        val CLAUDE_MODEL = stringPreferencesKey("claude_model")
        val OPENAI_KEY = stringPreferencesKey("openai_api_key")
        val OPENAI_MODEL = stringPreferencesKey("openai_model")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val CUSTOM_KEY = stringPreferencesKey("custom_api_key")
        val CUSTOM_MODEL = stringPreferencesKey("custom_model")
        val ACCENT = stringPreferencesKey("accent")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val UK_VOICE_NAME = stringPreferencesKey("uk_voice_name")
        val US_VOICE_NAME = stringPreferencesKey("us_voice_name")
        val PL_VOICE_NAME = stringPreferencesKey("pl_voice_name")
        val RANDOMIZE_UK_VOICE = booleanPreferencesKey("randomize_uk_voice")
        val PREFER_NATIVE_UK_AUDIO = booleanPreferencesKey("prefer_native_uk_audio")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val APPLE_PALETTE = stringPreferencesKey("apple_palette")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val DAILY_POINT_GOAL = intPreferencesKey("daily_point_goal")
        val AUTO_GENERATE_ART = booleanPreferencesKey("auto_generate_art")
        val AUTO_SPEAK_ON_SWIPE = booleanPreferencesKey("auto_speak_on_swipe")
        val PROFILE_DISPLAY_NAME = stringPreferencesKey("profile_display_name")
        val PROFILE_AVATAR_ID = stringPreferencesKey("profile_avatar_id")
        val PROFILE_AVATAR_COLOR = stringPreferencesKey("profile_avatar_color")
        val PROFILE_LEVEL_TARGET = stringPreferencesKey("profile_level_target")
        val PROFILE_LEVEL_BAND = stringPreferencesKey("profile_level_band")
        val PROFILE_LEARNING_GOAL = stringPreferencesKey("profile_learning_goal")
        val PROFILE_FOCUS_TRACKS = stringPreferencesKey("profile_focus_tracks")
        val PROFILE_PREFERRED_MODE = stringPreferencesKey("profile_preferred_mode")
        val PROFILE_ONBOARDING_COMPLETED = booleanPreferencesKey("profile_onboarding_completed")
        val QUIZ_BEST_SCORES_JSON = stringPreferencesKey("quiz_best_scores_json")
        val TOTAL_QUIZZES_COMPLETED = intPreferencesKey("total_quizzes_completed")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDER_SMART_MODE = booleanPreferencesKey("reminder_smart_mode")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SOUND_EFFECTS_ENABLED = booleanPreferencesKey("sound_effects_enabled")
        val SYNC_QUIZ_TO_SRS = booleanPreferencesKey("sync_quiz_to_srs")
        val LAST_DAILY_CHALLENGE_DAY = longPreferencesKey("last_daily_challenge_day")
        val TRIAL_STARTED_AT_MS = longPreferencesKey("trial_started_at_ms")
        val TRIAL_LAST_SEEN_AT_MS = longPreferencesKey("trial_last_seen_at_ms")
        val PRO_UNLOCKED = booleanPreferencesKey("pro_unlocked")
    }

    @Volatile
    private var lastKnownSettings: AppSettings? = null

    private fun decodePreferences(prefs: Preferences): AppSettings {
        val provider = runCatching {
            AiProvider.valueOf(prefs[Keys.ACTIVE_PROVIDER] ?: AiProvider.GEMINI.name)
        }.getOrDefault(AiProvider.GEMINI)

        return AppSettings(
            activeProvider = provider,
            geminiApiKey = KeystoreCipher.decrypt(prefs[Keys.GEMINI_KEY].orEmpty()),
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: AiProvider.GEMINI.defaultModel,
            claudeApiKey = KeystoreCipher.decrypt(prefs[Keys.CLAUDE_KEY].orEmpty()),
            claudeModel = prefs[Keys.CLAUDE_MODEL] ?: AiProvider.CLAUDE.defaultModel,
            openAiApiKey = KeystoreCipher.decrypt(prefs[Keys.OPENAI_KEY].orEmpty()),
            openAiModel = prefs[Keys.OPENAI_MODEL] ?: AiProvider.OPENAI.defaultModel,
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL] ?: "https://api.openai.com/v1",
            customApiKey = KeystoreCipher.decrypt(prefs[Keys.CUSTOM_KEY].orEmpty()),
            customModel = prefs[Keys.CUSTOM_MODEL] ?: AiProvider.CUSTOM.defaultModel,
            accent = prefs[Keys.ACCENT] ?: "UK",
            speechRate = prefs[Keys.SPEECH_RATE] ?: 0.95f,
            ukVoiceName = prefs[Keys.UK_VOICE_NAME].orEmpty(),
            usVoiceName = prefs[Keys.US_VOICE_NAME].orEmpty(),
            plVoiceName = prefs[Keys.PL_VOICE_NAME].orEmpty(),
            randomizeUkVoice = prefs[Keys.RANDOMIZE_UK_VOICE] ?: false,
            preferNativeUkAudio = prefs[Keys.PREFER_NATIVE_UK_AUDIO] ?: true,
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            uiStyle = UiStyle.fromKey(prefs[Keys.UI_STYLE]).key,
            applePalette = ApplePalette.fromKey(prefs[Keys.APPLE_PALETTE]).key,
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 15,
            dailyPointGoal = prefs[Keys.DAILY_POINT_GOAL] ?: 150,
            autoGenerateArt = prefs[Keys.AUTO_GENERATE_ART] ?: false,
            autoSpeakOnSwipe = prefs[Keys.AUTO_SPEAK_ON_SWIPE] ?: false,
            profile = ProfileCatalog.sanitizeProfile(
                run {
                    val rawTarget = prefs[Keys.PROFILE_LEVEL_TARGET] ?: "C1_TO_C2"
                    val rawBand = prefs[Keys.PROFILE_LEVEL_BAND]
                        ?: LevelBand.defaultForLevelTarget(rawTarget).key
                    UserProfile(
                        displayName = prefs[Keys.PROFILE_DISPLAY_NAME].orEmpty(),
                        avatarId = prefs[Keys.PROFILE_AVATAR_ID] ?: "monogram",
                        avatarColorKey = prefs[Keys.PROFILE_AVATAR_COLOR] ?: "purple",
                        levelTarget = rawTarget,
                        activeLevelBand = rawBand,
                        learningGoal = prefs[Keys.PROFILE_LEARNING_GOAL] ?: "FLUENCY",
                        focusTrackIds = prefs[Keys.PROFILE_FOCUS_TRACKS]
                            .orEmpty()
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() },
                        preferredPracticeMode = prefs[Keys.PROFILE_PREFERRED_MODE] ?: "ADAPTIVE",
                        onboardingCompleted = prefs[Keys.PROFILE_ONBOARDING_COMPLETED] ?: false
                    )
                }
            ),
            quizBestScoresJson = prefs[Keys.QUIZ_BEST_SCORES_JSON] ?: "{}",
            totalQuizzesCompleted = prefs[Keys.TOTAL_QUIZZES_COMPLETED] ?: 0,
            appLanguage = AppLang.fromCode(prefs[Keys.APP_LANGUAGE]).code,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = (prefs[Keys.REMINDER_HOUR] ?: 20).coerceIn(0, 23),
            reminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
            reminderSmartMode = prefs[Keys.REMINDER_SMART_MODE] ?: true,
            textScale = TextScalePreset.clamp(prefs[Keys.TEXT_SCALE] ?: DEFAULT_TEXT_SCALE),
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            soundEffectsEnabled = prefs[Keys.SOUND_EFFECTS_ENABLED] ?: true,
            syncQuizToSrs = prefs[Keys.SYNC_QUIZ_TO_SRS] ?: false,
            lastDailyChallengeDay = prefs[Keys.LAST_DAILY_CHALLENGE_DAY] ?: 0L,
            trialStartedAtMs = prefs[Keys.TRIAL_STARTED_AT_MS] ?: 0L,
            trialLastSeenAtMs = prefs[Keys.TRIAL_LAST_SEEN_AT_MS] ?: 0L,
            proUnlocked = prefs[Keys.PRO_UNLOCKED] ?: false
        )
    }

    private val settingsRefreshBump = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun retryKeystoreDecryptIfNeeded() {
        if (KeystoreCipher.hasPendingTransientDecryptRetry()) {
            settingsRefreshBump.value += 1
        }
    }

    val settingsFlow: Flow<AppSettings> = kotlinx.coroutines.flow.combine(
        context.settingsDataStore.data
            .retryWhen { cause, attempt ->
                if (cause is IOException && attempt < 3) {
                    kotlinx.coroutines.delay(250L * (attempt + 1))
                    true
                } else {
                    false
                }
            },
        settingsRefreshBump
    ) { prefs, _ -> decodePreferences(prefs).also { lastKnownSettings = it } }
        .catch { e ->
            if (e is IOException) emit(lastKnownSettings ?: AppSettings()) else throw e
        }
        .flowOn(Dispatchers.IO)

    suspend fun readSettingsOrNull(): AppSettings? = withContext(Dispatchers.IO) {
        var attempt = 0
        while (attempt < 3) {
            try {
                return@withContext decodePreferences(context.settingsDataStore.data.first()).also {
                    lastKnownSettings = it
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (io: IOException) {
                if (attempt == 2) return@withContext null
                kotlinx.coroutines.delay(150L * (attempt + 1))
                attempt++
            } catch (_: Throwable) {
                return@withContext null
            }
        }
        null
    }

    suspend fun updateSettings(updated: AppSettings, allowApiKeyOverwrite: Boolean = false) =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val savedPrefs = context.settingsDataStore.edit { prefs ->
                    val previous = if (allowApiKeyOverwrite) null else decodePreferences(prefs)
                    applySettingsToMutablePrefs(prefs, updated, previousForKeyGuard = previous)
                }
                lastKnownSettings = decodePreferences(savedPrefs)
            }
        }

    suspend fun transformSettings(transform: (AppSettings) -> AppSettings): AppSettings =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val savedPrefs = context.settingsDataStore.edit { prefs ->
                    val current = decodePreferences(prefs)
                    val updated = transform(current)
                    applySettingsToMutablePrefs(prefs, updated, previousForKeyGuard = current)
                }
                decodePreferences(savedPrefs).also { lastKnownSettings = it }
            }
        }

    suspend fun updateAllAiConfigs(
        draft: AppSettings,
        dirtyKeyProviders: Set<AiProvider> = emptySet(),
        activeProviderOverride: AiProvider? = null,
        dirtyModelProviders: Set<AiProvider>? = null,
        dirtyCustomBaseUrl: Boolean? = null
    ): AppSettings = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val savedPrefs = context.settingsDataStore.edit { prefs ->
                fun saveProviderSlot(
                    provider: AiProvider,
                    prefKey: Preferences.Key<String>,
                    modelKey: Preferences.Key<String>,
                    rawKey: String,
                    rawModel: String
                ) {
                    val existingStored = prefs[prefKey]
                    val keyDirty = provider in dirtyKeyProviders
                    if (keyDirty) {
                        val trimmed = rawKey.trim()
                        val encrypted = KeystoreCipher.encryptOrNull(trimmed)
                            ?: throw KeystoreEncryptionException("Android Keystore could not encrypt ${provider.displayName} API key.")
                        prefs[prefKey] = encrypted
                    } else if (KeystoreCipher.isLegacyPlaintext(existingStored)) {
                        val encrypted = KeystoreCipher.encryptOrNull(existingStored.orEmpty().trim())
                        if (encrypted != null) prefs[prefKey] = encrypted
                    }
                    val modelDirty = dirtyModelProviders == null || provider in dirtyModelProviders
                    if (modelDirty) {
                        prefs[modelKey] = rawModel.trim().ifBlank { provider.defaultModel }
                    }
                }
                if (activeProviderOverride != null || dirtyModelProviders == null) {
                    prefs[Keys.ACTIVE_PROVIDER] = (activeProviderOverride ?: draft.activeProvider).name
                }
                saveProviderSlot(AiProvider.GEMINI, Keys.GEMINI_KEY, Keys.GEMINI_MODEL, draft.geminiApiKey, draft.geminiModel)
                saveProviderSlot(AiProvider.CLAUDE, Keys.CLAUDE_KEY, Keys.CLAUDE_MODEL, draft.claudeApiKey, draft.claudeModel)
                saveProviderSlot(AiProvider.OPENAI, Keys.OPENAI_KEY, Keys.OPENAI_MODEL, draft.openAiApiKey, draft.openAiModel)
                saveProviderSlot(AiProvider.CUSTOM, Keys.CUSTOM_KEY, Keys.CUSTOM_MODEL, draft.customApiKey, draft.customModel)
                if (dirtyCustomBaseUrl == null || dirtyCustomBaseUrl) {
                    prefs[Keys.CUSTOM_BASE_URL] = draft.customBaseUrl.trim().ifBlank { "https://api.openai.com/v1" }
                }
            }
            decodePreferences(savedPrefs).also { lastKnownSettings = it }
        }
    }

    suspend fun updateAiProviderConfig(
        provider: AiProvider,
        apiKey: String,
        model: String,
        customBaseUrl: String?
    ): AppSettings = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val trimmedKey = apiKey.trim()
            val encrypted = KeystoreCipher.encryptOrNull(trimmedKey)
                ?: throw KeystoreEncryptionException("Android Keystore could not encrypt API key.")
            val savedPrefs = context.settingsDataStore.edit { prefs ->
                prefs[Keys.ACTIVE_PROVIDER] = provider.name
                when (provider) {
                    AiProvider.GEMINI -> {
                        prefs[Keys.GEMINI_KEY] = encrypted
                        prefs[Keys.GEMINI_MODEL] = model.trim().ifBlank { AiProvider.GEMINI.defaultModel }
                    }
                    AiProvider.CLAUDE -> {
                        prefs[Keys.CLAUDE_KEY] = encrypted
                        prefs[Keys.CLAUDE_MODEL] = model.trim().ifBlank { AiProvider.CLAUDE.defaultModel }
                    }
                    AiProvider.OPENAI -> {
                        prefs[Keys.OPENAI_KEY] = encrypted
                        prefs[Keys.OPENAI_MODEL] = model.trim().ifBlank { AiProvider.OPENAI.defaultModel }
                    }
                    AiProvider.CUSTOM -> {
                        prefs[Keys.CUSTOM_KEY] = encrypted
                        prefs[Keys.CUSTOM_MODEL] = model.trim().ifBlank { AiProvider.CUSTOM.defaultModel }
                        if (customBaseUrl != null) {
                            prefs[Keys.CUSTOM_BASE_URL] = customBaseUrl.trim().ifBlank { "https://api.openai.com/v1" }
                        }
                    }
                }
            }
            decodePreferences(savedPrefs).also { lastKnownSettings = it }
        }
    }

    suspend fun ensureTrialStartedAndHeartbeat(nowMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val savedPrefs = context.settingsDataStore.edit { prefs ->
                    val existingStart = prefs[Keys.TRIAL_STARTED_AT_MS] ?: 0L
                    if (existingStart <= 0L) {
                        prefs[Keys.TRIAL_STARTED_AT_MS] = nowMs
                    }
                    val existingSeen = prefs[Keys.TRIAL_LAST_SEEN_AT_MS] ?: 0L
                    if (nowMs > existingSeen) {
                        prefs[Keys.TRIAL_LAST_SEEN_AT_MS] = nowMs
                    }
                }
                lastKnownSettings = decodePreferences(savedPrefs)
            }
        }

    suspend fun setProUnlocked(unlocked: Boolean) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val savedPrefs = context.settingsDataStore.edit { prefs ->
                prefs[Keys.PRO_UNLOCKED] = unlocked
            }
            lastKnownSettings = decodePreferences(savedPrefs)
        }
    }

    companion object {
        private const val LANG_MIRROR_PREFS = "lexiflow_lang_mirror"
        private const val KEY_LANG_CODE = "app_lang"

        fun readCachedLang(context: Context): AppLang {
            val code = runCatching {
                context.applicationContext
                    .getSharedPreferences(LANG_MIRROR_PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_LANG_CODE, AppLang.PL.code)
            }.getOrNull()
            return AppLang.fromCode(code ?: AppLang.PL.code)
        }
    }

    private fun applySettingsToMutablePrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        updated: AppSettings,
        previousForKeyGuard: AppSettings?
    ) {
        val cleanProfile = ProfileCatalog.sanitizeProfile(updated.profile)
        fun updateEncryptedKey(prefKey: Preferences.Key<String>, newValue: String, prevValue: String?) {
                val existingStored = prefs[prefKey]
                val trimmed = newValue.trim()
                val changed = prevValue == null || trimmed != prevValue.trim()
                if (!changed) {
                    if (KeystoreCipher.isLegacyPlaintext(existingStored)) {
                        val migrated = KeystoreCipher.encryptOrNull(existingStored.orEmpty().trim())
                        if (migrated != null) prefs[prefKey] = migrated
                    }
                    return
                }
                // Never overwrite an already-stored key with empty string via guarded update
                if (prevValue != null && trimmed.isEmpty() && !existingStored.isNullOrEmpty()) return
                val encrypted = KeystoreCipher.encryptOrNull(trimmed)
                    ?: throw KeystoreEncryptionException("Android Keystore could not encrypt API key.")
                prefs[prefKey] = encrypted
            }

            prefs[Keys.ACTIVE_PROVIDER] = updated.activeProvider.name
            updateEncryptedKey(Keys.GEMINI_KEY, updated.geminiApiKey, previousForKeyGuard?.geminiApiKey)
            prefs[Keys.GEMINI_MODEL] = updated.geminiModel.trim().ifBlank { AiProvider.GEMINI.defaultModel }
            updateEncryptedKey(Keys.CLAUDE_KEY, updated.claudeApiKey, previousForKeyGuard?.claudeApiKey)
            prefs[Keys.CLAUDE_MODEL] = updated.claudeModel.trim().ifBlank { AiProvider.CLAUDE.defaultModel }
            updateEncryptedKey(Keys.OPENAI_KEY, updated.openAiApiKey, previousForKeyGuard?.openAiApiKey)
            prefs[Keys.OPENAI_MODEL] = updated.openAiModel.trim().ifBlank { AiProvider.OPENAI.defaultModel }
            prefs[Keys.CUSTOM_BASE_URL] = updated.customBaseUrl.trim().ifBlank { "https://api.openai.com/v1" }
            updateEncryptedKey(Keys.CUSTOM_KEY, updated.customApiKey, previousForKeyGuard?.customApiKey)
            prefs[Keys.CUSTOM_MODEL] = updated.customModel.trim().ifBlank { AiProvider.CUSTOM.defaultModel }
            prefs[Keys.ACCENT] = updated.accent
            prefs[Keys.SPEECH_RATE] = updated.speechRate.coerceIn(0.6f, 1.4f)
            prefs[Keys.UK_VOICE_NAME] = updated.ukVoiceName
            prefs[Keys.US_VOICE_NAME] = updated.usVoiceName
            prefs[Keys.PL_VOICE_NAME] = updated.plVoiceName
            prefs[Keys.RANDOMIZE_UK_VOICE] = updated.randomizeUkVoice
            prefs[Keys.PREFER_NATIVE_UK_AUDIO] = updated.preferNativeUkAudio
            prefs[Keys.THEME_MODE] = updated.themeMode
            prefs[Keys.UI_STYLE] = UiStyle.fromKey(updated.uiStyle).key
            prefs[Keys.APPLE_PALETTE] = ApplePalette.fromKey(updated.applePalette).key
            prefs[Keys.DAILY_GOAL] = updated.dailyGoal.coerceIn(5, 100)
            prefs[Keys.DAILY_POINT_GOAL] = updated.dailyPointGoal.coerceIn(50, 1000)
            prefs[Keys.AUTO_GENERATE_ART] = updated.autoGenerateArt
            prefs[Keys.AUTO_SPEAK_ON_SWIPE] = updated.autoSpeakOnSwipe
            prefs[Keys.PROFILE_DISPLAY_NAME] = cleanProfile.displayName
            prefs[Keys.PROFILE_AVATAR_ID] = cleanProfile.avatarId
            prefs[Keys.PROFILE_AVATAR_COLOR] = cleanProfile.avatarColorKey
            prefs[Keys.PROFILE_LEVEL_TARGET] = cleanProfile.levelTarget
            prefs[Keys.PROFILE_LEVEL_BAND] = cleanProfile.activeLevelBand
            prefs[Keys.PROFILE_LEARNING_GOAL] = cleanProfile.learningGoal
            prefs[Keys.PROFILE_FOCUS_TRACKS] = cleanProfile.focusTrackIds.joinToString(",")
            prefs[Keys.PROFILE_PREFERRED_MODE] = cleanProfile.preferredPracticeMode
            prefs[Keys.PROFILE_ONBOARDING_COMPLETED] = cleanProfile.onboardingCompleted
            prefs[Keys.QUIZ_BEST_SCORES_JSON] = updated.quizBestScoresJson.ifBlank { "{}" }
            prefs[Keys.TOTAL_QUIZZES_COMPLETED] = updated.totalQuizzesCompleted.coerceAtLeast(0)
            val resolvedLangCode = AppLang.fromCode(updated.appLanguage).code
            prefs[Keys.APP_LANGUAGE] = resolvedLangCode
            runCatching {
                context.getSharedPreferences(LANG_MIRROR_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LANG_CODE, resolvedLangCode)
                    .apply()
            }
            prefs[Keys.REMINDER_ENABLED] = updated.reminderEnabled
            prefs[Keys.REMINDER_HOUR] = updated.reminderHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = updated.reminderMinute.coerceIn(0, 59)
            prefs[Keys.REMINDER_SMART_MODE] = updated.reminderSmartMode
            prefs[Keys.TEXT_SCALE] = TextScalePreset.clamp(updated.textScale)
            prefs[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
            prefs[Keys.SOUND_EFFECTS_ENABLED] = updated.soundEffectsEnabled
            prefs[Keys.SYNC_QUIZ_TO_SRS] = updated.syncQuizToSrs
            prefs[Keys.LAST_DAILY_CHALLENGE_DAY] = updated.lastDailyChallengeDay.coerceAtLeast(0L)
            val existingStart = prefs[Keys.TRIAL_STARTED_AT_MS] ?: 0L
            if (existingStart <= 0L && updated.trialStartedAtMs > 0L) {
                prefs[Keys.TRIAL_STARTED_AT_MS] = updated.trialStartedAtMs
            } else if (updated.trialStartedAtMs in 1L until existingStart) {
                prefs[Keys.TRIAL_STARTED_AT_MS] = updated.trialStartedAtMs
            }
            val existingSeen = prefs[Keys.TRIAL_LAST_SEEN_AT_MS] ?: 0L
            val candidateSeen = updated.trialLastSeenAtMs.coerceAtLeast(0L)
            if (candidateSeen > existingSeen) {
                prefs[Keys.TRIAL_LAST_SEEN_AT_MS] = candidateSeen
            }
            // Note: proUnlocked is managed exclusively via PlayBillingManager -> setProUnlocked()
    }
}
