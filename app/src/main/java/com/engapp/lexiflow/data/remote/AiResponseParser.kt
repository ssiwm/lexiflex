package com.engapp.lexiflow.data.remote

import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.domain.RoleplayTurnResult
import com.engapp.lexiflow.ui.i18n.AppLang
import com.google.gson.JsonObject
import com.google.gson.JsonParser

data class WritingEvaluation(
    val scoreGrammar: Int,
    val scoreNaturalness: Int,
    val scoreRegister: Int,
    val usedTargetCorrectly: Boolean,
    val correctedSentence: String,
    val c2UpgradeSentence: String,
    val feedbackPl: String,
    val collocationTips: List<String>,
    val providerUsed: String
)

data class AiWordEnrichment(
    val term: String,
    val phoneticUk: String,
    val phoneticUs: String,
    val partOfSpeech: String,
    val cefrLevel: String,
    val registerTag: String,
    val definitionEn: String,
    val translationPl: String,
    val nuanceNote: String,
    val collocations: List<String>,
    val examples: List<ExampleSentence>,
    val synonyms: List<String>,
    val etymology: String
)

object AiResponseParser {

    fun extractJsonObject(raw: String): JsonObject {
        val cleaned = stripMarkdownFences(raw).trim()
        val direct = runCatching {
            val el = JsonParser.parseString(cleaned)
            if (el.isJsonObject) el.asJsonObject else null
        }.getOrNull()
        if (direct != null) return direct

        // Single-pass O(N) balanced-brace scan across cleaned text, then raw text.
        // Only tracks quotes inside '{...}' so stray '"' or '{' in prose never corrupts JSON parsing.
        for (source in listOf(cleaned, raw.trim())) {
            val openStack = ArrayDeque<Int>()
            val spans = ArrayList<IntRange>()
            var inString = false
            var escaped = false
            for (idx in source.indices) {
                val ch = source[idx]
                if (inString) {
                    if (escaped) {
                        escaped = false
                    } else if (ch == '\\') {
                        escaped = true
                    } else if (ch == '"') {
                        inString = false
                    }
                } else {
                    when (ch) {
                        '"' -> if (openStack.isNotEmpty()) inString = true
                        '{' -> openStack.addLast(idx)
                        '}' -> {
                            if (openStack.isNotEmpty()) {
                                val openIdx = openStack.removeLast()
                                spans.add(openIdx..idx)
                            }
                        }
                    }
                }
            }
            // Prefer largest (outermost) spans first, capped to prevent excessive parses on adversarial nesting
            val candidates = spans.sortedWith(compareByDescending<IntRange> { it.last - it.first }.thenBy { it.first })
            for (span in candidates.take(24)) {
                val slice = source.substring(span.first, span.last + 1)
                val parsed = runCatching {
                    val el = JsonParser.parseString(slice)
                    if (el.isJsonObject) el.asJsonObject else null
                }.getOrNull()
                if (parsed != null) return parsed
            }
            // Fallback pass: ignore stray '{' and unmatched '"' in preceding prose by starting
            // strictly from '{' followed by optional whitespace + '"' (capped, O(N) scan).
            val jsonStarts = Regex("\\{\\s*\"").findAll(source).map { it.range.first }.take(24).toList()
            for (startIdx in jsonStarts) {
                var depth = 0
                var inStr = false
                var esc = false
                for (j in startIdx until source.length) {
                    val c = source[j]
                    if (inStr) {
                        if (esc) esc = false
                        else if (c == '\\') esc = true
                        else if (c == '"') inStr = false
                    } else {
                        when (c) {
                            '"' -> inStr = true
                            '{' -> depth++
                            '}' -> {
                                depth--
                                if (depth == 0) {
                                    val slice = source.substring(startIdx, j + 1)
                                    val parsed = runCatching {
                                        val el = JsonParser.parseString(slice)
                                        if (el.isJsonObject) el.asJsonObject else null
                                    }.getOrNull()
                                    if (parsed != null) return parsed
                                    break
                                }
                            }
                        }
                    }
                }
            }
        }
        error("Could not parse JSON object from AI response.")
    }

