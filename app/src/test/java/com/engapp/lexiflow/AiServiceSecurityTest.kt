package com.engapp.lexiflow

import com.engapp.lexiflow.data.remote.AiService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiServiceSecurityTest {

    @Test
    fun redactSecretsRemovesApiKeysAndBearerTokens() {
        val raw = "Failed calling https://x?key=AIzaSySecretKey123456 with Authorization: Bearer mySecretTokenValue1234 and sk-proj-999999999999"
        val redacted = AiService.redactSecrets(raw, explicitApiKey = "myCustomSecret99")
        assertFalse(redacted.contains("AIzaSySecretKey123456"))
        assertFalse(redacted.contains("mySecretTokenValue1234"))
        assertFalse(redacted.contains("sk-proj-999999999999"))
        assertTrue(redacted.contains("[REDACTED"))

        val explicit = AiService.redactSecrets("Error echoing myCustomSecret99", explicitApiKey = "myCustomSecret99")
        assertFalse(explicit.contains("myCustomSecret99"))
        assertTrue(explicit.contains("[REDACTED]"))
    }

    @Test
    fun sanitizeModelSegmentStripsPathTraversalAndQueries() {
        assertEquals("gemini-2.5-flash", AiService.sanitizeModelSegment("models/gemini-2.5-flash"))
        assertEquals("gemini-2.5-flash", AiService.sanitizeModelSegment("gemini-2.5-flash?key=evil&x=1"))
        assertEquals("gemini-2.5-flash", AiService.sanitizeModelSegment("gemini-2.5-flash#frag"))
        assertFalse(AiService.sanitizeModelSegment("../../evil/model").contains("/"))
        assertFalse(AiService.sanitizeModelSegment("bad?model#frag").contains("?"))
        assertEquals("gemini-2.5-flash", AiService.sanitizeModelSegment("   "))
    }

    @Test
    fun r2_redactsExtendedBearerAndUrlEncodedSecrets() {
        val bearer = AiService.redactSecrets("Auth failed: Bearer abc+def/ghi=123:xyz")
        assertFalse(bearer.contains("abc+def/ghi=123:xyz"))
        val encoded = AiService.redactSecrets("Echoed key%2Fwith%2Bchars123", explicitApiKey = "key/with+chars123")
        assertFalse(encoded.contains("key%2Fwith%2Bchars123"))
        assertTrue(encoded.contains("[REDACTED]"))
    }

    @Test
    fun readCappedBytesAcceptsExactLimitAndRejectsOverflow() {
        val service = AiService()
        val exact = kotlinx.coroutines.runBlocking {
            service.readCappedBytes(java.io.ByteArrayInputStream("12345678".toByteArray(Charsets.UTF_8)), 8)
        }
        assertEquals("12345678", String(exact!!, Charsets.UTF_8))

        var threw = false
        try {
            kotlinx.coroutines.runBlocking {
                service.readCappedBytes(java.io.ByteArrayInputStream("123456789".toByteArray(Charsets.UTF_8)), 8)
            }
        } catch (_: java.io.IOException) {
            threw = true
        }
        assertTrue("Expected IOException when stream exceeds maxBytes by 1 byte", threw)
    }
}
