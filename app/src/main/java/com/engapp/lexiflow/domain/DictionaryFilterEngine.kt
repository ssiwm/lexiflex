package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.LevelBand
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.hasUniqueArt
import com.engapp.lexiflow.ui.i18n.AppLang

enum class DictFilter(val labelPl: String, val labelEn: String) {
    ALL("Wszystkie", "All"),
    FAVORITES("Ulubione ⭐", "Favorites ⭐"),
    POLISH_TRAPS("Pułapki PL", "PL Traps"),
    DUE_SRS("Zaległe SRS", "Due SRS"),
    UNIQUE_ART("1:1 3D", "1:1 Art"),
    LEARNING("W nauce", "Learning"),
    KNOWN("Znam", "Known"),
    B1("B1", "B1"),
    B2("B2", "B2"),
    C1("C1", "C1"),
    C2("C2", "C2"),
    IDIOMS("Idiomy", "Idioms"),
    PHRASALS("Phrasale", "Phrasals"),
    CUSTOM("Własne", "Custom");

    fun label(lang: AppLang): String = lang.pick(labelPl, labelEn)

    fun visibleFor(band: LevelBand): Boolean = when (this) {
        B1, B2 -> band != LevelBand.C1_C2
        C1, C2 -> band != LevelBand.B1_B2
        else -> true
    }

    companion object {
        fun forBand(band: LevelBand): List<DictFilter> = entries.filter { it.visibleFor(band) }
    }
}

enum class DictSort(val labelPl: String, val labelEn: String) {
    ALPHA_AZ("A–Z", "A–Z"),
    FREQUENCY_RANK("Częstość", "Frequency"),
    HARDEST_LAPSES("Najtrudniejsze", "Hardest"),
    DUE_SOONEST("Zaległe SRS", "Due soonest"),
    FAVORITES_FIRST("Ulubione ⭐", "Favorites ⭐");

    fun label(lang: AppLang): String = lang.pick(labelPl, labelEn)
}

object DictionaryFilterEngine {

    fun filterAndSort(
        entries: List<VocabEntryEntity>,
        query: String,
        filter: DictFilter,
        sort: DictSort,
        nowMillis: Long = System.currentTimeMillis()
    ): List<VocabEntryEntity> {
        val q = query.trim()
        val filtered = entries.filter { e ->
            val matchFilter = when (filter) {
                DictFilter.ALL -> true
                DictFilter.FAVORITES -> e.isFavorite
                DictFilter.POLISH_TRAPS -> e.polishTrap.isNotBlank()
                DictFilter.DUE_SRS -> e.knowledgeState == KnowledgeState.TO_LEARN && e.srsNextReviewAt <= nowMillis
                DictFilter.UNIQUE_ART -> e.hasUniqueArt()
                DictFilter.LEARNING -> e.knowledgeState == KnowledgeState.TO_LEARN
                DictFilter.KNOWN -> e.knowledgeState == KnowledgeState.KNOWN
                DictFilter.B1 -> e.cefrLevel.contains("B1", ignoreCase = true)
                DictFilter.B2 -> e.cefrLevel.contains("B2", ignoreCase = true)
                DictFilter.C1 -> e.cefrLevel.contains("C1", ignoreCase = true)
                DictFilter.C2 -> e.cefrLevel.contains("C2", ignoreCase = true)
                DictFilter.IDIOMS -> e.entryType == EntryType.IDIOM
                DictFilter.PHRASALS -> e.entryType == EntryType.PHRASAL_VERB
                DictFilter.CUSTOM -> e.isCustom
            }
            val matchQuery = q.isEmpty() ||
                e.term.contains(q, ignoreCase = true) ||
                e.definitionEn.contains(q, ignoreCase = true) ||
                e.translationPl.contains(q, ignoreCase = true) ||
                e.userNote.contains(q, ignoreCase = true)
            matchFilter && matchQuery
        }

        return when (sort) {
            DictSort.ALPHA_AZ -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.term })
            DictSort.FREQUENCY_RANK -> filtered.sortedWith(
                compareBy<VocabEntryEntity> {
                    if (it.cefrLevel.contains("B", ignoreCase = true)) 0 else 1
                }.thenBy { it.frequencyRank }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.term }
            )
            DictSort.HARDEST_LAPSES -> filtered.sortedWith(
                compareByDescending<VocabEntryEntity> { it.srsLapses }
                    .thenBy { it.srsEaseFactor }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.term }
            )
            DictSort.DUE_SOONEST -> filtered.sortedWith(
                compareBy<VocabEntryEntity> {
                    if (it.knowledgeState == KnowledgeState.TO_LEARN) 0 else 1
                }.thenBy {
                    if (it.knowledgeState == KnowledgeState.TO_LEARN) it.srsNextReviewAt.coerceAtLeast(0L)
                    else Long.MAX_VALUE
                }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.term }
            )
            DictSort.FAVORITES_FIRST -> filtered.sortedWith(
                compareByDescending<VocabEntryEntity> { it.isFavorite }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.term }
            )
        }
    }
}
