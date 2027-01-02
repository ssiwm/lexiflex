package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.data.local.TrackWordCrossRef
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.hasUniqueArt
import com.engapp.lexiflow.data.local.synonyms
import com.engapp.lexiflow.ui.components.findHighlightRanges
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlin.random.Random

enum class QuizMode(
    val key: String,
    val title: String,
    val subtitlePl: String,
    val defaultQuestions: Int,
    val isTimed: Boolean = false,
    val titleEn: String = title,
    val subtitleEn: String = subtitlePl
) {
    BLITZ_60S("BLITZ_60S", "60s Blitz", "Szybkie EN ↔ PL na czas z combo", 30, isTimed = true, "60s Blitz", "Rapid EN ↔ PL with streak combo"),
    VISUAL_3D("VISUAL_3D", "Zgadnij z grafiki 3D", "Rozpoznaj hasło po ilustracji 1:1 3D", 10, false, "Guess from 3D Art", "Identify the term from its 1:1 3D scene"),
    MATCH_PAIRS("MATCH_PAIRS", "Dopasuj pary", "Połącz 3 rundy po 5 par EN ↔ PL", 15, false, "Match Pairs", "Connect 3 rounds of 5 EN ↔ PL pairs"),
    SYNONYMS_REGISTER("SYNONYMS_REGISTER", "Synonimy i rejestr", "Precyzyjne synonimy C2 i rejestr", 10, false, "Synonyms & Register", "Precise C2 synonyms & register"),
    CPE_USE_OF_ENGLISH("CPE_USE_OF_ENGLISH", "Mini-test CPE", "Luki Cloze i naturalne kolokacje C1–C2", 10, false, "CPE Mini-Test", "Cloze gaps & natural C1–C2 collocations"),
    UPGRADE_B2_C2("UPGRADE_B2_C2", "Upgrade B2 → C2", "Podnieś proste zdanie B2 na precyzyjne C2", 10, false, "Upgrade B2 → C2", "Elevate plain B2 wording to crisp C2"),
    DAILY_CHALLENGE("DAILY_CHALLENGE", "Wyzwanie Dnia", "5 mieszanych pytań w 90 s • bonus +50 pkt", 5, isTimed = true, "Daily Challenge", "5 mixed questions in 90s • +50 pt bonus");

    fun title(lang: AppLang): String = lang.pick(title, titleEn)
    fun subtitle(lang: AppLang): String = lang.pick(subtitlePl, subtitleEn)

    fun title(lang: AppLang, band: LevelBand): String = when (this) {
        UPGRADE_B2_C2 -> when (band) {
            LevelBand.B1_B2 -> lang.pick("Upgrade A2 → B2", "Upgrade A2 → B2")
            LevelBand.ALL -> lang.pick("Upgrade A2 → C2", "Upgrade A2 → C2")
            LevelBand.C1_C2 -> title(lang)
        }
        CPE_USE_OF_ENGLISH -> when (band) {
            LevelBand.B1_B2 -> lang.pick("Mini-test B2", "B2 Mini-Test")
            LevelBand.ALL -> lang.pick("Mini-test B2–C2", "B2–C2 Mini-Test")
            LevelBand.C1_C2 -> title(lang)
        }
        else -> title(lang)
    }

    fun subtitle(lang: AppLang, band: LevelBand): String = when (this) {
        UPGRADE_B2_C2 -> when (band) {
            LevelBand.B1_B2 -> lang.pick("Podnieś proste zdanie A2 na naturalne B1–B2", "Elevate plain A2 wording to natural B1–B2")
            LevelBand.ALL -> lang.pick("Podnieś proste wyrażenie na wyższy poziom B2–C2", "Elevate plain phrasing to stronger B2–C2")
            LevelBand.C1_C2 -> subtitle(lang)
        }
        CPE_USE_OF_ENGLISH -> when (band) {
            LevelBand.B1_B2 -> lang.pick("Luki Cloze i naturalne kolokacje B1–B2", "Cloze gaps & natural B1–B2 collocations")
            LevelBand.ALL -> lang.pick("Luki Cloze i naturalne kolokacje B1–C2", "Cloze gaps & natural B1–C2 collocations")
            LevelBand.C1_C2 -> subtitle(lang)
        }
        SYNONYMS_REGISTER -> when (band) {
            LevelBand.B1_B2 -> lang.pick("Naturalne synonimy B1–B2 i rejestr", "Natural B1–B2 synonyms & register")
            LevelBand.ALL -> lang.pick("Precyzyjne synonimy B1–C2 i rejestr", "Precise B1–C2 synonyms & register")
            LevelBand.C1_C2 -> subtitle(lang)
        }
        else -> subtitle(lang)
    }
}

enum class QuizScope(val key: String, val label: String, val labelEn: String = label) {
    ALL("ALL", "Wszystkie", "All"),
    TO_LEARN("TO_LEARN", "W nauce", "Learning"),
    PRIORITY_TRACKS("PRIORITY_TRACKS", "Priorytety", "Priority"),
    B1_ONLY("B1_ONLY", "Poziom B1", "Level B1"),
    B2_ONLY("B2_ONLY", "Poziom B2", "Level B2"),
    C1_ONLY("C1_ONLY", "Poziom C1", "Level C1"),
    C2_ONLY("C2_ONLY", "Poziom C2", "Level C2"),
    UNIQUE_ART("UNIQUE_ART", "Unikalne 3D", "Unique 3D");

    fun label(lang: AppLang): String = lang.pick(label, labelEn)

    fun visibleFor(band: LevelBand): Boolean = when (this) {
        B1_ONLY, B2_ONLY -> band != LevelBand.C1_C2
        C1_ONLY, C2_ONLY -> band != LevelBand.B1_B2
        else -> true
    }