    fun stripMarkdownFences(raw: String): String {
        val text = raw.trim()
        val fenceRegex = Regex("```(?:json)?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val matches = fenceRegex.findAll(text).toList()
        if (matches.isNotEmpty()) {
            val preferred = matches.firstOrNull { it.value.startsWith("```json", ignoreCase = true) } ?: matches.first()
            return preferred.groupValues[1].trim()
        }
        return text
    }

    fun parseWritingEvaluation(
        raw: String,
        fallbackSentence: String,
        providerLabel: String,
        lang: AppLang = AppLang.PL,
        targetTerm: String = ""
    ): WritingEvaluation {
        return runCatching {
            val obj = extractJsonObject(raw)
            val tips = obj.stringList("collocationTips")

            WritingEvaluation(
                scoreGrammar = obj.intInRange("scoreGrammar", 7, 1, 10),
                scoreNaturalness = obj.intInRange("scoreNaturalness", 7, 1, 10),
                scoreRegister = obj.intInRange("scoreRegister", 7, 1, 10),
                usedTargetCorrectly = obj.boolOrDefault("usedTargetCorrectly", true),
                correctedSentence = obj.stringOrDefault("correctedSentence", fallbackSentence),
                c2UpgradeSentence = obj.stringOrDefault("c2UpgradeSentence", fallbackSentence),
                feedbackPl = obj.stringOrDefault(
                    "feedbackPl",
                    lang.pick("Brak dodatkowych uwag.", "No additional comments.")
                ),
                collocationTips = tips,
                providerUsed = providerLabel
            )
        }.getOrElse {
            localHeuristicEvaluation(targetTerm, fallbackSentence, lang).copy(
                feedbackPl = lang.pick(
                    "Nie udało się sparsować pełnej odpowiedzi JSON modelu — zastosowano ocenę offline.",
                    "Could not parse the model's full JSON response — using offline evaluation instead."
                ),
                providerUsed = "OFFLINE_FALLBACK"
            )
        }
    }

    fun parseWordEnrichment(raw: String, fallbackTerm: String): AiWordEnrichment {
        val obj = extractJsonObject(raw)
        val collocations = obj.stringList("collocations")
        val synonyms = obj.stringList("synonyms")
        val examples = obj.get("examples")?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { el ->
            val eObj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val sent = eObj.stringOrDefault("sentence", "")
            if (sent.isBlank()) null else ExampleSentence(
                contextLabel = eObj.stringOrDefault("contextLabel", "Context"),
                sentence = sent
            )
        } ?: emptyList()

        return AiWordEnrichment(
            term = obj.stringOrDefault("term", fallbackTerm),
            phoneticUk = obj.stringOrDefault("phoneticUk", ""),
            phoneticUs = obj.stringOrDefault("phoneticUs", ""),
            partOfSpeech = obj.stringOrDefault("partOfSpeech", "noun"),
            cefrLevel = obj.stringOrDefault("cefrLevel", "C1")
                .trim()
                .uppercase()
                .replace('–', '/')
                .replace('-', '/')
                .let {
                    if (it in setOf("B1", "B2", "B1/B2", "C1", "C2", "C1/C2")) it else "C1"
                },
            registerTag = obj.stringOrDefault("registerTag", "Formal"),
            definitionEn = obj.stringOrDefault("definitionEn", ""),
            translationPl = obj.stringOrDefault("translationPl", ""),
            nuanceNote = obj.stringOrDefault("nuanceNote", ""),
            collocations = collocations,
            examples = examples,
            synonyms = synonyms,
            etymology = obj.stringOrDefault("etymology", "")
        )
    }

    fun parseExamplesList(raw: String): List<ExampleSentence> {
        val obj = extractJsonObject(raw)
        val arr = obj.get("examples")?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val eObj = el.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
            val sent = eObj.stringOrDefault("sentence", "")
            if (sent.isBlank()) null else ExampleSentence(
                contextLabel = eObj.stringOrDefault("contextLabel", "AI Context"),
                sentence = sent
            )
        }
    }

