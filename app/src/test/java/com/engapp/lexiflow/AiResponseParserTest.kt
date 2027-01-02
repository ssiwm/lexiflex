package com.engapp.lexiflow

import com.engapp.lexiflow.data.remote.AiResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiResponseParserTest {

    @Test
    fun parsesPlainJsonWritingEvaluation() {
        val json = """
            {
              "scoreGrammar": 9,
              "scoreNaturalness": 8,
              "scoreRegister": 10,
              "usedTargetCorrectly": true,
              "correctedSentence": "Her cogent argument swayed the entire board.",
              "c2UpgradeSentence": "Her remarkably cogent argument brought even sceptical directors on board.",
              "feedbackPl": "Świetne użycie słowa cogent w formalnym rejestrze biznesowym.",
              "collocationTips": ["cogent case", "cogent analysis"]
            }
        """.trimIndent()

        val result = AiResponseParser.parseWritingEvaluation(json, "fallback", "Gemini")
        assertEquals(9, result.scoreGrammar)
        assertEquals(8, result.scoreNaturalness)
        assertEquals(10, result.scoreRegister)
        assertTrue(result.usedTargetCorrectly)
        assertEquals("Her cogent argument swayed the entire board.", result.correctedSentence)
        assertEquals(2, result.collocationTips.size)
        assertEquals("Gemini", result.providerUsed)
    }

    @Test
    fun parsesMarkdownFencedJsonWithSurroundingText() {
        val raw = """
            Sure, here is the assessment:
            ```json
            {
              "scoreGrammar": 7,
              "scoreNaturalness": 6,
              "scoreRegister": 8,
              "usedTargetCorrectly": false,
              "correctedSentence": "We need to ameliorate the effects of the delay.",
              "c2UpgradeSentence": "Targeted concessions should ameliorate the fallout from the delay.",
              "feedbackPl": "Czasownik ameliorate stosujemy wyłącznie do poprawy negatywnych warunków.",
              "collocationTips": ["ameliorate hardship"]
            }
            ```
        """.trimIndent()

        val result = AiResponseParser.parseWritingEvaluation(raw, "fallback", "Claude")
        assertEquals(7, result.scoreGrammar)
        assertFalse(result.usedTargetCorrectly)
        assertEquals(listOf("ameliorate hardship"), result.collocationTips)
    }

    @Test
    fun handlesMalformedResponseGracefully() {
        val raw = "This is not valid JSON at all."
        val result = AiResponseParser.parseWritingEvaluation(raw, "Original sentence.", "OpenAI")
        assertEquals("Original sentence.", result.correctedSentence)
        assertTrue(result.feedbackPl.contains("nie udało się sparsować", ignoreCase = true))
    }

    @Test
    fun localHeuristicDetectsTargetAndFixesPunctuation() {
        val eval = AiResponseParser.localHeuristicEvaluation(
            targetTerm = "ubiquitous",
            userSentence = "smartphones are now ubiquitous across European cities"
        )
        assertEquals("LOCAL_HEURISTIC", eval.providerUsed)
        assertTrue(eval.usedTargetCorrectly)
        assertTrue(eval.correctedSentence.startsWith("S"))
        assertTrue(eval.correctedSentence.endsWith("."))

        val missing = AiResponseParser.localHeuristicEvaluation(
            targetTerm = "magnanimous",
            userSentence = "He was very nice after winning."
        )
        assertFalse(missing.usedTargetCorrectly)
    }

    @Test
    fun balancedBraceExtractionAndAllowedMissionTermFilteringWork() {
        val raw = "Note {ignore me}\n```json\n{\"partnerReplyEn\":\"Good point.\",\"microFeedbackPl\":\"Ok\",\"newlyUsedTargets\":[\"hallucinated\",\"ameliorate\"],\"turnScore\":8}\n```\nTrailing {note}"
        val parsed = AiResponseParser.parseRoleplayTurn(
            raw = raw,
            fallbackPartnerReply = "fallback",
            detectedTargets = emptyList(),
            providerLabel = "Gemini",
            allowedMissionTerms = listOf("Ameliorate", "Cogent")
        )
        assertEquals("Good point.", parsed.partnerReplyEn)
        assertEquals(listOf("Ameliorate"), parsed.newlyUsedTargets)
    }

    @Test
    fun malformedWritingUsesOfflineFallbackProvider() {
        val result = AiResponseParser.parseWritingEvaluation("not json at all", "hello world", "Gemini")
        assertEquals("OFFLINE_FALLBACK", result.providerUsed)
    }

    @Test
    fun r2_extractJsonObjectResistsQuadraticOpenBraceFlood() {
        val flood = "{".repeat(150_000)
        val start = System.currentTimeMillis()
        val failed = runCatching { AiResponseParser.extractJsonObject(flood) }.isFailure
        val elapsed = System.currentTimeMillis() - start
        assertTrue(failed)
        assertTrue("Expected linear scan (<5000ms), took ${elapsed}ms", elapsed < 5_000L)
    }

    @Test
    fun r3_extractJsonObjectIgnoresUnmatchedQuoteAndOpenBraceInProse() {
        val raw = "Here's an unmatched \" quote and stray { brace before:\n" +
            "{\"scoreGrammar\":8,\"scoreNaturalness\":8,\"scoreRegister\":9,\"usedTargetCorrectly\":true,\"correctedSentence\":\"Clean.\",\"c2UpgradeSentence\":\"Crisp.\",\"feedbackPl\":\"Ok\",\"collocationTips\":[]}"
        val eval = AiResponseParser.parseWritingEvaluation(raw, "fallback", "Gemini")
        assertEquals("Gemini", eval.providerUsed)
        assertEquals(8, eval.scoreGrammar)
        assertEquals("Clean.", eval.correctedSentence)
    }

    @Test
    fun r4_nanInfinityScoresFallBackToDefaultAndYesBooleanParsesTrue() {
        val raw = """{"scoreGrammar":"NaN","scoreNaturalness":"Infinity","scoreRegister":9,"usedTargetCorrectly":"yes","correctedSentence":"Ok.","c2UpgradeSentence":"Fine.","feedbackPl":"Note","collocationTips":[]}"""
        val eval = AiResponseParser.parseWritingEvaluation(raw, "fallback", "Gemini")
        assertEquals(7, eval.scoreGrammar)
        assertEquals(7, eval.scoreNaturalness)
        assertEquals(9, eval.scoreRegister)
        assertTrue(eval.usedTargetCorrectly)
    }

    @Test
    fun r5_numericZeroBooleanParsesFalseAndOneParsesTrue() {
        val rawFalse = """{"scoreGrammar":6,"scoreNaturalness":6,"scoreRegister":7,"usedTargetCorrectly":0.0,"correctedSentence":"Ok.","c2UpgradeSentence":"Fine.","feedbackPl":"Note","collocationTips":[]}"""
        val evalFalse = AiResponseParser.parseWritingEvaluation(rawFalse, "fallback", "Gemini")
        assertFalse(evalFalse.usedTargetCorrectly)

        val rawTrue = """{"scoreGrammar":8,"scoreNaturalness":8,"scoreRegister":9,"usedTargetCorrectly":1.0,"correctedSentence":"Ok.","c2UpgradeSentence":"Fine.","feedbackPl":"Note","collocationTips":[]}"""
        val evalTrue = AiResponseParser.parseWritingEvaluation(rawTrue, "fallback", "Gemini")
        assertTrue(evalTrue.usedTargetCorrectly)
    }

    @Test
    fun r6_strayBraceBeforeUnmatchedQuoteInProseStillParsesJson() {
        val raw = "Note: use { for \"emphasis\n" +
            "{\"scoreGrammar\":9,\"scoreNaturalness\":8,\"scoreRegister\":9,\"usedTargetCorrectly\":true,\"correctedSentence\":\"Clean.\",\"c2UpgradeSentence\":\"Crisp.\",\"feedbackPl\":\"Ok\",\"collocationTips\":[]}"
        val eval = AiResponseParser.parseWritingEvaluation(raw, "fallback", "Gemini")
        assertEquals("Gemini", eval.providerUsed)
        assertEquals(9, eval.scoreGrammar)
        assertEquals("Clean.", eval.correctedSentence)
    }

    @Test
    fun r8_parseWordEnrichmentPreservesB1AndB2Levels() {
        val raw = """{"term":"sensible","phoneticUk":"/ˈsen.sə.bəl/","phoneticUs":"/ˈsen.sə.bəl/","partOfSpeech":"adjective","cefrLevel":"b2","registerTag":"Neutral","definitionEn":"Practical.","translationPl":"rozsądny","nuanceNote":"n","collocations":[],"examples":[],"synonyms":[],"etymology":"e"}"""
        val parsed = AiResponseParser.parseWordEnrichment(raw, "sensible")
        assertEquals("B2", parsed.cefrLevel)
        val b1 = AiResponseParser.parseWordEnrichment(raw.replace("\"b2\"", "\"B1\""), "sensible")
        assertEquals("B1", b1.cefrLevel)
        val enDash = AiResponseParser.parseWordEnrichment(raw.replace("\"b2\"", "\"B1–B2\""), "sensible")
        assertEquals("B1/B2", enDash.cefrLevel)
    }
}