    companion object {
        fun forBand(band: LevelBand): List<QuizScope> = entries.filter { it.visibleFor(band) }
    }
}

data class ArenaMcqQuestion(
    val entry: VocabEntryEntity,
    val badge: String,
    val promptTitle: String,
    val promptSubtitle: String,
    val showImage: Boolean,
    val speakText: String?,
    val options: List<String>,
    val correctOption: String,
    val explanationPl: String
)

data class MatchPairItem(
    val wordId: Long,
    val term: String,
    val translationPl: String,
    val phoneticUk: String,
    val phoneticUs: String = ""
)

data class MatchPairsRound(
    val roundNumber: Int,
    val pairs: List<MatchPairItem>,
    val shuffledTerms: List<MatchPairItem>,
    val shuffledTranslations: List<MatchPairItem>
)

object QuizArenaEngine {

    private val METAPHOR_STOPWORDS = setOf(
        "a", "an", "the", "to", "of", "in", "on", "at", "by", "for", "up", "it",
        "out", "off", "from", "into", "over", "down", "with", "under", "about",
        "around", "through", "across", "back", "away", "as", "all", "and", "or",
        "is", "be", "not", "your", "my", "its", "his", "her", "our", "their",
        "one's", "someone's", "someone", "something", "yourself", "oneself"
    )
    private val TOKEN_SPLIT_REGEX = Regex("[\\s-]+")

    fun filterPool(
        allEntries: List<VocabEntryEntity>,
        scope: QuizScope,
        focusTrackIds: List<String> = emptyList(),
        crossRefs: List<TrackWordCrossRef> = emptyList()
    ): List<VocabEntryEntity> {
        if (allEntries.isEmpty()) return emptyList()
        val filtered = when (scope) {
            QuizScope.ALL -> allEntries
            QuizScope.TO_LEARN -> allEntries.filter { it.knowledgeState == com.engapp.lexiflow.data.local.KnowledgeState.TO_LEARN }
            QuizScope.PRIORITY_TRACKS -> {
                val trackSet = focusTrackIds.toSet()
                if (trackSet.isEmpty()) emptyList()
                else {
                    val wordIds = crossRefs.filter { it.trackId in trackSet }.map { it.wordId }.toSet()
                    allEntries.filter { it.id in wordIds }
                }
            }
            QuizScope.B1_ONLY -> allEntries.filter { it.cefrLevel.contains("B1", ignoreCase = true) }
            QuizScope.B2_ONLY -> allEntries.filter { it.cefrLevel.contains("B2", ignoreCase = true) }
            QuizScope.C1_ONLY -> allEntries.filter { it.cefrLevel.contains("C1", ignoreCase = true) }
            QuizScope.C2_ONLY -> allEntries.filter { it.cefrLevel.contains("C2", ignoreCase = true) }
            QuizScope.UNIQUE_ART -> allEntries.filter { it.hasUniqueArt() }
        }
        return if (filtered.size >= 4) filtered else allEntries
    }

    fun buildMcqQuestions(
        mode: QuizMode,
        pool: List<VocabEntryEntity>,
        allEntries: List<VocabEntryEntity>,
        count: Int = mode.defaultQuestions,
        seed: Int = 42,
        lang: AppLang = AppLang.PL,
        accent: String = "UK"
    ): List<ArenaMcqQuestion> {
        val safeAll = if (allEntries.size >= 4) allEntries else pool
        if (safeAll.size < 4 || count <= 0) return emptyList()

        val rng = Random(seed)
        val distractorSource = (pool + safeAll).distinctBy { it.id }

        val baseCandidates = when (mode) {
            QuizMode.VISUAL_3D -> {
                val poolUnique = pool.filter { it.hasUniqueArt() }.shuffled(rng)
                val poolRest = pool.filterNot { it.hasUniqueArt() }.shuffled(rng)
                val fallback = if (pool.size < count) {
                    (safeAll.filter { it.hasUniqueArt() }.shuffled(rng) + safeAll.shuffled(rng))
                } else emptyList()
                (poolUnique + poolRest + fallback).distinctBy { it.id }
            }
            QuizMode.SYNONYMS_REGISTER -> {
                val shuffledPool = pool.shuffled(rng)
                val poolSyn = shuffledPool.asSequence().filter { it.synonyms().isNotEmpty() }.take(count).toList()
                val synIds = poolSyn.map { it.id }.toSet()
                val poolRest = if (poolSyn.size < count) shuffledPool.filter { it.id !in synIds } else emptyList()
                val fallback = if (pool.size < count) {
                    val poolIds = pool.mapTo(HashSet()) { it.id }
                    val shuffledAll = safeAll.filter { it.id !in poolIds }.shuffled(rng)
                    val need = count - pool.size
                    val allSyn = shuffledAll.asSequence().filter { it.synonyms().isNotEmpty() }.take(need).toList()
                    val allSynIds = allSyn.mapTo(HashSet()) { it.id }
                    allSyn + shuffledAll.asSequence().filter { it.id !in allSynIds }.take(need).toList()
                } else emptyList()
                (poolSyn + poolRest + fallback).distinctBy { it.id }
            }
            QuizMode.UPGRADE_B2_C2 -> {
                val allCatalogTerms = safeAll.map { it.term.trim().lowercase() }.toSet()
                val poolWithContrast = pool.shuffled(rng).asSequence()
                    .filter { extractNuanceB2Phrase(it, allCatalogTerms) != null && hasMaskableExample(it) }
                    .take(count)
                    .toList()
                val contrastIds = poolWithContrast.map { it.id }.toSet()
                val poolWithSynAndEx = if (poolWithContrast.size < count) {
                    pool.shuffled(rng).asSequence()
                        .filter { it.id !in contrastIds && it.synonyms().isNotEmpty() && hasMaskableExample(it) }
                        .take(count - poolWithContrast.size)
                        .toList()
                } else emptyList()
                val poolRest = pool.shuffled(rng)
                val fallback = if (pool.size < count) safeAll.shuffled(rng) else emptyList()
                (poolWithContrast + poolWithSynAndEx + poolRest + fallback).distinctBy { it.id }
            }
            else -> {
                val shuffledPool = pool.shuffled(rng)
                val fallback = if (pool.size < count) safeAll.shuffled(rng) else emptyList()
                (shuffledPool + fallback).distinctBy { it.id }
            }
        }

        val selected = mutableListOf<VocabEntryEntity>()
        var cursor = 0
        while (selected.size < count && baseCandidates.isNotEmpty()) {
            selected.add(baseCandidates[cursor % baseCandidates.size])
            cursor++
        }

        val precomputedCatalogTerms = distractorSource.map { it.term.trim().lowercase() }.toSet()
        return selected.mapIndexedNotNull { idx, entry ->
            when (mode) {
                QuizMode.BLITZ_60S -> buildBlitzQuestion(entry, distractorSource, idx, rng, accent)
                QuizMode.VISUAL_3D -> buildVisual3dQuestion(entry, distractorSource, rng, lang)
                QuizMode.SYNONYMS_REGISTER -> buildSynonymQuestion(entry, distractorSource, idx, rng, lang, accent)
                QuizMode.CPE_USE_OF_ENGLISH -> buildCpeQuestion(entry, distractorSource, idx, seed + idx * 17, rng, lang, accent)
                QuizMode.UPGRADE_B2_C2 -> buildUpgradeB2C2Question(entry, distractorSource, seed + idx * 19, rng, lang, precomputedCatalogTerms, accent)
                QuizMode.DAILY_CHALLENGE -> buildBlitzQuestion(entry, distractorSource, idx, rng, accent)
                QuizMode.MATCH_PAIRS -> null
            }
        }
    }