    fun parseRoleplayTurn(
        raw: String,
        fallbackPartnerReply: String,
        detectedTargets: List<String>,
        providerLabel: String,
        lang: AppLang = AppLang.PL,
        allowedMissionTerms: Collection<String> = emptyList(),
        alreadyUsedTerms: Set<String> = emptySet(),
        fallbackSummary: String = ""
    ): RoleplayTurnResult {
        val alreadyLower = alreadyUsedTerms.map { it.trim().lowercase() }.toSet()
        return runCatching {
            val obj = extractJsonObject(raw)
            val allowedMap = allowedMissionTerms.associateBy { it.trim().lowercase() }
            val aiTargets = obj.stringList("newlyUsedTargets").mapNotNull { candidate ->
                if (allowedMap.isEmpty()) candidate
                else allowedMap[candidate.trim().lowercase()]
            }
            val merged = (detectedTargets + aiTargets)
                .distinctBy { it.lowercase() }
                .filter { it.trim().lowercase() !in alreadyLower }
            RoleplayTurnResult(
                partnerReplyEn = obj.stringOrDefault("partnerReplyEn", fallbackPartnerReply),
                microFeedbackPl = obj.stringOrDefault(
                    "microFeedbackPl",
                    lang.pick(
                        "Dobra odpowiedź — utrzymuj naturalny rejestr i dokładne kolokacje.",
                        "Solid reply — keep maintaining a natural register and accurate collocations."
                    )
                ),
                c2RewriteSuggestion = obj.stringOrDefault("c2RewriteSuggestion", ""),
                newlyUsedTargets = merged,
                turnScore = obj.intInRange("turnScore", 8, 1, 10),
                sessionSummaryPl = obj.stringOrDefault("sessionSummaryPl", fallbackSummary),
                providerUsed = providerLabel
            )
        }.getOrElse {
            RoleplayTurnResult(
                partnerReplyEn = fallbackPartnerReply,
                microFeedbackPl = lang.pick(
                    "Nie udało się sparsować JSON modelu. Użyj poniższej odpowiedzi i kontynuuj dialog.",
                    "Could not parse the model's JSON response. Use the reply below and continue the dialogue."
                ),
                c2RewriteSuggestion = "",
                newlyUsedTargets = detectedTargets.filter { it.trim().lowercase() !in alreadyLower },
                turnScore = 7,
                sessionSummaryPl = fallbackSummary,
                providerUsed = "OFFLINE_FALLBACK"
            )
        }
    }

