package com.engapp.lexiflow.domain

import com.engapp.lexiflow.ui.i18n.AppLang
import kotlin.math.min
import kotlin.math.roundToInt

enum class TokenMatchStatus {
    EXACT,
    CLOSE,
    MISSED
}

data class TokenFeedback(
    val expected: String,
    val spoken: String?,
    val status: TokenMatchStatus
)

enum class PronunciationVerdict {
    EXCELLENT,
    GOOD,
    ALMOST,
    RETRY;

    fun label(lang: AppLang): String = when (this) {
        EXCELLENT -> lang.pick("Świetna wymowa!", "Excellent!")
        GOOD -> lang.pick("Bardzo dobrze", "Great job")
        ALMOST -> lang.pick("Blisko — spróbuj ponownie", "Close — try once more")
        RETRY -> lang.pick("Spróbuj jeszcze raz", "Try again")
    }
}

data class PronunciationResult(
    val scorePercent: Int,
    val matchedTargetTerm: Boolean,
    val bestTranscript: String,
    val tokenFeedback: List<TokenFeedback>,
    val verdict: PronunciationVerdict
)

object PronunciationEvaluator {

    private val CONTRACTIONS: Map<String, List<String>> = mapOf(
        "don't" to listOf("do", "not"),
        "can't" to listOf("can", "not"),
        "cannot" to listOf("can", "not"),
        "won't" to listOf("will", "not"),
        "it's" to listOf("it", "is"),
        "i'm" to listOf("i", "am"),
        "i'll" to listOf("i", "will"),
        "i've" to listOf("i", "have"),
        "i'd" to listOf("i", "would"),
        "we'll" to listOf("we", "will"),
        "we've" to listOf("we", "have"),
        "you'll" to listOf("you", "will"),
        "you've" to listOf("you", "have"),
        "they'll" to listOf("they", "will"),
        "they've" to listOf("they", "have"),
        "that'll" to listOf("that", "will"),
        "he's" to listOf("he", "is"),
        "she's" to listOf("she", "is"),
        "let's" to listOf("let", "us"),
        "what's" to listOf("what", "is"),
        "they're" to listOf("they", "are"),
        "we're" to listOf("we", "are"),
        "you're" to listOf("you", "are"),
        "isn't" to listOf("is", "not"),
        "aren't" to listOf("are", "not"),
        "wasn't" to listOf("was", "not"),
        "weren't" to listOf("were", "not"),
        "haven't" to listOf("have", "not"),
        "hasn't" to listOf("has", "not"),
        "wouldn't" to listOf("would", "not"),
        "couldn't" to listOf("could", "not"),
        "shouldn't" to listOf("should", "not"),
        "didn't" to listOf("did", "not"),
        "doesn't" to listOf("does", "not"),
        "that's" to listOf("that", "is"),
        "there's" to listOf("there", "is")
    )