    fun buildDailyChallengeQuestions(
        pool: List<VocabEntryEntity>,
        allEntries: List<VocabEntryEntity>,
        daySeed: Int,
        lang: AppLang = AppLang.PL,
        accent: String = "UK"
    ): List<ArenaMcqQuestion> {
        val safeAll = if (allEntries.size >= 4) allEntries else pool
        if (safeAll.size < 4) return emptyList()
        val rng = Random(daySeed * 97 + 13)
        val distractorSource = (pool + safeAll).distinctBy { it.id }

        val targetSource = if (pool.size >= 4) pool else distractorSource
        val trapPool = targetSource.shuffled(rng).asSequence().filter { it.polishTrap.isNotBlank() }.take(3).toList()
        val artPool = targetSource.shuffled(rng).asSequence().filter { it.hasUniqueArt() }.take(3).toList()
        val synPool = targetSource.shuffled(rng).asSequence().filter { it.synonyms().isNotEmpty() }.take(4).toList()
        val allCatalogTerms = safeAll.map { it.term.trim().lowercase() }.toSet()
        val upgradePool = targetSource.shuffled(rng).asSequence()
            .filter { extractNuanceB2Phrase(it, allCatalogTerms) != null && hasMaskableExample(it) }
            .take(5)
            .toList()
        val basePool = (pool.shuffled(rng) + if (pool.size < 5) safeAll.shuffled(rng) else emptyList()).distinctBy { it.id }

        val chosenIds = mutableSetOf<Long>()
        fun pickNext(primary: List<VocabEntryEntity>): VocabEntryEntity? =
            primary.firstOrNull { it.id !in chosenIds }?.also { chosenIds.add(it.id) }
                ?: basePool.firstOrNull { it.id !in chosenIds }?.also { chosenIds.add(it.id) }

        val questions = mutableListOf<ArenaMcqQuestion>()
        // 1. Polish trap / Blitz
        pickNext(trapPool)?.let { entry ->
            val q = buildBlitzQuestion(entry, distractorSource, 0, rng, accent)
            if (q != null) {
                questions.add(
                    if (entry.polishTrap.isNotBlank()) q.copy(
                        badge = lang.pick("PUŁAPKA PL • ${entry.cefrLevel}", "PL TRAP • ${entry.cefrLevel}"),
                        explanationPl = entry.polishTrap
                    ) else q
                )
            }
        }
        // 2. 3D Visual (only when unique bespoke artwork exists; otherwise substitute CPE or Blitz)
        if (artPool.isNotEmpty()) {
            pickNext(artPool)?.let { entry ->
                buildVisual3dQuestion(entry, distractorSource, rng, lang)?.let(questions::add)
            }
        } else {
            pickNext(basePool)?.let { entry ->
                (buildCpeQuestion(entry, distractorSource, 1, daySeed + 19, rng, lang, accent)
                    ?: buildBlitzQuestion(entry, distractorSource, 1, rng, accent))
                    ?.let(questions::add)
            }
        }
        // 3. CPE Cloze
        pickNext(basePool)?.let { entry ->
            buildCpeQuestion(entry, distractorSource, 0, daySeed + 31, rng, lang, accent)?.let(questions::add)
        }
        // 4. Synonym / Register
        pickNext(synPool)?.let { entry ->
            buildSynonymQuestion(entry, distractorSource, 0, rng, lang, accent)?.let(questions::add)
        }
        // 5. Upgrade B2 -> C2
        pickNext(upgradePool)?.let { entry ->
            buildUpgradeB2C2Question(entry, distractorSource, daySeed + 53, rng, lang, allCatalogTerms, accent)?.let(questions::add)
        }
        // Backfill if any slot returned null
        var safety = 0
        while (questions.size < 5 && safety < 10) {
            safety++
            val entry = pickNext(basePool) ?: break
            buildBlitzQuestion(entry, distractorSource, safety, rng, accent)?.let(questions::add)
        }
        return questions.take(5)
    }

