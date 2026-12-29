package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.examples
import com.engapp.lexiflow.data.local.synonyms
import com.engapp.lexiflow.domain.CustomEntryEditor
import com.engapp.lexiflow.domain.CustomWordEditDraft
import com.engapp.lexiflow.domain.EditValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomEntryEditorTest {

    @Test
    fun fromEntityAndApplyEdit_preservesSrsAndUpdatesAllEditableFields() {
        val original = VocabEntryEntity(
            id = 42,
            term = "ephemeral spark",
            phoneticUk = "/ɪˈfemərəl spɑːk/",
            partOfSpeech = "noun phrase",
            cefrLevel = "C1",
            registerTag = "Neutral",
            entryType = EntryType.WORD,
            definitionEn = "A brief flash of inspiration.",
            translationPl = "(do uzupełnienia)",
            knowledgeState = KnowledgeState.TO_LEARN,
            srsEaseFactor = 2.7,
            srsIntervalDays = 8,
            srsRepetitions = 3,
            srsLapses = 1,
            srsNextReviewAt = 1_799_000_000_000L,
            artAssetKey = "",
            customImagePath = "/files/custom.webp",
            isCustom = true
        )
        val initial = CustomEntryEditor.fromEntity(original)
        val edited = initial.copy(
            translationPl = "ulotna iskra",
            cefrLevel = "C2",
            registerTag = "Literary",
            entryType = EntryType.IDIOM,
            collocationsRaw = "catch an ephemeral spark, ignite an ephemeral spark, Catch an ephemeral spark",
            synonymsRaw = "fleeting flash; brief glimmer",
            nuanceNote = "Poetic register used in essays.",
            polishTrap = "Nie mylić z 'ephemeral' = wieczny."
        )

        val updated = CustomEntryEditor.applyEdit(original, edited)
        assertEquals(42L, updated.id)
        assertTrue(updated.isCustom)
        assertEquals(KnowledgeState.TO_LEARN, updated.knowledgeState)
        assertEquals(2.7, updated.srsEaseFactor, 0.001)
        assertEquals(8, updated.srsIntervalDays)
        assertEquals(3, updated.srsRepetitions)
        assertEquals(1, updated.srsLapses)
        assertEquals(1_799_000_000_000L, updated.srsNextReviewAt)
        assertEquals("/files/custom.webp", updated.customImagePath)
        assertEquals("ulotna iskra", updated.translationPl)
        assertEquals("C2", updated.cefrLevel)
        assertEquals("Literary", updated.registerTag)
        assertEquals(EntryType.IDIOM, updated.entryType)
        assertEquals(listOf("catch an ephemeral spark", "ignite an ephemeral spark"), updated.collocations())
        assertEquals(listOf("fleeting flash", "brief glimmer"), updated.synonyms())
        assertEquals("Poetic register used in essays.", updated.nuanceNote)
        assertEquals("Nie mylić z 'ephemeral' = wieczny.", updated.polishTrap)
    }

    @Test
    fun validate_rejectsEmptyTermEmptyMeaningAndDuplicateTerm() {
        val existing = setOf("ubiquitous", "cogent")
        assertEquals(
            EditValidationError.EMPTY_TERM,
            CustomEntryEditor.validate(CustomWordEditDraft(term = "   ", translationPl = "test"), existing, "old")
        )
        assertEquals(
            EditValidationError.EMPTY_MEANING,
            CustomEntryEditor.validate(CustomWordEditDraft(term = "fresh", definitionEn = "", translationPl = "  "), existing, "old")
        )
        assertEquals(
            EditValidationError.DUPLICATE_TERM,
            CustomEntryEditor.validate(CustomWordEditDraft(term = "Cogent", translationPl = "przekonujący"), existing, "old")
        )
    }

    @Test
    fun validate_allowsKeepingSameTermCaseInsensitive() {
        val existing = setOf("my phrase", "cogent")
        assertNull(
            CustomEntryEditor.validate(
                CustomWordEditDraft(term = "My Phrase", translationPl = "moja fraza"),
                existing,
                originalTerm = "my phrase"
            )
        )
    }

    @Test
    fun appendPersonalExample_deduplicatesAndEnforcesMinLength() {
        val entry = VocabEntryEntity(
            id = 1,
            term = "cogent",
            definitionEn = "Clear and convincing.",
            translationPl = "przekonujący",
            examplesJson = encodeExamples(listOf(ExampleSentence("News", "She made a cogent case.")))
        )
        assertNull(CustomEntryEditor.appendPersonalExample(entry, "short"))
        assertNull(CustomEntryEditor.appendPersonalExample(entry, "she made a cogent case."))
        val updated = CustomEntryEditor.appendPersonalExample(entry, "Their proposal relied on cogent evidence.")
        assertNotNull(updated)
        assertEquals(2, updated!!.examples().size)
        assertEquals("Custom", updated.examples().first().contextLabel)
    }

    @Test
    fun removeExample_allowsCustomExamplesAndProtectsBuiltInExamples() {
        val builtIn = VocabEntryEntity(
            id = 10,
            term = "salient",
            definitionEn = "Most noticeable.",
            translationPl = "istotny",
            isCustom = false,
            examplesJson = encodeExamples(
                listOf(
                    ExampleSentence("Custom", "My personal salient sentence."),
                    ExampleSentence("News", "The salient point was clear.")
                )
            )
        )
        assertTrue(CustomEntryEditor.canRemoveExample(builtIn, builtIn.examples()[0]))
        assertFalse(CustomEntryEditor.canRemoveExample(builtIn, builtIn.examples()[1]))
        assertNull(CustomEntryEditor.removeExample(builtIn, "The salient point was clear."))
        val afterRemove = CustomEntryEditor.removeExample(builtIn, "My personal salient sentence.")
        assertNotNull(afterRemove)
        assertEquals(1, afterRemove!!.examples().size)
        assertEquals("News", afterRemove.examples().first().contextLabel)

        val custom = builtIn.copy(isCustom = true)
        assertTrue(CustomEntryEditor.canRemoveExample(custom, custom.examples()[1]))
        val afterCustomRemove = CustomEntryEditor.removeExample(custom, "The salient point was clear.")
        assertNotNull(afterCustomRemove)
        assertEquals(1, afterCustomRemove!!.examples().size)
    }

    @Test
    fun r8_preservesB1AndB2LevelsInEditorRoundTrip() {
        val b1Entry = VocabEntryEntity(
            id = 55,
            term = "sensible",
            cefrLevel = "B1",
            definitionEn = "Practical.",
            translationPl = "rozsądny",
            isCustom = true
        )
        val draft = CustomEntryEditor.fromEntity(b1Entry)
        assertEquals("B1", draft.cefrLevel)
        val edited = CustomEntryEditor.applyEdit(b1Entry, draft.copy(cefrLevel = "b2"))
        assertEquals("B2", edited.cefrLevel)
    }

    @Test
    fun normalizeCefrHandlesDashesSpacesAndFallback() {
        assertEquals("B1/B2", CustomEntryEditor.normalizeCefr("B1–B2"))
        assertEquals("C1/C2", CustomEntryEditor.normalizeCefr("C1-C2"))
        assertEquals("C1/C2", CustomEntryEditor.normalizeCefr("C1 / C2"))
        assertEquals("B1/B2", CustomEntryEditor.normalizeCefr("b1/b2"))
        assertEquals("B1/B2", CustomEntryEditor.normalizeCefr("B1—B2"))
        assertEquals("C1", CustomEntryEditor.normalizeCefr("unknown", fallback = "C1"))

        val legacyDash = VocabEntryEntity(
            id = 56,
            term = "bridge",
            cefrLevel = "B1–B2",
            definitionEn = "A structure spanning water.",
            translationPl = "most",
            isCustom = true
        )
        val edited = CustomEntryEditor.applyEdit(legacyDash, CustomEntryEditor.fromEntity(legacyDash).copy(cefrLevel = "invalid"))
        assertEquals("B1/B2", edited.cefrLevel)
    }
}
