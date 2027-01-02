package com.engapp.lexiflow

import com.engapp.lexiflow.data.remote.ArticleWebFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleWebFetcherTest {

    @Test
    fun extractReadableTextStripsChromeAndDecodesEntities() {
        val html = """
            <html>
              <head>
                <title>Britain&#39;s New Strategy | The Economist</title>
                <style>.nav { color: red; }</style>
                <script>console.log("ignore me");</script>
              </head>
              <body>
                <nav><a href="/">Home Menu Navigation Item Here</a></nav>
                <article>
                  <p>Policymakers face a ubiquitous challenge when trying to ameliorate entrenched inequality &amp; fiscal drag.</p>
                  <p>Pragmatic leaders prefer to iron out bottlenecks quietly rather than indulge in &ldquo;political theatre&rdquo;.</p>
                </article>
                <footer>Copyright 2026 Publisher All Rights Reserved.</footer>
              </body>
            </html>
        """.trimIndent()

        val (title, body) = ArticleWebFetcher.extractReadableTextFromHtml(html)
        assertEquals("Britain's New Strategy", title)
        assertTrue(body.contains("ubiquitous challenge"))
        assertTrue(body.contains("& fiscal drag"))
        assertTrue(body.contains("“political theatre”"))
        assertFalse(body.contains("ignore me"))
        assertFalse(body.contains("Home Menu"))
        assertFalse(body.contains("Copyright 2026"))
    }

    @Test
    fun normalizeAndValidateRejectsHttpAndPrivateAddresses() {
        assertEquals(null, ArticleWebFetcher.normalizeUrl("http://example.com/article"))
        assertEquals(null, ArticleWebFetcher.normalizeUrl("https://user:pass@example.com/a"))
        assertEquals("https://www.economist.com/a", ArticleWebFetcher.normalizeUrl("https://www.economist.com/a"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrl("https://localhost/secret"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrl("https://127.0.0.1/admin"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrl("https://10.0.0.5/internal"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrl("https://192.168.1.1/router"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrl("https://169.254.169.254/latest/meta-data"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrl("https://100.64.0.1/cgnat"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrl("https://service.local/test"))
        assertEquals(true, ArticleWebFetcher.isDisallowedAddress(java.net.InetAddress.getByAddress(
            byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0xFF.toByte(), 0xFF.toByte(), 127, 0, 0, 1)
        )))
        assertEquals(true, ArticleWebFetcher.isDisallowedAddress(java.net.InetAddress.getByAddress(
            byteArrayOf(0x00, 0x64, 0xFF.toByte(), 0x9B.toByte(), 0, 0, 0, 0, 0, 0, 0, 0, 127, 0, 0, 1)
        )))
    }

    @Test
    fun decodeEntitiesAvoidsDoubleDecodingAndHandlesSupplementaryUnicode() {
        assertEquals("&lt;b&gt;", ArticleWebFetcher.decodeHtmlEntities("&amp;lt;b&amp;gt;"))
        assertEquals("😀", ArticleWebFetcher.decodeHtmlEntities("&#128512;"))
        assertEquals("🚀", ArticleWebFetcher.decodeHtmlEntities("&#x1F680;"))
    }

    @Test
    fun truncatedUnclosedScriptTailIsStripped() {
        val html = "<p>A genuine C1-C2 article paragraph with enough length to pass filtering.</p><script>var secretPayload = 12345"
        val (_, body) = ArticleWebFetcher.extractReadableTextFromHtml(html)
        assertTrue(body.contains("genuine C1-C2 article"))
        assertFalse(body.contains("secretPayload"))
    }

    @Test
    fun publicWordPressRangeAllowedAndSpecialRangesPortsBlocked() {
        assertFalse(ArticleWebFetcher.isDisallowedAddress(java.net.InetAddress.getByName("192.0.78.24")))
        assertTrue(ArticleWebFetcher.isDisallowedAddress(java.net.InetAddress.getByName("255.255.255.255")))
        assertTrue(ArticleWebFetcher.isDisallowedAddress(java.net.InetAddress.getByName("192.0.2.1")))
        assertTrue(ArticleWebFetcher.isDisallowedAddress(java.net.InetAddress.getByName("198.51.100.1")))
        assertTrue(ArticleWebFetcher.isDisallowedAddress(java.net.InetAddress.getByName("203.0.113.1")))
        assertEquals(null, ArticleWebFetcher.normalizeUrl("https://example.com:8443/article"))
        assertEquals("https://example.com:443/article", ArticleWebFetcher.normalizeUrl("https://example.com:443/article"))
    }

    @Test
    fun linearHtmlExtractorResistsUnclosedTagRedos() {
        val evil = "<p>".repeat(40_000) + "<script>".repeat(10_000)
        val startMs = System.currentTimeMillis()
        ArticleWebFetcher.extractReadableTextFromHtml(evil)
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("Expected linear HTML extraction (<5000ms), took ${elapsedMs}ms", elapsedMs < 5_000L)
    }

    @Test
    fun r2_scriptWithComparisonsNestedScriptAndCommentsDoesNotSwallowBody() {
        val html = """
            <html>
              <head>
                <script>
                  for (var i = 0; i < n; i++) { var s = "<script>x"; }
                  <!-- unclosed html comment inside JS
                </script>
              </head>
              <body>
                <p title="a>b">This is a genuine first paragraph with enough text to be extracted cleanly.</p>
                <p>Second paragraph contains line one<br>line two and <em>ubiquitous</em> nuance.</p>
              </body>
            </html>
        """.trimIndent()
        val (_, body) = ArticleWebFetcher.extractReadableTextFromHtml(html)
        assertTrue("Expected first paragraph: $body", body.contains("genuine first paragraph"))
        assertFalse("Quoted '>' must not leak: $body", body.contains("b\">"))
        assertTrue("Break inside <p> must not glue words: $body", body.contains("line one line two"))
        assertFalse("Inline <em> should not inject double spaces: $body", body.contains("ubiquitous  nuance"))
    }

    @Test
    fun r2_unclosedTitleStopsAtBodyAndCharsetHandlesSingleQuotes() {
        val html = "<html><head><title>Open Title<body><p>Body paragraph one is long enough to be extracted properly.</p><p>Body paragraph two confirms recovery from an unclosed title element.</p></body></html>"
        val (title, body) = ArticleWebFetcher.extractReadableTextFromHtml(html)
        assertEquals("Open Title", title)
        assertTrue(body.contains("Body paragraph one"))

        val cs1 = ArticleWebFetcher.detectCharset("text/html; charset='iso-8859-2'", ByteArray(0))
        assertEquals(java.nio.charset.Charset.forName("ISO-8859-2"), cs1)
        val cs2 = ArticleWebFetcher.detectCharset(
            "text/html; charset=bogus-invalid",
            "<meta charset=\"windows-1250\">".toByteArray(Charsets.ISO_8859_1)
        )
        assertEquals(java.nio.charset.Charset.forName("windows-1250"), cs2)
    }

    @Test
    fun r3_resistsUnclosedAttrFloodHandlesApostropheScriptAttrAndCdata() {
        val flood = "<a".repeat(150_000)
        val t0 = System.currentTimeMillis()
        ArticleWebFetcher.extractReadableTextFromHtml(flood)
        val elapsed = System.currentTimeMillis() - t0
        assertTrue("Expected linear extraction (<5000ms), took ${elapsed}ms", elapsed < 5_000L)

        val html = """
            <html>
              <head>
                <script type="text/javascript">var a = 1;</script type="text/javascript">
              </head>
              <body>
                <p><img alt=O'Reilly>Real article content follows safely with plenty of words.</p>
                <![CDATA[Hidden XML payload should never leak into readable prose.]]>
                <p>Second valid paragraph confirms normal extraction continues cleanly.</p>
              </body>
            </html>
        """.trimIndent()
        val (_, body) = ArticleWebFetcher.extractReadableTextFromHtml(html)
        assertTrue("Expected real paragraph: $body", body.contains("Real article content"))
        assertTrue("Expected second paragraph: $body", body.contains("Second valid paragraph"))
        assertFalse("CDATA must be stripped: $body", body.contains("Hidden XML payload"))
    }

    @Test
    fun r4_longAttributeDoesNotPoisonPageAndCdataInsideParagraphIsStripped() {
        val longDataUri = "data:image/png;base64," + "A".repeat(4_500)
        val html = """
            <html><body>
              <img src="$longDataUri">
              <script>window.evil = 1;</script>
              <p>Lead paragraph <![CDATA[HIDDEN_XML_INSIDE_P]]> with plenty of genuine words.</p>
              <p>Second valid paragraph confirming parser recovery after long attributes.</p>
            </body></html>
        """.trimIndent()
        val (_, body) = ArticleWebFetcher.extractReadableTextFromHtml(html)
        assertTrue("Expected lead paragraph: $body", body.contains("Lead paragraph"))
        assertTrue("Expected second paragraph: $body", body.contains("Second valid paragraph"))
        assertFalse("Script must be stripped: $body", body.contains("window.evil"))
        assertFalse("CDATA inside <p> must be stripped: $body", body.contains("HIDDEN_XML_INSIDE_P"))

        val decoded = ArticleWebFetcher.decodeHtmlEntities("&pound;40bn &euro;5 &#X1F600; &#xD800; &#0;")
        assertTrue("Expected £40bn €5: $decoded", decoded.contains("£40bn €5"))
        assertTrue("Expected uppercase hex emoji: $decoded", decoded.contains("😀"))
        assertTrue("Unpaired surrogate & NUL must not decode: $decoded", decoded.contains("&#xD800;") && decoded.contains("&#0;"))
    }

    @Test
    fun r5_resistsQuadraticUnclosedQuoteAttrDoSAndResetsFirstBareGt() {
        val evil = "<a".repeat(100_000) + "=\">\""
        val t0 = System.currentTimeMillis()
        ArticleWebFetcher.extractReadableTextFromHtml(evil)
        val elapsed = System.currentTimeMillis() - t0
        assertTrue("Expected linear extraction (<5000ms), took ${elapsed}ms", elapsed < 5_000L)

        val longDataUri = "data:image/png;base64," + "A".repeat(4_200)
        val html = """<html><body><p title="a>b" data-img="$longDataUri">Real text with enough length to survive extraction.</p></body></html>"""
        val (_, body) = ArticleWebFetcher.extractReadableTextFromHtml(html)
        assertTrue("Expected clean real text: $body", body.contains("Real text with enough length"))
        assertFalse("Quoted '>' or long data-uri must not leak: $body", body.contains("data:image"))
    }

    @Test
    fun r6_unclosedTagCapDoesNotLeakScriptAndFinalOptionalParagraphPreserved() {
        val evil = "<a <a <a <a x=\" <p>Paragraph one with plenty of words.</p> <script>var secret = 12345;</script> \""
        val (_, evilBody) = ArticleWebFetcher.extractReadableTextFromHtml(evil)
        assertFalse("Script must never leak after unclosedTagMisses cap: $evilBody", evilBody.contains("secret = 12345"))

        val html5 = """
            <html><body><div>
              <p>First genuine paragraph with enough characters for extraction.</p>
              <p>Second genuine paragraph with enough characters for extraction.</p>
              <p>Third final optional-closing paragraph directly before closing div.
            </div></body></html>
        """.trimIndent()
        val (_, body5) = ArticleWebFetcher.extractReadableTextFromHtml(html5)
        assertTrue("Final HTML5 optional-closing <p> must be preserved: $body5", body5.contains("Third final optional-closing paragraph"))
    }

    @Test
    fun r7_truncatedMidTagDoesNotFlushAndBlockOpenFlushesParagraph() {
        val truncated = "<p>First opening paragraph with enough words for readable extraction.</p>" +
            "<p>Second opening paragraph with enough words for readable extraction.</p>" +
            "<p>Third paragraph truncated mid tag with enough words <a href=\"https://example.com"
        val (_, truncBody) = ArticleWebFetcher.extractReadableTextFromHtml(truncated)
        assertFalse("Truncated tag attribute must never leak: $truncBody", truncBody.contains("href"))
        assertFalse("Truncated mid-tag paragraph must not flush: $truncBody", truncBody.contains("Third paragraph truncated"))
        assertTrue(truncBody.contains("First opening paragraph"))
        assertTrue(truncBody.contains("Second opening paragraph"))

        val blockOpen = "<p>First paragraph without close before div with enough characters." +
            "<div>Second block paragraph inside div with enough characters.</div>"
        val (_, blockBody) = ArticleWebFetcher.extractReadableTextFromHtml(blockOpen)
        assertTrue("Expected two separate paragraphs separated on open div: $blockBody", blockBody.contains("\n\n"))
        assertTrue(blockBody.contains("First paragraph without close"))
        assertTrue(blockBody.contains("Second block paragraph inside div"))
    }

    @Test
    fun r14_validatingDnsThrowsIoExceptionUnderAsyncEnqueue() {
        val dns = ArticleWebFetcher.createValidatingDns {
            arrayOf(java.net.InetAddress.getByName("127.0.0.1"))
        }
        val client = okhttp3.OkHttpClient.Builder().dns(dns).build()
        val req = okhttp3.Request.Builder().url("https://rebind.example.test/article").build()
        val latch = java.util.concurrent.CountDownLatch(1)
        val capturedFailure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        client.newCall(req).enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                capturedFailure.set(e)
                latch.countDown()
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                response.close()
                latch.countDown()
            }
        })
        assertTrue("Async OkHttp call must invoke onFailure instead of crashing dispatcher", latch.await(5, java.util.concurrent.TimeUnit.SECONDS))
        val err = capturedFailure.get()
        assertTrue("Expected DisallowedHostException (IOException), got: $err", err is ArticleWebFetcher.Companion.DisallowedHostException)

        val metaDns = ArticleWebFetcher.createValidatingDns {
            arrayOf(java.net.InetAddress.getByName("169.254.169.254"))
        }
        val metaErr = runCatching { metaDns.lookup("metadata.example.test") }.exceptionOrNull()
        assertTrue("Expected DisallowedHostException for metadata IP, got: $metaErr", metaErr is ArticleWebFetcher.Companion.DisallowedHostException)
    }

    @Test
    fun r14_validatePublicHttpsUrlSyntaxAllowsUnknownDomainWithoutDnsCall() {
        assertEquals(
            "https://nonexistent.invalid/story",
            ArticleWebFetcher.validatePublicHttpsUrlSyntax("https://nonexistent.invalid/story")
        )
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrlSyntax("https://127.0.0.1/story"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrlSyntax("https://localhost/story"))
        assertEquals(null, ArticleWebFetcher.validatePublicHttpsUrlSyntax("http://example.com/story"))
    }
}