    private fun formatPhonetic(entry: VocabEntryEntity, accent: String): String =
        if (accent.equals("US", ignoreCase = true)) entry.phoneticUs.ifBlank { entry.phoneticUk } else entry.phoneticUk

    private fun buildBlitzQuestion(
        entry: VocabEntryEntity,
        source: List<VocabEntryEntity>,
        idx: Int,
        rng: Random,
        accent: String = "UK"
    ): ArenaMcqQuestion? {
        val enToPl = idx % 2 == 0
        return if (enToPl) {
            val distractors = source
                .filter { it.id != entry.id && !it.translationPl.equals(entry.translationPl, ignoreCase = true) && it.translationPl.isNotBlank() }
                .shuffled(rng)
                .map { it.translationPl }
                .distinctBy { it.lowercase() }
                .take(3)
            if (distractors.size < 3) return null
            ArenaMcqQuestion(
                entry = entry,
                badge = "EN → PL • ${entry.cefrLevel}",
                promptTitle = entry.term,
                promptSubtitle = formatPhonetic(entry, accent).ifBlank { entry.partOfSpeech },
                showImage = false,
                speakText = entry.term,
                options = (distractors + entry.translationPl).shuffled(rng),
                correctOption = entry.translationPl,
                explanationPl = "${entry.translationPl} — ${entry.definitionEn}"
            )
        } else {
            val distractors = source
                .filter {
                    it.id != entry.id &&
                        !it.term.equals(entry.term, ignoreCase = true) &&
                        !it.translationPl.equals(entry.translationPl, ignoreCase = true)
                }
                .shuffled(rng)
                .map { it.term }
                .distinctBy { it.lowercase() }
                .take(3)
            if (distractors.size < 3) return null
            ArenaMcqQuestion(
                entry = entry,
                badge = "PL → EN • ${entry.cefrLevel}",
                promptTitle = entry.translationPl,
                promptSubtitle = "${entry.cefrLevel} • ${entry.partOfSpeech}",
                showImage = false,
                speakText = null,
                options = (distractors + entry.term).shuffled(rng),
                correctOption = entry.term,
                explanationPl = "${entry.term} (${formatPhonetic(entry, accent)}) — ${entry.definitionEn}"
            )
        }
    }

    private fun buildVisual3dQuestion(
        entry: VocabEntryEntity,
        source: List<VocabEntryEntity>,
        rng: Random,
        lang: AppLang
    ): ArenaMcqQuestion? {
        val diffSceneSameType = source.filter {
            it.id != entry.id &&
                it.entryType == entry.entryType &&
                !it.term.equals(entry.term, ignoreCase = true) &&
                it.visualScene != entry.visualScene
        }.shuffled(rng)
        val sameType = source.filter {
            it.id != entry.id &&
                it.entryType == entry.entryType &&
                !it.term.equals(entry.term, ignoreCase = true) &&
                it.visualScene == entry.visualScene
        }.shuffled(rng)
        val fallback = source.filter {
            it.id != entry.id && it.entryType != entry.entryType && !it.term.equals(entry.term, ignoreCase = true)
        }.shuffled(rng)
        val distractors = (diffSceneSameType + sameType + fallback)
            .map { it.term }
            .distinctBy { it.lowercase() }
            .take(3)
        if (distractors.size < 3) return null
        val isUnique = entry.hasUniqueArt()
        val subtitle = if (!isUnique && entry.visualMetaphor.isNotBlank()) {
            maskTargetInMetaphor(entry.visualMetaphor, entry.term)
        } else {
            "${entry.cefrLevel} • ${entry.partOfSpeech}"
        }
        return ArenaMcqQuestion(
            entry = entry,
            badge = if (isUnique) "1:1 3D ART • ${entry.cefrLevel}" else lang.pick("METAFORA • ${entry.cefrLevel}", "METAPHOR • ${entry.cefrLevel}"),
            promptTitle = if (isUnique) {
                lang.pick("Co przedstawia ta ilustracja?", "What does this illustration show?")
            } else {
                lang.pick("Które hasło opisuje ta metafora?", "Which item fits this visual metaphor?")
            },
            promptSubtitle = subtitle,
            showImage = true,
            speakText = null,
            options = (distractors + entry.term).shuffled(rng),
            correctOption = entry.term,
            explanationPl = "${entry.translationPl} — ${entry.definitionEn}"
        )
    }

