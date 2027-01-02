package com.engapp.lexiflow.domain

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import com.engapp.lexiflow.data.local.LexiFlowDao
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.remote.ArticleWebFetcher
import com.engapp.lexiflow.data.remote.FreeDictionaryClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AudioCacheStats(
    val fileCount: Int = 0,
    val totalBytes: Long = 0L
)

/**
 * Plays authentic British English (en-GB) dictionary MP3 recordings when available
 * and caches them locally for instant offline replay. Falls back seamlessly to the
 * best installed en-GB neural TTS voice.
 */
internal class PlaybackGenTracker {
    private val gen = AtomicLong(0L)

    fun nextSpeakGen(): Long = gen.incrementAndGet()
    fun invalidateAll(): Long = gen.incrementAndGet()
    fun current(): Long = gen.get()
    fun isCurrent(expectedGen: Long): Boolean = gen.get() == expectedGen
}

class BritishAudioPlayer(
    context: Context,
    private val ttsSpeaker: TtsSpeaker,
    private val freeDictionaryClient: FreeDictionaryClient,
    private val dao: LexiFlowDao,
    private val baseHttpClientProvider: () -> OkHttpClient = {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
) {
    private enum class PlayOutcome {
        PLAYED,
        FAILED,
        SUPERSEDED
    }

    private val appContext = context.applicationContext
    private val audioManager by lazy { appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    private val cacheDir by lazy {
        File(appContext.cacheDir, "uk_audio").apply { mkdirs() }
    }
    private val httpClient by lazy {
        baseHttpClientProvider().newBuilder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .dns(ArticleWebFetcher.createValidatingDns())
            .build()
    }

    private val playerLock = Any()
    private val focusLock = Any()
    private val playbackToken = AtomicLong(0L)
    private val speakGen = PlaybackGenTracker()
    private val cacheGeneration = AtomicLong(0L)
    private var activePlayer: MediaPlayer? = null
    private var activePlayerToken: Long = 0L
    private var activeDeferred: CompletableDeferred<Unit>? = null
    private var transientFocusRequest: AudioFocusRequest? = null
    private var focusOwnerToken: Long = 0L

    private val _lastPlaybackSource = MutableStateFlow<String?>(null)
    val lastPlaybackSource: StateFlow<String?> = _lastPlaybackSource.asStateFlow()

    suspend fun speakWordOrPhrase(
        entry: VocabEntryEntity?,
        text: String,
        accent: String = "UK",
        speechRate: Float = 0.95f,
        slow: Boolean = false,
        preferNativeUkMp3: Boolean = true,
        preferredUkVoiceName: String = "",
        randomizeUkVoice: Boolean = false
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val myGen = speakGen.nextSpeakGen()

        if (accent.equals("US", ignoreCase = true) || accent.equals("PL", ignoreCase = true)) {
            stopMediaPlayer()
            ttsSpeaker.awaitReady()
            if (!speakGen.isCurrent(myGen)) return
            val isUs = accent.equals("US", ignoreCase = true)
            val rate = if (slow && isUs) 0.72f else speechRate
            val speedSuffix = if (slow && isUs) " (0.72×)" else ""
            ttsSpeaker.speak(
                text = cleanText,
                accent = accent,
                speechRate = rate,
                preferredUkVoiceName = preferredUkVoiceName,
                randomizeUkVoice = false,
                onVoiceResolved = { resolvedLabel ->
                    if (speakGen.isCurrent(myGen)) {
                        _lastPlaybackSource.value = resolvedLabel + speedSuffix
                    }
                }
            )
            return
        }

        val isSingleWord = !cleanText.contains(' ') && cleanText.length <= 32
        if (preferNativeUkMp3 && isSingleWord) {
            val mp3File = resolveOrDownloadUkMp3(entry, cleanText)
            if (!speakGen.isCurrent(myGen)) return
            if (mp3File != null) {
                ttsSpeaker.stop()
                val mp3Speed = if (slow) 0.78f else speechRate.coerceIn(0.75f, 1.25f)
                val appliedSpeedRef = java.util.concurrent.atomic.AtomicReference(mp3Speed)
                when (playFile(mp3File, mp3Speed, expectedGen = myGen, appliedSpeedOut = appliedSpeedRef)) {
                    PlayOutcome.PLAYED -> {
                        if (speakGen.isCurrent(myGen)) {
                            _lastPlaybackSource.value = "UK Native MP3 (${String.format(Locale.US, "%.2f", appliedSpeedRef.get())}×)"
                        }
                        return
                    }
                    PlayOutcome.SUPERSEDED -> return
                    PlayOutcome.FAILED -> Unit
                }
            }
        }

        stopMediaPlayer()
        ttsSpeaker.awaitReady()
        if (!speakGen.isCurrent(myGen)) return
        val speedSuffix = if (slow) " (0.72×)" else ""
        val onResolved: (String) -> Unit = { resolvedLabel ->
            if (speakGen.isCurrent(myGen)) {
                _lastPlaybackSource.value = resolvedLabel + speedSuffix
            }
        }
        if (slow) {
            ttsSpeaker.speakSlowUk(cleanText, preferredUkVoiceName, randomizeUkVoice = randomizeUkVoice, onVoiceResolved = onResolved)
        } else {
            ttsSpeaker.speak(cleanText, "UK", speechRate, preferredUkVoiceName, randomizeUkVoice = randomizeUkVoice, onVoiceResolved = onResolved)
        }
    }

    suspend fun speakAndAwait(
        entry: VocabEntryEntity?,
        text: String,
        accent: String = "UK",
        speechRate: Float = 0.95f,
        slow: Boolean = false,
        preferNativeUkMp3: Boolean = true,
        preferredUkVoiceName: String = "",
        manageAudioFocus: Boolean = true,
        allowNetworkFetch: Boolean = true,
        randomizeUkVoice: Boolean = false
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val myGen = speakGen.nextSpeakGen()

        if (accent.equals("PL", ignoreCase = true) || accent.equals("US", ignoreCase = true)) {
            stopMediaPlayer()
            if (!speakGen.isCurrent(myGen)) return
            val isUs = accent.equals("US", ignoreCase = true)
            val rate = if (slow && isUs) 0.72f else speechRate
            val speedSuffix = if (slow && isUs) " (0.72×)" else ""
            ttsSpeaker.speakAndAwait(
                text = cleanText,
                accent = accent,
                speechRate = rate,
                preferredUkVoiceName = preferredUkVoiceName,
                manageAudioFocus = manageAudioFocus,
                randomizeUkVoice = false,
                onVoiceResolved = { resolvedLabel ->
                    if (speakGen.isCurrent(myGen)) {
                        _lastPlaybackSource.value = resolvedLabel + speedSuffix
                    }
                }
            )
            return
        }

        val isSingleWord = !cleanText.contains(' ') && cleanText.length <= 32
        if (preferNativeUkMp3 && isSingleWord) {
            val mp3File = resolveOrDownloadUkMp3(entry, cleanText, allowNetworkFetch = allowNetworkFetch)
            if (!speakGen.isCurrent(myGen)) return
            if (mp3File != null) {
                ttsSpeaker.stop()
                val mp3Speed = if (slow) 0.78f else speechRate.coerceIn(0.75f, 1.25f)
                val appliedSpeedRef = java.util.concurrent.atomic.AtomicReference(mp3Speed)
                when (
                    playFileAndAwait(
                        file = mp3File,
                        speed = mp3Speed,
                        manageAudioFocus = manageAudioFocus,
                        expectedGen = myGen,
                        appliedSpeedOut = appliedSpeedRef,
                        onStarted = { applied ->
                            if (speakGen.isCurrent(myGen)) {
                                _lastPlaybackSource.value = "UK Native MP3 (${String.format(Locale.US, "%.2f", applied)}×)"
                            }
                        }
                    )
                ) {
                    PlayOutcome.PLAYED -> return
                    PlayOutcome.SUPERSEDED -> return
                    PlayOutcome.FAILED -> Unit
                }
            }
        }

        stopMediaPlayer()
        if (!speakGen.isCurrent(myGen)) return
        val rate = if (slow) 0.72f else speechRate
        val speedSuffix = if (slow) " (0.72×)" else ""
        ttsSpeaker.speakAndAwait(
            text = cleanText,
            accent = "UK",
            speechRate = rate,
            preferredUkVoiceName = preferredUkVoiceName,
            manageAudioFocus = manageAudioFocus,
            randomizeUkVoice = randomizeUkVoice,
            onVoiceResolved = { resolvedLabel ->
                if (speakGen.isCurrent(myGen)) {
                    _lastPlaybackSource.value = resolvedLabel + speedSuffix
                }
            }
        )
    }

    suspend fun getCacheStats(): AudioCacheStats = withContext(Dispatchers.IO) {
        val files = cacheDir.listFiles { f -> f.isFile && f.name.endsWith(".mp3") }.orEmpty()
        var total = 0L
        for (f in files) {
            total += f.length().coerceAtLeast(0L)
        }
        AudioCacheStats(fileCount = files.size, totalBytes = total)
    }

    suspend fun clearAudioCache(): Int = withContext(Dispatchers.IO) {
        speakGen.invalidateAll()
        cacheGeneration.incrementAndGet()
        stopMediaPlayer()
        val files = cacheDir.listFiles { f -> f.isFile && (f.name.endsWith(".mp3") || f.name.endsWith(".tmp")) }.orEmpty()
        var removed = 0
        for (f in files) {
            if (runCatching { f.delete() }.getOrDefault(false)) {
                if (f.name.endsWith(".mp3")) removed++
            }
        }
        removed
    }

    fun stop() {
        speakGen.invalidateAll()
        stopMediaPlayer()
        ttsSpeaker.stop()
    }

    suspend fun warmUpUkAudio(entry: VocabEntryEntity): Boolean {
        val clean = entry.term.trim()
        if (clean.isEmpty() || clean.contains(' ') || clean.length > 32) return false
        return resolveOrDownloadUkMp3(entry, clean) != null
    }

    private suspend fun resolveOrDownloadUkMp3(
        entry: VocabEntryEntity?,
        word: String,
        allowNetworkFetch: Boolean = true
    ): File? = withContext(Dispatchers.IO) {
        val startCacheGen = cacheGeneration.get()
        val key = sha256Short(word.lowercase())
        val cached = File(cacheDir, "$key.mp3")
        if (cached.exists() && cached.length() > 1_024L && !looksLikeHtmlFile(cached)) {
            return@withContext cached
        }
        if (cached.exists() && looksLikeHtmlFile(cached)) {
            runCatching { cached.delete() }
        }
        if (!allowNetworkFetch) return@withContext null

        val storedUrl = entry?.audioUkUrl.orEmpty().trim()
        var url = storedUrl.takeIf { ArticleWebFetcher.validatePublicHttpsUrl(it) != null }.orEmpty()
        if (url.isBlank()) {
            val discovered = freeDictionaryClient.findBritishAudioUrl(word).orEmpty().trim()
            if (discovered.isNotBlank() && ArticleWebFetcher.validatePublicHttpsUrl(discovered) != null) {
                url = discovered
                if (entry != null && entry.id > 0L) {
                    try {
                        dao.updateAudioUkUrl(entry.id, url)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                    }
                }
            }
        }
        if (url.isBlank()) {
            return@withContext null
        }

        try {
            val request = Request.Builder().url(url).get().build()
            val call = httpClient.newCall(request)
            val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
                if (cause != null) runCatching { call.cancel() }
            }
            try {
                val resp = awaitCall(call)
                resp.use { r ->
                    if (!r.isSuccessful) return@withContext null
                    val contentType = r.header("Content-Type").orEmpty().lowercase()
                    if (contentType.startsWith("text/") ||
                        contentType.contains("html") ||
                        contentType.contains("json") ||
                        contentType.contains("xml")
                    ) {
                        return@withContext null
                    }
                    val bytes = r.body?.byteStream()?.use { stream ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0
                        val maxBytes = 5_000_000
                        while (total <= maxBytes) {
                            currentCoroutineContext().ensureActive()
                            val toRead = minOf(buf.size, maxBytes + 1 - total)
                            val read = stream.read(buf, 0, toRead)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                return@use null
                            }
                            out.write(buf, 0, read)
                        }
                        out.toByteArray()
                    } ?: return@withContext null
                    if (bytes.size < 1_024 || looksLikeHtmlBytes(bytes)) return@withContext null
                    val tmp = File(cacheDir, "$key.${System.nanoTime()}.tmp")
                    try {
                        if (cacheGeneration.get() != startCacheGen) return@withContext null
                        tmp.writeBytes(bytes)
                        if (cacheGeneration.get() != startCacheGen) return@withContext null
                        if (!tmp.renameTo(cached)) {
                            tmp.copyTo(cached, overwrite = true)
                        }
                    } finally {
                        runCatching { if (tmp.exists()) tmp.delete() }
                    }
                    if (cacheGeneration.get() != startCacheGen) null else cached
                }
            } finally {
                cancelHandle.dispose()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    private fun looksLikeHtmlBytes(bytes: ByteArray): Boolean {
        var idx = 0
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            idx = 3
        }
        while (idx < bytes.size && idx < 35 && (bytes[idx] == ' '.code.toByte() || bytes[idx] == '\n'.code.toByte() || bytes[idx] == '\r'.code.toByte() || bytes[idx] == '\t'.code.toByte())) {
            idx++
        }
        return idx < bytes.size && bytes[idx] == '<'.code.toByte()
    }

    private fun looksLikeHtmlFile(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val head = ByteArray(32)
            val n = input.read(head)
            if (n <= 0) false else looksLikeHtmlBytes(head.copyOf(n))
        }
    }.getOrDefault(false)

    private suspend fun awaitCall(call: Call): Response = suspendCancellableCoroutine { cont ->
        val ref = java.util.concurrent.atomic.AtomicReference<Response?>(null)
        cont.invokeOnCancellation {
            runCatching { call.cancel() }
            ref.getAndSet(null)?.let { runCatching { it.close() } }
        }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                ref.set(response)
                if (cont.isActive) {
                    cont.resume(response) { _, res, _ -> runCatching { res.close() } }
                } else {
                    ref.getAndSet(null)?.let { runCatching { it.close() } }
                }
            }
        })
    }

    private fun requestTransientAudioFocus(ownerToken: Long) {
        val am = audioManager ?: return
        synchronized(focusLock) {
            focusOwnerToken = ownerToken
            if (transientFocusRequest != null) return
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAcceptsDelayedFocusGain(false)
                .build()
            runCatching {
                if (am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                    transientFocusRequest = req
                }
            }
        }
    }

    private fun abandonTransientAudioFocus(ownerToken: Long? = null) {
        val req = synchronized(focusLock) {
            if (ownerToken != null && focusOwnerToken != ownerToken) return
            val existing = transientFocusRequest
            transientFocusRequest = null
            focusOwnerToken = 0L
            existing
        } ?: return
        runCatching { audioManager?.abandonAudioFocusRequest(req) }
    }

    private suspend fun playFile(
        file: File,
        speed: Float,
        expectedGen: Long = speakGen.current(),
        appliedSpeedOut: java.util.concurrent.atomic.AtomicReference<Float>? = null
    ): PlayOutcome = withContext(Dispatchers.IO) {
        if (!speakGen.isCurrent(expectedGen)) return@withContext PlayOutcome.SUPERSEDED
        val token = playbackToken.incrementAndGet()
        var createdPlayer: MediaPlayer? = null
        var prepared = false
        var registered = false
        try {
            val player = MediaPlayer()
            createdPlayer = player
            player.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener { mp ->
                    val ownsRelease = synchronized(playerLock) {
                        if (activePlayer === mp && activePlayerToken == token) {
                            activePlayer = null
                            activePlayerToken = 0L
                            true
                        } else {
                            false
                        }
                    }
                    if (ownsRelease) {
                        runCatching { mp.release() }
                        abandonTransientAudioFocus(token)
                    }
                }
                setOnErrorListener { mp, _, _ ->
                    val ownsRelease = synchronized(playerLock) {
                        if (activePlayer === mp && activePlayerToken == token) {
                            activePlayer = null
                            activePlayerToken = 0L
                            true
                        } else {
                            false
                        }
                    }
                    if (ownsRelease) {
                        runCatching { mp.release() }
                        abandonTransientAudioFocus(token)
                    }
                    true
                }
                prepare()
            }
            prepared = true
            val superseded: MediaPlayer?
            val oldDeferred: CompletableDeferred<Unit>?
            val shouldStart: Boolean
            val stillActive = currentCoroutineContext().isActive
            synchronized(playerLock) {
                if (!stillActive || playbackToken.get() != token || !speakGen.isCurrent(expectedGen)) {
                    superseded = player
                    oldDeferred = null
                    shouldStart = false
                } else {
                    superseded = activePlayer
                    oldDeferred = activeDeferred
                    activePlayer = player
                    activePlayerToken = token
                    activeDeferred = null
                    registered = true
                    shouldStart = true
                }
            }
            superseded?.let { mp ->
                runCatching { mp.stop() }
                runCatching { mp.release() }
            }
            oldDeferred?.complete(Unit)
            if (!shouldStart) {
                createdPlayer = null
                return@withContext PlayOutcome.SUPERSEDED
            }
            requestTransientAudioFocus(token)
            var ownsRelease = false
            val startedSafely = synchronized(playerLock) {
                if (activePlayer !== player || activePlayerToken != token || !speakGen.isCurrent(expectedGen)) {
                    if (activePlayer === player && activePlayerToken == token) {
                        activePlayer = null
                        activePlayerToken = 0L
                        ownsRelease = true
                    }
                    false
                } else {
                    if (kotlin.math.abs(speed - 1.0f) > 0.01f) {
                        val applied = runCatching {
                            player.playbackParams = PlaybackParams()
                                .setSpeed(speed.coerceIn(0.6f, 1.4f))
                                .setPitch(1.0f)
                            if (!player.isPlaying) player.start()
                        }.isSuccess
                        if (applied) {
                            appliedSpeedOut?.set(speed.coerceIn(0.6f, 1.4f))
                        } else {
                            appliedSpeedOut?.set(1.0f)
                            player.start()
                        }
                    } else {
                        appliedSpeedOut?.set(1.0f)
                        player.start()
                    }
                    true
                }
            }
            if (!startedSafely) {
                if (ownsRelease) {
                    runCatching { player.release() }
                }
                abandonTransientAudioFocus(token)
                return@withContext PlayOutcome.SUPERSEDED
            }
            PlayOutcome.PLAYED
        } catch (ce: CancellationException) {
            val ownsRelease = synchronized(playerLock) {
                if (!registered) {
                    true
                } else if (activePlayer === createdPlayer && activePlayerToken == token) {
                    activePlayer = null
                    activePlayerToken = 0L
                    true
                } else {
                    false
                }
            }
            if (ownsRelease) {
                runCatching { createdPlayer?.release() }
            }
            abandonTransientAudioFocus(token)
            throw ce
        } catch (_: Throwable) {
            val ownsRelease = synchronized(playerLock) {
                if (!registered) {
                    true
                } else if (activePlayer === createdPlayer && activePlayerToken == token) {
                    activePlayer = null
                    activePlayerToken = 0L
                    true
                } else {
                    false
                }
            }
            if (ownsRelease) {
                runCatching { createdPlayer?.release() }
            }
            abandonTransientAudioFocus(token)
            if (playbackToken.get() != token) {
                PlayOutcome.SUPERSEDED
            } else {
                if (!prepared) {
                    runCatching { file.delete() }
                }
                PlayOutcome.FAILED
            }
        }
    }

    private suspend fun playFileAndAwait(
        file: File,
        speed: Float,
        manageAudioFocus: Boolean,
        expectedGen: Long = speakGen.current(),
        appliedSpeedOut: java.util.concurrent.atomic.AtomicReference<Float>? = null,
        onStarted: ((Float) -> Unit)? = null
    ): PlayOutcome {
        val done = CompletableDeferred<Unit>()
        val failed = java.util.concurrent.atomic.AtomicBoolean(false)
        val token = playbackToken.incrementAndGet()
        try {
            val outcome = withContext(Dispatchers.IO) {
                if (!speakGen.isCurrent(expectedGen)) {
                    done.complete(Unit)
                    return@withContext PlayOutcome.SUPERSEDED
                }
                var createdPlayer: MediaPlayer? = null
                val preparedRef = java.util.concurrent.atomic.AtomicBoolean(false)
                var prepared = false
                var registered = false
                try {
                    val player = MediaPlayer()
                    createdPlayer = player
                    player.apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                        setDataSource(file.absolutePath)
                        setOnCompletionListener { mp ->
                            val ownsRelease = synchronized(playerLock) {
                                if (activePlayer === mp && activePlayerToken == token) {
                                    activePlayer = null
                                    activePlayerToken = 0L
                                    activeDeferred = null
                                    true
                                } else {
                                    false
                                }
                            }
                            if (ownsRelease) {
                                runCatching { mp.release() }
                                if (manageAudioFocus) abandonTransientAudioFocus(token)
                            }
                            done.complete(Unit)
                        }
                        setOnErrorListener { mp, _, _ ->
                            failed.set(true)
                            if (!preparedRef.get()) {
                                runCatching { file.delete() }
                            }
                            val ownsRelease = synchronized(playerLock) {
                                if (activePlayer === mp && activePlayerToken == token) {
                                    activePlayer = null
                                    activePlayerToken = 0L
                                    activeDeferred = null
                                    true
                                } else {
                                    false
                                }
                            }
                            if (ownsRelease) {
                                runCatching { mp.release() }
                                if (manageAudioFocus) abandonTransientAudioFocus(token)
                            }
                            done.complete(Unit)
                            true
                        }
                        prepare()
                    }
                    prepared = true
                    preparedRef.set(true)
                    val superseded: MediaPlayer?
                    val oldDeferred: CompletableDeferred<Unit>?
                    val shouldStart: Boolean
                    val stillActive = currentCoroutineContext().isActive
                    synchronized(playerLock) {
                        if (!stillActive || playbackToken.get() != token || !speakGen.isCurrent(expectedGen)) {
                            superseded = player
                            oldDeferred = null
                            shouldStart = false
                        } else {
                            superseded = activePlayer
                            oldDeferred = activeDeferred
                            activePlayer = player
                            activePlayerToken = token
                            activeDeferred = done
                            registered = true
                            shouldStart = true
                        }
                    }
                    superseded?.let { mp ->
                        runCatching { mp.stop() }
                        runCatching { mp.release() }
                    }
                    oldDeferred?.complete(Unit)
                    if (!shouldStart) {
                        createdPlayer = null
                        done.complete(Unit)
                        return@withContext PlayOutcome.SUPERSEDED
                    }
                    if (manageAudioFocus) {
                        requestTransientAudioFocus(token)
                    }
                    var ownsRelease = false
                    var appliedSpeedValue = 1.0f
                    val startedSafely = synchronized(playerLock) {
                        if (activePlayer !== player || activePlayerToken != token || !speakGen.isCurrent(expectedGen)) {
                            if (activePlayer === player && activePlayerToken == token) {
                                activePlayer = null
                                activePlayerToken = 0L
                                activeDeferred = null
                                ownsRelease = true
                            }
                            false
                        } else {
                            if (kotlin.math.abs(speed - 1.0f) > 0.01f) {
                                val applied = runCatching {
                                    player.playbackParams = PlaybackParams()
                                        .setSpeed(speed.coerceIn(0.6f, 1.4f))
                                        .setPitch(1.0f)
                                    if (!player.isPlaying) player.start()
                                }.isSuccess
                                if (applied) {
                                    appliedSpeedValue = speed.coerceIn(0.6f, 1.4f)
                                } else {
                                    appliedSpeedValue = 1.0f
                                    player.start()
                                }
                            } else {
                                appliedSpeedValue = 1.0f
                                player.start()
                            }
                            appliedSpeedOut?.set(appliedSpeedValue)
                            true
                        }
                    }
                    if (!startedSafely) {
                        if (ownsRelease) {
                            runCatching { player.release() }
                        }
                        if (manageAudioFocus) abandonTransientAudioFocus(token)
                        done.complete(Unit)
                        return@withContext PlayOutcome.SUPERSEDED
                    }
                    onStarted?.invoke(appliedSpeedValue)
                    PlayOutcome.PLAYED
                } catch (ce: CancellationException) {
                    val ownsRelease = synchronized(playerLock) {
                        if (!registered) {
                            true
                        } else if (activePlayer === createdPlayer && activePlayerToken == token) {
                            activePlayer = null
                            activePlayerToken = 0L
                            activeDeferred = null
                            true
                        } else {
                            false
                        }
                    }
                    if (ownsRelease) {
                        runCatching { createdPlayer?.release() }
                    }
                    if (manageAudioFocus) abandonTransientAudioFocus(token)
                    done.complete(Unit)
                    throw ce
                } catch (_: Throwable) {
                    val ownsRelease = synchronized(playerLock) {
                        if (!registered) {
                            true
                        } else if (activePlayer === createdPlayer && activePlayerToken == token) {
                            activePlayer = null
                            activePlayerToken = 0L
                            activeDeferred = null
                            true
                        } else {
                            false
                        }
                    }
                    if (ownsRelease) {
                        runCatching { createdPlayer?.release() }
                    }
                    if (manageAudioFocus) abandonTransientAudioFocus(token)
                    done.complete(Unit)
                    if (playbackToken.get() != token) {
                        PlayOutcome.SUPERSEDED
                    } else {
                        if (!prepared) {
                            runCatching { file.delete() }
                        }
                        PlayOutcome.FAILED
                    }
                }
            }
            if (outcome != PlayOutcome.PLAYED) return outcome
            withTimeoutOrNull(12_000L) { done.await() }
            return when {
                failed.get() -> PlayOutcome.FAILED
                playbackToken.get() != token -> PlayOutcome.SUPERSEDED
                else -> PlayOutcome.PLAYED
            }
        } finally {
            if (!done.isCompleted) {
                stopMediaPlayerIfTokenMatches(token)
            }
        }
    }

    private fun stopMediaPlayer() {
        playbackToken.incrementAndGet()
        val playerToStop: MediaPlayer?
        val deferredToComplete: CompletableDeferred<Unit>?
        synchronized(playerLock) {
            playerToStop = activePlayer
            deferredToComplete = activeDeferred
            activePlayer = null
            activePlayerToken = 0L
            activeDeferred = null
        }
        playerToStop?.let { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        deferredToComplete?.complete(Unit)
        abandonTransientAudioFocus(null)
    }

    private fun stopMediaPlayerIfTokenMatches(token: Long) {
        val playerToStop: MediaPlayer?
        val deferredToComplete: CompletableDeferred<Unit>?
        synchronized(playerLock) {
            if (activePlayerToken != token) return
            playerToStop = activePlayer
            deferredToComplete = activeDeferred
            activePlayer = null
            activePlayerToken = 0L
            activeDeferred = null
        }
        playerToStop?.let { mp ->
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        deferredToComplete?.complete(Unit)
        abandonTransientAudioFocus(token)
    }

    fun release() {
        stopMediaPlayer()
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