    // Canonicalize common UK <-> US spelling pairs so ASR spelling preference never penalizes speech.
    private val UK_US_CANONICAL: Map<String, String> = mapOf(
        "colour" to "color",
        "colours" to "colors",
        "realise" to "realize",
        "realised" to "realized",
        "realising" to "realizing",
        "organise" to "organize",
        "organised" to "organized",
        "organising" to "organizing",
        "favour" to "favor",
        "favours" to "favor" + "s",
        "behaviour" to "behavior",
        "behaviours" to "behaviors",
        "analyse" to "analyze",
        "analysed" to "analyzed",
        "analysing" to "analyzing",
        "defence" to "defense",
        "centre" to "center",
        "travelling" to "traveling",
        "travelled" to "traveled",
        "programme" to "program",
        "programmes" to "programs",
        "judgement" to "judgment",
        "recognise" to "recognize",
        "recognised" to "recognized",
        "emphasise" to "emphasize",
        "emphasised" to "emphasized",
        "minimise" to "minimize",
        "minimised" to "minimized",
        "prioritise" to "prioritize",
        "prioritised" to "prioritized",
        "criticise" to "criticize",
        "criticised" to "criticized",
        "optimise" to "optimize",
        "optimised" to "optimized",
        "cancelled" to "canceled",
        "grey" to "gray",
        "neighbour" to "neighbor",
        "neighbours" to "neighbors",
        "honour" to "honor",
        "labour" to "labor",
        "humour" to "humor",
        "artefact" to "artifact",
        "artefacts" to "artifacts",
        "sceptic" to "skeptic",
        "sceptical" to "skeptical",
        "scepticism" to "skepticism",
        "manoeuvre" to "maneuver",
        "manoeuvres" to "maneuvers",
        "candour" to "candor",
        "rigour" to "rigor",
        "sombre" to "somber",
        "theatre" to "theater",
        "plough" to "plow",
        "ploughed" to "plowed",
        "ploughing" to "plowing",
        "draughty" to "drafty",
        "draught" to "draft",
        "mould" to "mold",
        "moulded" to "molded",
        "moulding" to "molding",
        "manoeuvred" to "maneuvered",
        "manoeuvring" to "maneuvering",
        "parcelled" to "parceled",
        "parcelling" to "parceling",
        "cancelling" to "canceling",
        "labelled" to "labeled",
        "labelling" to "labeling",
        "modelled" to "modeled",
        "modelling" to "modeling",
        "signalled" to "signaled",
        "signalling" to "signaling",
        "honoured" to "honored",
        "laboured" to "labored",
        "favoured" to "favored",
        "coloured" to "colored",
        "offence" to "offense",
        "licence" to "license",
        "licences" to "licenses",
        "pretence" to "pretense",
        "practise" to "practice",
        "practised" to "practiced",
        "practising" to "practicing",
        "backwards" to "backward",
        "towards" to "toward",
        "afterwards" to "afterward",
        "centred" to "centered",
        "centres" to "centers",
        "centring" to "centering",
        "neighbourhood" to "neighborhood",
        "neighbourhoods" to "neighborhoods",
        "neighbouring" to "neighboring",
        "favouring" to "favoring",
        "favourite" to "favorite",
        "favourites" to "favorites",
        "unfavourable" to "unfavorable",
        "honourable" to "honorable",
        "honours" to "honors",
        "colourful" to "colorful",
        "rumour" to "rumor",
        "rumours" to "rumors",
        "defences" to "defenses",
        "judgements" to "judgments",
        "fuelled" to "fueled",
        "fuelling" to "fueling",
        "panelling" to "paneling",
        "traveller" to "traveler",
        "travellers" to "travelers",
        "fulfilment" to "fulfillment",
        "skilful" to "skillful",
        "skilfully" to "skillfully",
        "wilful" to "willful",
        "ageing" to "aging",
        "cosy" to "cozy",
        "tyre" to "tire",
        "tyres" to "tires",
        "storey" to "story",
        "storeys" to "stories",
        "metre" to "meter",
        "metres" to "meters",
        "theatres" to "theaters",
        "dialogue" to "dialog",
        "dialogues" to "dialogs",
        "catalogue" to "catalog",
        "catalogues" to "catalogs",
        "catalogued" to "cataloged",
        "monologue" to "monolog",
        "baulk" to "balk",
        "baulked" to "balked",
        "burnt" to "burned",
        "spilt" to "spilled",
        "savoury" to "savory",
        "furore" to "furor",
        "panellist" to "panelist",
        "panellists" to "panelists",
        "recognisable" to "recognizable",
        "equaliser" to "equalizer",
        "archaeological" to "archeological"
    )

