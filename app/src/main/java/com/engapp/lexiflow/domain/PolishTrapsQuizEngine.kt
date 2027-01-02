package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlin.random.Random

enum class TrapQuizCategory(val label: String) {
    ALL("All Traps"),
    FALSE_FRIENDS("False Friends"),
    PREPOSITIONS_GRAMMAR("Prepositions & Grammar"),
    IDIOMS_UK("UK Idioms & Phrasals");

    fun label(lang: AppLang, accent: String = "UK"): String = when (this) {
        ALL -> lang.pick("Wszystkie pułapki", "All Traps")
        FALSE_FRIENDS -> lang.pick("Fałszywi przyjaciele", "False Friends")
        PREPOSITIONS_GRAMMAR -> lang.pick("Przyimki i gramatyka", "Prepositions & Grammar")
        IDIOMS_UK -> {
            if (accent.equals("US", ignoreCase = true)) {
                lang.pick("Idiomy i phrasale", "Idioms & Phrasals")
            } else {
                lang.pick("Idiomy i phrasale UK", "UK Idioms & Phrasals")
            }
        }
    }
}

enum class TrapQuestionStyle(val badge: String) {
    TRAP_TO_TERM("SPOT THE TRAP"),
    CONTEXT_PITFALL("CONTEXT CHOICE"),
    MEANING_NUANCE("NUANCE CHECK");

    fun badge(lang: AppLang): String = when (this) {
        TRAP_TO_TERM -> lang.pick("WYKRYJ PUŁAPKĘ", "SPOT THE TRAP")
        CONTEXT_PITFALL -> lang.pick("WYBÓR W KONTEKŚCIE", "CONTEXT CHOICE")
        MEANING_NUANCE -> lang.pick("TEST NIUANSU", "NUANCE CHECK")
    }
}

data class PolishTrapQuestion(
    val target: VocabEntryEntity,
    val style: TrapQuestionStyle,
    val promptTitle: String,
    val promptBody: String,
    val options: List<String>,
    val correctOption: String,
    val blurArtworkBeforeAnswer: Boolean
)

object PolishTrapsQuizEngine {

    private val falseFriendRegex = Regex(
        "false[- ]friend|confus|myl|nie znaczy|nie oznacza|skojarz|nie ma związku|to nie|zamiast",
        RegexOption.IGNORE_CASE
    )
    private val prepositionGrammarRegex = Regex(
        "preposition|separab|uncountable|countab|gerund|passiv|article|przyim|\\bwith\\b|\\bfrom\\b|\\binto\\b|\\bof\\b|rozdziel|rodzajnik|niepolicz|bezokolicznik|przechodni|dopełnien",
        RegexOption.IGNORE_CASE
    )

    fun filterByCategory(
        entries: List<VocabEntryEntity>,
        category: TrapQuizCategory
    ): List<VocabEntryEntity> {
        val withTraps = entries.filter { it.polishTrap.isNotBlank() }
        if (withTraps.isEmpty()) return emptyList()
        val filtered = when (category) {
            TrapQuizCategory.ALL -> withTraps
            TrapQuizCategory.FALSE_FRIENDS -> withTraps.filter { falseFriendRegex.containsMatchIn(it.polishTrap) }
            TrapQuizCategory.PREPOSITIONS_GRAMMAR -> withTraps.filter { prepositionGrammarRegex.containsMatchIn(it.polishTrap) }
            TrapQuizCategory.IDIOMS_UK -> withTraps.filter {
                it.entryType == EntryType.IDIOM || it.entryType == EntryType.PHRASAL_VERB
            }
        }
        return if (filtered.size >= 4) filtered else withTraps
    }

