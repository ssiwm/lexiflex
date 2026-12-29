package com.engapp.lexiflow.data.remote

import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.ui.i18n.AppLang
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DictionaryLookupResult(
    val term: String,
    val phonetic: String,
    val audioUkUrl: String = "",
    val partOfSpeech: String,
    val definitionEn: String,
    val examples: List<ExampleSentence>,
    val synonyms: List<String>,
    val source: String = "Free Dictionary API"
)

class FreeDictionaryClient(
    baseHttpClient: OkHttpClient = OkHttpClient()
) {
    private val httpClient: OkHttpClient = baseHttpClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun lookup(rawTerm: String, lang: AppLang = AppLang.PL): Result<DictionaryLookupResult> = withContext(Dispatchers.IO) {
        val clean = rawTerm.trim()
        if (clean.isEmpty() || clean == "." || clean == "..") return@withContext Result.failure(
            IllegalArgumentException(lang.pick("Wpisz poprawne słowo do wyszukania.", "Enter a valid word to look up."))
        )

        try {
            val encoded = URLEncoder.encode(clean, StandardCharsets.UTF_8.name()).replace("+", "%20")
            val request = Request.Builder()
                .url("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
                .header("Accept", "application/json")
                .get()
                .build()

            val call = httpClient.newCall(request)
            val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
                if (cause != null) runCatching { call.cancel() }
            }
            try {
                val response = suspendCancellableCoroutine<Response> { cont ->
                    val ref = AtomicReference<Response?>(null)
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
                response.use { resp ->
                    val body = resp.body?.byteStream()?.use { stream ->
                        readCappedUtf8(stream, MAX_RESPONSE_BYTES)
                    }.orEmpty()
                    if (!resp.isSuccessful) {
                        if (resp.code == 404) {
                            error(
                                lang.pick(
                                    "Nie znaleziono hasła „$clean” w słowniku online. Użyj wzbogacania AI.",
                                    "Word \"$clean\" was not found in the online dictionary. Try AI Enrichment instead."
                                )
                            )
                        } else {
                            error(
                                lang.pick(
                                    "Błąd słownika online (HTTP ${resp.code}).",
                                    "Dictionary API error (HTTP ${resp.code})."
                                )
                            )
                        }
                    }
                    Result.success(parseDictionaryJson(clean, body, lang))
                }
            } finally {
                cancelHandle.dispose()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    internal suspend fun readCappedUtf8(stream: java.io.InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            currentCoroutineContext().ensureActive()
            val read = stream.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        if (total >= maxBytes && stream.read() != -1) {
            throw java.io.IOException("Response exceeded maximum allowed size ($maxBytes bytes).")
        }
        return out.toString(StandardCharsets.UTF_8.name())
    }

    companion object {
        private const val MAX_RESPONSE_BYTES = 512_000
    }

    suspend fun findBritishAudioUrl(rawTerm: String): String? = withContext(Dispatchers.IO) {
        val clean = rawTerm.trim()
        if (clean.isEmpty() || clean.contains(' ')) return@withContext null
        lookup(clean).getOrNull()?.audioUkUrl?.takeIf { it.isNotBlank() }
    }

    internal fun parseDictionaryJson(
        fallbackTerm: String,
        json: String,
        lang: AppLang = AppLang.PL
    ): DictionaryLookupResult {
        val parsed = JsonParser.parseString(json)
        val rootArray = parsed.takeIf { it.isJsonArray }?.asJsonArray
            ?: error(lang.pick("Nieprawidłowa odpowiedź ze słownika online.", "Invalid dictionary response."))
        val first = rootArray.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
            ?: error(lang.pick("Pusta odpowiedź ze słownika online.", "Empty dictionary response."))

        val word = first.get("word")?.takeIf { it.isJsonPrimitive }?.asString ?: fallbackTerm
        var phonetic = first.get("phonetic")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
        var audioUkUrl = ""
        val phoneticsArr = first.get("phonetics")?.takeIf { it.isJsonArray }?.asJsonArray
        if (phoneticsArr != null) {
            val candidates = mutableListOf<String>()
            for (p in phoneticsArr) {
                val pObj = p.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val t = pObj.get("text")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                if (phonetic.isBlank() && t.isNotBlank()) {
                    phonetic = t
                }
                val audio = pObj.get("audio")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty().trim()
                if (com.engapp.lexiflow.domain.BackupCodec.isValidSyntacticPublicHttpsUrl(audio)) {
                    candidates.add(audio)
                }
            }
            audioUkUrl = candidates.firstOrNull {
                val lower = it.lowercase()
                lower.contains("-uk.") || lower.contains("_uk") || lower.contains("-gb.") || lower.contains("_gb_") || lower.contains("/uk/")
            }.orEmpty()
        }

        var partOfSpeech = "noun"
        val definitions = mutableListOf<String>()
        val examples = mutableListOf<ExampleSentence>()
        val synonyms = linkedSetOf<String>()

        val meanings = first.get("meanings")?.takeIf { it.isJsonArray }?.asJsonArray
        if (meanings != null) {
            meanings.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("partOfSpeech")?.takeIf { it.isJsonPrimitive }?.asString?.let {
                    partOfSpeech = it
                }
            for (m in meanings) {
                val mObj = m.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                mObj.get("synonyms")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { syn ->
                    if (syn.isJsonPrimitive && synonyms.size < 6) synonyms.add(syn.asString)
                }
                val defs = mObj.get("definitions")?.takeIf { it.isJsonArray }?.asJsonArray ?: continue
                for (d in defs) {
                    val dObj = d.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val defText = dObj.get("definition")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    if (defText.isNotBlank() && definitions.size < 2) {
                        definitions.add(defText)
                    }
                    val exText = dObj.get("example")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    if (exText.isNotBlank() && examples.size < 3) {
                        examples.add(ExampleSentence(contextLabel = "Dictionary", sentence = exText))
                    }
                    dObj.get("synonyms")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { syn ->
                        if (syn.isJsonPrimitive && synonyms.size < 6) synonyms.add(syn.asString)
                    }
                }
            }
        }

        return DictionaryLookupResult(
            term = word,
            phonetic = phonetic,
            audioUkUrl = audioUkUrl,
            partOfSpeech = partOfSpeech,
            definitionEn = definitions.joinToString(" | ").ifBlank { "No definition returned." },
            examples = examples,
            synonyms = synonyms.toList()
        )
    }
}
