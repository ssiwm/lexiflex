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
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Plays authentic British English (en-GB) dictionary MP3 recordings when available
 * and caches them locally for instant offline replay. Falls back seamlessly to the
 * best installed en-GB neural TTS voice.
 */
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
            .followRedirects(false)
            .followSslRedirects(false)
            .dns(ArticleWebFetcher.createValidatingDns())
            .build()
    }

    private val playerLock = Any()
    private val focusLock = Any()
    private val playbackToken = AtomicLong(0L)
    private val stopSeq = AtomicLong(0L)
    private var activePlayer: MediaPlayer? = null
    private var activePlayerToken: Long = 0L
    private var activeDeferred: CompletableDeferred<Unit>? = null
    private var transientFocusRequest: AudioFocusRequest? = null
    private var focusOwnerToken: Long = 0L

    private val _lastPlaybackSource = MutableStateFlow("UK Voice")
    val lastPlaybackSource: StateFlow<String> = _lastPlaybackSource.asStateFlow()

    suspend fun speakWordOrPhrase(
        entry: VocabEntryEntity?,
        text: String,
        accent: String = "UK",
        speechRate: Float = 0.95f,
        slow: Boolean = false,
        preferNativeUkMp3: Boolean = true,
        preferredUkVoiceName: String = ""
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val myStopSeq = stopSeq.get()

        if (accent.equals("US", ignoreCase = true)) {
            stopMediaPlayer()
            ttsSpeaker.awaitReady()
            if (stopSeq.get() != myStopSeq) return
            val rate = if (slow) 0.72f else speechRate
            ttsSpeaker.speak(cleanText, "US", rate, preferredUkVoiceName)
            _lastPlaybackSource.value = if (slow) "US Voice (0.72× en-US)" else "US Voice (en-US)"
            return
        }

        val isSingleWord = !cleanText.contains(' ') && cleanText.length <= 32
        if (preferNativeUkMp3 && isSingleWord) {
            val mp3File = resolveOrDownloadUkMp3(entry, cleanText)
            if (stopSeq.get() != myStopSeq) return
            if (mp3File != null) {
                ttsSpeaker.stop()
                when (playFile(mp3File, if (slow) 0.78f else 1.0f, expectedStopSeq = myStopSeq)) {
                    PlayOutcome.PLAYED -> {
                        _lastPlaybackSource.value = if (slow) "UK Native Audio (0.78×)" else "UK Native Audio (en-GB)"
                        return
                    }
                    PlayOutcome.SUPERSEDED -> return
                    PlayOutcome.FAILED -> Unit
                }
            }
        }

        stopMediaPlayer()
        ttsSpeaker.awaitReady()
        if (stopSeq.get() != myStopSeq) return
        if (slow) {
            ttsSpeaker.speakSlowUk(cleanText, preferredUkVoiceName)
            _lastPlaybackSource.value = "UK Voice (0.72× en-GB)"
        } else {
            ttsSpeaker.speak(cleanText, "UK", speechRate, preferredUkVoiceName)
            _lastPlaybackSource.value = "UK Voice (en-GB)"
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
        allowNetworkFetch: Boolean = true
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val myStopSeq = stopSeq.get()

        if (accent.equals("PL", ignoreCase = true) || accent.equals("US", ignoreCase = true)) {
            stopMediaPlayer()
            if (stopSeq.get() != myStopSeq) return
            val rate = if (slow && accent.equals("US", ignoreCase = true)) 0.72f else speechRate
            ttsSpeaker.speakAndAwait(
                text = cleanText,
                accent = accent,
                speechRate = rate,
                preferredUkVoiceName = preferredUkVoiceName,
                manageAudioFocus = manageAudioFocus
            )
            return
        }

        val isSingleWord = !cleanText.contains(' ') && cleanText.length <= 32
        if (preferNativeUkMp3 && isSingleWord) {
            val mp3File = resolveOrDownloadUkMp3(entry, cleanText, allowNetworkFetch = allowNetworkFetch)
            if (stopSeq.get() != myStopSeq) return
            if (mp3File != null) {
                ttsSpeaker.stop()
                when (playFileAndAwait(mp3File, if (slow) 0.78f else 1.0f, manageAudioFocus, expectedStopSeq = myStopSeq)) {
                    PlayOutcome.PLAYED -> {
                        _lastPlaybackSource.value = if (slow) "UK Native Audio (0.78×)" else "UK Native Audio (en-GB)"
                        return
                    }
                    PlayOutcome.SUPERSEDED -> return
                    PlayOutcome.FAILED -> Unit
                }
            }
        }

        stopMediaPlayer()
        if (stopSeq.get() != myStopSeq) return
        val rate = if (slow) 0.72f else speechRate
        _lastPlaybackSource.value = if (slow) "UK Voice (0.72× en-GB)" else "UK Voice (en-GB)"
        ttsSpeaker.speakAndAwait(
            text = cleanText,
            accent = "UK",
            speechRate = rate,
            preferredUkVoiceName = preferredUkVoiceName,
            manageAudioFocus = manageAudioFocus
        )
    }

    fun stop() {
        stopSeq.incrementAndGet()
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
                        while (total < maxBytes) {
                            currentCoroutineContext().ensureActive()
                            val read = stream.read(buf, 0, minOf(buf.size, maxBytes - total))
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            total += read
                        }
                        out.toByteArray()
                    } ?: return@withContext null
                    if (bytes.size < 1_024 || looksLikeHtmlBytes(bytes)) return@withContext null
                    val tmp = File(cacheDir, "$key.${System.nanoTime()}.tmp")
                    try {
                        tmp.writeBytes(bytes)
                        if (!tmp.renameTo(cached)) {
                            tmp.copyTo(cached, overwrite = true)
                        }
                    } finally {
                        runCatching { if (tmp.exists()) tmp.delete() }
                    }
                    cached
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

    private suspend fun playFile(file: File, speed: Float, expectedStopSeq: Long = stopSeq.get()): PlayOutcome = withContext(Dispatchers.IO) {
        if (stopSeq.get() != expectedStopSeq) return@withContext PlayOutcome.SUPERSEDED
        val token = playbackToken.incrementAndGet()
        var createdPlayer: MediaPlayer? = null
        var prepared = false
        var registered = false
        try {
            requestTransientAudioFocus(token)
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
                if (!stillActive || playbackToken.get() != token || stopSeq.get() != expectedStopSeq) {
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
                abandonTransientAudioFocus(token)
                return@withContext PlayOutcome.SUPERSEDED
            }
            var ownsRelease = false
            val startedSafely = synchronized(playerLock) {
                if (activePlayer !== player || activePlayerToken != token || stopSeq.get() != expectedStopSeq) {
                    if (activePlayer === player && activePlayerToken == token) {
                        activePlayer = null
                        activePlayerToken = 0L
                        ownsRelease = true
                    }
                    false
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
                        runCatching {
                            player.playbackParams = PlaybackParams().setSpeed(speed.coerceIn(0.6f, 1.4f))
                        }.onFailure {
                            player.start()
                        }
                    } else {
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
        expectedStopSeq: Long = stopSeq.get()
    ): PlayOutcome {
        val done = CompletableDeferred<Unit>()
        val failed = java.util.concurrent.atomic.AtomicBoolean(false)
        val token = playbackToken.incrementAndGet()
        try {
            val outcome = withContext(Dispatchers.IO) {
                if (stopSeq.get() != expectedStopSeq) {
                    done.complete(Unit)
                    return@withContext PlayOutcome.SUPERSEDED
                }
                var createdPlayer: MediaPlayer? = null
                var prepared = false
                var registered = false
                try {
                    if (manageAudioFocus) {
                        requestTransientAudioFocus(token)
                    }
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
                            runCatching { file.delete() }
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
                    val superseded: MediaPlayer?
                    val oldDeferred: CompletableDeferred<Unit>?
                    val shouldStart: Boolean
                    val stillActive = currentCoroutineContext().isActive
                    synchronized(playerLock) {
                        if (!stillActive || playbackToken.get() != token || stopSeq.get() != expectedStopSeq) {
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
                        if (manageAudioFocus) abandonTransientAudioFocus(token)
                        done.complete(Unit)
                        return@withContext PlayOutcome.SUPERSEDED
                    }
                    var ownsRelease = false
                    val startedSafely = synchronized(playerLock) {
                        if (activePlayer !== player || activePlayerToken != token || stopSeq.get() != expectedStopSeq) {
                            if (activePlayer === player && activePlayerToken == token) {
                                activePlayer = null
                                activePlayerToken = 0L
                                activeDeferred = null
                                ownsRelease = true
                            }
                            false
                        } else {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
                                runCatching {
                                    player.playbackParams = PlaybackParams().setSpeed(speed.coerceIn(0.6f, 1.4f))
                                }.onFailure {
                                    player.start()
                                }
                            } else {
                                player.start()
                            }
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
