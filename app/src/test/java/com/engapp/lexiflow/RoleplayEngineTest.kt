package com.engapp.lexiflow

import com.engapp.lexiflow.data.local.EntryType
import com.engapp.lexiflow.data.local.KnowledgeState
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.remote.AiResponseParser
import com.engapp.lexiflow.domain.RoleplayEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleplayEngineTest {

    private val entries = listOf(
        VocabEntryEntity(id = 1, term = "ameliorate", entryType = EntryType.WORD, definitionEn = "Improve.", translationPl = "łagodzić", knowledgeState = KnowledgeState.TO_LEARN, frequencyRank = 1),
        VocabEntryEntity(id = 2, term = "commensurate", entryType = EntryType.WORD, definitionEn = "Proportional.", translationPl = "współmierny", knowledgeState = KnowledgeState.TO_LEARN, frequencyRank = 2),
        VocabEntryEntity(id = 3, term = "burn the midnight oil", entryType = EntryType.IDIOM, definitionEn = "Work late.", translationPl = "pracować po nocach", knowledgeState = KnowledgeState.UNSEEN, frequencyRank = 3),
        VocabEntryEntity(id = 4, term = "ubiquitous", entryType = EntryType.WORD, definitionEn = "Everywhere.", translationPl = "wszechobecny", knowledgeState = KnowledgeState.UNSEEN, frequencyRank = 4),
        VocabEntryEntity(id = 5, term = "pragmatic", entryType = EntryType.WORD, definitionEn = "Practical.", translationPl = "pragmatyczny", knowledgeState = KnowledgeState.UNSEEN, frequencyRank = 5)
    )

    @Test
    fun pickMissionWordsPrioritizesToLearnEntries() {
        val scenario = RoleplayEngine.scenarios.first()
        val toLearn = entries.filter { it.knowledgeState == KnowledgeState.TO_LEARN }
        val mission = RoleplayEngine.pickMissionWords(toLearn, entries, scenario, count = 4, seed = 1)
        assertEquals(4, mission.size)
        val firstTwo = mission.take(2).map { it.term }.toSet()
        assertTrue(firstTwo.contains("ameliorate"))
        assertTrue(firstTwo.contains("commensurate"))
    }

    @Test
    fun detectUsedTargetsFindsInflectedAndIdiomForms() {
        val used = RoleplayEngine.detectUsedTargets(
            "Our team was burning the midnight oil to ensure reforms ameliorated the risk.",
            entries
        )
        assertTrue(used.contains("ameliorate"))
        assertTrue(used.contains("burn the midnight oil"))
    }

    @Test
    fun parseRoleplayTurnHandlesMarkdownFencesAndMergesTargets() {
        val raw = """
            ```json
            {
              "partnerReplyEn": "A persuasive point—what happens next quarter?",
              "microFeedbackPl": "Bardzo naturalny rejestr.",
              "c2RewriteSuggestion": "We must ensure investment remains commensurate with risk.",
              "newlyUsedTargets": ["commensurate"],
              "turnScore": 9,
              "sessionSummaryPl": ""
            }
            ```
        """.trimIndent()

        val parsed = AiResponseParser.parseRoleplayTurn(
            raw = raw,
            fallbackPartnerReply = "Fallback reply",
            detectedTargets = listOf("ameliorate"),
            providerLabel = "Gemini"
        )
        assertEquals("A persuasive point—what happens next quarter?", parsed.partnerReplyEn)
        assertEquals(9, parsed.turnScore)
        assertTrue(parsed.newlyUsedTargets.contains("ameliorate"))
        assertTrue(parsed.newlyUsedTargets.contains("commensurate"))
    }

    @Test
    fun offlinePartnerTurnProducesDebriefSummaryOnFinalTurn() {
        val scenario = RoleplayEngine.scenarios.first()
        val res = RoleplayEngine.offlinePartnerTurn(
            scenario = scenario,
            missionWords = entries.take(4),
            alreadyUsedTerms = setOf("ameliorate"),
            userMessage = "We should take a commensurate approach to budget allocation.",
            turnNumber = 4,
            maxTurns = 4
        )
        assertTrue(res.newlyUsedTargets.contains("commensurate"))
        assertTrue(res.sessionSummaryPl.contains("2 / 4"))
    }

    @Test
    fun customScenarioAndTranscriptRoundTripWork() {
        val custom = RoleplayEngine.createCustomScenario(
            title = "Senior Engineer Interview",
            roleTitle = "VP Engineering",
            registerBadge = "Interview",
            setting = "Discussing distributed systems trade-offs in London."
        )
        assertTrue(custom.isCustom)
        assertTrue(custom.id.startsWith("custom_"))
        assertTrue(custom.openingLineEn.contains("VP Engineering"))

        val msgs = listOf(
            com.engapp.lexiflow.domain.RoleplayMessage(id = "p_0", fromUser = false, text = custom.openingLineEn),
            com.engapp.lexiflow.domain.RoleplayMessage(id = "u_1", fromUser = true, text = "Let's take a pragmatic view.", turnScore = 8)
        )
        val encoded = RoleplayEngine.encodeTranscript(msgs)
        val decoded = RoleplayEngine.decodeTranscript(encoded)
        assertEquals(2, decoded.size)
        assertEquals(8, decoded[1].turnScore)
    }

    @Test
    fun offlinePartnerTurnHandlesEmptyFollowUpPrompts() {
        val emptyPrompts = RoleplayEngine.scenarios.first().copy(followUpPrompts = emptyList())
        val res = RoleplayEngine.offlinePartnerTurn(
            scenario = emptyPrompts,
            missionWords = entries.take(2),
            alreadyUsedTerms = emptySet(),
            userMessage = "A pragmatic decision helps.",
            turnNumber = 1,
            maxTurns = 4
        )
        assertTrue(res.partnerReplyEn.isNotBlank())
    }

    @Test
    fun r3_remitRejectsRemindAndDecodeTranscriptDeduplicatesIds() {
        val remit = VocabEntryEntity(id = 10, term = "remit", entryType = EntryType.WORD, definitionEn = "Scope.", translationPl = "zakres")
        val used = RoleplayEngine.detectUsedTargets("Please remind me about tomorrow's meeting.", listOf(remit))
        assertTrue("'remind' must not match 'remit': $used", used.isEmpty())

        val dupJson = """
            [
              {"id":"m1","fromUser":false,"text":"One"},
              {"id":"m1","fromUser":true,"text":"Two"},
              {"id":"m1","fromUser":false,"text":"Three"}
            ]
        """.trimIndent()
        val decoded = RoleplayEngine.decodeTranscript(dupJson)
        assertEquals(3, decoded.size)
        assertEquals(3, decoded.map { it.id }.distinct().size)
    }

    @Test
    fun r4_detectUsedTargetsMatchesAccentedTerm() {
        val blase = VocabEntryEntity(id = 20, term = "blasé", entryType = EntryType.WORD, definitionEn = "Unimpressed.", translationPl = "znudzony")
        val used = RoleplayEngine.detectUsedTargets("He seemed surprisingly blasé about the verdict.", listOf(blase))
        assertEquals(listOf("blasé"), used)
    }

    @Test
    fun b1B2ScenariosExistAndUseMatchingLevelBandSummary() {
        val b12 = RoleplayEngine.scenarios.filter { it.levelBand == "B1–B2" }
        assertEquals(4, b12.size)
        val res = RoleplayEngine.offlinePartnerTurn(
            scenario = b12.first(),
            missionWords = entries.take(3),
            alreadyUsedTerms = emptySet(),
            userMessage = "Could we move to a quieter room tonight please?",
            turnNumber = 4,
            maxTurns = 4
        )
        assertTrue("Summary should mention B1–B2: ${res.sessionSummaryPl}", res.sessionSummaryPl.contains("B1–B2"))
    }

    @Test
    fun scenariosForBandFiltersStrictlyByBand() {
        val b12 = RoleplayEngine.scenariosForBand(com.engapp.lexiflow.data.local.LevelBand.B1_B2)
        val c12 = RoleplayEngine.scenariosForBand(com.engapp.lexiflow.data.local.LevelBand.C1_C2)
        val all = RoleplayEngine.scenariosForBand(com.engapp.lexiflow.data.local.LevelBand.ALL)

        assertTrue(b12.isNotEmpty() && b12.all { it.levelBand == "B1–B2" })
        assertTrue(c12.isNotEmpty() && c12.all { it.levelBand == "C1–C2" })
        assertEquals(RoleplayEngine.scenarios.size, all.size)
        assertEquals(b12.size + c12.size, all.size)
    }
}