    private fun normalizeUkUsSpelling(word: String): String {
        UK_US_CANONICAL[word]?.let { return it }
        return when {
            word.length > 5 && word.endsWith("isation") -> word.dropLast(7) + "ization"
            word.length > 6 && word.endsWith("isations") -> word.dropLast(8) + "izations"
            word.length > 4 && word.endsWith("ising") -> word.dropLast(5) + "izing"
            word.length > 4 && word.endsWith("ised") -> word.dropLast(4) + "ized"
            word.length > 4 && word.endsWith("ises") -> word.dropLast(4) + "izes"
            word.length > 4 && word.endsWith("ise") && word !in setOf("arise", "promise", "premise", "exercise", "advise", "devise", "revise", "surprise", "compromise", "franchise", "expertise", "treatise", "concise", "precise") -> word.dropLast(3) + "ize"
            word.length > 4 && word.endsWith("yse") -> word.dropLast(3) + "yze"
            word.length > 5 && word.endsWith("ysed") -> word.dropLast(4) + "yzed"
            word.length > 6 && word.endsWith("ysing") -> word.dropLast(5) + "yzing"
            word.length > 5 && word.endsWith("our") && word !in setOf("devour", "velour", "contour", "tour", "hour", "four", "your", "pour", "sour", "flour") -> word.dropLast(3) + "or"
            else -> word
        }
    }

    private data class ExpectedUnit(
        val display: String,
        val canonicalParts: List<String>
    )

    fun evaluate(
        expectedText: String,
        hypotheses: List<String>,
        targetTerm: String? = null
    ): PronunciationResult {
        val expectedUnits = tokenizeExpected(expectedText)
        val cleanHypotheses = hypotheses.map { it.trim() }.filter { it.isNotEmpty() }

        if (expectedUnits.isEmpty() || cleanHypotheses.isEmpty()) {
            return PronunciationResult(
                scorePercent = 0,
                matchedTargetTerm = false,
                bestTranscript = cleanHypotheses.firstOrNull().orEmpty(),
                tokenFeedback = expectedUnits.map {
                    TokenFeedback(expected = it.display, spoken = null, status = TokenMatchStatus.MISSED)
                },
                verdict = PronunciationVerdict.RETRY
            )
        }

        var best = scoreSingleHypothesis(expectedUnits, cleanHypotheses.first(), targetTerm)
        for (i in 1 until cleanHypotheses.size) {
            val candidate = scoreSingleHypothesis(expectedUnits, cleanHypotheses[i], targetTerm)
            if (candidate.scorePercent > best.scorePercent ||
                (candidate.scorePercent == best.scorePercent && candidate.matchedTargetTerm && !best.matchedTargetTerm)
            ) {
                best = candidate
            }
        }
        return best
    }

