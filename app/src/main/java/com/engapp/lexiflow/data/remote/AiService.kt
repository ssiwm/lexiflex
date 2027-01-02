package com.engapp.lexiflow.data.remote

import com.engapp.lexiflow.data.local.AiProvider
import com.engapp.lexiflow.data.local.AppSettings
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.domain.RoleplayEngine
import com.engapp.lexiflow.domain.RoleplayMessage
import com.engapp.lexiflow.domain.RoleplayScenario
import com.engapp.lexiflow.domain.RoleplayTurnResult
import com.engapp.lexiflow.ui.i18n.AppLang
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resumeWithException

class AiService(
    baseHttpClient: OkHttpClient = OkHttpClient()
) {
    private val httpClient: OkHttpClient = baseHttpClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(55, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun <T> OkHttpClient.executeCancellable(
        request: Request,
        block: suspend (Response) -> T
    ): T {
        val call = newCall(request)
        val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause != null) runCatching { call.cancel() }
        }
        return try {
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
                block(resp)
            }
        } finally {
            cancelHandle.dispose()
        }
    }

    private fun levelProfileHint(settings: AppSettings): String =
        when (settings.profile.resolvedLevelBand()) {
            com.engapp.lexiflow.data.local.LevelBand.B1_B2 ->
                "B1-B2 (upper-intermediate ${variety(settings)})"
            com.engapp.lexiflow.data.local.LevelBand.ALL ->
                "B1-C2 (upper-intermediate to advanced ${variety(settings)})"
            com.engapp.lexiflow.data.local.LevelBand.C1_C2 ->
                "C1-C2 (advanced ${variety(settings)})"
        }

    private fun variety(settings: AppSettings): String =
        if (settings.accent.equals("US", ignoreCase = true)) "American English" else "British English"

    private fun varietyAdj(settings: AppSettings): String =
        if (settings.accent.equals("US", ignoreCase = true)) "American" else "British"

    suspend fun evaluateSentence(
        targetTerm: String,
        definitionHint: String,
        userSentence: String,
        settings: AppSettings
    ): WritingEvaluation = withContext(Dispatchers.IO) {
        val lang = settings.resolvedLang()
        val feedbackLangName = if (lang == AppLang.PL) "Polish" else "English"
        val levelHint = levelProfileHint(settings)
        if (!settings.hasActiveKey()) {
            return@withContext AiResponseParser.localHeuristicEvaluation(targetTerm, userSentence, lang)
        }

        val systemPrompt = """
            You are an experienced ${variety(settings)} examiner and writing coach tutoring a learner at $levelHint.
            Always respond strictly with a single valid JSON object (no markdown fences, no commentary outside JSON).
            Required JSON schema:
            {
              "scoreGrammar": <integer 1-10>,
              "scoreNaturalness": <integer 1-10>,
              "scoreRegister": <integer 1-10>,
              "usedTargetCorrectly": <boolean>,
              "correctedSentence": "<minimal natural fix preserving learner's meaning>",
              "c2UpgradeSentence": "<polished natural rewrite tailored to $levelHint>",
              "feedbackPl": "<concise, actionable explanation in $feedbackLangName covering grammar, nuance, register, and collocations>",
              "collocationTips": ["<collocation 1>", "<collocation 2>", "<collocation 3>"]
            }
        """.trimIndent()

        val targetBlock = if (targetTerm.isNotBlank()) {
            "Target expression: \"$targetTerm\"\nMeaning hint: $definitionHint\n"
        } else {
            "Mode: Free $levelHint writing (no single mandatory target expression).\n"
        }
        val userPrompt = "${targetBlock}Learner's sentence:\n\"${userSentence.trim()}\"\nEvaluate rigorously for $levelHint accuracy, idiomatic flow, and register."

        val providerLabel = "${settings.activeProvider.displayName} (${settings.activeModel()})"
        val raw = try {
            callProvider(settings, systemPrompt, userPrompt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Throwable) {
            val safeError = redactSecrets(ex.message ?: "nieznany błąd", settings.activeApiKey())
            return@withContext AiResponseParser.localHeuristicEvaluation(targetTerm, userSentence, lang).copy(
                feedbackPl = lang.pick(
                    "Nie udało się połączyć z ${settings.activeProvider.displayName}: $safeError. Zastosowano sprawdzenie offline.",
                    "Could not reach ${settings.activeProvider.displayName}: $safeError. Using offline check instead."
                ),
                providerUsed = "OFFLINE_FALLBACK"
            )
        }

        AiResponseParser.parseWritingEvaluation(raw, userSentence.trim(), providerLabel, lang, targetTerm)
    }

    suspend fun enrichWord(term: String, settings: AppSettings): Result<AiWordEnrichment> = withContext(Dispatchers.IO) {
        val lang = settings.resolvedLang()
        if (!settings.hasActiveKey()) {
            return@withContext Result.failure(
                IllegalStateException(
                    lang.pick(
                        "Dodaj klucz API Gemini, Claude lub OpenAI w Ustawieniach, aby użyć wzbogacania AI.",
                        "Add a Gemini, Claude, or OpenAI API key in Settings to use AI enrichment."
                    )
                )
            )
        }

        val levelHint = levelProfileHint(settings)
        val systemPrompt = """
            You are a lexicographer writing ${variety(settings)} entries for a Polish learner at $levelHint.
            Respond strictly with a single valid JSON object (no markdown fences):
            {
              "term": "<canonical term>",
              "phoneticUk": "<British IPA>",
              "phoneticUs": "<American IPA>",
              "partOfSpeech": "<noun/verb/adjective/adverb/idiom/phrasal verb>",
              "cefrLevel": "<B1, B2, C1, or C2>",
              "registerTag": "<Formal|Academic|Business|Literary|Native|Neutral>",
              "definitionEn": "<crisp precise English definition>",
              "translationPl": "<nuanced Polish equivalents>",
              "nuanceNote": "<concise usage nuance, register advice, or contrast in English>",
              "collocations": ["<colloc 1>", "<colloc 2>", "<colloc 3>"],
              "examples": [
                {"contextLabel": "News", "sentence": "<authentic sentence>"},
                {"contextLabel": "Business", "sentence": "<authentic sentence>"},
                {"contextLabel": "Dialogue", "sentence": "<natural spoken sentence>"}
              ],
              "synonyms": ["<syn 1>", "<syn 2>", "<syn 3>"],
              "etymology": "<brief origin>"
            }
        """.trimIndent()

        try {
            val raw = callProvider(settings, systemPrompt, "Create a detailed dictionary entry tailored to $levelHint for: \"$term\".")
            Result.success(AiResponseParser.parseWordEnrichment(raw, term.trim()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Throwable) {
            Result.failure(IllegalStateException(redactSecrets(ex.message ?: "AI error", settings.activeApiKey())))
        }
    }

    suspend fun generateMoreExamples(
        term: String,
        definitionEn: String,
        settings: AppSettings
    ): Result<List<ExampleSentence>> = withContext(Dispatchers.IO) {
        val lang = settings.resolvedLang()
        if (!settings.hasActiveKey()) {
            return@withContext Result.failure(
                IllegalStateException(
                    lang.pick(
                        "Skonfiguruj klucz API AI w Ustawieniach, aby generować nowe przykłady zdań.",
                        "Configure an AI API key in Settings to generate fresh example sentences."
                    )
                )
            )
        }

        val levelHint = levelProfileHint(settings)
        val systemPrompt = """
            You are a ${variety(settings)} editor crafting examples for a learner at $levelHint. Respond strictly with valid JSON (no markdown fences):
            {
              "examples": [
                {"contextLabel": "<Essay|Business|News|Dialogue|Tech>", "sentence": "<vivid natural sentence>"},
                {"contextLabel": "<Essay|Business|News|Dialogue|Tech>", "sentence": "<vivid natural sentence>"},
                {"contextLabel": "<Essay|Business|News|Dialogue|Tech>", "sentence": "<vivid natural sentence>"}
              ]
            }
        """.trimIndent()

        try {
            val raw = callProvider(
                settings,
                systemPrompt,
                "Write 3 distinct, natural $levelHint example sentences using \"$term\" (meaning: $definitionEn)."
            )
            val parsed = AiResponseParser.parseExamplesList(raw)
            if (parsed.isEmpty()) error(lang.pick("AI nie zwróciło żadnych przykładów zdań.", "AI returned no example sentences."))
            Result.success(parsed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Throwable) {
            Result.failure(IllegalStateException(redactSecrets(ex.message ?: "AI error", settings.activeApiKey())))
        }
    }

    suspend fun testConnection(settings: AppSettings): Result<String> = withContext(Dispatchers.IO) {
        val lang = settings.resolvedLang()
        if (!settings.hasActiveKey()) {
            return@withContext Result.failure(
                IllegalArgumentException(lang.pick("Podaj najpierw klucz API.", "Enter an API key first."))
            )
        }
        try {
            val reply = callProvider(
                settings,
                "Respond strictly with JSON: {\"status\":\"ok\",\"note\":\"ready\"}",
                "Ping."
            )
            val preview = redactSecrets(
                reply.replace(Regex("\\s+"), " ").take(4096),
                settings.activeApiKey()
            ).take(80)
            Result.success(
                lang.pick(
                    "Połączono z ${settings.activeProvider.displayName} (${settings.activeModel()}): $preview",
                    "Connected to ${settings.activeProvider.displayName} (${settings.activeModel()}): $preview"
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Throwable) {
            Result.failure(IllegalStateException(redactSecrets(ex.message ?: "Connection failed", settings.activeApiKey())))
        }
    }

    suspend fun generateRoleplayTurn(
        scenario: RoleplayScenario,
        missionWords: List<VocabEntryEntity>,
        alreadyUsedTerms: Set<String>,
        history: List<RoleplayMessage>,
        userMessage: String,
        turnNumber: Int,
        maxTurns: Int,
        settings: AppSettings
    ): RoleplayTurnResult = withContext(Dispatchers.IO) {
        val lang = settings.resolvedLang()
        val feedbackLangName = if (lang == com.engapp.lexiflow.ui.i18n.AppLang.PL) "Polish" else "English"
        val localDetected = RoleplayEngine.detectUsedTargets(userMessage, missionWords)
        val offlineFallback = RoleplayEngine.offlinePartnerTurn(
            scenario = scenario,
            missionWords = missionWords,
            alreadyUsedTerms = alreadyUsedTerms,
            userMessage = userMessage,
            turnNumber = turnNumber,
            maxTurns = maxTurns,
            lang = lang
        )
        if (!settings.hasActiveKey()) {
            return@withContext offlineFallback
        }

        val systemPrompt = """
            You are playing "${scenario.roleTitle}" in a natural, authentic ${varietyAdj(settings)} ${scenario.levelBand} roleplay: "${scenario.title}" (${scenario.registerBadge}).
            Stay completely in character in "partnerReplyEn" (2-3 crisp, natural ${varietyAdj(settings)} sentences matched to ${scenario.levelBand}).
            Also act as a supportive ${variety(settings)} coach giving concise $feedbackLangName feedback.
            Respond strictly with a single valid JSON object (no markdown fences):
            {
              "partnerReplyEn": "<in-character ${varietyAdj(settings)} reply advancing the scene${if (turnNumber >= maxTurns) " and wrapping up the conversation naturally" else ""}>",
              "microFeedbackPl": "<1-2 concise sentences in $feedbackLangName evaluating naturalness, register, and collocations>",
              "c2RewriteSuggestion": "<crisp polished native ${scenario.levelBand} alternative for the learner's last turn>",
              "newlyUsedTargets": ["<exact mission terms used accurately this turn>"],
              "turnScore": <integer 1-10>,
              "sessionSummaryPl": "<${if (turnNumber >= maxTurns) "short motivating $feedbackLangName debrief summarising strengths & what to refine" else "empty string"}>"
            }
        """.trimIndent()

        val transcript = history.takeLast(6).joinToString("\n") { m ->
            val who = if (m.fromUser) "Learner" else scenario.roleTitle
            "$who: ${m.text}"
        }
        val missionList = missionWords.joinToString(", ") {
            val status = if (it.term in alreadyUsedTerms) "[ALREADY USED]" else "[PENDING]"
            "\"${it.term}\" $status"
        }
        val userPrompt = """
            Turn: $turnNumber / $maxTurns
            Mission expressions: $missionList
            Recent dialogue:
            $transcript
            Learner just said: "$userMessage"
            Locally detected mission targets in this turn: ${localDetected.ifEmpty { listOf("none") }}
        """.trimIndent()

        val providerLabel = "${settings.activeProvider.displayName} (${settings.activeModel()})"
        val raw = try {
            callProvider(settings, systemPrompt, userPrompt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Throwable) {
            val safeError = redactSecrets(ex.message ?: "offline", settings.activeApiKey())
            return@withContext offlineFallback.copy(
                microFeedbackPl = lang.pick(
                    "Błąd połączenia z ${settings.activeProvider.displayName} ($safeError). Kontynuujesz w trybie offline coach.",
                    "Connection error with ${settings.activeProvider.displayName} ($safeError). Continuing in offline coach mode."
                ),
                providerUsed = "OFFLINE_FALLBACK"
            )
        }

        AiResponseParser.parseRoleplayTurn(
            raw = raw,
            fallbackPartnerReply = offlineFallback.partnerReplyEn,
            detectedTargets = localDetected,
            providerLabel = providerLabel,
            lang = lang,
            allowedMissionTerms = missionWords.map { it.term },
            alreadyUsedTerms = alreadyUsedTerms,
            fallbackSummary = offlineFallback.sessionSummaryPl
        )
    }

    internal fun sanitizeImagePrompt(raw: String): String =
        raw
            .replace(Regex("(?i)\\b(?:Pixar|DreamWorks|Disney)(?:-style)?\\b"), "stylized 3D animated storybook")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

    suspend fun generateIllustrationBytes(
        term: String,
        definition: String,
        metaphor: String,
        imagePrompt: String = "",
        settings: AppSettings
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val lang = settings.resolvedLang()
        if (!settings.hasActiveKey()) {
            return@withContext Result.failure(
                IllegalStateException(
                    lang.pick(
                        "Dodaj klucz API Gemini lub OpenAI w Ustawieniach, aby generować grafiki 3D.",
                        "Add a Gemini or OpenAI API key in Settings to generate bespoke 3D illustrations."
                    )
                )
            )
        }
        val prompt = if (imagePrompt.isNotBlank()) {
            val cleaned = sanitizeImagePrompt(imagePrompt)
            val suffix = "square 1:1 composition, strictly NO text, NO letters, NO words, NO logos."
            if (cleaned.contains("no text", ignoreCase = true)) cleaned else "$cleaned, $suffix"
        } else {
            buildString {
                append("Stylized 3D animated storybook illustration, stylized 3D animated film quality render, ")
                append("visually depicting the English concept \"$term\" ($definition). ")
                if (metaphor.isNotBlank()) append("Visual scene cue: $metaphor. ")
                append("Warm volumetric lighting, expressive characters or objects, vibrant colors, crisp depth of field, square 1:1 composition, strictly NO text, NO letters, NO words, NO logos.")
            }
        }

        try {
            val bytes = when (settings.activeProvider) {
                AiProvider.OPENAI -> callOpenAiImage(settings.activeApiKey(), prompt)
                AiProvider.GEMINI -> callGeminiImageWithFallback(settings.activeApiKey(), prompt)
                else -> error(
                    lang.pick(
                        "Generowanie grafik 3D obsługuje obecnie klucze API OpenAI lub Gemini.",
                        "Custom 3D image generation currently supports OpenAI or Gemini API keys."
                    )
                )
            }
            Result.success(bytes)
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Throwable) {
            Result.failure(IllegalStateException(redactSecrets(ex.message ?: "Image error", settings.activeApiKey())))
        }
    }

    private suspend fun callGeminiImageWithFallback(apiKey: String, prompt: String): ByteArray {
        val imagenResult = try {
            Result.success(callGeminiImagen(apiKey, prompt))
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Throwable) {
            Result.failure(ex)
        }
        if (imagenResult.isSuccess) return imagenResult.getOrThrow()

        currentCoroutineContext().ensureActive()
        val msg = imagenResult.exceptionOrNull()?.message.orEmpty()
        val canFallback = msg.contains("HTTP 400") || msg.contains("HTTP 403") || msg.contains("HTTP 404") ||
            msg.contains("HTTP 429") || msg.contains("HTTP 500") || msg.contains("HTTP 502") ||
            msg.contains("HTTP 503") || msg.contains("HTTP 504") ||
            msg.contains("not found", ignoreCase = true)
        if (!canFallback) throw imagenResult.exceptionOrNull() ?: error("Image generation failed.")

        return callGeminiFlashImage(apiKey, prompt)
    }

    private suspend fun callGeminiFlashImage(apiKey: String, prompt: String): ByteArray {
        val payload = JsonObject().apply {
            add("contents", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "user")
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", prompt) })
                    })
                })
            })
            add("generationConfig", JsonObject().apply {
                add("responseModalities", JsonArray().apply { add("IMAGE") })
            })
        }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return httpClient.executeCancellable(req) { resp ->
            val body = readCappedText(resp.body?.byteStream(), MAX_IMAGE_JSON_BYTES)
            if (!resp.isSuccessful) error("Gemini Flash Image HTTP ${resp.code}: ${extractErrorMessage(body, apiKey)}")
            val root = runCatching { JsonParser.parseString(body) }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("Malformed Gemini Flash Image JSON.")
            val parts = root.get("candidates")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("content")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("parts")?.takeIf { it.isJsonArray }?.asJsonArray
            val b64 = parts?.firstOrNull { el ->
                el.isJsonObject && el.asJsonObject.get("inlineData")?.isJsonObject == true
            }?.asJsonObject?.get("inlineData")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.getStringOrNull("data")
                ?: error("No image inlineData returned by Gemini Flash Image.")
            Base64.getMimeDecoder().decode(b64)
        }
    }

    private suspend fun callOpenAiImage(apiKey: String, prompt: String): ByteArray {
        val payload = JsonObject().apply {
            addProperty("model", "gpt-image-1")
            addProperty("prompt", prompt)
            addProperty("size", "1024x1024")
        }
        val req = Request.Builder()
            .url("https://api.openai.com/v1/images/generations")
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return httpClient.executeCancellable(req) { resp ->
            val body = readCappedText(resp.body?.byteStream(), MAX_IMAGE_JSON_BYTES)
            if (!resp.isSuccessful) error("OpenAI Images HTTP ${resp.code}: ${extractErrorMessage(body, apiKey)}")
            val root = runCatching { JsonParser.parseString(body) }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("Malformed OpenAI Images JSON.")
            val dataObj = root.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("No image data returned.")
            val b64 = dataObj.getStringOrNull("b64_json")
            if (!b64.isNullOrBlank()) {
                return@executeCancellable Base64.getMimeDecoder().decode(b64)
            }
            val url = dataObj.getStringOrNull("url")
                ?: error("Missing image URL/base64.")
            if (ArticleWebFetcher.validatePublicHttpsUrlSyntax(url) == null) {
                error("Unsafe or private image download URL.")
            }
            val safeImgClient = httpClient.newBuilder().dns(ArticleWebFetcher.validatingDns).build()
            safeImgClient.executeCancellable(Request.Builder().url(url).get().build()) { imgResp ->
                if (!imgResp.isSuccessful) error("Image download failed: HTTP ${imgResp.code}")
                readCappedBytes(imgResp.body?.byteStream(), MAX_IMAGE_BYTES)
                    ?: error("Empty image body.")
            }
        }
    }

    private suspend fun callGeminiImagen(apiKey: String, prompt: String): ByteArray {
        val payload = JsonObject().apply {
            add("instances", JsonArray().apply {
                add(JsonObject().apply { addProperty("prompt", prompt) })
            })
            add("parameters", JsonObject().apply {
                addProperty("sampleCount", 1)
                addProperty("aspectRatio", "1:1")
            })
        }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/imagen-3.0-generate-002:predict")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return httpClient.executeCancellable(req) { resp ->
            val body = readCappedText(resp.body?.byteStream(), MAX_IMAGE_JSON_BYTES)
            if (!resp.isSuccessful) error("Gemini Imagen HTTP ${resp.code}: ${extractErrorMessage(body, apiKey)}")
            val root = runCatching { JsonParser.parseString(body) }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("Malformed Gemini Imagen JSON.")
            val b64 = root.get("predictions")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.getStringOrNull("bytesBase64Encoded")
                ?: error("No Imagen prediction returned.")
            Base64.getMimeDecoder().decode(b64)
        }
    }

    private suspend fun callProvider(settings: AppSettings, systemPrompt: String, userPrompt: String): String {
        val key = settings.activeApiKey()
        val model = settings.activeModel()
        return when (settings.activeProvider) {
            AiProvider.GEMINI -> callGemini(key, model, systemPrompt, userPrompt)
            AiProvider.CLAUDE -> callClaude(key, model, systemPrompt, userPrompt)
            AiProvider.OPENAI -> callOpenAiCompatible("https://api.openai.com/v1", key, model, systemPrompt, userPrompt)
            AiProvider.CUSTOM -> callOpenAiCompatible(settings.customBaseUrl.trimEnd('/'), key, model, systemPrompt, userPrompt)
        }
    }

    private suspend fun callGemini(apiKey: String, model: String, systemPrompt: String, userPrompt: String): String {
        val safeModel = sanitizeModelSegment(model)
        val payload = JsonObject().apply {
            add("systemInstruction", JsonObject().apply {
                add("parts", JsonArray().apply {
                    add(JsonObject().apply { addProperty("text", systemPrompt) })
                })
            })
            add("contents", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "user")
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", userPrompt) })
                    })
                })
            })
            add("generationConfig", JsonObject().apply {
                addProperty("temperature", 0.3)
                addProperty("responseMimeType", "application/json")
            })
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return httpClient.executeCancellable(request) { response ->
            val body = readCappedText(response.body?.byteStream(), MAX_TEXT_RESPONSE_BYTES)
            if (!response.isSuccessful) error("HTTP ${response.code}: ${extractErrorMessage(body, apiKey)}")
            val root = runCatching { JsonParser.parseString(body) }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("Malformed Gemini response.")
            val parts = root.get("candidates")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("content")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("parts")?.takeIf { it.isJsonArray }?.asJsonArray
            // Gemini 2.5 thinking models emit parts with {"thought": true}; skip those
            val nonThoughtParts = parts?.mapNotNull { el ->
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
                val isThought = obj.get("thought")?.takeIf { !it.isJsonNull && it.isJsonPrimitive }
                    ?.asJsonPrimitive?.let { it.isBoolean && it.asBoolean } == true
                if (isThought) null else obj.getStringOrNull("text")
            }.orEmpty()
            nonThoughtParts.joinToString("\n").takeIf { it.isNotBlank() }
                ?: error("Empty Gemini response.")
        }
    }

    private suspend fun callClaude(apiKey: String, model: String, systemPrompt: String, userPrompt: String): String {
        val payload = JsonObject().apply {
            addProperty("model", model)
            addProperty("max_tokens", 2048)
            addProperty("system", systemPrompt)
            add("messages", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "user")
                    addProperty("content", userPrompt)
                })
            })
        }

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .header("content-type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return httpClient.executeCancellable(request) { response ->
            val body = readCappedText(response.body?.byteStream(), MAX_TEXT_RESPONSE_BYTES)
            if (!response.isSuccessful) error("HTTP ${response.code}: ${extractErrorMessage(body, apiKey)}")
            val root = runCatching { JsonParser.parseString(body) }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("Malformed Claude response.")
            root.get("content")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull { el ->
                    el.isJsonObject && el.asJsonObject.getStringOrNull("type") != "thinking" &&
                        !el.asJsonObject.getStringOrNull("text").isNullOrBlank()
                }?.asJsonObject?.getStringOrNull("text")
                ?: error("Empty Claude response.")
        }
    }

    private suspend fun callOpenAiCompatible(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val normalizedBase = baseUrl.trim().trimEnd('/')
        if (!normalizedBase.startsWith("https://", ignoreCase = true)) {
            error("Custom AI base URL must use https://.")
        }
        if (normalizedBase.contains('?') || normalizedBase.contains('#')) {
            error("Custom AI base URL must not contain query parameters or fragments.")
        }
        if (ArticleWebFetcher.validatePublicHttpsUrlSyntax(normalizedBase) == null) {
            error("Custom AI base URL must point to a public https:// host.")
        }
        val url = if (normalizedBase.endsWith("/chat/completions")) normalizedBase else "$normalizedBase/chat/completions"

        val payload = JsonObject().apply {
            addProperty("model", model)
            addProperty("temperature", 0.3)
            add("messages", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "system")
                    addProperty("content", systemPrompt)
                })
                add(JsonObject().apply {
                    addProperty("role", "user")
                    addProperty("content", userPrompt)
                })
            })
        }

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val safeClient = httpClient.newBuilder().dns(ArticleWebFetcher.validatingDns).build()
        return safeClient.executeCancellable(request) { response ->
            val body = readCappedText(response.body?.byteStream(), MAX_TEXT_RESPONSE_BYTES)
            if (!response.isSuccessful) error("HTTP ${response.code}: ${extractErrorMessage(body, apiKey)}")
            val root = runCatching { JsonParser.parseString(body) }.getOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("Malformed OpenAI-compatible response.")
            root.get("choices")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.firstOrNull()?.takeIf { it.isJsonObject }?.asJsonObject
                ?.get("message")?.takeIf { it.isJsonObject }?.asJsonObject
                ?.getStringOrNull("content")
                ?: error("Empty OpenAI-compatible response.")
        }
    }

    private fun extractErrorMessage(body: String, apiKey: String = ""): String {
        val bounded = body.take(4096)
        val raw = runCatching {
            val obj = JsonParser.parseString(bounded).asJsonObject
            val err = obj.get("error")
            when {
                err == null || err.isJsonNull -> bounded
                err.isJsonObject -> err.asJsonObject.getStringOrNull("message") ?: bounded
                err.isJsonPrimitive -> err.asString
                else -> bounded
            }
        }.getOrElse { bounded }
        // Redact secrets BEFORE truncating so echoed keys straddling the cut boundary cannot leak prefixes
        return redactSecrets(raw, apiKey).take(180)
    }

    private fun JsonObject.getStringOrNull(key: String): String? {
        val el: JsonElement = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asString }.getOrNull()
    }

    private suspend fun readCappedText(stream: InputStream?, maxBytes: Int): String {
        val bytes = readCappedBytes(stream, maxBytes) ?: return ""
        return String(bytes, StandardCharsets.UTF_8)
    }

    internal suspend fun readCappedBytes(stream: InputStream?, maxBytes: Int): ByteArray? {
        if (stream == null) return null
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (total < maxBytes) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
            if (total >= maxBytes) {
                val extra = input.read()
                if (extra != -1) {
                    throw java.io.IOException("Response exceeded maximum allowed size ($maxBytes bytes).")
                }
            }
            return out.toByteArray()
        }
    }

    companion object {
        private const val MAX_TEXT_RESPONSE_BYTES = 1_000_000
        private const val MAX_IMAGE_JSON_BYTES = 12_000_000
        private const val MAX_IMAGE_BYTES = 10_000_000

        private val modelAllowedRegex = Regex("[^A-Za-z0-9._-]")
        private val googleKeyRegex = Regex("AIza[0-9A-Za-z_-]{10,}")
        private val skKeyRegex = Regex("sk-(?:proj-|ant-)?[0-9A-Za-z_-]{10,}")
        private val bearerRegex = Regex("(?i)Bearer\\s+[^\\s\"'<>]{8,}")
        private val keyParamRegex = Regex("(?i)([?&]key=)[^&\\s\"']+")

        internal fun sanitizeModelSegment(model: String): String {
            val base = model.trim()
                .removePrefix("models/")
                .substringBefore("?")
                .substringBefore("#")
            val cleaned = base.replace(modelAllowedRegex, "")
            return cleaned.ifBlank { AiProvider.GEMINI.defaultModel }
        }

        internal fun redactSecrets(input: String, explicitApiKey: String = ""): String {
            var out = input
            val key = explicitApiKey.trim()
            if (key.length >= 6) {
                out = out.replace(key, "[REDACTED]")
                runCatching { java.net.URLEncoder.encode(key, "UTF-8") }.getOrNull()?.let { enc ->
                    if (enc != key && enc.length >= 6) out = out.replace(enc, "[REDACTED]")
                }
            }
            out = googleKeyRegex.replace(out, "[REDACTED_KEY]")
            out = skKeyRegex.replace(out, "[REDACTED_KEY]")
            out = bearerRegex.replace(out, "Bearer [REDACTED]")
            out = keyParamRegex.replace(out, "$1[REDACTED]")
            return out
        }
    }
}
