package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.ExampleSentence
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.encodeExamples
import com.engapp.lexiflow.data.local.encodeStrings
import com.engapp.lexiflow.domain.CsvVocabCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvVocabCodecTest {

    @Test
    fun exportAndParseRoundTripHandlesQuotesCommasAndBom() {
        val entries = listOf(
            VocabEntryEntity(
                id = 1,
                term = "ubiquitous",
                translationPl = "wszechobecny, powszechny",
                phoneticUk = "/juːˈbɪk.wɪ.təs/",
                definitionEn = "Present, appearing, or found \"everywhere\".",
                cefrLevel = "C1",
                userNote = "Hear this on BBC",
                collocationsJson = encodeStrings(listOf("ubiquitous presence", "become ubiquitous")),
                examplesJson = encodeExamples(listOf(ExampleSentence("Tech", "Phones are ubiquitous, even in villages.")))
            ),
            VocabEntryEntity(
                id = 2,
                term = "commensurate",
                translationPl = "współmierny",
                phoneticUk = "/kəˈmen.ʃər.ət/",
                definitionEn = "Corresponding in size or degree.",
                cefrLevel = "C2",
                collocationsJson = encodeStrings(listOf("commensurate with")),
                examplesJson = encodeExamples(listOf(ExampleSentence("Biz", "Salary is commensurate with experience.")))
            )
        )

        val csv = CsvVocabCodec.exportToCsv(entries, delimiter = ',', includeBom = true)
        assertTrue(csv.startsWith("\uFEFF"))
        val rows = CsvVocabCodec.parseCsvOrTsv(csv)
        assertEquals(2, rows.size)
        assertEquals("ubiquitous", rows[0].term)
        assertEquals("wszechobecny, powszechny", rows[0].translationPl)
        assertEquals("Present, appearing, or found \"everywhere\".", rows[0].definitionEn)
        assertEquals(listOf("ubiquitous presence", "become ubiquitous"), rows[0].collocations)
        assertEquals("Hear this on BBC", rows[0].userNote)
        assertEquals("commensurate", rows[1].term)
    }

    @Test
    fun parseDetectsTabAndSemicolonAndDeduplicatesTerms() {
        val tsv = "Term\tTranslation\tIPA\n# comment\nalacrity\tochota\t/əˈlæk.rə.ti/\nAlacrity\tdup\t/x/\nephemeral\tulotny\t/ɪˈfem.ər.əl/"
        val tsvRows = CsvVocabCodec.parseCsvOrTsv(tsv)
        assertEquals(2, tsvRows.size)
        assertEquals("alacrity", tsvRows[0].term)
        assertEquals("ochota", tsvRows[0].translationPl)

        val semi = "slowo;znaczenie\ncogent;przekonujący"
        val semiRows = CsvVocabCodec.parseCsvOrTsv(semi)
        assertEquals(1, semiRows.size)
        assertEquals("cogent", semiRows[0].term)
        assertEquals("przekonujący", semiRows[0].translationPl)
    }

    @Test
    fun r1_neutralizesFormulasSkipsHeaderAfterCommentAndHandlesStrayQuotes() {
        val tricky = listOf(
            VocabEntryEntity(
                id = 10,
                term = "=SUM(A1:A2)",
                translationPl = "+cmd",
                definitionEn = "Normal def",
                userNote = "@danger"
            )
        )
        val csv = CsvVocabCodec.exportToCsv(tricky, includeBom = false)
        assertTrue(csv.contains("'=SUM(A1:A2)"))
        assertTrue(csv.contains("'+cmd"))
        assertTrue(csv.contains("'@danger"))
        // Round-trip re-import restores original un-prefixed strings
        val rt = CsvVocabCodec.parseCsvOrTsv(csv)
        assertEquals(1, rt.size)
        assertEquals("=SUM(A1:A2)", rt[0].term)
        assertEquals("+cmd", rt[0].translationPl)
        assertEquals("@danger", rt[0].userNote)

        val withCommentsAndQuotes = """
            # Anki deck export
            
            Term,Translation_PL,Definition_EN
            ruler,linijka,A 12" wooden ruler
            cogent,przekonujący,Clear and logical
        """.trimIndent()
        val parsed = CsvVocabCodec.parseCsvOrTsv(withCommentsAndQuotes)
        assertEquals(2, parsed.size)
        assertEquals("ruler", parsed[0].term)
        assertEquals("cogent", parsed[1].term)
    }

    @Test
    fun preservesEofUnclosedQuoteNeutralizesMultilineFormulaAndCountsInvalid() {
        val unclosed = "Term,Translation\nameliorate,\"łagodzić"
        val parsedUnclosed = CsvVocabCodec.parseCsvOrTsvDetailed(unclosed)
        assertEquals(1, parsedUnclosed.rows.size)
        assertEquals("ameliorate", parsedUnclosed.rows[0].term)
        assertEquals("łagodzić", parsedUnclosed.rows[0].translationPl)

        val multi = listOf(
            VocabEntryEntity(id = 1, term = "safe", definitionEn = "Not dangerous", translationPl = "line1\n=SUM(A1)\n- bullet")
        )
        val exported = CsvVocabCodec.exportToCsv(multi, includeBom = false)
        assertTrue(exported.contains("\n'=SUM(A1)"))
        val roundTripped = CsvVocabCodec.parseCsvOrTsv(exported)
        assertEquals(1, roundTripped.size)
        assertEquals("line1\n=SUM(A1)\n- bullet", roundTripped[0].translationPl)

        val headerlessTerm = "term,okres,def\ncogent,przekonujący,Clear"
        val parsedHeaderless = CsvVocabCodec.parseCsvOrTsv(headerlessTerm)
        assertEquals(2, parsedHeaderless.size)
        assertEquals("term", parsedHeaderless[0].term)

        val spacedQuote = "term, \"pl1, pl2\", \"/ipa/\""
        val parsedSpaced = CsvVocabCodec.parseCsvOrTsv(spacedQuote)
        assertEquals(1, parsedSpaced.size)
        assertEquals("pl1, pl2", parsedSpaced[0].translationPl)

        val withInvalid = "Term,Translation\n${"x".repeat(90)},too long\nvalid,ok"
        val res = CsvVocabCodec.parseCsvOrTsvDetailed(withInvalid)
        assertEquals(1, res.rows.size)
        assertEquals(1, res.skippedInvalid)
    }

    @Test
    fun r2_literalApostrophePrefixCommentQuoteAndMultilineHeaderRoundTrip() {
        val apostropheEntry = listOf(
            VocabEntryEntity(id = 1, term = "'-ing", translationPl = "'-ed", definitionEn = "'+ inf.")
        )
        val exported = CsvVocabCodec.exportToCsv(apostropheEntry, includeBom = false)
        val roundTripped = CsvVocabCodec.parseCsvOrTsv(exported)
        assertEquals(1, roundTripped.size)
        assertEquals("'-ing", roundTripped[0].term)
        assertEquals("'-ed", roundTripped[0].translationPl)
        assertEquals("'+ inf.", roundTripped[0].definitionEn)

        val commented = "# Deck: \"C1 Notes\nTerm;Translation_PL\ncogent;przekonujący"
        val parsedCommented = CsvVocabCodec.parseCsvOrTsv(commented)
        assertEquals(1, parsedCommented.size)
        assertEquals("cogent", parsedCommented[0].term)

        val multilineHeader = "\"Term\n(EN)\";Translation\nameliorate;łagodzić"
        val parsedHeader = CsvVocabCodec.parseCsvOrTsv(multilineHeader)
        assertEquals(1, parsedHeader.size)
        assertEquals("ameliorate", parsedHeader[0].term)
        assertEquals("łagodzić", parsedHeader[0].translationPl)
    }

    @Test
    fun r3_midFileCommentWithUnclosedQuoteAndLeadingSpaceFormula() {
        val midComment = "Term,Translation\ncogent,przekonujący\n# comment, \"unclosed\nameliorate,łagodzić"
        val parsed = CsvVocabCodec.parseCsvOrTsv(midComment)
        assertEquals(2, parsed.size)
        assertEquals("cogent", parsed[0].term)
        assertEquals("ameliorate", parsed[1].term)

        val spacedEscaped = CsvVocabCodec.escapeField("  =CMD|'/c calc'", neutralizeFormulas = true)
        assertTrue("Expected formula neutralization even with leading spaces: $spacedEscaped", spacedEscaped.startsWith("'  =CMD"))
        val spacedFormula = listOf(
            VocabEntryEntity(id = 1, term = "  =CMD|'/c calc'", definitionEn = "Def", translationPl = "pl")
        )
        val exported = CsvVocabCodec.exportToCsv(spacedFormula, includeBom = false)
        assertTrue("Expected trimmed + neutralized formula in exportToCsv: $exported", exported.contains("'=CMD"))
    }

    @Test
    fun r4_indentedBulletRoundTripHashTermAndMidFieldQuoteDelimiter() {
        val bulletEntry = listOf(
            VocabEntryEntity(id = 1, term = "#1 priority", definitionEn = "Top item", translationPl = "priorytet", userNote = "Usage:\n  - formal only")
        )
        val csv1 = CsvVocabCodec.exportToCsv(bulletEntry, includeBom = false)
        val rt1 = CsvVocabCodec.parseCsvOrTsv(csv1)
        assertEquals(1, rt1.size)
        assertEquals("#1 priority", rt1[0].term)
        assertEquals("Usage:\n  - formal only", rt1[0].userNote)

        val csv2 = CsvVocabCodec.exportToCsv(
            listOf(VocabEntryEntity(id = 2, term = rt1[0].term, definitionEn = "Top item", translationPl = rt1[0].translationPl, userNote = rt1[0].userNote)),
            includeBom = false
        )
        val rt2 = CsvVocabCodec.parseCsvOrTsv(csv2)
        assertEquals("Usage:\n  - formal only", rt2[0].userNote)

        val inchSemi = "12\" ruler;linijka;measuring stick"
        val parsedSemi = CsvVocabCodec.parseCsvOrTsv(inchSemi)
        assertEquals(1, parsedSemi.size)
        assertEquals("12\" ruler", parsedSemi[0].term)
        assertEquals("linijka", parsedSemi[0].translationPl)
    }

    @Test
    fun r5_interleavedApostropheSpaceAndTabBeforeQuoteRoundTrip() {
        val entry = listOf(
            VocabEntryEntity(id = 1, term = "gerund", definitionEn = "Verb form.", translationPl = "rzeczownik odczasownikowy", userNote = "Usage:\n  '-ing suffix")
        )
        val csv1 = CsvVocabCodec.exportToCsv(entry, includeBom = false)
        val rt1 = CsvVocabCodec.parseCsvOrTsv(csv1)
        assertEquals(1, rt1.size)
        assertEquals("Usage:\n  '-ing suffix", rt1[0].userNote)

        val csv2 = CsvVocabCodec.exportToCsv(
            listOf(entry.first().copy(id = 2, userNote = rt1[0].userNote)),
            includeBom = false
        )
        val rt2 = CsvVocabCodec.parseCsvOrTsv(csv2)
        assertEquals("Usage:\n  '-ing suffix", rt2[0].userNote)

        val tabQuoted = "foo,\t\"line1\n# note\"\ncogent,przekonujący"
        val parsedTabQuoted = CsvVocabCodec.parseCsvOrTsv(tabQuoted)
        assertEquals(2, parsedTabQuoted.size)
        assertEquals("line1\n# note", parsedTabQuoted[0].translationPl)
        assertEquals("cogent", parsedTabQuoted[1].term)
    }

    @Test
    fun r6_ankiTsvWithCommasAndLeadingTabSemicolonCsv() {
        val tsv2 = "ubiquitous\twszechobecny, powszechny\nameliorate\tłagodzić, poprawiać"
        val r2 = CsvVocabCodec.parseCsvOrTsv(tsv2)
        assertEquals(2, r2.size)
        assertEquals("ubiquitous", r2[0].term)
        assertEquals("wszechobecny, powszechny", r2[0].translationPl)

        val tsv3 = "cogent\tprzekonujący\tClear, logical, and convincing"
        val r3 = CsvVocabCodec.parseCsvOrTsv(tsv3)
        assertEquals(1, r3.size)
        assertEquals("cogent", r3[0].term)
        assertEquals("przekonujący", r3[0].translationPl)

        val leadTabSemi = "\t\"Term\";Translation_PL\ncogent;przekonujący"
        val rs = CsvVocabCodec.parseCsvOrTsv(leadTabSemi)
        assertEquals(1, rs.size)
        assertEquals("cogent", rs[0].term)
        assertEquals("przekonujący", rs[0].translationPl)
    }

    @Test
    fun r7_leadingTabQuotedTsvAndTabPaddedUnquotedCsv() {
        assertEquals('\t', CsvVocabCodec.detectDelimiter("\t\"foo\"\ta, b, c"))
        assertEquals(',', CsvVocabCodec.detectDelimiter("Term,\tTranslation,\tDefinition"))
        assertEquals(';', CsvVocabCodec.detectDelimiter("Term;\tTranslation;\tDefinition"))
        assertEquals('\t', CsvVocabCodec.detectDelimiter("ubiquitous\twszechobecny, powszechny"))

        val padded = "Term,\tTranslation,\tPhonetic,\tDefinition\ncogent,\tprzekonujący,\t/ˈkəʊ.dʒənt/,\tClear argument"
        val parsed = CsvVocabCodec.parseCsvOrTsv(padded)
        assertEquals(1, parsed.size)
        assertEquals("cogent", parsed[0].term)
        assertEquals("przekonujący", parsed[0].translationPl)
        assertEquals("/ˈkəʊ.dʒənt/", parsed[0].phoneticUk)
        assertEquals("Clear argument", parsed[0].definitionEn)
    }

    @Test
    fun defaultCefrParameterAppliesWhenColumnMissing() {
        val raw = "Term,Translation\nreliable,niezawodny"
        val b2Parsed = CsvVocabCodec.parseCsvOrTsvDetailed(raw, defaultCefr = "B2")
        assertEquals("B2", b2Parsed.rows.first().cefrLevel)
        val defaultParsed = CsvVocabCodec.parseCsvOrTsvDetailed(raw)
        assertEquals("C1", defaultParsed.rows.first().cefrLevel)
    }

    @Test
    fun normalizesInvalidCefrColumnToDefault() {
        val raw = "Term,Translation,IPA,Def,Ex,Collocs,CEFR\nreliable,niezawodny,,,,a,DECK_1"
        val parsed = CsvVocabCodec.parseCsvOrTsvDetailed(raw, defaultCefr = "B2")
        assertEquals("B2", parsed.rows.first().cefrLevel)
    }

    @Test
    fun r14_rejectsCsvExceedingMaxRowCap() {
        val sb = StringBuilder("Term,Translation\n")
        for (i in 1..(CsvVocabCodec.MAX_CSV_ROWS + 5)) {
            sb.append("word$i,pl$i\n")
        }
        val err = runCatching { CsvVocabCodec.parseCsvOrTsvDetailed(sb.toString()) }.exceptionOrNull()
        assertTrue("Expected IllegalArgumentException for >${CsvVocabCodec.MAX_CSV_ROWS} rows, got $err", err is IllegalArgumentException)
    }
}
