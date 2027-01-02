package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.ui.components.findHighlightRanges
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlin.random.Random

enum class PracticeMode(val label: String) {
    ADAPTIVE("Smart Mix"),
    FLASHCARD("Visual Recall"),
    CLOZE("Cloze"),
    COLLOCATION("Collocations"),
    LISTENING("UK Spelling"),
    ACTIVE_RECALL("Active PL→EN"),
    SPEAKING("Speaking");

    fun label(lang: AppLang, accent: String = "UK"): String = when (this) {
        ADAPTIVE -> lang.pick("Smart Mix", "Smart Mix")
        FLASHCARD -> lang.pick("Fiszki 3D", "Visual Recall")
        CLOZE -> lang.pick("Luki (Cloze)", "Cloze")
        COLLOCATION -> lang.pick("Kolokacje", "Collocations")
        LISTENING -> {
            val tag = if (accent.equals("US", ignoreCase = true)) "US" else "UK"
            lang.pick("Dyktando $tag", "$tag Spelling")
        }
        ACTIVE_RECALL -> lang.pick("Aktywne PL→EN", "Active PL→EN")
        SPEAKING -> lang.pick("Mówienie", "Speaking")
    }

    companion object {
        fun fromKey(key: String?): PracticeMode =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: ADAPTIVE
    }
}

data class ClozeQuestion(
    val maskedSentence: String,
    val fullSentence: String,
    val surfaceForm: String,
    val correctAnswer: String,
    val options: List<String>,
    val contextLabel: String
)

data class CollocationQuestion(
    val correctCollocation: String,
    val options: List<String>
)

data class ActiveRecallPrompt(
    val polishCue: String,
    val maskedSentence: String?,
    val fullSentence: String?,
    val surfaceForm: String?,
    val contextLabel: String?,
    val expectedTerm: String,
    val letterMaskHint: String
)

object PracticeExerciseGenerator {
    private val articleRx = Regex("\\b(a|an)\\s+([A-Za-z][A-Za-z'-]*)", RegexOption.IGNORE_CASE)
    private val whitespaceSplitRx = Regex("\\s+")

    fun pickStageForCard(
        selectedMode: PracticeMode,
        cardIndex: Int,
        entry: VocabEntryEntity,
        poolSize: Int = 10
    ): PracticeMode {
        val candidate = if (selectedMode == PracticeMode.ADAPTIVE) {
            when (cardIndex % 4) {
                0 -> PracticeMode.FLASHCARD
                1 -> PracticeMode.CLOZE
                2 -> if (entry.entryType != com.engapp.lexiflow.data.local.EntryType.IDIOM) {
                    PracticeMode.COLLOCATION
                } else {
                    PracticeMode.CLOZE
                }
                else -> if (!entry.term.contains(' ') && entry.term.length <= 22) {
                    PracticeMode.LISTENING
                } else {
                    PracticeMode.CLOZE
                }
            }
        } else {
            selectedMode
        }

        return when (candidate) {
            PracticeMode.CLOZE -> {
                if (entry.examples().isNotEmpty() && poolSize >= 4) PracticeMode.CLOZE
                else PracticeMode.FLASHCARD
            }
            PracticeMode.COLLOCATION -> {
                if (entry.entryType != com.engapp.lexiflow.data.local.EntryType.IDIOM &&
                    entry.collocations().isNotEmpty() && poolSize >= 4
                ) {
                    PracticeMode.COLLOCATION
                } else if (entry.examples().isNotEmpty() && poolSize >= 4) {
                    PracticeMode.CLOZE
                } else {
                    PracticeMode.FLASHCARD
                }
            }
            PracticeMode.LISTENING -> PracticeMode.LISTENING
            PracticeMode.ACTIVE_RECALL -> PracticeMode.ACTIVE_RECALL
            PracticeMode.SPEAKING -> PracticeMode.SPEAKING
            else -> PracticeMode.FLASHCARD
        }
    }

