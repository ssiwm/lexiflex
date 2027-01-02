package com.engapp.lexiflow.domain

import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.local.collocations
import com.engapp.lexiflow.data.local.examples
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class CsvVocabRow(
    val term: String,
    val translationPl: String,
    val phoneticUk: String = "",
    val definitionEn: String = "",
    val exampleSentence: String = "",
    val collocations: List<String> = emptyList(),
    val cefrLevel: String = "C1",
    val userNote: String = "",
    val phoneticUs: String = ""
)

data class CsvImportSummary(
    val inserted: Int,
    val skippedExisting: Int,
    val skippedInvalid: Int
)

object CsvVocabCodec {
    private const val UTF8_BOM = "\uFEFF"
    const val MAX_CSV_CHARS = 2_000_000
    const val MAX_CSV_ROWS = 5_000
    private val HEADER_NAMES = setOf("term", "word", "expression", "front", "slowo", "słowo", "hasło", "haslo")
    private val FILENAME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

    fun buildExportFilename(now: LocalDateTime = LocalDateTime.now()): String =
        "lexiflow_anki_${now.format(FILENAME_FMT)}.csv"

    private fun unescapeFormula(raw: String): String {
        if (raw.isEmpty()) return raw
        val dangerous = setOf('=', '+', '-', '@', '\t', '\r')
        return raw.split('\n').joinToString("\n") { line ->
            var idx = 0
            while (idx < line.length && (line[idx] == '\'' || line[idx] == ' ')) idx++
            if (line.startsWith("'") && idx < line.length && line[idx] in dangerous) {
                line.substring(1)
            } else {
                line
            }
        }
    }

    private fun cleanCol(raw: String?): String = unescapeFormula(raw.orEmpty().trim(' ')).trim()
    private fun neutralizeFormula(raw: String): String {
        if (raw.isEmpty()) return raw
        val dangerous = setOf('=', '+', '-', '@', '\t', '\r')
        return raw.split('\n').joinToString("\n") { line ->
            var idx = 0
            while (idx < line.length && (line[idx] == '\'' || line[idx] == ' ')) idx++
            if (idx < line.length && line[idx] in dangerous) "'$line" else line
        }
    }