    private fun buildSynonymQuestion(
        entry: VocabEntryEntity,
        source: List<VocabEntryEntity>,
        idx: Int,
        rng: Random,
        lang: AppLang,
        accent: String = "UK"
    ): ArenaMcqQuestion? {
        val termLow = entry.term.trim().lowercase()
        val ownSyns = entry.synonyms()
            .map { it.trim() }
            .filter {
                val low = it.lowercase()
                it.isNotBlank() &&
                    low != termLow &&
                    !wholeTermRegex(termLow).containsMatchIn(low) &&
                    !wholeTermRegex(low).containsMatchIn(termLow) &&
                    !sharesFiveCharStem(termLow, low)
            }
        if (ownSyns.isEmpty()) return buildBlitzQuestion(entry, source, 1, rng, accent)
        val targetSyn = ownSyns[idx % ownSyns.size]
        val forbidden = (ownSyns + entry.term).map { it.lowercase() }.toSet()

        return if (idx % 2 == 0) {
            val distractors = source
                .asSequence()
                .filter { other ->
                    other.id != entry.id &&
                        other.term.trim().lowercase() !in forbidden &&
                        other.synonyms().none { s -> s.trim().lowercase() in forbidden }
                }
                .toList()
                .shuffled(rng)
                .asSequence()
                .flatMap { it.synonyms().asSequence() }
                .map { it.trim() }
                .filter { it.isNotBlank() && it.lowercase() !in forbidden }
                .distinctBy { it.lowercase() }
                .take(3)
                .toList()
            if (distractors.size < 3) return buildBlitzQuestion(entry, source, 0, rng, accent)
            ArenaMcqQuestion(
                entry = entry,
                badge = lang.pick("SYNONIM • ${entry.registerTag}", "SYNONYM • ${entry.registerTag}"),
                promptTitle = lang.pick("Najlepszy synonim dla: „${entry.term}”", "Best synonym for: “${entry.term}”"),
                promptSubtitle = "${entry.cefrLevel} • ${entry.partOfSpeech} • ${entry.translationPl}",
                showImage = false,
                speakText = entry.term,
                options = (distractors + targetSyn).shuffled(rng),
                correctOption = targetSyn,
                explanationPl = lang.pick("Synonimy „${entry.term}”: ", "Synonyms for “${entry.term}”: ") + ownSyns.joinToString(", ")
            )
        } else {
            val distractors = source
                .filter { other ->
                    other.id != entry.id &&
                        !other.term.equals(entry.term, ignoreCase = true) &&
                        other.term.trim().lowercase() !in forbidden &&
                        other.synonyms().none { s -> s.trim().lowercase() in forbidden }
                }
                .shuffled(rng)
                .map { it.term }
                .distinctBy { it.lowercase() }
                .take(3)
            if (distractors.size < 3) return buildBlitzQuestion(entry, source, 0, rng, accent)
            ArenaMcqQuestion(
                entry = entry,
                badge = lang.pick("REJESTR • ${entry.registerTag}", "REGISTER • ${entry.registerTag}"),
                promptTitle = lang.pick(
                    "Które hasło (${entry.registerTag}) zastąpi: „$targetSyn”?",
                    "Which ${entry.registerTag} term replaces “$targetSyn”?"
                ),
                promptSubtitle = "${entry.cefrLevel} • ${entry.translationPl}",
                showImage = false,
                speakText = null,
                options = (distractors + entry.term).shuffled(rng),
                correctOption = entry.term,
                explanationPl = "${entry.term} (${entry.registerTag}) — ${entry.definitionEn}"
            )
        }
    }

    private fun buildCpeQuestion(
        entry: VocabEntryEntity,
        source: List<VocabEntryEntity>,
        idx: Int,
        seed: Int,
        rng: Random,
        lang: AppLang,
        accent: String = "UK"
    ): ArenaMcqQuestion? {
        if (idx % 2 == 0) {
            val cloze = PracticeExerciseGenerator.buildClozeQuestion(entry, source, seed)
            if (cloze != null) {
                return ArenaMcqQuestion(
                    entry = entry,
                    badge = "${if (entry.cefrLevel.contains("B", ignoreCase = true)) "B2" else "CPE"} CLOZE • ${entry.cefrLevel}",
                    promptTitle = cloze.maskedSentence,
                    promptSubtitle = "${cloze.contextLabel} • ${entry.translationPl}",
                    showImage = false,
                    speakText = null,
                    options = cloze.options,
                    correctOption = cloze.correctAnswer,
                    explanationPl = cloze.fullSentence
                )
            }
        } else {
            val colloc = PracticeExerciseGenerator.buildCollocationQuestion(entry, source, seed)
            if (colloc != null) {
                return ArenaMcqQuestion(
                    entry = entry,
                    badge = lang.pick("KOLOKACJA • ${entry.cefrLevel}", "COLLOCATION • ${entry.cefrLevel}"),
                    promptTitle = lang.pick(
                        "Wybierz naturalną kolokację dla: „${entry.term}”",
                        "Pick the natural collocation for “${entry.term}”"
                    ),
                    promptSubtitle = "${formatPhonetic(entry, accent)} • ${entry.translationPl}",
                    showImage = false,
                    speakText = entry.term,
                    options = colloc.options,
                    correctOption = colloc.correctCollocation,
                    explanationPl = lang.pick("Poprawna kolokacja: „${colloc.correctCollocation}”", "Correct collocation: “${colloc.correctCollocation}”")
                )
            }
        }
        val distractors = source
            .filter { it.id != entry.id && !it.term.equals(entry.term, ignoreCase = true) }
            .shuffled(rng)
            .map { it.term }
            .distinctBy { it.lowercase() }
            .take(3)
        if (distractors.size < 3) return null
        return ArenaMcqQuestion(
            entry = entry,
            badge = lang.pick("DEFINICJA • ${entry.cefrLevel}", "DEFINITION • ${entry.cefrLevel}"),
            promptTitle = entry.definitionEn,
            promptSubtitle = entry.translationPl,
            showImage = false,
            speakText = null,
            options = (distractors + entry.term).shuffled(rng),
            correctOption = entry.term,
            explanationPl = "${entry.term} (${formatPhonetic(entry, accent)}) — ${entry.translationPl}"
        )
    }

    private val NUANCE_B2_REGEX = Regex(
        "(?:than|replace|instead of|over)\\s+(?:[a-z]+\\s+)?(?:\u2018([^\u2019]{2,36})\u2019|'([^']+(?:'[a-z]+[^']*)*)'(?![a-z]))",
        RegexOption.IGNORE_CASE
    )