    private fun scoreSingleHypothesis(
        expectedUnits: List<ExpectedUnit>,
        hypothesis: String,
        targetTerm: String?
    ): PronunciationResult {
        val spokenDisplay = splitRawWords(hypothesis)
        val spokenFlat = mutableListOf<Pair<String, String>>() // canonical -> display
        for (w in spokenDisplay) {
            for (part in canonicalizeWord(w)) {
                spokenFlat.add(part to w)
            }
        }
        val spokenCanonical = spokenFlat.map { it.first }

        // Flatten expected units into canonical tokens
        val expTokens = mutableListOf<String>()
        for (unit in expectedUnits) {
            for (p in unit.canonicalParts) {
                expTokens.add(p)
            }
        }

        val m = expTokens.size
        val n = spokenCanonical.size
        // Optimal O(M*N) weighted LCS / Needleman-Wunsch DP alignment (prevents dropping an early repeated word from stealing later matches)
        val dp = Array(m + 1) { DoubleArray(n + 1) }
        val choice = Array(m + 1) { ByteArray(n + 1) } // 1 = match(diag), 2 = skip exp(up), 3 = skip spoken(left)
        val diagExact = Array(m + 1) { BooleanArray(n + 1) }

        for (i in 1..m) {
            val e = expTokens[i - 1]
            for (j in 1..n) {
                val s = spokenCanonical[j - 1]
                val isExact = matches(e, s, closeAllowed = false)
                val isClose = !isExact && matches(e, s, closeAllowed = true)
                val matchScore = when {
                    isExact -> 1.0
                    isClose -> 0.75
                    else -> -1.0
                }
                val bestSkipUp = dp[i - 1][j]
                val bestSkipLeft = dp[i][j - 1]
                val candDiag = if (matchScore > 0.0) dp[i - 1][j - 1] + matchScore else Double.NEGATIVE_INFINITY

                if (candDiag >= bestSkipUp && candDiag >= bestSkipLeft) {
                    dp[i][j] = candDiag
                    choice[i][j] = 1
                    diagExact[i][j] = isExact
                } else if (bestSkipUp >= bestSkipLeft) {
                    dp[i][j] = bestSkipUp
                    choice[i][j] = 2
                } else {
                    dp[i][j] = bestSkipLeft
                    choice[i][j] = 3
                }
            }
        }

        val matchedSpokenIdx = IntArray(m) { -1 }
        val matchedWeight = DoubleArray(m)
        val matchedIsExact = BooleanArray(m)
        val matchedInOrder = BooleanArray(m)
        val usedSpoken = BooleanArray(n)

        var ci = m
        var cj = n
        while (ci > 0 && cj > 0) {
            when (choice[ci][cj].toInt()) {
                1 -> {
                    val ei = ci - 1
                    val sj = cj - 1
                    matchedSpokenIdx[ei] = sj
                    matchedIsExact[ei] = diagExact[ci][cj]
                    matchedWeight[ei] = if (diagExact[ci][cj]) 1.0 else 0.75
                    matchedInOrder[ei] = true
                    usedSpoken[sj] = true
                    ci--
                    cj--
                }
                2 -> ci--
                else -> cj--
            }
        }

        // Second pass: award reduced credit (0.35 exact / 0.25 close) only to leftover unmatched tokens
        for (ei in 0 until m) {
            if (matchedSpokenIdx[ei] >= 0) continue
            val target = expTokens[ei]
            var foundIdx = -1
            var foundExact = false
            for (sj in 0 until n) {
                if (!usedSpoken[sj] && matches(target, spokenCanonical[sj], closeAllowed = false)) {
                    foundIdx = sj
                    foundExact = true
                    break
                }
            }
            if (foundIdx < 0) {
                for (sj in 0 until n) {
                    if (!usedSpoken[sj] && matches(target, spokenCanonical[sj], closeAllowed = true)) {
                        foundIdx = sj
                        foundExact = false
                        break
                    }
                }
            }
            if (foundIdx >= 0) {
                usedSpoken[foundIdx] = true
                matchedSpokenIdx[ei] = foundIdx
                matchedIsExact[ei] = foundExact
                matchedWeight[ei] = if (foundExact) 0.35 else 0.25
                matchedInOrder[ei] = false
            }
        }

        // Aggregate back to per-ExpectedUnit feedback
        val feedback = mutableListOf<TokenFeedback>()
        var totalWeight = 0.0
        var offset = 0
        for (unit in expectedUnits) {
            val partCount = unit.canonicalParts.size
            val end = offset + partCount
            if (partCount == 1) {
                val sj = matchedSpokenIdx[offset]
                totalWeight += matchedWeight[offset]
                if (sj >= 0) {
                    feedback.add(
                        TokenFeedback(
                            unit.display,
                            spokenFlat[sj].second,
                            if (matchedIsExact[offset] && matchedInOrder[offset]) TokenMatchStatus.EXACT else TokenMatchStatus.CLOSE
                        )
                    )
                } else {
                    feedback.add(TokenFeedback(unit.display, null, TokenMatchStatus.MISSED))
                }
            } else {
                var partSum = 0.0
                var allExact = true
                var allInOrder = true
                val spokenParts = mutableListOf<String>()
                for (k in offset until end) {
                    partSum += matchedWeight[k]
                    val sj = matchedSpokenIdx[k]
                    if (sj >= 0) {
                        spokenParts.add(spokenFlat[sj].second)
                        if (!matchedIsExact[k]) allExact = false
                        if (!matchedInOrder[k]) allInOrder = false
                    } else {
                        allExact = false
                        allInOrder = false
                    }
                }
                val ratio = partSum / partCount
                totalWeight += ratio
                if (spokenParts.isNotEmpty()) {
                    val status = when {
                        allExact && allInOrder && spokenParts.size == partCount -> TokenMatchStatus.EXACT
                        ratio >= 0.5 -> TokenMatchStatus.CLOSE
                        else -> TokenMatchStatus.MISSED
                    }
                    feedback.add(TokenFeedback(unit.display, spokenParts.distinct().joinToString(" "), status))
                } else {
                    feedback.add(TokenFeedback(unit.display, null, TokenMatchStatus.MISSED))
                }
            }
            offset = end
        }

        val expectedCanonicalCount = expectedUnits.sumOf { it.canonicalParts.size }
        val rawScore = (totalWeight / expectedUnits.size) * 100.0
        val extraWords = (spokenCanonical.size - expectedCanonicalCount - 1).coerceAtLeast(0)
        // Scale insertion penalty proportionally so rambling 50-word answers can't score 75% on a 1-word target
        val insertionPenalty = if (expectedCanonicalCount > 0 && extraWords > 0) {
            ((extraWords.toDouble() / expectedCanonicalCount.coerceAtLeast(1)) * 35.0).coerceAtMost(75.0)
        } else {
            0.0
        }
        val score = (rawScore - insertionPenalty).roundToInt().coerceIn(0, 100)
        val matchedTarget = checkTargetTermMatch(targetTerm, spokenCanonical, score)
        val verdict = when {
            score >= 85 -> PronunciationVerdict.EXCELLENT
            score >= 65 -> PronunciationVerdict.GOOD
            score >= 40 -> PronunciationVerdict.ALMOST
            else -> PronunciationVerdict.RETRY
        }
        return PronunciationResult(
            scorePercent = score,
            matchedTargetTerm = matchedTarget,
            bestTranscript = hypothesis,
            tokenFeedback = feedback,
            verdict = verdict
        )
    }

