package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.synonyms

data class CustomWordEditDraft(
    val term: String = "",
    val partOfSpeech: String = "word",
    val cefrLevel: String = "C1",
    val registerTag: String = "Neutral",
    val entryType: String = EntryType.WORD,
    val phoneticUk: String = "",
    val definitionEn: String = "",
    val translationPl: String = "",
    val nuanceNote: String = "",
    val collocationsRaw: String = "",
    val synonymsRaw: String = "",
    val polishTrap: String = ""
)

enum class EditValidationError {
    EMPTY_TERM,
    EMPTY_MEANING,
    DUPLICATE_TERM
}

object CustomEntryEditor {
    val REMOVABLE_EXAMPLE_LABELS = setOf("Custom", "Article", "AI Context")
    private val VALID_ENTRY_TYPES = setOf(EntryType.WORD, EntryType.IDIOM, EntryType.PHRASAL_VERB)
    private val VALID_CEFR_LEVELS = setOf("B1", "B2", "B1/B2", "C1", "C2", "C1/C2")

    fun normalizeCefr(raw: String, fallback: String = "C1"): String {
        val clean = raw.trim()
            .uppercase()
            .replace('–', '/')
            .replace('-', '/')
            .replace(Regex("\\s*/\\s*"), "/")
        return clean.takeIf { it in VALID_CEFR_LEVELS } ?: fallback
    }

    fun fromEntity(entry: VocabEntryEntity): CustomWordEditDraft =
        CustomWordEditDraft(
            term = entry.term,
            partOfSpeech = entry.partOfSpeech,
            cefrLevel = normalizeCefr(entry.cefrLevel, "C1"),
            registerTag = entry.registerTag.ifBlank { "Neutral" },
            entryType = entry.entryType.takeIf { it in VALID_ENTRY_TYPES } ?: EntryType.WORD,
            phoneticUk = entry.phoneticUk,
            definitionEn = entry.definitionEn,
            translationPl = entry.translationPl,
            nuanceNote = entry.nuanceNote,
            collocationsRaw = entry.collocations().joinToString(", "),
            synonymsRaw = entry.synonyms().joinToString(", "),
            polishTrap = entry.polishTrap
        )

    fun parseListField(raw: String): List<String> =
        raw.split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

    fun validate(
        draft: CustomWordEditDraft,
        existingLowerTerms: Set<String>,
        originalTerm: String
    ): EditValidationError? {
        val cleanTerm = draft.term.trim()
        if (cleanTerm.isEmpty()) return EditValidationError.EMPTY_TERM
        if (draft.definitionEn.trim().isEmpty() && draft.translationPl.trim().isEmpty()) {
            return EditValidationError.EMPTY_MEANING
        }
        val newLower = cleanTerm.lowercase()
        if (newLower != originalTerm.trim().lowercase() && newLower in existingLowerTerms) {
            return EditValidationError.DUPLICATE_TERM
        }
        return null
    }

    fun applyEdit(existing: VocabEntryEntity, draft: CustomWordEditDraft): VocabEntryEntity =
        existing.copy(
            term = draft.term.trim(),
            partOfSpeech = draft.partOfSpeech.trim().ifBlank { "word" },
            cefrLevel = normalizeCefr(draft.cefrLevel, existing.cefrLevel.takeIf { it.trim().uppercase() in VALID_CEFR_LEVELS } ?: "C1"),
            registerTag = draft.registerTag.trim().ifBlank { "Neutral" },
            entryType = draft.entryType.takeIf { it in VALID_ENTRY_TYPES } ?: EntryType.WORD,
            phoneticUk = draft.phoneticUk.trim(),
            definitionEn = draft.definitionEn.trim(),
            translationPl = draft.translationPl.trim(),
            nuanceNote = draft.nuanceNote.trim(),
            collocationsJson = encodeStrings(parseListField(draft.collocationsRaw)),
            synonymsJson = encodeStrings(parseListField(draft.synonymsRaw)),
            polishTrap = draft.polishTrap.trim()
        )

    fun appendPersonalExample(
        existing: VocabEntryEntity,
        sentence: String,
        contextLabel: String = "Custom"
    ): VocabEntryEntity? {
        val clean = sentence.trim()
        if (clean.length < 6) return null
        val current = existing.examples()
        if (current.any { it.sentence.trim().equals(clean, ignoreCase = true) }) {
            return null
        }
        return existing.copy(
            examplesJson = encodeExamples(listOf(ExampleSentence(contextLabel, clean)) + current)
        )
    }

    fun canRemoveExample(entry: VocabEntryEntity, example: ExampleSentence): Boolean =
        entry.isCustom || example.contextLabel in REMOVABLE_EXAMPLE_LABELS ||
            example.contextLabel.startsWith("AI", ignoreCase = true)

    fun removeExample(existing: VocabEntryEntity, sentenceToRemove: String): VocabEntryEntity? {
        val target = sentenceToRemove.trim()
        val current = existing.examples()
        val idx = current.indexOfFirst {
            it.sentence.trim().equals(target, ignoreCase = true) && canRemoveExample(existing, it)
        }
        if (idx < 0) return null
        val updated = current.toMutableList().apply { removeAt(idx) }
        return existing.copy(examplesJson = encodeExamples(updated))
    }
}