    fun buildClozeQuestion(
        entry: VocabEntryEntity,
        pool: List<VocabEntryEntity>,
        seed: Int = entry.id.toInt()
    ): ClozeQuestion? {
        val exampleList = entry.examples()
        if (exampleList.isEmpty()) return null

        val rng = Random(seed * 31 + entry.term.hashCode())
        val maskableExamples = exampleList.mapNotNull { ex ->
            val sentence = ex.sentence.trim()
            if (sentence.isBlank()) return@mapNotNull null
            val ranges = findHighlightRanges(sentence, entry.term)
            if (ranges.isNotEmpty()) {
                val (m, sf) = maskRanges(sentence, ranges, entry.term)
                Triple(ex, m, sf)
            } else {
                val wordRx = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(entry.term)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                val found = wordRx.findAll(sentence).toList()
                if (found.isNotEmpty()) {
                    val m = wordRx.replace(sentence, "________")
                    Triple(ex, m, found.first().value)
                } else null
            }
        }
        if (maskableExamples.isEmpty()) return null
        val preferredExamples = if (entry.term.trim().contains(' ')) {
            maskableExamples.filter { (_, _, sf) -> sf.trim().contains(' ') }.ifEmpty { maskableExamples }
        } else {
            maskableExamples
        }
        val (ex, masked, surfaceForm) = preferredExamples[Math.floorMod(seed, preferredExamples.size)]
        val sentence = ex.sentence.trim()

        val sameType = pool.filter {
            it.id != entry.id &&
                !it.term.equals(entry.term, ignoreCase = true) &&
                it.entryType == entry.entryType
        }
        val fallback = pool.filter {
            it.id != entry.id &&
                !it.term.equals(entry.term, ignoreCase = true) &&
                it.entryType != entry.entryType
        }
        val distractors = (sameType.shuffled(rng) + fallback.shuffled(rng))
            .map { it.term }
            .distinctBy { it.lowercase() }
            .take(3)

        if (distractors.size < 3) return null

        val options = (listOf(entry.term) + distractors).shuffled(rng)
        return ClozeQuestion(
            maskedSentence = masked,
            fullSentence = sentence,
            surfaceForm = surfaceForm,
            correctAnswer = entry.term,
            options = options,
            contextLabel = ex.contextLabel
        )
    }

