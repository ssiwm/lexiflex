package com.engapp.lexiflow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.BrandCyan
import com.engapp.lexiflow.ui.theme.LexiTheme

private fun escapeWithApostrophe(raw: String): String =
    raw.replace('’', '\'').split('\'').joinToString("['’]") { Regex.escape(it) }

fun findHighlightRanges(sentence: String, targetTerm: String): List<IntRange> {
    if (sentence.isBlank() || targetTerm.isBlank()) return emptyList()
    val cleanTarget = targetTerm.trim().replace('’', '\'')

    // 1. Whole-word / phrase match first (including inflected suffix for single words, Unicode boundaries)
    val escTarget = escapeWithApostrophe(cleanTarget)
    val exactPattern = if (!cleanTarget.contains(' ')) {
        "(?<![\\p{L}\\p{N}])$escTarget[\\p{L}'’-]*?(?![\\p{L}\\p{N}])"
    } else {
        "(?<![\\p{L}\\p{N}])$escTarget(?![\\p{L}\\p{N}])"
    }
    val exactRegex = Regex(exactPattern, RegexOption.IGNORE_CASE)
    val exactMatches = exactRegex.findAll(sentence).map { it.range }.toList()
    if (exactMatches.isNotEmpty()) return exactMatches

    // 2. Strip articles / placeholders for idioms & phrasal verbs
    val core = cleanTarget
        .replace(Regex("^(a|an|the|to)\\s+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\b(one's|someone's|someone|something|yourself|oneself)\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\b(your|my|its)\\b", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    if (core.isNotEmpty()) {
        val coreMatches = Regex(
            "(?<![\\p{L}\\p{N}])${escapeWithApostrophe(core)}(?![\\p{L}\\p{N}])",
            RegexOption.IGNORE_CASE
        ).findAll(sentence).map { it.range }.toList()
        if (coreMatches.isNotEmpty()) return coreMatches
    }

    // 3. Stem & irregular-verb matching for single words & conjugated verbs / separable phrasals
    val words = core.split(" ").filter { it.length >= 2 || it.equals("a", ignoreCase = true) }
    if (words.isEmpty()) return emptyList()

    val ranges = mutableListOf<IntRange>()
    if (words.size == 1) {
        val w = words.first()
        val irregForms = com.engapp.lexiflow.domain.ArticleAnalyzer.irregularVerbForms[w.lowercase()]
        if (irregForms != null) {
            val all = (listOf(w.lowercase()) + irregForms).distinct().joinToString("|") { Regex.escape(it) }
            Regex("(?<![\\p{L}\\p{N}])(?:$all)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).findAll(sentence).forEach { ranges.add(it.range) }
        }
        if (ranges.isEmpty()) {
            val stem = when {
                w.length >= 7 -> w.dropLast(2)
                w.length >= 5 -> w.dropLast(1)
                else -> w
            }
            val stemRegex = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(stem)}[\\p{L}'’-]*", RegexOption.IGNORE_CASE)
            stemRegex.findAll(sentence).forEach { ranges.add(it.range) }
        }
    } else {
        val highlightStopwords = setOf(
            "a", "an", "the", "to", "of", "in", "on", "at", "by", "for", "up", "it",
            "out", "off", "from", "into", "over", "down", "with", "under", "about",
            "around", "through", "across", "back", "away", "as", "all", "and", "or",
            "is", "be", "not"
        )
        val nonInflectingHeads = highlightStopwords - "back" - "be"
        val first = words.first()
        val firstLow = first.lowercase()
        val contentTokens = words.drop(1).filter { it.length >= 2 && it.lowercase() !in highlightStopwords }
        val stopTokens = words.drop(1).filter { (it.length >= 2 || it.equals("a", ignoreCase = true)) && it.lowercase() in highlightStopwords }

        // Build proper English verb inflections (never blind dropLast(1)+wildcard like "call"->"calmly" or "in"->"into")
        val verbRegex = if (firstLow in nonInflectingHeads) {
            Regex("(?<![\\p{L}\\p{N}])${escapeWithApostrophe(firstLow)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
        } else if (firstLow == "be") {
            Regex(
                "(?<![\\p{L}\\p{N}])(?:be|am|is|are|was|were|been|being|isn['’]t|aren['’]t|wasn['’]t|weren['’]t|i['’]m|you['’]re|we['’]re|they['’]re|he['’]s|she['’]s|it['’]s)(?![\\p{L}\\p{N}])",
                RegexOption.IGNORE_CASE
            )
        } else {
            val alts = linkedSetOf<String>()
            val irregForms = com.engapp.lexiflow.domain.ArticleAnalyzer.irregularVerbForms[firstLow]
            if (irregForms != null) {
                alts.addAll(irregForms.map { escapeWithApostrophe(it) })
            }
            val escFirst = escapeWithApostrophe(firstLow)
            alts.add("${escFirst}(?:s|es|ed|d|ing)?")
            if (firstLow.endsWith("e") && firstLow.length >= 3) {
                alts.add("${Regex.escape(firstLow.dropLast(1))}(?:es|ed|ing)")
            }
            if (firstLow.endsWith("y") && firstLow.length >= 3) {
                alts.add("${Regex.escape(firstLow.dropLast(1))}(?:ies|ied|ying)")
            }
            val isCvc = firstLow.length in 3..5 &&
                firstLow.matches(Regex("^[a-z]*[bcdfghjklmnpqrstvwxz][aeiou][bcdfghjklmnpqrstvz]$"))
            if (isCvc || (firstLow.length >= 5 && firstLow.endsWith("el"))) {
                alts.add("${Regex.escape(firstLow + firstLow.last())}(?:ed|ing)")
            }
            Regex("(?<![\\p{L}\\p{N}])(?:${alts.joinToString("|")})(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
        }

        // Pre-find content token matches to disambiguate multiple verb hits in the sentence
        val verbCandidates = verbRegex.findAll(sentence).toList()
        val verbMatch = if (verbCandidates.size <= 1 || contentTokens.isEmpty()) {
            verbCandidates.firstOrNull()
        } else {
            val contentHits = contentTokens.flatMap { token ->
                val tokLow = token.lowercase()
                val irreg = com.engapp.lexiflow.domain.ArticleAnalyzer.irregularVerbForms[tokLow]
                val pat = when {
                    irreg != null -> {
                        val all = (listOf(tokLow) + irreg).distinct().joinToString("|") { Regex.escape(it) }
                        "(?<![\\p{L}\\p{N}])(?:$all)(?![\\p{L}\\p{N}])"
                    }
                    tokLow.endsWith("y") && tokLow.length >= 4 -> "(?<![\\p{L}\\p{N}])${Regex.escape(tokLow.dropLast(1))}(?:y|ies|ied)(?![\\p{L}\\p{N}])"
                    tokLow.endsWith("s") && tokLow.length >= 4 -> "(?<![\\p{L}\\p{N}])${Regex.escape(tokLow.dropLast(1))}(?:s|es)?(?![\\p{L}\\p{N}])"
                    else -> "(?<![\\p{L}\\p{N}])${Regex.escape(token)}(?:s|es|ed|ing)?(?![\\p{L}\\p{N}])"
                }
                Regex(pat, RegexOption.IGNORE_CASE).findAll(sentence).map { it.range }.toList()
            }
            if (contentHits.isEmpty()) verbCandidates.firstOrNull()
            else verbCandidates.minByOrNull { vm ->
                contentHits.minOf { ch ->
                    when {
                        ch.first > vm.range.last -> ch.first - vm.range.last
                        vm.range.first > ch.last -> vm.range.first - ch.last
                        else -> 0
                    }
                }
            }
        }

        if (verbMatch != null) {
            ranges.add(verbMatch.range)
            val usedRanges = mutableSetOf<IntRange>(verbMatch.range)

            val matchedContent = mutableListOf<IntRange>()
            contentTokens.forEach { token ->
                val tokLow = token.lowercase()
                val irreg = com.engapp.lexiflow.domain.ArticleAnalyzer.irregularVerbForms[tokLow]
                val pat = when {
                    irreg != null -> {
                        val all = (listOf(tokLow) + irreg).distinct().joinToString("|") { Regex.escape(it) }
                        "(?<![\\p{L}\\p{N}])(?:$all)(?![\\p{L}\\p{N}])"
                    }
                    tokLow.endsWith("y") && tokLow.length >= 4 -> "(?<![\\p{L}\\p{N}])${Regex.escape(tokLow.dropLast(1))}(?:y|ies|ied)(?![\\p{L}\\p{N}])"
                    tokLow.endsWith("s") && tokLow.length >= 4 -> "(?<![\\p{L}\\p{N}])${Regex.escape(tokLow.dropLast(1))}(?:s|es)?(?![\\p{L}\\p{N}])"
                    else -> "(?<![\\p{L}\\p{N}])${Regex.escape(token)}(?:s|es|ed|ing)?(?![\\p{L}\\p{N}])"
                }
                val tokRegex = Regex(pat, RegexOption.IGNORE_CASE)
                val tokMatch = tokRegex.findAll(sentence)
                    .filter { m ->
                        usedRanges.none { ur -> m.range.first <= ur.last && m.range.last >= ur.first }
                    }
                    .map { m ->
                        val dist = if (m.range.first > verbMatch.range.last) {
                            m.range.first - verbMatch.range.last
                        } else {
                            verbMatch.range.first - m.range.last
                        }
                        m to dist
                    }
                    .filter { (_, dist) -> dist <= 48 }
                    .minByOrNull { (_, dist) -> dist }
                    ?.first
                if (tokMatch != null) {
                    ranges.add(tokMatch.range)
                    usedRanges.add(tokMatch.range)
                    matchedContent.add(tokMatch.range)
                }
            }
            val maxContentEnd = matchedContent.maxOfOrNull { it.last } ?: (verbMatch.range.last + 45)
            val trailingLimit = if (matchedContent.isNotEmpty()) maxContentEnd + 14 else verbMatch.range.last + 45
            val baseStart = (verbMatch.range.last + 1).coerceAtMost(sentence.length)
            stopTokens.forEach { token ->
                val tokRegex = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(token)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                val candidates = tokRegex.findAll(sentence, startIndex = baseStart)
                    .filter { m ->
                        usedRanges.none { ur -> m.range.first <= ur.last && m.range.last >= ur.first } &&
                            m.range.first <= trailingLimit &&
                            m.range.first - verbMatch.range.last <= 48
                    }
                    .toList()
                val chosen = if (token.equals("the", ignoreCase = true) && matchedContent.isNotEmpty() && candidates.size > 1) {
                    // Prefer the article immediately preceding a matched idiom content word (e.g. "the cold shoulder")
                    candidates.firstOrNull { m ->
                        matchedContent.any { cr -> cr.first - m.range.last in 1..4 }
                    } ?: candidates.firstOrNull()
                } else {
                    candidates.firstOrNull()
                }
                if (chosen != null) {
                    ranges.add(chosen.range)
                    usedRanges.add(chosen.range)
                }
            }
        } else if (words.size >= 3) {
            // Tail-content fallback for verb-swapped or nominalized multi-word idioms
            val tailContent = words.drop(1).filter { it.length >= 3 && it.lowercase() !in highlightStopwords }.distinctBy { it.lowercase() }
            val tailMatches = tailContent.mapNotNull { token ->
                val tokLow = token.lowercase()
                val pat = if (tokLow.endsWith("s") && tokLow.length >= 4) {
                    "(?<![\\p{L}\\p{N}])${Regex.escape(tokLow.dropLast(1))}(?:s|es)?(?![\\p{L}\\p{N}])"
                } else {
                    "(?<![\\p{L}\\p{N}])${Regex.escape(token)}(?:s|es|ed|ing)?(?![\\p{L}\\p{N}])"
                }
                Regex(pat, RegexOption.IGNORE_CASE).find(sentence)
            }
            if (tailMatches.size >= 2) {
                val minStart = tailMatches.minOf { it.range.first }
                val maxEnd = tailMatches.maxOf { it.range.last }
                if (maxEnd - minStart <= 44) {
                    ranges.add(minStart..maxEnd)
                }
            }
        }
    }
    return ranges.distinct().sortedBy { it.first }
}

@Composable
fun HighlightedContextSentence(
    sentence: String,
    targetTerm: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    highlightColor: Color = MaterialTheme.colorScheme.primary,
    baseColor: Color = MaterialTheme.colorScheme.onSurface,
    textAlign: TextAlign = TextAlign.Start,
    showBackgroundPill: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val annotated = androidx.compose.runtime.remember(sentence, targetTerm, highlightColor, showBackgroundPill) {
        val ranges = findHighlightRanges(sentence, targetTerm)
        buildAnnotatedString {
            append(sentence)
            ranges.forEach { range ->
                val start = range.first.coerceIn(0, sentence.length)
                val end = (range.last + 1).coerceIn(start, sentence.length)
                if (end > start) {
                    addStyle(
                        SpanStyle(
                            color = highlightColor,
                            fontWeight = FontWeight.Bold,
                            background = if (showBackgroundPill) highlightColor.copy(alpha = 0.12f) else Color.Unspecified
                        ),
                        start = start,
                        end = end
                    )
                }
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        color = baseColor,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier
    )
}

@Composable
fun ExampleSentenceBox(
    sentence: String,
    targetTerm: String,
    modifier: Modifier = Modifier,
    contextLabel: String = "",
    exampleIndex: Int = 0,
    exampleCount: Int = 1,
    onNextExample: (() -> Unit)? = null,
    onSpeak: (() -> Unit)? = null,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Start
) {
    val lc = LexiTheme.colors
    val isApple = LexiTheme.isApple
    Surface(
        color = lc.cardTinted,
        shape = RoundedCornerShape(14.dp),
        border = if (isApple) AppleSystemColors.subtleCardBorder() else BorderStroke(
            1.dp,
            lc.accentViolet.copy(alpha = if (lc.isDark) 0.30f else 0.24f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = contextLabel.ifBlank { tr("Przykład w zdaniu", "Example sentence") },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = lc.accentCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (exampleCount > 1 && onNextExample != null) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onNextExample),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = lc.elevated,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${exampleIndex + 1}/$exampleCount ↻",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = lc.textSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    if (onSpeak != null) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onSpeak),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.size(28.dp),
                                color = (if (LexiTheme.isApple) AppleSystemColors.blueTint() else BrandCyan).copy(alpha = if (lc.isDark) 0.22f else 0.14f),
                                shape = CircleShape
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = tr("Odsłuchaj przykład", "Listen to example"),
                                        tint = lc.accentCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HighlightedContextSentence(
                sentence = "“$sentence”",
                targetTerm = targetTerm,
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                highlightColor = lc.accentViolet,
                baseColor = lc.textPrimary,
                textAlign = textAlign,
                showBackgroundPill = true,
                maxLines = maxLines,
                overflow = if (maxLines < Int.MAX_VALUE) TextOverflow.Ellipsis else TextOverflow.Clip
            )
        }
    }
}
