package com.engapp.lexiflow.domain

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

data class SpeechInputState(
    val activeSessionId: String? = null,
    val isListening: Boolean = false,
    val rmsDb: Float = 0f,
    val partialText: String = "",
    val finalHypotheses: List<String> = emptyList(),
    val finalResultNonce: Long = 0L,
    val errorMessage: String? = null
)

class SpeechInputManager(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val requestToken = AtomicLong(0L)
    private val resultNonce = AtomicLong(0L)

    private val _state = MutableStateFlow(SpeechInputState())
    val state: StateFlow<SpeechInputState> = _state.asStateFlow()

    fun isAvailable(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

    fun startListening(
        sessionId: String,
        localeTag: String = "en-GB",
        lang: AppLang = AppLang.PL
    ) {
        val token = requestToken.incrementAndGet()
        runOnMain {
            if (requestToken.get() != token) return@runOnMain
            if (!isAvailable()) {
                _state.value = SpeechInputState(
                    activeSessionId = sessionId,
                    isListening = false,
                    errorMessage = lang.pick(
                        "Rozpoznawanie mowy Google nie jest dostępne na tym urządzeniu. Nadal możesz użyć nagrywania Shadowing offline.",
                        "Google Speech Services are unavailable on this device. You can still use offline Shadowing recording."
                    )
                )
                return@runOnMain
            }

            destroyRecognizerOnMain()

            _state.value = SpeechInputState(
                activeSessionId = sessionId,
                isListening = true,
                rmsDb = 0f,
                partialText = "",
                finalHypotheses = emptyList(),
                finalResultNonce = _state.value.finalResultNonce,
                errorMessage = null
            )

            val fresh = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
            if (fresh == null) {
                _state.value = _state.value.copy(
                    isListening = false,
                    errorMessage = lang.pick(
                        "Nie udało się uruchomić mikrofonu ASR.",
                        "Could not initialize speech recognizer."
                    )
                )
                return@runOnMain
            }
            recognizer = fresh

            fresh.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (requestToken.get() != token) return
                    _state.value = _state.value.copy(isListening = true, errorMessage = null)
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    if (requestToken.get() != token) return
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.value = _state.value.copy(rmsDb = normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    if (requestToken.get() != token) return
                    _state.value = _state.value.copy(rmsDb = 0f)
                }

                override fun onError(error: Int) {
                    if (requestToken.get() != token) return
                    requestToken.incrementAndGet()
                    destroyRecognizerOnMain()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        errorMessage = mapErrorMessage(error, lang, localeTag)
                    )
                }

                override fun onResults(results: Bundle?) {
                    if (requestToken.get() != token) return
                    requestToken.incrementAndGet()
                    val list = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                    destroyRecognizerOnMain()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        partialText = list.firstOrNull().orEmpty(),
                        finalHypotheses = list,
                        finalResultNonce = resultNonce.incrementAndGet(),
                        errorMessage = if (list.isEmpty()) {
                            lang.pick("Nie usłyszałem wyraźnej wypowiedzi.", "No clear speech detected.")
                        } else null
                    )
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (requestToken.get() != token) return
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        _state.value = _state.value.copy(partialText = partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            }

            runCatching { fresh.startListening(intent) }
                .onFailure {
                    destroyRecognizerOnMain()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        errorMessage = lang.pick(
                            "Błąd startu rozpoznawania mowy.",
                            "Failed to start speech recognition."
                        )
                    )
                }
        }
    }

    private var stopWatchdogRunnable: Runnable? = null

    fun stopListening() {
        val tokenAtStop = requestToken.get()
        runOnMain {
            if (requestToken.get() != tokenAtStop) return@runOnMain
            stopWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
            runCatching { recognizer?.stopListening() }
            val watchdog = Runnable {
                if (requestToken.get() == tokenAtStop && _state.value.isListening) {
                    requestToken.incrementAndGet()
                    destroyRecognizerOnMain()
                    _state.value = _state.value.copy(
                        isListening = false,
                        rmsDb = 0f,
                        partialText = ""
                    )
                }
            }
            stopWatchdogRunnable = watchdog
            mainHandler.postDelayed(watchdog, 4_000L)
        }
    }

    fun cancel() {
        val cancelledToken = requestToken.incrementAndGet()
        runOnMain {
            if (requestToken.get() != cancelledToken) return@runOnMain
            stopWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
            stopWatchdogRunnable = null
            destroyRecognizerOnMain()
            _state.value = _state.value.copy(
                isListening = false,
                rmsDb = 0f,
                partialText = ""
            )
        }
    }

    fun clearResult() {
        _state.value = _state.value.copy(
            finalHypotheses = emptyList(),
            partialText = "",
            errorMessage = null
        )
    }

    fun destroy() {
        cancel()
    }

    private fun destroyRecognizerOnMain() {
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun mapErrorMessage(error: Int, lang: AppLang, localeTag: String = "en-GB"): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH ->
            lang.pick("Nie udało się rozpoznać wypowiedzi — spróbuj ponownie.", "Couldn't match speech — try again.")
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            lang.pick("Nie wykryto mowy. Mów bliżej mikrofonu.", "No speech detected. Speak closer to the mic.")
        SpeechRecognizer.ERROR_AUDIO ->
            lang.pick("Problem z rejestracją audio z mikrofonu.", "Audio recording error on microphone.")
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            lang.pick(
                "Brak połączenia do rozpoznawania mowy (zainstaluj pakiet $localeTag offline lub użyj Shadowingu).",
                "Network error for speech recognition (install offline $localeTag pack or use Shadowing)."
            )
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            lang.pick("Brak uprawnienia do mikrofonu.", "Microphone permission is required.")
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            lang.pick("Rozpoznawanie mowy jest zajęte — spróbuj za chwilę.", "Speech recognizer is busy — retry in a moment.")
        else ->
            lang.pick("Błąd rozpoznawania mowy (kod $error).", "Speech recognition error (code $error).")
    }
}