    fun buildCollocationQuestion(
        entry: VocabEntryEntity,
        pool: List<VocabEntryEntity>,
        seed: Int = entry.id.toInt()
    ): CollocationQuestion? {
        val ownCollocs = entry.collocations().map { it.trim() }.filter { it.isNotBlank() }
        if (ownCollocs.isEmpty()) return null

        val rng = Random(seed * 37 + entry.term.hashCode())
        val correct = ownCollocs[Math.floorMod(seed, ownCollocs.size)]
        val termLower = entry.term.trim().lowercase()

        fun primaryPos(rawPos: String): String {
            val p = rawPos.trim().lowercase()
            return when {
                p.startsWith("noun") || p == "n" -> "noun"
                p.startsWith("verb") || p == "v" -> "verb"
                p.startsWith("adj") -> "adj"
                p.startsWith("adv") -> "adv"
                else -> p.substringBefore(' ').substringBefore('/')
            }
        }

        fun fixIndefiniteArticle(phrase: String): String {
            return articleRx.replace(phrase) { m ->
                val art = m.groupValues[1]
                val next = m.groupValues[2]
                val low = next.lowercase()
                // Skip capital single-letter variable placeholders like "between A and B"
                if (art == "A" && low in setOf("and", "or", "to", "vs")) return@replace m.value
                val consonantSoundExceptions = listOf("uni", "use", "usu", "eur", "eu", "ubi")
                val uniVowelExemptions = listOf("unin", "unim", "unid")
                val vowelSoundExceptions = listOf("honest", "hour", "heir", "herb", "honor", "honour")
                val needsAn = when {
                    vowelSoundExceptions.any { low.startsWith(it) } -> true
                    low == "one" || low.startsWith("one-") || low == "once" -> false
                    uniVowelExemptions.any { low.startsWith(it) } -> true
                    consonantSoundExceptions.any { low.startsWith(it) } -> false
                    else -> low.first() in setOf('a', 'e', 'i', 'o', 'u')
                }
                val fixedArt = if (art[0].isUpperCase()) {
                    if (needsAn) "An" else "A"
                } else {
                    if (needsAn) "an" else "a"
                }
                "$fixedArt $next"
            }
        }

        val targetPos = primaryPos(entry.partOfSpeech)
        val isSingleWord = entry.entryType == com.engapp.lexiflow.data.local.EntryType.WORD
        val isPhrasal = entry.entryType == com.engapp.lexiflow.data.local.EntryType.PHRASAL_VERB
        val entryWordCount = entry.term.trim().split(whitespaceSplitRx).size

        // Detect actual surface form of entry.term inside correct (handles inflected collocations like "curbing inflation")
        val targetSurface = findHighlightRanges(correct, entry.term)
            .firstOrNull()
            ?.let { r -> correct.substring(r) }
            ?: entry.term.trim()

        // Prefer swapped-partner distractors for WORD (matching POS) and PHRASAL_VERB (matching word count), max 1 per source entry
        val partnerCandidates = if (isSingleWord || isPhrasal) {
            val eligiblePool = pool
                .filter {
                    it.id != entry.id &&
                        it.entryType == entry.entryType &&
                        (!isSingleWord || primaryPos(it.partOfSpeech) == targetPos) &&
                        (!isPhrasal || it.term.trim().split(whitespaceSplitRx).size == entryWordCount)
                }
            // Shuffle index list only when small or sample lazily
            val sampledPool = if (eligiblePool.size <= 160) eligiblePool.shuffled(rng) else {
                val chosen = HashSet<Int>(minOf(eligiblePool.size, 160))
                val out = ArrayList<VocabEntryEntity>(160)
                while (out.size < 160 && chosen.size < eligiblePool.size) {
                    val idx = rng.nextInt(eligiblePool.size)
                    if (chosen.add(idx)) out.add(eligiblePool[idx])
                }
                out
            }
            sampledPool
                .asSequence()
                .mapNotNull { other ->
                    val otherLow = other.term.trim().lowercase()
                    if (otherLow.length < 3) return@mapNotNull null
                    other.collocations().firstNotNullOfOrNull { c ->
                        val trimmed = c.trim()
                        if (trimmed.isBlank() || trimmed.lowercase().contains(termLower)) return@firstNotNullOfOrNull null
                        val range = findHighlightRanges(trimmed, other.term).firstOrNull()
                            ?: return@firstNotNullOfOrNull null
                        val replacement = if (range.first == 0 && trimmed[0].isUpperCase()) {
                            targetSurface.replaceFirstChar { it.uppercaseChar() }
                        } else {
                            targetSurface.replaceFirstChar { it.lowercaseChar() }
                        }
                        val swapped = fixIndefiniteArticle(trimmed.replaceRange(range, replacement))
                        if (swapped.equals(correct, ignoreCase = true) || ownCollocs.any { it.equals(swapped, ignoreCase = true) }) {
                            null
                        } else {
                            swapped
                        }
                    }
                }
                .distinctBy { it.lowercase() }
                .take(3)
                .toList()
        } else {
            emptyList()
        }

        // Do not fall back to unswapped collocations from other terms (would leak the answer visually)
        val distractors = partnerCandidates.take(3)
        if (distractors.size < 3) return null

        return CollocationQuestion(
            correctCollocation = correct,
            options = (listOf(correct) + distractors).shuffled(rng)
        )
    }