    private fun extractNuanceB2Phrase(
        entry: VocabEntryEntity,
        catalogTerms: Set<String> = emptySet()
    ): String? {
        val m = NUANCE_B2_REGEX.find(entry.nuanceNote) ?: return null
        val prefixBefore = entry.nuanceNote.substring((m.range.first - 24).coerceAtLeast(0), m.range.first).lowercase()
        val matchLead = m.value.substringBefore('\u2018').substringBefore('\'').lowercase()
        val blockedBefore = listOf("less ", "severe ", "polish ")
        val blockedLead = listOf("less ", "severe ", "american ", "british ", "formal ", "informal ", "polish ")
        if (blockedBefore.any { prefixBefore.contains(it) } || blockedLead.any { matchLead.contains(it) }) return null
        val candidate = (m.groupValues.getOrNull(1).orEmpty().ifBlank { m.groupValues.getOrNull(2).orEmpty() }).trim()
        if (candidate.contains("...") || candidate.contains("…") || candidate.contains('/')) return null
        if (candidate.any { it.isDigit() }) return null
        val words = candidate.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 3) return null
        val danglingPreps = setOf("of", "to", "for", "in", "with", "on", "at", "by")
        if (words.last().lowercase() in danglingPreps) return null
        val leadingPreps = setOf("at", "in", "on", "to", "for")
        if (entry.partOfSpeech.trim().lowercase().startsWith("noun") &&
            !entry.term.trim().contains(' ') &&
            words.first().lowercase() in leadingPreps
        ) return null
        val candLow = candidate.lowercase()
        val termLow = entry.term.trim().lowercase()
        if (candLow == termLow || wholeTermRegex(termLow).containsMatchIn(candLow) || wholeTermRegex(candLow).containsMatchIn(termLow)) return null
        if (candLow in catalogTerms) return null
        // Reject inflected/plural Greek/Latin variants sharing a >=5-char stem prefix (e.g. oxymoron -> oxymora)
        if (sharesFiveCharStem(termLow, candLow)) return null
        return candidate
    }

    private fun sharesFiveCharStem(termLow: String, candLow: String): Boolean {
        if (termLow.contains(' ') || candLow.contains(' ') || termLow.length < 6 || candLow.length < 6) {
            return false
        }
        val prefixLen = minOf(termLow.length, candLow.length, 5)
        return termLow.substring(0, prefixLen) == candLow.substring(0, prefixLen)
    }

    private fun wholeTermRegex(term: String): Regex =
        Regex("(?<![\\p{L}\\p{N}])${Regex.escape(term.trim())}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)

    private fun hasMaskableExample(entry: VocabEntryEntity): Boolean {
        val termRx = wholeTermRegex(entry.term)
        return entry.examples().any { ex ->
            ex.sentence.isNotBlank() &&
                (findHighlightRanges(ex.sentence, entry.term).isNotEmpty() || termRx.containsMatchIn(ex.sentence))
        }
    }

    fun extractSimpleB2Phrase(
        entry: VocabEntryEntity,
        catalogTerms: Set<String> = emptySet()
    ): String? {
        extractNuanceB2Phrase(entry, catalogTerms)?.let { return it }
        val termLow = entry.term.trim().lowercase()
        val validSyns = entry.synonyms()
            .map { it.trim() }
            .filter {
                val low = it.lowercase()
                it.isNotBlank() &&
                    low != termLow &&
                    !wholeTermRegex(termLow).containsMatchIn(low) &&
                    !wholeTermRegex(low).containsMatchIn(termLow) &&
                    !sharesFiveCharStem(termLow, low)
            }
        return validSyns.filter { it.lowercase() !in catalogTerms }.minByOrNull { it.length }
            ?: validSyns.minByOrNull { it.length }
    }

    internal fun maskTargetInMetaphor(metaphor: String, term: String): String {
        val cleanTerm = term.trim()
        if (metaphor.isBlank() || cleanTerm.isBlank()) return metaphor
        val isMultiWord = cleanTerm.contains(' ')
        var masked = metaphor
        val exactRx = wholeTermRegex(cleanTerm)
        if (exactRx.containsMatchIn(masked)) {
            masked = exactRx.replace(masked, "________")
        } else if (!isMultiWord) {
            val ranges = findHighlightRanges(masked, cleanTerm)
            for (r in ranges.sortedByDescending { it.first }) {
                val s = r.first.coerceIn(0, masked.length)
                val e = (r.last + 1).coerceIn(s, masked.length)
                if (e > s) masked = masked.substring(0, s) + "________" + masked.substring(e)
            }
        } else {
            // For multi-word terms, never blank lone prepositions/stopwords (e.g. "on" in "on purpose")
            val contentRanges = findHighlightRanges(masked, cleanTerm).filter { r ->
                val s = r.first.coerceIn(0, masked.length)
                val e = (r.last + 1).coerceIn(s, masked.length)
                val matchedText = masked.substring(s, e).trim().lowercase().replace('’', '\'')
                matchedText.length >= 3 && matchedText !in METAPHOR_STOPWORDS
            }
            if (contentRanges.isNotEmpty()) {
                for (r in contentRanges.sortedByDescending { it.first }) {
                    val s = r.first.coerceIn(0, masked.length)
                    val e = (r.last + 1).coerceIn(s, masked.length)
                    if (e > s) masked = masked.substring(0, s) + "________" + masked.substring(e)
                }
            }
            // Also mask any verbatim distinctive (>=4 chars, non-stopword) idiom tokens (matching straight or curly apostrophes)
            val distinctiveTokens = cleanTerm.lowercase().replace('’', '\'')
                .split(TOKEN_SPLIT_REGEX)
                .filter { it.length >= 4 && it !in METAPHOR_STOPWORDS }
                .distinct()
            for (tok in distinctiveTokens) {
                val rx = if (tok.contains('\'')) {
                    val escaped = tok.split('\'').joinToString("['’]") { Regex.escape(it) }
                    Regex("(?i)(?<![A-Za-z])$escaped(?![A-Za-z])")
                } else {
                    wholeTermRegex(tok)
                }
                if (rx.containsMatchIn(masked)) {
                    masked = rx.replace(masked, "________")
                }
            }
        }
        return masked
    }

    private fun buildUpgradeB2C2Question(
        entry: VocabEntryEntity,
        source: List<VocabEntryEntity>,
        seed: Int,
        rng: Random,
        lang: AppLang,
        precomputedCatalogTerms: Set<String>? = null,
        accent: String = "UK"
    ): ArenaMcqQuestion? {
        val allCatalogTerms = precomputedCatalogTerms ?: source
            .map { it.term.trim().lowercase() }
            .toSet()
        val simpleB2 = extractSimpleB2Phrase(entry, allCatalogTerms)
        val placeholderToken = simpleB2?.let { "[ $it ]" } ?: "________"
        val termRx = wholeTermRegex(entry.term)
        val maskableExamples = entry.examples().filter { ex ->
            ex.sentence.isNotBlank() &&
                (findHighlightRanges(ex.sentence, entry.term).isNotEmpty() || termRx.containsMatchIn(ex.sentence))
        }

        val promptTitle = if (maskableExamples.isNotEmpty()) {
            val ex = maskableExamples[Math.floorMod(seed, maskableExamples.size)]
            val sentence = ex.sentence.trim()
            val ranges = findHighlightRanges(sentence, entry.term)
            if (ranges.isNotEmpty()) {
                val sorted = ranges.sortedBy { it.first }
                if (!entry.term.trim().contains(' ')) {
                    // Single-word term: replace every matched occurrence individually from right to left
                    var masked = sentence
                    for (r in sorted.asReversed()) {
                        val s = r.first.coerceIn(0, masked.length)
                        val e = (r.last + 1).coerceIn(s, masked.length)
                        if (e > s) {
                            masked = masked.substring(0, s) + placeholderToken + masked.substring(e)
                        }
                    }
                    masked
                } else if (entry.entryType == com.engapp.lexiflow.data.local.EntryType.PHRASAL_VERB &&
                    sorted.size == 2 &&
                    sorted[1].first - sorted[0].last > 2
                ) {
                    val r0 = sorted[0]
                    val r1 = sorted[1]
                    val middle = sentence.substring((r0.last + 1).coerceAtMost(sentence.length), r1.first.coerceAtLeast(r0.last + 1)).trim()
                    val tail = sentence.substring((r1.last + 1).coerceAtMost(sentence.length))
                    val prefix = sentence.substring(0, r0.first.coerceIn(0, sentence.length))
                    val nonObjectMiddles = setOf(
                        "right", "straight", "round", "around", "back", "well", "fast", "hard",
                        "down", "up", "out", "in", "off", "on", "through", "away", "over"
                    )
                    val canReorder = simpleB2 != null &&
                        !simpleB2.contains(' ') &&
                        !middle.endsWith("ly", ignoreCase = true) &&
                        middle.lowercase() !in nonObjectMiddles
                    when {
                        middle.isNotEmpty() && middle.length <= 36 && canReorder ->
                            "$prefix$placeholderToken $middle$tail"
                        middle.isNotEmpty() && middle.length <= 36 ->
                            "${prefix}________ $middle ________$tail"
                        else -> {
                            val start = r0.first.coerceIn(0, sentence.length)
                            val end = (r1.last + 1).coerceIn(start, sentence.length)
                            sentence.substring(0, start) + placeholderToken + sentence.substring(end)
                        }
                    }
                } else if (entry.entryType == com.engapp.lexiflow.data.local.EntryType.IDIOM && sorted.size >= 2) {
                    val tightClusters = mutableListOf<IntRange>()
                    for (r in sorted) {
                        val prev = tightClusters.lastOrNull()
                        if (prev != null && r.first - prev.last <= 2) {
                            tightClusters[tightClusters.lastIndex] = prev.first..maxOf(prev.last, r.last)
                        } else {
                            tightClusters.add(r)
                        }
                    }
                    val nonObjectGap = setOf(
                        "a", "an", "the", "my", "your", "his", "her", "its", "our", "their", "one's", "someone's"
                    )
                    val c0 = tightClusters.firstOrNull()
                    val c1 = tightClusters.getOrNull(1)
                    val middle = if (tightClusters.size == 2 && c0 != null && c1 != null && c1.first - c0.last in 3..45) {
                        sentence.substring((c0.last + 1).coerceAtMost(sentence.length), c1.first.coerceAtLeast(c0.last + 1)).trim()
                    } else ""
                    if (c0 != null && c1 != null && middle.isNotEmpty() && middle.lowercase().replace('’', '\'') !in nonObjectGap) {
                        val prefix = sentence.substring(0, c0.first.coerceIn(0, sentence.length))
                        val tail = sentence.substring((c1.last + 1).coerceAtMost(sentence.length))
                        "${prefix}________ $middle ________$tail"
                    } else {
                        val first = sorted.first()
                        val last = sorted.filter { it.first - first.last <= 48 }.maxByOrNull { it.last } ?: first
                        val start = first.first.coerceIn(0, sentence.length)
                        val end = (last.last + 1).coerceIn(start, sentence.length)
                        sentence.substring(0, start) + placeholderToken + sentence.substring(end)
                    }
                } else {
                    val first = sorted.first()
                    val last = sorted.filter { it.first - first.last <= 48 }.maxByOrNull { it.last } ?: first
                    val start = first.first.coerceIn(0, sentence.length)
                    val end = (last.last + 1).coerceIn(start, sentence.length)
                    sentence.substring(0, start) + placeholderToken + sentence.substring(end)
                }
            } else {
                val match = termRx.find(sentence)
                if (match != null) {
                    sentence.substring(0, match.range.first) + placeholderToken + sentence.substring(match.range.last + 1)
                } else {
                    if (simpleB2 != null) {
                        lang.pick(
                            "Zamień potoczne „$simpleB2” na precyzyjne ${entry.cefrLevel} (${entry.registerTag}):",
                            "Upgrade plain “$simpleB2” to crisp ${entry.cefrLevel} (${entry.registerTag}):"
                        )
                    } else {
                        lang.pick(
                            "Wybierz precyzyjne wyrażenie ${entry.cefrLevel} (${entry.registerTag}):",
                            "Pick the crisp ${entry.cefrLevel} expression (${entry.registerTag}):"
                        )
                    }
                }
            }
        } else {
            if (simpleB2 != null) {
                lang.pick(
                    "Zamień potoczne „$simpleB2” na precyzyjne ${entry.cefrLevel} (${entry.registerTag}):",
                    "Upgrade plain “$simpleB2” to crisp ${entry.cefrLevel} (${entry.registerTag}):"
                )
            } else {
                lang.pick(
                    "Wybierz precyzyjne wyrażenie ${entry.cefrLevel} (${entry.registerTag}):",
                    "Pick the crisp ${entry.cefrLevel} expression (${entry.registerTag}):"
                )
            }
        }

        val forbiddenSyns = (entry.synonyms() + listOfNotNull(entry.term, simpleB2)).map { it.trim().lowercase() }.toSet()
        fun isAllowedDistractor(other: VocabEntryEntity): Boolean =
            other.id != entry.id &&
                other.term.trim().lowercase() !in forbiddenSyns &&
                other.synonyms().none { s -> s.trim().lowercase() in forbiddenSyns }
        val sameTypeAndPos = source.filter {
            isAllowedDistractor(it) &&
                it.entryType == entry.entryType &&
                it.partOfSpeech.equals(entry.partOfSpeech, ignoreCase = true)
        }.shuffled(rng)
        val sameType = if (sameTypeAndPos.size >= 3) emptyList() else source.filter {
            isAllowedDistractor(it) &&
                it.entryType == entry.entryType &&
                !it.partOfSpeech.equals(entry.partOfSpeech, ignoreCase = true)
        }.shuffled(rng)
        val fallback = if (sameTypeAndPos.size + sameType.size >= 3) emptyList() else source.filter {
            isAllowedDistractor(it) &&
                it.entryType != entry.entryType
        }.shuffled(rng)
        val distractors = (sameTypeAndPos + sameType + fallback)
            .map { it.term }
            .distinctBy { it.lowercase() }
            .take(3)
        if (distractors.size < 3) return null

        val subtitle = if (simpleB2 != null) {
            lang.pick(
                "Podnieś „$simpleB2” → ${entry.cefrLevel} • ${entry.translationPl}",
                "Upgrade “$simpleB2” → ${entry.cefrLevel} • ${entry.partOfSpeech}"
            )
        } else {
            lang.pick(
                "${entry.cefrLevel} • ${entry.partOfSpeech} • ${entry.translationPl}",
                "${entry.cefrLevel} • ${entry.partOfSpeech}"
            )
        }

        val upgradeBadge = if (entry.cefrLevel.contains("B", ignoreCase = true)) {
            "A2 → ${entry.cefrLevel} • ${entry.registerTag}"
        } else {
            "B2 → ${entry.cefrLevel.ifBlank { "C2" }} • ${entry.registerTag}"
        }

        return ArenaMcqQuestion(
            entry = entry,
            badge = upgradeBadge,
            promptTitle = promptTitle,
            promptSubtitle = subtitle,
            showImage = false,
            speakText = null,
            options = (distractors + entry.term).shuffled(rng),
            correctOption = entry.term,
            explanationPl = if (entry.nuanceNote.isNotBlank()) {
                "${entry.term} (${formatPhonetic(entry, accent)}) — ${entry.nuanceNote}"
            } else {
                "${entry.term} (${formatPhonetic(entry, accent)}) — ${entry.definitionEn}"
            }
        )
    }

    fun buildMatchPairsRounds(
        pool: List<VocabEntryEntity>,
        allEntries: List<VocabEntryEntity>,
        rounds: Int = 3,
        pairsPerRound: Int = 5,
        seed: Int = 42
    ): List<MatchPairsRound> {
        if (rounds <= 0 || pairsPerRound < 2) return emptyList()
        val rng = Random(seed)
        val need = rounds * pairsPerRound
        val candidates = (pool.shuffled(rng) + allEntries.shuffled(rng))
            .distinctBy { it.id }
            .filter { it.term.isNotBlank() && it.translationPl.isNotBlank() }

        val picked = mutableListOf<MatchPairItem>()
        val seenTerms = mutableSetOf<String>()
        val seenPl = mutableSetOf<String>()
        for (e in candidates) {
            val tLow = e.term.trim().lowercase()
            val plLow = e.translationPl.trim().lowercase()
            if (tLow !in seenTerms && plLow !in seenPl) {
                seenTerms.add(tLow)
                seenPl.add(plLow)
                picked.add(MatchPairItem(e.id, e.term, e.translationPl, e.phoneticUk, e.phoneticUs))
                if (picked.size >= need) break
            }
        }

        return picked.chunked(pairsPerRound)
            .filter { it.size >= 2 }
            .mapIndexed { idx, chunk ->
                MatchPairsRound(
                    roundNumber = idx + 1,
                    pairs = chunk,
                    shuffledTerms = chunk.shuffled(Random(seed + idx * 13 + 1)),
                    shuffledTranslations = chunk.shuffled(Random(seed + idx * 29 + 7))
                )
            }
    }

    fun calculatePoints(correctCount: Int, maxStreak: Int, mode: QuizMode): Int {
        if (correctCount <= 0) return 0
        val base = when (mode) {
            QuizMode.DAILY_CHALLENGE -> 15
            QuizMode.CPE_USE_OF_ENGLISH, QuizMode.UPGRADE_B2_C2 -> 12
            else -> 10
        }
        return (correctCount * base + maxStreak * 5).coerceAtLeast(10)
    }
}