    fun localHeuristicEvaluation(
        targetTerm: String,
        userSentence: String,
        lang: AppLang = AppLang.PL
    ): WritingEvaluation {
        val trimmed = userSentence.trim()
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        val startsUpper = trimmed.firstOrNull()?.isUpperCase() == true
        val endsPunct = trimmed.lastOrNull() in setOf('.', '!', '?')

        val targetFound = if (targetTerm.isBlank()) {
            true
        } else {
            val fakeEntry = com.engapp.lexiflow.data.local.VocabEntryEntity(
                id = -1L,
                term = targetTerm.trim(),
                definitionEn = "",
                translationPl = ""
            )
            com.engapp.lexiflow.domain.ArticleAnalyzer.analyzeArticle(trimmed, listOf(fakeEntry))
                .matches
                .isNotEmpty() ||
                Regex("(?<![\\p{L}\\p{N}])${Regex.escape(targetTerm.trim())}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                    .containsMatchIn(trimmed)
        }

        val grammarScore = buildList {
            add(7)
            if (startsUpper) add(1) else add(-2)
            if (endsPunct) add(1) else add(-1)
            if (words.size >= 6) add(1) else add(-1)
        }.sum().coerceIn(3, 9)

        val naturalScore = (if (words.size in 8..32) 7 else 5).let {
            if (targetFound) it else (it - 2).coerceAtLeast(3)
        }
        val registerScore = if (words.size >= 10) 7 else 6

        var fixed = trimmed
        if (fixed.isNotEmpty() && fixed.first().isLowerCase()) {
            fixed = fixed.replaceFirstChar { it.uppercaseChar() }
        }
        if (fixed.isNotEmpty() && fixed.last() !in setOf('.', '!', '?')) {
            fixed += "."
        }

        val notes = mutableListOf<String>()
        notes.add(
            lang.pick(
                "Sprawdzenie offline (brak skonfigurowanego klucza AI).",
                "Offline check (no AI API key configured)."
            )
        )
        if (targetTerm.isNotBlank()) {
            if (targetFound) {
                notes.add(
                    lang.pick(
                        "Wygląda na to, że docelowe wyrażenie „$targetTerm” pojawiło się w zdaniu.",
                        "Your target expression \"$targetTerm\" appears to be used in the sentence."
                    )
                )
            } else {
                notes.add(
                    lang.pick(
                        "Nie wykryto wyraźnie docelowego wyrażenia „$targetTerm” — upewnij się, że użyłeś/aś go w odpowiedniej formie.",
                        "Target expression \"$targetTerm\" was not clearly detected — double-check its form."
                    )
                )
            }
        }
        if (!startsUpper) {
            notes.add(
                lang.pick(
                    "Zdanie powinno zaczynać się wielką literą.",
                    "A sentence should start with a capital letter."
                )
            )
        }
        if (!endsPunct) {
            notes.add(
                lang.pick(
                    "Brakuje znaku interpunkcyjnego na końcu zdania.",
                    "Ending punctuation is missing."
                )
            )
        }
        if (words.size < 8) {
            notes.add(
                lang.pick(
                    "Warto rozbudować kontekst zdania (min. 8–12 słów), aby pokazać naturalne kolokacje.",
                    "Try adding more context (8–12+ words) to showcase natural collocations."
                )
            )
        }
        notes.add(
            lang.pick(
                "Skonfiguruj Gemini, Claude lub OpenAI w Ustawieniach, aby otrzymywać pełną korektę stylistyczną i ulepszoną wersję zdania.",
                "Configure Gemini, Claude, or OpenAI in Settings for full stylistic feedback and a polished rewrite."
            )
        )

        return WritingEvaluation(
            scoreGrammar = grammarScore,
            scoreNaturalness = naturalScore,
            scoreRegister = registerScore,
            usedTargetCorrectly = targetFound,
            correctedSentence = fixed,
            c2UpgradeSentence = fixed,
            feedbackPl = notes.joinToString(" "),
            collocationTips = emptyList(),
            providerUsed = "LOCAL_HEURISTIC"
        )
    }

    private fun JsonObject.stringOrDefault(key: String, default: String): String =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.let {
            runCatching { it.asString.trim() }.getOrNull()
        }?.takeIf { it.isNotEmpty() } ?: default

    private fun JsonObject.boolOrDefault(key: String, default: Boolean): Boolean =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.let { el ->
            val prim = el.asJsonPrimitive
            when {
                prim.isBoolean -> prim.asBoolean
                prim.isNumber -> when (runCatching { prim.asDouble }.getOrNull()) {
                    1.0 -> true
                    0.0 -> false
                    else -> default
                }
                else -> when (runCatching { prim.asString.trim().lowercase() }.getOrNull()) {
                    "true", "yes", "1" -> true
                    "false", "no", "0" -> false
                    else -> default
                }
            }
        } ?: default

    private fun JsonObject.intInRange(key: String, default: Int, min: Int, max: Int): Int =
        get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.let { el ->
            val d = runCatching { el.asDouble }.getOrNull()
            if (d != null && d.isFinite()) kotlin.math.round(d).toInt() else default
        }?.coerceIn(min, max) ?: default

    private fun JsonObject.stringList(key: String): List<String> =
        get(key)?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { el ->
                el.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.let {
                    runCatching { it.asString.trim() }.getOrNull()
                }
            }
            ?.filter { it.isNotEmpty() } ?: emptyList()
}