    private val placeholderTokens = setOf(
        "ones", "someones", "someone", "something", "sb", "sth",
        "your", "my", "his", "her", "its", "our", "their",
        "yourself", "myself", "himself", "herself", "itself", "ourselves", "yourselves", "themselves", "oneself"
    )

    private fun checkTargetTermMatch(
        targetTerm: String?,
        spokenCanonical: List<String>,
        overallScore: Int
    ): Boolean {
        if (targetTerm.isNullOrBlank()) return overallScore >= 70
        val cleanedTarget = targetTerm
            .replace(Regex("^(a|an|the|to)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
        val rawParts = tokenizeCanonical(cleanedTarget)
            .filter { it !in placeholderTokens }
        if (rawParts.isEmpty()) return overallScore >= 70
        if (spokenCanonical.isEmpty()) return false

        // Direct normalized phrase match (in-order)
        if (rawParts.size > 1) {
            val joinedSpoken = " ${spokenCanonical.joinToString(" ")} "
            val joinedTarget = " ${rawParts.joinToString(" ")} "
            if (joinedSpoken.contains(joinedTarget)) return true
        }

        // Preserve order for multi-word targets while allowing optional intervening objects/possessives
        // and simple morphological inflection (e.g. "glossed over", "curbing", "burn your bridges")
        var cursor = 0
        var matched = 0
        for (t in rawParts) {
            var foundIdx = -1
            for (i in cursor until spokenCanonical.size) {
                val s = spokenCanonical[i]
                if (s == t || isCloseMatch(t, s) || isInflectedMatch(t, s)) {
                    foundIdx = i
                    break
                }
            }
            if (foundIdx >= 0) {
                matched++
                cursor = foundIdx + 1
            } else {
                return false
            }
        }
        return matched == rawParts.size
    }

    internal fun isInflectedMatch(base: String, spoken: String): Boolean {
        val b = base.lowercase()
        val s = spoken.lowercase()
        if (b == s) return true
        val irreg = ArticleAnalyzer.irregularVerbForms[b]
        if (irreg != null && s in irreg) return true
        if (base.length < 3 || spoken.length < 3) return false

        val directSuffixes = if (b.endsWith("e")) {
            listOf("s", "es", "ed", "d", "ing", "er", "est", "ly")
        } else {
            listOf("s", "es", "ed", "ing", "er", "est", "ly")
        }
        if (directSuffixes.any { s == b + it }) return true

        val prevChar = if (b.length >= 2) b[b.length - 2] else 'a'
        val isConsonantY = b.endsWith("y") && b.length >= 4 && prevChar !in setOf('a', 'e', 'i', 'o', 'u')
        if (isConsonantY) {
            val yStem = b.dropLast(1)
            if (listOf("ies", "ied", "ier", "iest", "ily").any { s == yStem + it }) return true
        }
        if (b.endsWith("e") && !b.endsWith("ee") && b.length > 3) {
            val eStem = b.dropLast(1)
            if (listOf("ing", "ed", "er", "est", "en").any { s == eStem + it }) return true
        }
        val allowDoubled = (b.length in 3..5 || (b.length >= 5 && b.endsWith("el")) || (b.length >= 6 && b.endsWith("pin")))
        return allowDoubled && listOf("ed", "ing").any { suf -> s == b + b.last() + suf }
    }

    private fun matches(expected: String, spoken: String, closeAllowed: Boolean): Boolean =
        if (closeAllowed) isCloseMatch(expected, spoken) else expected == spoken

    private fun isCloseMatch(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.isEmpty() || b.isEmpty()) return false
        val maxLen = maxOf(a.length, b.length)
        val minLen = min(a.length, b.length)
        val dist = levenshtein(a, b)
        val sim = 1.0 - (dist.toDouble() / maxLen.toDouble())
        return when {
            maxLen >= 8 -> dist <= 2 && sim >= 0.72
            minLen >= 4 -> dist <= 1 && sim >= 0.75
            else -> false
        }
    }

    private fun tokenizeExpected(raw: String): List<ExpectedUnit> =
        splitRawWords(raw).mapNotNull { display ->
            val parts = canonicalizeWord(display)
            if (parts.isEmpty()) null else ExpectedUnit(display = display, canonicalParts = parts)
        }

    private fun tokenizeCanonical(raw: String): List<String> =
        splitRawWords(raw).flatMap { canonicalizeWord(it) }

    private fun splitRawWords(raw: String): List<String> =
        raw.replace('’', '\'')
            .replace('‘', '\'')
            .replace('-', ' ')
            .replace('/', ' ')
            .replace('—', ' ')
            .replace('–', ' ')
            .split(Regex("\\s+"))
            .map { it.trim { ch -> !ch.isLetterOrDigit() && ch != '\'' } }
            .filter { it.any { ch -> ch.isLetterOrDigit() } }

    private fun canonicalizeWord(raw: String): List<String> {
        val folded = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        val cleaned = folded.lowercase()
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace(Regex("[^a-z0-9']"), "")
            .trim('\'')
        if (cleaned.isEmpty()) return emptyList()
        CONTRACTIONS[cleaned]?.let { expanded ->
            return expanded.map { normalizeUkUsSpelling(it) }
        }
        val unquoted = cleaned.replace("'", "")
        return listOf(normalizeUkUsSpelling(unquoted))
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            for (j in 0..b.length) prev[j] = curr[j]
        }
        return prev[b.length]
    }

    fun mergeDictatedText(existing: String, dictated: String): String {
        val cleanDictated = dictated.trim()
        if (cleanDictated.isEmpty()) return existing
        val cleanExisting = existing.trimEnd()
        val shouldCapitalize = cleanExisting.isEmpty() ||
            cleanExisting.endsWith('.') ||
            cleanExisting.endsWith('!') ||
            cleanExisting.endsWith('?')
        val formatted = if (shouldCapitalize) {
            cleanDictated.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
        } else {
            cleanDictated
        }
        return if (cleanExisting.isEmpty()) formatted else "$cleanExisting $formatted"
    }
}
