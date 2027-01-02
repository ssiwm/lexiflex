package com.engapp.lexiflow

import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.engapp.lexiflow.billing.PlayBillingManager
import com.engapp.lexiflow.data.local.VocabEntryEntity
import com.engapp.lexiflow.data.remote.AiService
import com.engapp.lexiflow.domain.BackupCodec
import com.engapp.lexiflow.domain.CsvVocabCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReleaseHardeningTest {

    @Test
    fun sanitizeImagePrompt_stripsStudioTrademarks() {
        val raw = "Pixar-style 3D scene with DreamWorks lighting and Disney charm, no text."
        val clean = AiService().sanitizeImagePrompt(raw)
        assertFalse("Pixar leaked: $clean", clean.contains("pixar", ignoreCase = true))
        assertFalse("DreamWorks leaked: $clean", clean.contains("dreamworks", ignoreCase = true))
        assertFalse("Disney leaked: $clean", clean.contains("disney", ignoreCase = true))
        assertTrue(clean.contains("stylized 3D animated storybook", ignoreCase = true))
    }

    @Test
    fun csvVocabCodec_separatesUsAndUkPhoneticsOnRoundTrip() {
        val e = VocabEntryEntity(
            id = 1,
            term = "schedule",
            definitionEn = "A timetable.",
            translationPl = "harmonogram",
            phoneticUk = "/ˈʃedjuːl/",
            phoneticUs = "/ˈskedʒuːl/",
            cefrLevel = "B2"
        )
        val usCsv = CsvVocabCodec.exportToCsv(listOf(e), includeBom = false, accent = "US")
        val usRow = CsvVocabCodec.parseCsvOrTsv(usCsv).single()
        assertEquals("", usRow.phoneticUk)
        assertEquals("/ˈskedʒuːl/", usRow.phoneticUs)

        val ukCsv = CsvVocabCodec.exportToCsv(listOf(e), includeBom = false, accent = "UK")
        val ukRow = CsvVocabCodec.parseCsvOrTsv(ukCsv).single()
        assertEquals("/ˈʃedjuːl/", ukRow.phoneticUk)
        assertEquals("", ukRow.phoneticUs)
    }

    @Test
    fun backupCodec_clampsOversizedQuizBestScoresInsteadOfWrapping() {
        val json = """
            {
              "version": 4,
              "settings": {
                "quizBestScoresJson": "{\"BLITZ_60S\":999999999999,\"MATCH_PAIRS\":42}"
              }
            }
        """.trimIndent()
        val parsed = BackupCodec.parseAndValidate(json).getOrThrow()
        assertTrue(parsed.settings != null)
        assertTrue(parsed.settings!!.quizBestScoresJson?.contains("999999999999") == true)
        // Verify BackupCodec.mergeSettings does not throw or wrap negative
        val (merged, _) = BackupCodec.mergeSettings(
            current = com.engapp.lexiflow.data.local.AppSettings(),
            payload = parsed
        )
        assertTrue("Expected clamped Int.MAX_VALUE score, got ${merged.quizBestScoresJson}", merged.quizBestScoresJson.contains(Int.MAX_VALUE.toString()))
        assertTrue(merged.quizBestScoresJson.contains("\"MATCH_PAIRS\":42"))
    }

    @Test
    fun playBilling_classifiesTransientVsPermanentAckErrors() {
        assertTrue(PlayBillingManager.isTransientAckError(BillingResponseCode.SERVICE_UNAVAILABLE))
        assertTrue(PlayBillingManager.isTransientAckError(BillingResponseCode.SERVICE_DISCONNECTED))
        assertTrue(PlayBillingManager.isTransientAckError(BillingResponseCode.NETWORK_ERROR))
        assertTrue(PlayBillingManager.isTransientAckError(BillingResponseCode.ERROR))
        assertFalse(PlayBillingManager.isTransientAckError(BillingResponseCode.ITEM_NOT_OWNED))
        assertFalse(PlayBillingManager.isTransientAckError(BillingResponseCode.DEVELOPER_ERROR))
        assertFalse(PlayBillingManager.isTransientAckError(BillingResponseCode.BILLING_UNAVAILABLE))
    }

    @Test
    fun roomSchemaV7_existsAndMatchesCurrentVersion() {
        val schema = listOf(
            File("schemas/com.engapp.lexiflow.data.local.LexiFlowDatabase/7.json"),
            File("app/schemas/com.engapp.lexiflow.data.local.LexiFlowDatabase/7.json")
        ).firstOrNull { it.exists() }
        assertTrue("Expected Room schema 7.json to exist", schema != null && schema.length() > 1000L)
        val text = schema!!.readText(Charsets.UTF_8)
        assertTrue(text.contains("\"version\": 7"))
    }
}