    private val ipaSlashRx = Regex("/[^/\\s]{2,}/")
    private val asciiCueWordRx = Regex("[a-zA-Z]{2,10}")
    private val phoneticBeforeCueRx = Regex("(?:never|sounds\\s+like|pronounced|wymow|nie)\\b", RegexOption.IGNORE_CASE)
    private val phoneticAfterCueRx = Regex("^[\\s,;.!?)]*\\b(?:not|never|nie)\\b", RegexOption.IGNORE_CASE)
    private val asciiBeforeMaskedRx = Regex("/[a-zA-Z]{2,10}/(?=[\\s,;()—–-]{0,12}(?:not|never|nie|vs\\.?)?[\\s,;()—–-]{0,6}/________/)", RegexOption.IGNORE_CASE)
    private val asciiAfterMaskedRx = Regex("(?<=/________/[\\s,;()—–-]{0,12}(?:not|never|nie|vs\\.?)?[\\s,;()—–-]{0,6})/[a-zA-Z]{2,10}/", RegexOption.IGNORE_CASE)
    private val leadingArticleToRx = Regex("^(a|an|the|to)\\s+", RegexOption.IGNORE_CASE)
    private val multiSpaceRx = Regex("\\s+")

    fun maskTargetInTrap(trapText: String, term: String): String {
        if (trapText.isBlank() || term.isBlank()) return trapText
        var result = trapText
        val cleanTerm = term.trim()

        // 1. Mask IPA phonetic transcriptions like /dɪˈvaɪz/ or /kjuː/ and ASCII respellings near phonetic cues
        result = ipaSlashRx.replace(result) { m ->
            val inner = m.value.trim('/')
            val hasIpaGlyph = inner.any { ch -> ch in "ˈˌɪʊəɛæɒɔʌɑɜːŋʃʒθðʤʧɡ" }
            val start = (m.range.first - 28).coerceAtLeast(0)
            val before = result.substring(start, m.range.first)
            val after = result.substring(m.range.last + 1, (m.range.last + 24).coerceAtMost(result.length))
            val isAsciiPhoneticCue = asciiCueWordRx.matches(inner) &&
                (phoneticBeforeCueRx.containsMatchIn(before) ||
                    before.contains("/________/") ||
                    after.contains("/________/") ||
                    phoneticAfterCueRx.containsMatchIn(after))
            if (hasIpaGlyph || isAsciiPhoneticCue) "/________/" else m.value
        }
        // Second pass for /ascii/ appearing right before or right after a newly masked /________/
        result = asciiBeforeMaskedRx.replace(result, "/________/")
        result = asciiAfterMaskedRx.replace(result, "/________/")

        // 2. Mask exact term (Unicode word-boundary safe)
        result = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(cleanTerm)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
            .replace(result, "________")

        // 2. Mask version without leading article/to
        val core = cleanTerm.replace(leadingArticleToRx, "").trim()
        if (core.length >= 3) {
            result = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(core)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                .replace(result, "________")
        }

        // 3. Multi-word idioms/phrasal verbs: handle possessives, plurals, inflected/irregular verbs, hyphens & separable objects
        if (core.contains(' ')) {
            val tokens = core.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.size >= 2) {
                val patternParts = tokens.mapIndexed { idx, tok ->
                    val low = tok.lowercase().replace('’', '\'')
                    when {
                        low == "one's" || low == "someone's" || low == "your" || low == "my" || low == "its" ->
                            "(?:my|your|his|her|its|our|their|one['’]s|[\\p{L}]+(?:'s|’s))"
                        low == "yourself" || low == "oneself" ->
                            "(?:myself|yourself|himself|herself|itself|ourselves|yourselves|themselves|oneself)"
                        low == "someone" || low == "something" ->
                            "(?:[\\p{L}'’\\-]+(?:\\s+[\\p{L}'’\\-]+){0,2})?"
                        idx == 0 && low.length >= 2 -> {
                            val irreg = ArticleAnalyzer.irregularVerbForms[low]
                            val alts = mutableListOf<String>()
                            if (irreg != null) {
                                alts.addAll((listOf(low) + irreg).distinct().map { Regex.escape(it) })
                            }
                            if (low.endsWith("y") && low.length >= 3) {
                                alts.add("${Regex.escape(low.dropLast(1))}(?:y|ies|ied|ying)")
                            }
                            val verbStem = if (low.endsWith("e") && low.length > 3) low.dropLast(1) else low
                            if (low.endsWith("e") && low.length > 3) {
                                alts.add("${Regex.escape(verbStem)}(?:e|es|ed|ing)")
                            } else {
                                alts.add("${Regex.escape(verbStem)}(?:s|es|ed|d|ing)?")
                            }
                            val isCvc = low.length in 3..6 &&
                                low.last() in "bdfgklmnprstz" &&
                                low[low.length - 2] in "aeiou" &&
                                low[low.length - 3] !in "aeiou"
                            val isUkEl = low.length >= 4 && low.endsWith("el")
                            if (isCvc || isUkEl) {
                                alts.add("${Regex.escape(low + low.last())}(?:ed|ing)")
                            }
                            "(?:${alts.distinct().joinToString("|")})"
                        }
                        idx == tokens.lastIndex && low.length >= 4 -> {
                            if (low.endsWith("is")) {
                                "(?:${Regex.escape(low)}|${Regex.escape(low.dropLast(2))}es)"
                            } else {
                                "${Regex.escape(low)}(?:s|es|ed|ing)?"
                            }
                        }
                        else -> Regex.escape(low)
                    }
                }
                // Build flex pattern with strict "[\\s-]+" except around optional "someone"/"something" placeholders
                val flexBuilder = StringBuilder("(?<![\\p{L}\\p{N}])")
                tokens.forEachIndexed { idx, tok ->
                    val low = tok.lowercase().replace('’', '\'')
                    if (idx > 0) {
                        if (low == "someone" || low == "something") {
                            flexBuilder.append("(?:[\\s-]+(?:[\\p{L}'’\\-]+(?:\\s+[\\p{L}'’\\-]+){0,2}))?")
                        } else {
                            flexBuilder.append("[\\s-]+")
                        }
                    }
                    if (low != "someone" && low != "something") {
                        flexBuilder.append(patternParts[idx])
                    }
                }
                val flexContrastLookbehindRx = Regex("(?:distinct from|confuse with|not to be confused with|\\bwith|\\bvs\\.?)\\s+[‘'\"]?$", RegexOption.IGNORE_CASE)
                flexBuilder.append("(?![\\p{L}\\p{N}])")
                runCatching { Regex(flexBuilder.toString(), RegexOption.IGNORE_CASE) }.getOrNull()?.let { rx ->
                    result = rx.replace(result) { m ->
                        val start = (m.range.first - 42).coerceAtLeast(0)
                        val clausePrefix = result.substring(start, m.range.first).substringAfterLast('.').substringAfterLast(';')
                        if (flexContrastLookbehindRx.containsMatchIn(clausePrefix)) m.value else "________"
                    }
                }
                // Mask verb-only slash/dash forms like "'cast / cast / cast'" or "lie–lay–lain"
                if (tokens.size in 2..3) {
                    val slashRx = runCatching {
                        Regex("(?<![\\p{L}\\p{N}])${patternParts[0]}\\s*[/–—]\\s*${patternParts[0]}(?:\\s*[/–—]\\s*${patternParts[0]})?(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                    }.getOrNull()
                    if (slashRx != null) {
                        result = slashRx.replace(result, "________")
                    }
                }
                // Separable 3-4 word idiom BEFORE tailTokens so "nip IT in the bud" masks as a single blank
                if (tokens.size in 3..4) {
                    val sepIdiom = "(?<![\\p{L}\\p{N}])${patternParts[0]}\\s+(?:[\\p{L}'’\\-]+\\s+){1,2}" +
                        patternParts.drop(1).joinToString("[\\s-]+") + "(?![\\p{L}\\p{N}])"
                    runCatching { Regex(sepIdiom, RegexOption.IGNORE_CASE) }.getOrNull()?.let { rx ->
                        result = rx.replace(result, "________")
                    }
                    // Also mask passive/reordered idioms like "get one's fingers burnt" for "burn one's fingers"
                    val passiveReordered = "(?<![\\p{L}\\p{N}])(?:get|got|gotten|gets|getting|have|has|had)\\s+" +
                        patternParts.drop(1).joinToString("[\\s-]+") + "\\s+${patternParts[0]}(?![\\p{L}\\p{N}])"
                    runCatching { Regex(passiveReordered, RegexOption.IGNORE_CASE) }.getOrNull()?.let { rx ->
                        result = rx.replace(result, "________")
                    }
                }
                // Hyphenated compound dropping leading verb + optional possessive ("bury one's head in the sand" -> "head-in-the-sand")
                val articleSet = setOf("a", "an", "the")
                val tailTokens = when {
                    tokens.size >= 4 && (tokens[1].lowercase().replace('’', '\'') == "one's" || tokens[1].lowercase().replace('’', '\'') == "someone's") ->
                        patternParts.drop(2)
                    tokens.size >= 4 -> patternParts.drop(1)
                    tokens.size == 3 && (tokens[1].length + tokens[2].length >= 7) &&
                        tokens[1].lowercase() !in articleSet && tokens[2].lowercase() !in articleSet ->
                        patternParts.drop(1)
                    else -> emptyList()
                }
                if (tailTokens.size >= 2) {
                    val tailPattern = "(?<![\\p{L}\\p{N}])" + tailTokens.joinToString("[\\s-]+") + "(?![\\p{L}\\p{N}])"
                    runCatching { Regex(tailPattern, RegexOption.IGNORE_CASE) }.getOrNull()?.let { rx ->
                        result = rx.replace(result, "________")
                    }
                }
                val contrastLookbehindRx = Regex("(?:distinct from|confuse with|not to be confused with)", RegexOption.IGNORE_CASE)
                val headContrastLookbehindRx = Regex("(?:distinct from|confuse with|not to be confused with|rather than|simply)", RegexOption.IGNORE_CASE)
                // Separable phrasal verb / idiom: e.g. "force it through", "bail someone out", "nip it in the bud"
                if (tokens.size in 2..3 && tokens[1].length <= 8) {
                    if (tokens.size == 2) {
                        val sepPattern = "(?<![\\p{L}\\p{N}])${patternParts[0]}\\s+(?:[\\p{L}'’\\-]+\\s+){1,3}${Regex.escape(tokens[1])}(?![\\p{L}\\p{N}])"
                        runCatching { Regex(sepPattern, RegexOption.IGNORE_CASE) }.getOrNull()?.let { rx ->
                            result = rx.replace(result) { m ->
                                val start = (m.range.first - 36).coerceAtLeast(0)
                                val clausePrefix = result.substring(start, m.range.first).substringAfterLast('.').substringAfterLast(';')
                                if (contrastLookbehindRx.containsMatchIn(clausePrefix)) m.value else "________"
                            }
                        }
                    }
                    // Mask wrong-preposition forms inside asterisk-marked error examples (*'abide to', *'run counter against')
                    val headForStar = if (tokens.size >= 3) "${patternParts[0]}(?:\\s+${patternParts[1]})?" else patternParts[0]
                    val starredWrongPrepRx = runCatching {
                        Regex("(\\*\\s*[‘'\"]\\s*)$headForStar(?=[\\s'’]+(?:to|with|for|of|in|on|at|from|by|a|an|the|against|about)(?![\\p{L}\\p{N}]))", RegexOption.IGNORE_CASE)
                    }.getOrNull()
                    if (starredWrongPrepRx != null) {
                        result = starredWrongPrepRx.replace(result, "$1________")
                    }
                    // Also mask standalone quoted head verb ('wriggle', 'rack'), preserving contrast words
                    val quotedHeadRx = runCatching {
                        Regex("([‘'\"])\\s*${patternParts[0]}\\s*([’'\"])", RegexOption.IGNORE_CASE)
                    }.getOrNull()
                    if (quotedHeadRx != null) {
                        result = quotedHeadRx.replace(result) { m ->
                            val start = (m.range.first - 42).coerceAtLeast(0)
                            val clausePrefix = result.substring(start, m.range.first).substringAfterLast('.').substringAfterLast(';')
                            if (headContrastLookbehindRx.containsMatchIn(clausePrefix)) m.value else "${m.groupValues[1]}________${m.groupValues[2]}"
                        }
                    }
                }
                // Mask distinctive irregular past/participle forms of head verb (e.g. "burnt" in "burn one's fingers")
                val firstLow = tokens[0].lowercase().replace('’', '\'')
                val irregHeadForms = ArticleAnalyzer.irregularVerbForms[firstLow]
                    .orEmpty()
                    .filter { it.length >= 5 && it != firstLow }
                if (irregHeadForms.isNotEmpty()) {
                    val irregRx = runCatching {
                        Regex("(?<![\\p{L}\\p{N}])(?:${irregHeadForms.joinToString("|") { Regex.escape(it) }})(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                    }.getOrNull()
                    if (irregRx != null) {
                        result = irregRx.replace(result) { m ->
                            val start = (m.range.first - 42).coerceAtLeast(0)
                            val clausePrefix = result.substring(start, m.range.first).substringAfterLast('.').substringAfterLast(';')
                            if (headContrastLookbehindRx.containsMatchIn(clausePrefix)) m.value else "________"
                        }
                    }
                }
            }
        } else if (core.length >= 4) {
            // 4. Single-word term (>= 4 chars): match genuine inflectional / Polish case suffixes
            //    so contrasted false friends (seminar/seminal, rational/rationale, candidate/candid,
            //    motive/motif, pros/prose, constituency/constituent) are NOT clobbered.
            val low = core.lowercase()
            val forms = linkedSetOf(Regex.escape(low))
            ArticleAnalyzer.irregularVerbForms[low]?.forEach { forms.add(Regex.escape(it)) }
            val enSuffixes = "(?:s|es|ed|d|ing|er|est|ly|a|e|ę|i|y|u|o|ów|om|ach|ami|em)?"
            forms.add("${Regex.escape(low)}$enSuffixes")
            if (low.endsWith("e") && low.length >= 5) {
                forms.add("${Regex.escape(low.dropLast(1))}(?:es|ed|ing|er|est|y)")
            }
            if (low.endsWith("y") && low.length >= 4) {
                forms.add("${Regex.escape(low.dropLast(1))}(?:ies|ied|ier|iest)")
            }
            if (low.endsWith("a") && low.length >= 5) {
                forms.add("${Regex.escape(low.dropLast(1))}(?:ę|ą|y|o)")
            }
            if (low.endsWith("is") && low.length >= 5) {
                forms.add("${Regex.escape(low.dropLast(2))}es")
            }
            if (low.endsWith("um") && low.length >= 5) {
                forms.add("${Regex.escape(low.dropLast(2))}a")
            }
            if (low.endsWith("our") && low.length >= 5) {
                forms.add("${Regex.escape(low.dropLast(3))}or$enSuffixes")
            }
            if (low.endsWith("re") && low.length >= 5) {
                forms.add("${Regex.escape(low.dropLast(2))}er$enSuffixes")
            }
            val singleRx = "(?<![\\p{L}\\p{N}])(?:${forms.joinToString("|")})(?![\\p{L}\\p{N}])"
            runCatching { Regex(singleRx, RegexOption.IGNORE_CASE) }.getOrNull()?.let { rx ->
                result = rx.replace(result, "________")
            }
            // Mask hyphen-spelled words (e.g. "d-i-s-i-l-l-u-s-i-o-n-e-d")
            val lowCoreNoHyph = low.replace("-", "")
            val hyphenSpelledRx = Regex("(?<![\\p{L}\\p{N}])\\p{L}(?:\\s*-\\s*\\p{L}){3,}(?![\\p{L}\\p{N}])")
            result = hyphenSpelledRx.replace(result) { m ->
                val collapsed = m.value.lowercase().replace(Regex("[\\s-]"), "")
                if (collapsed == lowCoreNoHyph) "________" else m.value
            }
            // Mask asterisk-marked misspellings (*‘disilusioned’, NEVER *greatful, NOT 'determinated') within Levenshtein <= 2
            if (low.length >= 5) {
                val starredQuotedRx = Regex("((?:\\*|\\b(?:NOT|NEVER)\\s+\\*?)\\s*[‘'\"]?)([\\p{L}]{4,})([’'\"]?)", RegexOption.IGNORE_CASE)
                result = starredQuotedRx.replace(result) { m ->
                    val candidate = m.groupValues[2].lowercase()
                    if (levenshtein(candidate, low) <= 2) {
                        val open = m.groupValues[1].trimEnd()
                        val close = m.groupValues[3]
                        if (open == "*" && close.isEmpty()) "‘________’"
                        else "${m.groupValues[1]}________$close"
                    } else {
                        m.value
                    }
                }
            }
            // Mask stress-hyphenated splits (RE-fund / re-FUND / de-VEL-op) and spaced compound splits (take away / back up)
            if (low.length >= 5 && !low.contains('-')) {
                val splitAlts = (2..low.length - 2).joinToString("|") { k ->
                    "${Regex.escape(low.substring(0, k))}[\\s-]+${Regex.escape(low.substring(k))}"
                }
                runCatching {
                    Regex("(?<![\\p{L}\\p{N}])(?:$splitAlts)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                }.getOrNull()?.let { rx ->
                    result = rx.replace(result, "________")
                }
                val multiSyllableHyphenRx = Regex("(?<![\\p{L}\\p{N}])\\p{L}+(?:-\\p{L}+){2,}(?![\\p{L}\\p{N}])")
                result = multiSyllableHyphenRx.replace(result) { m ->
                    if (m.value.replace("-", "").lowercase() == low) "________" else m.value
                }
            }
        } else if (core.length in 2..3 && core.all { it.isLetter() && it.isUpperCase() }) {
            // Short uppercase acronyms (e.g. CV -> CVs, CV's)
            result = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(core)}(?:s|['’]s)?(?![\\p{L}\\p{N}])")
                .replace(result, "________")
        }

        // Collapse consecutive blanks and normalize stray unquoted *________ while preserving trailing punctuation
        return result
            .replace(Regex("\\*\\s*________(?![’'\"])"), "‘________’")
            .replace(Regex("(?:________\\s+){2,}"), "________ ")
            .replace(Regex("________\\s*[,.;:]+\\s*________"), "________")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun generateSession(
        entries: List<VocabEntryEntity>,
        category: TrapQuizCategory = TrapQuizCategory.ALL,
        count: Int = 10,
        seed: Int = 0,
        lang: AppLang = AppLang.PL,
        accent: String = "UK"
    ): List<PolishTrapQuestion> {
        if (count <= 0) return emptyList()
        val pool = filterByCategory(entries, category)
        if (pool.size < 4) return emptyList()

        val rng = Random(seed * 97 + category.ordinal * 31 + pool.size)
        val targets = pool.shuffled(rng).take(count)

        return targets.mapIndexedNotNull { idx, target ->
            val desiredStyle = when (idx % 3) {
                0 -> TrapQuestionStyle.TRAP_TO_TERM
                1 -> TrapQuestionStyle.CONTEXT_PITFALL
                else -> TrapQuestionStyle.MEANING_NUANCE
            }
            when (desiredStyle) {
                TrapQuestionStyle.CONTEXT_PITFALL -> buildContextPitfallQuestion(target, pool, idx + seed, lang)
                    ?: buildTrapToTermQuestion(target, pool, rng, lang)
                    ?: buildMeaningNuanceQuestion(target, pool, rng, lang, accent)
                TrapQuestionStyle.MEANING_NUANCE -> buildMeaningNuanceQuestion(target, pool, rng, lang, accent)
                    ?: buildContextPitfallQuestion(target, pool, idx + seed, lang)
                    ?: buildTrapToTermQuestion(target, pool, rng, lang)
                TrapQuestionStyle.TRAP_TO_TERM -> buildTrapToTermQuestion(target, pool, rng, lang)
                    ?: buildContextPitfallQuestion(target, pool, idx + seed, lang)
                    ?: buildMeaningNuanceQuestion(target, pool, rng, lang, accent)
            }
        }
    }

    private fun buildTrapToTermQuestion(
        target: VocabEntryEntity,
        pool: List<VocabEntryEntity>,
        rng: Random,
        lang: AppLang = AppLang.PL
    ): PolishTrapQuestion? {
        val eligible = pool.filter { it.id != target.id && !it.term.equals(target.term, ignoreCase = true) }
        val sameType = eligible.filter { it.entryType == target.entryType }.shuffled(rng)
        val otherType = eligible.filter { it.entryType != target.entryType }.shuffled(rng)
        val distractors = (sameType + otherType)
            .map { it.term }
            .distinctBy { it.lowercase() }
            .take(3)
        if (distractors.size < 3) return null

        val maskedTrap = maskTargetInTrap(target.polishTrap, target.term)
        val stop = setOf(
            "the", "and", "for", "with", "from", "into", "over", "under", "down", "back", "away", "out", "off",
            "one's", "someone", "something", "your", "my", "its", "yourself", "oneself",
            "get", "put", "set", "run", "take", "make", "give", "come", "keep",
            "hold", "call", "turn", "look", "fall", "go", "do", "be", "have", "bounce", "double", "bring", "play"
        )
        val cleanTerm = target.term.trim().lowercase()
        val distinctiveTokens = cleanTerm.split(Regex("[\\s-]+"))
            .filter { it.length >= 4 && it !in stop }
        val contrastMarkerRx = Regex("(?:not|nie|myl z|confuse with|distinct from|versus|vs\\.?)\\s+[‘'\"]?$", RegexOption.IGNORE_CASE)
        val hasDirectLeak = distinctiveTokens.any { tok ->
            val singular = if (tok.endsWith("s") && tok.length >= 5) tok.dropLast(1) else tok
            val leakRx = Regex(
                "(?<![\\p{L}\\p{N}])(?:${Regex.escape(tok)}|${Regex.escape(singular)}s?)(?![\\p{L}\\p{N}])",
                RegexOption.IGNORE_CASE
            )
            leakRx.findAll(maskedTrap).any { m ->
                val before = maskedTrap.substring((m.range.first - 24).coerceAtLeast(0), m.range.first)
                !contrastMarkerRx.containsMatchIn(before)
            }
        }
        val hasCorePairLeak = if (distinctiveTokens.isEmpty()) {
            val tokens = cleanTerm.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.size >= 2) {
                val head = tokens[0]
                val particle = tokens[1]
                val alts = mutableListOf<String>()
                ArticleAnalyzer.irregularVerbForms[head]?.let { alts.addAll(it.map { f -> Regex.escape(f) }) }
                if (head.endsWith("y") && head.length >= 3) {
                    alts.add("${Regex.escape(head.dropLast(1))}(?:y|ies|ied|ying)")
                }
                val headStem = if (head.endsWith("e") && head.length > 3) head.dropLast(1) else head
                if (head.endsWith("e") && head.length > 3) {
                    alts.add("${Regex.escape(headStem)}(?:e|es|ed|ing)")
                } else {
                    alts.add("${Regex.escape(headStem)}(?:s|es|ed|d|ing)?")
                }
                val isCvc = head.length in 3..6 &&
                    head.last() in "bdfgklmnprstz" &&
                    head[head.length - 2] in "aeiou" &&
                    head[head.length - 3] !in "aeiou"
                if (isCvc) {
                    alts.add("${Regex.escape(head + head.last())}(?:ed|ing)")
                }
                val pairRx = Regex(
                    "(?<![\\p{L}\\p{N}])(?:${alts.distinct().joinToString("|")})[\\s+\\-]+${Regex.escape(particle)}(?![\\p{L}\\p{N}])",
                    RegexOption.IGNORE_CASE
                )
                pairRx.findAll(maskedTrap).any { m ->
                    val before = maskedTrap.substring((m.range.first - 24).coerceAtLeast(0), m.range.first)
                    !contrastMarkerRx.containsMatchIn(before)
                }
            } else {
                false
            }
        } else {
            false
        }
        val hasDerivativeLeak = if (!cleanTerm.contains(' ') && cleanTerm.length >= 5) {
            val stemPrefix = cleanTerm.take(5)
            val derivRx = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(stemPrefix)}[\\p{L}]{0,8}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
            val hitPrefix = derivRx.findAll(maskedTrap).any { m ->
                val found = m.value.lowercase()
                val before = maskedTrap.substring((m.range.first - 24).coerceAtLeast(0), m.range.first)
                found != cleanTerm && !contrastMarkerRx.containsMatchIn(before)
            }
            val wordRx = Regex("(?<![\\p{L}\\p{N}])[\\p{L}]{${(cleanTerm.length - 1).coerceAtLeast(4)},${cleanTerm.length + 1}}(?![\\p{L}\\p{N}])")
            val hitFuzzy = wordRx.findAll(maskedTrap).any { m ->
                val found = m.value.lowercase()
                val before = maskedTrap.substring((m.range.first - 24).coerceAtLeast(0), m.range.first)
                found != cleanTerm && !contrastMarkerRx.containsMatchIn(before) && levenshtein(found, cleanTerm) <= 1
            }
            hitPrefix || hitFuzzy
        } else {
            false
        }
        if (hasDirectLeak || hasCorePairLeak || hasDerivativeLeak) return null
        return PolishTrapQuestion(
            target = target,
            style = TrapQuestionStyle.TRAP_TO_TERM,
            promptTitle = lang.pick(
                "Które wyrażenie kryje się za tą pułapką?",
                "Which English item matches this Polish learner trap?"
            ),
            promptBody = maskedTrap,
            options = (listOf(target.term) + distractors).shuffled(rng),
            correctOption = target.term,
            blurArtworkBeforeAnswer = true
        )
    }

    private fun buildContextPitfallQuestion(
        target: VocabEntryEntity,
        pool: List<VocabEntryEntity>,
        seed: Int,
        lang: AppLang = AppLang.PL
    ): PolishTrapQuestion? {
        val cloze = PracticeExerciseGenerator.buildClozeQuestion(target, pool, seed = seed) ?: return null
        return PolishTrapQuestion(
            target = target,
            style = TrapQuestionStyle.CONTEXT_PITFALL,
            promptTitle = lang.pick(
                "Uzupełnij zdanie (${cloze.contextLabel}) bez wpadki:",
                "Complete the ${cloze.contextLabel} sentence without falling for a trap:"
            ),
            promptBody = cloze.maskedSentence,
            options = cloze.options,
            correctOption = cloze.correctAnswer,
            blurArtworkBeforeAnswer = true
        )
    }

    private fun buildMeaningNuanceQuestion(
        target: VocabEntryEntity,
        pool: List<VocabEntryEntity>,
        rng: Random,
        lang: AppLang = AppLang.PL,
        accent: String = "UK"
    ): PolishTrapQuestion? {
        val distractors = pool
            .filter {
                it.id != target.id &&
                    it.translationPl.isNotBlank() &&
                    !it.translationPl.equals(target.translationPl, ignoreCase = true)
            }
            .shuffled(rng)
            .map { it.translationPl }
            .distinctBy { it.lowercase() }
            .take(3)
        if (distractors.size < 3) return null

        val phonetic = if (accent.equals("US", ignoreCase = true)) {
            target.phoneticUs.ifBlank { target.phoneticUk }
        } else {
            target.phoneticUk
        }
        return PolishTrapQuestion(
            target = target,
            style = TrapQuestionStyle.MEANING_NUANCE,
            promptTitle = lang.pick(
                "Wybierz dokładny polski niuans (uwaga na fałszywych przyjaciół!):",
                "Choose the exact Polish nuance (avoid false friends!):"
            ),
            promptBody = "${target.term}  $phonetic",
            options = (listOf(target.translationPl) + distractors).shuffled(rng),
            correctOption = target.translationPl,
            blurArtworkBeforeAnswer = false
        )
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = minOf(curr[j] + 1, prev[j + 1] + 1, prev[j] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