    fun buildActiveRecallPrompt(
        entry: VocabEntryEntity,
        seed: Int = entry.id.toInt()
    ): ActiveRecallPrompt {
        val exampleList = entry.examples().filter { it.sentence.isNotBlank() }
        var maskedSentence: String? = null
        var fullSentence: String? = null
        var surfaceForm: String? = null
        var contextLabel: String? = null

        if (exampleList.isNotEmpty()) {
            val maskable = exampleList.mapNotNull { ex ->
                val sentence = ex.sentence.trim()
                val ranges = findHighlightRanges(sentence, entry.term)
                if (ranges.isNotEmpty()) {
                    val (m, sf) = maskRanges(sentence, ranges, entry.term)
                    Triple(ex, m, sf)
                } else {
                    val wordRx = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(entry.term)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                    val found = wordRx.findAll(sentence).toList()
                    if (found.isNotEmpty()) {
                        Triple(ex, wordRx.replace(sentence, "________"), found.first().value)
                    } else null
                }
            }
            if (maskable.isNotEmpty()) {
                val preferred = if (entry.term.trim().contains(' ')) {
                    maskable.filter { (_, _, sf) -> sf.trim().contains(' ') }.ifEmpty { maskable }
                } else {
                    maskable
                }
                val (ex, m, sf) = preferred[Math.floorMod(seed, preferred.size)]
                surfaceForm = sf
                maskedSentence = m
                fullSentence = ex.sentence.trim()
                contextLabel = ex.contextLabel
            }
        }

        val words = entry.term.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val mask = words.joinToString("  ") { w ->
            if (w.length <= 1) w
            else w.first() + " " + List(w.length - 1) { "_" }.joinToString(" ")
        }
        val letterMaskHint = if (words.size == 1 && words[0].length > 1) {
            "$mask (${words[0].length})"
        } else {
            mask
        }

        return ActiveRecallPrompt(
            polishCue = entry.translationPl.ifBlank { entry.definitionEn },
            maskedSentence = maskedSentence,
            fullSentence = fullSentence,
            surfaceForm = surfaceForm,
            contextLabel = contextLabel,
            expectedTerm = entry.term,
            letterMaskHint = letterMaskHint
        )
    }

    fun checkActiveRecallAnswer(
        input: String,
        expected: String,
        surfaceForm: String? = null
    ): Boolean {
        if (checkSpellingAnswer(input, expected)) return true
        if (surfaceForm.isNullOrBlank()) return false
        val strippedExpected = expected.trim()
            .replace('’', '\'')
            .replace(Regex("^(a|an|the|to)\\s+", RegexOption.IGNORE_CASE), "")
        val placeholders = setOf("one's", "someone's", "someone", "something", "your", "my", "its", "yourself", "oneself")
        val minCoreWords = strippedExpected.split(Regex("[\\s-]+"))
            .count { it.isNotBlank() && it.lowercase() !in placeholders }
        val surfaceWords = surfaceForm.trim().split(Regex("[\\s-]+")).count { it.isNotBlank() }
        if (minCoreWords >= 2 && surfaceWords < minCoreWords) return false
        return checkSpellingAnswer(input, surfaceForm)
    }

    fun checkSpellingAnswer(input: String, expected: String): Boolean {
        return normalizeAnswer(input) == normalizeAnswer(expected) && normalizeAnswer(expected).isNotEmpty()
    }

    fun nextHintPrefix(currentInput: String, expected: String): String {
        val cleanExp = expected.trim()
        val currentTrim = currentInput.trim()
        var matchLen = 0
        while (matchLen < currentTrim.length &&
            matchLen < cleanExp.length &&
            currentTrim[matchLen].equals(cleanExp[matchLen], ignoreCase = true)
        ) {
            matchLen++
        }
        var nextLen = (matchLen + 1).coerceAtMost(cleanExp.length)
        // Skip over spaces so multi-word entries always reveal a visible letter on each tap
        while (nextLen < cleanExp.length && cleanExp[nextLen - 1].isWhitespace()) {
            nextLen++
        }
        return cleanExp.substring(0, nextLen)
    }