    fun escapeField(raw: String, delimiter: Char = ',', neutralizeFormulas: Boolean = false): String {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val safe = if (neutralizeFormulas) neutralizeFormula(normalized) else normalized
        val needsQuotes = safe.indexOf(delimiter) >= 0 ||
            safe.indexOf('"') >= 0 ||
            safe.indexOf('\n') >= 0 ||
            safe.trimStart(' ', '\t').startsWith("#")
        return if (needsQuotes) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    fun exportToCsv(
        entries: List<VocabEntryEntity>,
        delimiter: Char = ',',
        includeBom: Boolean = true,
        accent: String = "UK"
    ): String {
        val isUs = accent.equals("US", ignoreCase = true)
        val sb = StringBuilder()
        if (includeBom) sb.append(UTF8_BOM)
        val headers = listOf(
            "Term",
            "Translation_PL",
            if (isUs) "Phonetic_US" else "Phonetic_UK",
            "Definition_EN",
            "Example",
            "Collocations",
            "CEFR",
            "Note"
        )
        sb.append(headers.joinToString(delimiter.toString()) { escapeField(it, delimiter) }).append("\r\n")
        for (e in entries) {
            val example = e.examples().firstOrNull()?.sentence.orEmpty()
            val colloc = e.collocations().take(4).joinToString(" | ")
            val phonetic = if (isUs) e.phoneticUs.ifBlank { e.phoneticUk } else e.phoneticUk
            val cols = listOf(
                e.term.trim(),
                e.translationPl.trim(),
                phonetic.trim(),
                e.definitionEn.trim(),
                example.trim(),
                colloc,
                e.cefrLevel.trim().ifBlank { "C1" },
                e.userNote.trim()
            )
            sb.append(cols.joinToString(delimiter.toString()) { escapeField(it, delimiter, neutralizeFormulas = true) }).append("\r\n")
        }
        return sb.toString()
    }

    fun detectDelimiter(sampleLine: String): Char {
        var inQuotes = false
        var atFieldStart = true
        var prevWasCommaOrSemi = false
        var commas = 0
        var tabs = 0
        var semis = 0
        var i = 0
        while (i < sampleLine.length) {
            val ch = sampleLine[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < sampleLine.length && sampleLine[i + 1] == '"') {
                        i += 2
                        continue
                    }
                    inQuotes = false
                }
            } else {
                when {
                    ch == '"' && atFieldStart -> {
                        inQuotes = true
                        atFieldStart = false
                        prevWasCommaOrSemi = false
                    }
                    ch == ',' -> {
                        commas++
                        atFieldStart = true
                        prevWasCommaOrSemi = true
                    }
                    ch == '\t' -> {
                        // Ignore indentation tab(s) before a quoted field right after ',' or ';',
                        // or at column 0 when the rest of the line contains unquoted ',' or ';'.
                        var look = i + 1
                        while (look < sampleLine.length && (sampleLine[look] == ' ' || sampleLine[look] == '\t')) look++
                        val nextIsQuote = look < sampleLine.length && sampleLine[look] == '"'
                        val isLeadingIndentBeforeQuote = tabs == 0 && commas == 0 && semis == 0 && atFieldStart && nextIsQuote &&
                            run {
                                // Find the closing quote of the first quoted field and verify ONLY
                                // the first non-space char immediately after it is ',' or ';'.
                                var k = look + 1
                                var closed = false
                                while (k < sampleLine.length) {
                                    val c = sampleLine[k]
                                    if (c == '"') {
                                        if (k + 1 < sampleLine.length && sampleLine[k + 1] == '"') {
                                            k += 2
                                            continue
                                        }
                                        closed = true
                                        break
                                    }
                                    k++
                                }
                                if (!closed) {
                                    false
                                } else {
                                    var after = k + 1
                                    while (after < sampleLine.length && sampleLine[after] == ' ') after++
                                    after < sampleLine.length && (sampleLine[after] == ',' || sampleLine[after] == ';')
                                }
                            }
                        if (!(prevWasCommaOrSemi || isLeadingIndentBeforeQuote)) {
                            tabs++
                        }
                        atFieldStart = true
                    }
                    ch == ';' -> {
                        semis++
                        atFieldStart = true
                        prevWasCommaOrSemi = true
                    }
                    ch != ' ' -> {
                        atFieldStart = false
                        prevWasCommaOrSemi = false
                    }
                }
            }
            i++
        }
        return when {
            tabs >= commas && tabs >= semis && tabs > 0 -> '\t'
            semis > commas && semis > 0 -> ';'
            else -> ','
        }
    }

    data class CsvParseResult(
        val rows: List<CsvVocabRow>,
        val skippedInvalid: Int
    )

    fun parseCsvOrTsv(rawText: String): List<CsvVocabRow> = parseCsvOrTsvDetailed(rawText).rows

    private fun stripUnquotedComments(text: String, delimiter: Char? = null): String {
        val out = StringBuilder(text.length)
        var inQuotes = false
        var atFieldStart = true
        var i = 0
        val len = text.length
        while (i < len) {
            // Skip entire line if at start of a line outside quotes and first non-space char is '#'
            if (!inQuotes && (i == 0 || text[i - 1] == '\n' || text[i - 1] == '\r')) {
                var p = i
                while (p < len && (text[p] == ' ' || text[p] == '\t')) p++
                if (p < len && text[p] == '#') {
                    while (p < len && text[p] != '\n' && text[p] != '\r') p++
                    if (p < len && text[p] == '\r' && p + 1 < len && text[p + 1] == '\n') p += 2
                    else if (p < len) p++
                    i = p
                    atFieldStart = true
                    continue
                }
            }
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && text[i + 1] == '"') {
                        out.append("\"\"")
                        i += 2
                        continue
                    }
                    inQuotes = false
                }
                out.append(ch)
            } else {
                val isDelim = if (delimiter != null) ch == delimiter else (ch == ',' || ch == ';' || ch == '\t')
                if (ch == '"' && atFieldStart) {
                    inQuotes = true
                    atFieldStart = false
                } else if (isDelim || ch == '\n' || ch == '\r') {
                    atFieldStart = true
                } else if (ch != ' ' && (delimiter == '\t' || ch != '\t')) {
                    atFieldStart = false
                }
                out.append(ch)
            }
            i++
        }
        return out.toString()
    }

    fun parseCsvOrTsvDetailed(rawText: String, defaultCefr: String = "C1"): CsvParseResult {
        val rawClean = rawText.removePrefix(UTF8_BOM)
        val cleaned = if (rawClean.length > MAX_CSV_CHARS) {
            val cut = rawClean.lastIndexOf('\n', MAX_CSV_CHARS)
            if (cut > 0) rawClean.substring(0, cut) else rawClean.take(MAX_CSV_CHARS)
        } else {
            rawClean
        }
        val firstRecordBuilder = StringBuilder()
        var inHeaderQuotes = false
        var headerFieldStart = true
        var hi = 0
        while (hi < cleaned.length) {
            if (!inHeaderQuotes && (hi == 0 || cleaned[hi - 1] == '\n' || cleaned[hi - 1] == '\r')) {
                var p = hi
                while (p < cleaned.length && (cleaned[p] == ' ' || cleaned[p] == '\t')) p++
                if (p < cleaned.length && cleaned[p] == '#') {
                    while (p < cleaned.length && cleaned[p] != '\n' && cleaned[p] != '\r') p++
                    if (p < cleaned.length && cleaned[p] == '\r' && p + 1 < cleaned.length && cleaned[p + 1] == '\n') p += 2
                    else if (p < cleaned.length) p++
                    hi = p
                    headerFieldStart = true
                    continue
                }
                if (p < cleaned.length && (cleaned[p] == '\n' || cleaned[p] == '\r')) {
                    hi = p + 1
                    continue
                }
            }
            val ch = cleaned[hi]
            if (inHeaderQuotes) {
                if (ch == '"') {
                    if (hi + 1 < cleaned.length && cleaned[hi + 1] == '"') {
                        firstRecordBuilder.append("\"\"")
                        hi += 2
                        continue
                    }
                    inHeaderQuotes = false
                }
                firstRecordBuilder.append(ch)
            } else {
                if (ch == '\n' || ch == '\r') break
                if (ch == '"' && headerFieldStart) {
                    inHeaderQuotes = true
                    headerFieldStart = false
                } else if (ch == ',' || ch == ';' || ch == '\t') {
                    headerFieldStart = true
                } else if (ch != ' ') {
                    headerFieldStart = false
                }
                firstRecordBuilder.append(ch)
            }
            hi++
        }
        val delimiter = detectDelimiter(firstRecordBuilder.toString())
        val strippedComments = stripUnquotedComments(cleaned, delimiter).trimStart('\r', '\n')
        if (strippedComments.isBlank()) return CsvParseResult(emptyList(), 0)

        val records = parseRecords(strippedComments, delimiter)
        val rows = mutableListOf<CsvVocabRow>()
        val seenTerms = mutableSetOf<String>()
        var headerChecked = false
        var thirdColIsUs = false
        var skippedInvalid = 0

        for (cols in records) {
            if (cols.isEmpty() || cols.all { it.isBlank() }) continue
            if (rows.size >= MAX_CSV_ROWS) {
                throw IllegalArgumentException("CSV exceeds maximum limit of $MAX_CSV_ROWS rows.")
            }
            val first = cleanCol(cols[0])
            if (!headerChecked) {
                headerChecked = true
                val col1 = cleanCol(cols.getOrNull(1)).lowercase()
                val looksLikeHeaderCol1 = col1.isEmpty() ||
                    col1 in setOf("translation", "translation_pl", "meaning", "polish", "pl", "back", "def", "definition", "definition_en", "znaczenie", "tłumaczenie", "tlumaczenie", "ipa", "phonetic", "phonetic_uk", "phonetic_us") ||
                    col1.startsWith("translation") ||
                    col1.startsWith("definition") ||
                    col1.startsWith("tłumacz") ||
                    col1.startsWith("tlumacz")
                val firstLineHeader = first.lineSequence().firstOrNull()?.trim().orEmpty().lowercase()
                if ((first.lowercase() in HEADER_NAMES || firstLineHeader in HEADER_NAMES) && looksLikeHeaderCol1) {
                    val col2Header = cleanCol(cols.getOrNull(2)).lowercase()
                    thirdColIsUs = col2Header == "phonetic_us" || col2Header.contains("ipa_us") || col2Header == "us_ipa"
                    continue
                }
            }
            if (first.isBlank() || first.length > 80) {
                skippedInvalid++
                continue
            }
            val key = first.lowercase()
            if (!seenTerms.add(key)) continue

            val translationPl = cleanCol(cols.getOrNull(1)).take(160)
            val col2Phonetic = cleanCol(cols.getOrNull(2)).take(60)
            val phoneticUk = if (thirdColIsUs) "" else col2Phonetic
            val phoneticUs = if (thirdColIsUs) col2Phonetic else ""
            val definitionEn = cleanCol(cols.getOrNull(3)).take(400)
            val exampleSentence = cleanCol(cols.getOrNull(4)).take(360)
            val collocations = cleanCol(cols.getOrNull(5))
                .split("|", "•")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(8)
            val rawCefr = cleanCol(cols.getOrNull(6)).take(12)
            val cefr = if (rawCefr.isBlank()) defaultCefr else CustomEntryEditor.normalizeCefr(rawCefr, defaultCefr)
            val note = cleanCol(cols.getOrNull(7)).take(500)

            rows.add(
                CsvVocabRow(
                    term = first,
                    translationPl = translationPl,
                    phoneticUk = phoneticUk,
                    definitionEn = definitionEn,
                    exampleSentence = exampleSentence,
                    collocations = collocations,
                    cefrLevel = cefr,
                    userNote = note,
                    phoneticUs = phoneticUs
                )
            )
        }
        return CsvParseResult(rows = rows, skippedInvalid = skippedInvalid)
    }

    private fun parseRecords(text: String, delimiter: Char): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> {
                        if (field.isEmpty() || field.toString().all { it == ' ' || it == '\t' }) {
                            field.setLength(0)
                            inQuotes = true
                        } else {
                            field.append(ch)
                        }
                    }
                    delimiter -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.setLength(0)
                        records.add(currentRow.toList())
                        currentRow.clear()
                        if (records.size > MAX_CSV_ROWS + 5) return records
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        records.add(currentRow.toList())
                        currentRow.clear()
                        if (records.size > MAX_CSV_ROWS + 5) return records
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            records.add(currentRow.toList())
        }
        return records
    }
}