    private fun maskRanges(sentence: String, ranges: List<IntRange>, term: String): Pair<String, String> {
        val sorted = ranges.sortedBy { it.first }
        val isMultiWord = term.trim().contains(' ')
        if (isMultiWord) {
            val wordCount = term.trim().split(Regex("\\s+")).size
            // Preserve direct object for 2-word separable phrasal verbs BEFORE merging nearby spans
            if (wordCount == 2 && sorted.size == 2 && sorted[1].first - sorted[0].last > 2 && sorted[1].first - sorted[0].last <= 48) {
                val p0 = sentence.substring(sorted[0].first.coerceIn(0, sentence.length), (sorted[0].last + 1).coerceIn(0, sentence.length))
                val p1 = sentence.substring(sorted[1].first.coerceIn(0, sentence.length), (sorted[1].last + 1).coerceIn(0, sentence.length))
                if (!p0.contains(' ') && !p1.contains(' ')) {
                    val sb = StringBuilder(sentence)
                    for (r in sorted.asReversed()) {
                        val s = r.first.coerceIn(0, sb.length)
                        val e = (r.last + 1).coerceIn(s, sb.length)
                        sb.replace(s, e, "________")
                    }
                    return sb.toString() to "$p0 $p1"
                }
            }
            // Preserve direct object for 3-5-word separable idioms (e.g. "nip <obj> in the bud")
            if (wordCount >= 3 && sorted.size >= 2) {
                val tightClusters = mutableListOf<IntRange>()
                for (r in sorted) {
                    val prev = tightClusters.lastOrNull()
                    if (prev != null && r.first - prev.last <= 2) {
                        tightClusters[tightClusters.lastIndex] = prev.first..maxOf(prev.last, r.last)
                    } else {
                        tightClusters.add(r)
                    }
                }
                if (tightClusters.size == 2 && tightClusters[1].first - tightClusters[0].last in 3..45) {
                    val gapText = sentence.substring(
                        (tightClusters[0].last + 1).coerceIn(0, sentence.length),
                        tightClusters[1].first.coerceIn(0, sentence.length)
                    ).trim()
                    val nonObjectGap = setOf(
                        "a", "an", "the", "my", "your", "his", "her", "its", "our", "their", "one's", "someone's"
                    )
                    if (gapText.lowercase().replace('’', '\'') !in nonObjectGap) {
                        val s0 = sentence.substring(tightClusters[0].first.coerceIn(0, sentence.length), (tightClusters[0].last + 1).coerceIn(0, sentence.length))
                        val s1 = sentence.substring(tightClusters[1].first.coerceIn(0, sentence.length), (tightClusters[1].last + 1).coerceIn(0, sentence.length))
                        val sb = StringBuilder(sentence)
                        for (r in tightClusters.asReversed()) {
                            val s = r.first.coerceIn(0, sb.length)
                            val e = (r.last + 1).coerceIn(s, sb.length)
                            sb.replace(s, e, "________")
                        }
                        return sb.toString() to "$s0 $s1"
                    }
                }
            }
            // Merge adjacent tokens of a single multi-word idiom into one clean span
            val merged = mutableListOf<IntRange>()
            for (r in sorted) {
                val prev = merged.lastOrNull()
                if (prev != null && r.first - prev.last <= 45) {
                    merged[merged.lastIndex] = prev.first..maxOf(prev.last, r.last)
                } else {
                    merged.add(r)
                }
            }
            val surfaceForm = sentence.substring(merged.first().first.coerceIn(0, sentence.length), (merged.first().last + 1).coerceIn(0, sentence.length))
            val sb = StringBuilder(sentence)
            for (r in merged.asReversed()) {
                val s = r.first.coerceIn(0, sb.length)
                val e = (r.last + 1).coerceIn(s, sb.length)
                sb.replace(s, e, "________")
            }
            return sb.toString() to surfaceForm
        }
        // For single-word terms, mask EVERY occurrence individually without deleting text between them
        val surfaceForm = sentence.substring(sorted.first().first.coerceIn(0, sentence.length), (sorted.first().last + 1).coerceIn(0, sentence.length))
        val sb = StringBuilder(sentence)
        for (r in sorted.asReversed()) {
            val s = r.first.coerceIn(0, sb.length)
            val e = (r.last + 1).coerceIn(s, sb.length)
            sb.replace(s, e, "________")
        }
        return sb.toString() to surfaceForm
    }

    private fun normalizeAnswer(raw: String): String {
        val folded = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
        return folded.trim()
            .lowercase()
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace('-', ' ')
            .replace(Regex("[^a-z0-9'\\s]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
