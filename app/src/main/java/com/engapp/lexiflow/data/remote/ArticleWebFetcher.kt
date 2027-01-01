package com.engapp.lexiflow.data.remote

import com.engapp.lexiflow.ui.i18n.AppLang
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resumeWithException

data class FetchedArticle(
    val title: String,
    val body: String,
    val sourceUrl: String
)

class ArticleWebFetcher(
    private val hostResolver: (String) -> Array<InetAddress> = { InetAddress.getAllByName(it) },
    baseHttpClient: OkHttpClient = defaultBaseHttpClient()
) {
    private val httpClient: OkHttpClient = baseHttpClient.newBuilder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .dns(createValidatingDns(hostResolver))
        .build()

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun Call.awaitResponse(): Response {
        val call = this
        return suspendCancellableCoroutine { cont ->
            val ref = AtomicReference<Response?>(null)
            cont.invokeOnCancellation {
                runCatching { call.cancel() }
                ref.getAndSet(null)?.let { runCatching { it.close() } }
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    ref.set(response)
                    if (cont.isActive) {
                        cont.resume(response) { _, res, _ -> runCatching { res.close() } }
                    } else {
                        ref.getAndSet(null)?.let { runCatching { it.close() } }
                    }
                }
            })
        }
    }

    suspend fun fetchArticle(rawUrl: String, lang: AppLang = AppLang.PL): Result<FetchedArticle> = withContext(Dispatchers.IO) {
        val initialUrl = normalizeUrl(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException(
                    lang.pick(
                        "Podaj poprawny publiczny adres artykułu https://.",
                        "Enter a valid public https:// article URL."
                    )
                )
            )

        try {
            var currentUrl = initialUrl
            var redirects = 0
            while (redirects <= MAX_REDIRECTS) {
                currentCoroutineContext().ensureActive()
                validatePublicHttpsUrlSyntax(currentUrl)
                    ?: return@withContext Result.failure(
                        SecurityException(
                            lang.pick(
                                "Zablokowano niedozwolony lub prywatny adres URL. Użyj publicznego adresu https://.",
                                "Blocked disallowed or private URL. Use a public https:// article address."
                            )
                        )
                    )
                if (hostResolver !== DEFAULT_HOST_RESOLVER) {
                    val uri = runCatching { URI(currentUrl) }.getOrNull()
                    val host = uri?.host?.lowercase()?.trimEnd('.')
                    if (host.isNullOrBlank()) {
                        return@withContext Result.failure(
                            SecurityException(
                                lang.pick(
                                    "Zablokowano niedozwolony lub prywatny adres URL. Użyj publicznego adresu https://.",
                                    "Blocked disallowed or private URL. Use a public https:// article address."
                                )
                            )
                        )
                    }
                    val addrs = hostResolver(host)
                    if (addrs.isEmpty() || addrs.any { isDisallowedAddress(it) }) {
                        return@withContext Result.failure(
                            SecurityException(
                                lang.pick(
                                    "Zablokowano niedozwolony lub prywatny adres URL. Użyj publicznego adresu https://.",
                                    "Blocked disallowed or private URL. Use a public https:// article address."
                                )
                            )
                        )
                    }
                }

                val req = Request.Builder()
                    .url(currentUrl)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    )
                    .header("Accept", "text/html,application/xhtml+xml;q=0.9,text/plain;q=0.5,*/*;q=0.1")
                    .get()
                    .build()

                val call = httpClient.newCall(req)
                val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
                    if (cause != null) runCatching { call.cancel() }
                }
                val nextUrl: String? = try {
                    call.awaitResponse().use { resp ->
                        if (resp.code in 300..399) {
                            val location = resp.header("Location")?.trim().orEmpty()
                            if (location.isBlank() || redirects >= MAX_REDIRECTS) {
                                error(
                                    lang.pick(
                                        "Zbyt wiele przekierowań podczas ładowania artykułu. Wklej tekst ręcznie.",
                                        "Too many redirects while loading article. Try pasting the text directly."
                                    )
                                )
                            }
                            val resolved = runCatching { URI(currentUrl).resolve(location).toString() }.getOrNull()
                                ?: error(
                                    lang.pick(
                                        "Nieprawidłowe przekierowanie z adresu artykułu.",
                                        "Invalid redirect URL from article host."
                                    )
                                )
                            return@use resolved
                        }

                        if (!resp.isSuccessful) {
                            error(
                                lang.pick(
                                    "Błąd HTTP ${resp.code} podczas ładowania artykułu. Wklej tekst ręcznie.",
                                    "HTTP ${resp.code} while loading article. Try pasting the text directly."
                                )
                            )
                        }

                        val contentType = resp.header("Content-Type").orEmpty()
                        if (contentType.isNotBlank() && !isReadableContentType(contentType)) {
                            error(
                                lang.pick(
                                    "Nieobsługiwany typ treści ($contentType). Wklej tekst artykułu ręcznie.",
                                    "Unsupported content type ($contentType). Copy & paste the article text instead."
                                )
                            )
                        }

                        val bytes = resp.body?.byteStream()?.use { stream ->
                            readCapped(stream, MAX_HTML_BYTES)
                        } ?: error(lang.pick("Pusta odpowiedź z podanego adresu URL.", "Empty response from URL."))

                        val charset = detectCharset(contentType, bytes)
                        val html = String(bytes, charset)
                        val (title, body) = if (contentType.contains("text/plain", ignoreCase = true)) {
                            "" to html.replace("\r\n", "\n").trim().take(MAX_BODY_CHARS)
                        } else {
                            extractReadableTextFromHtml(html)
                        }
                        if (body.length < 40) {
                            error(
                                lang.pick(
                                    "Nie udało się wyciągnąć treści artykułu (strona może wymagać JS lub logowania). Wklej tekst ręcznie.",
                                    "Could not extract article text (site may require JS or login). Copy & paste the article text instead."
                                )
                            )
                        }
                        return@withContext Result.success(
                            FetchedArticle(title = title, body = body, sourceUrl = currentUrl)
                        )
                    }
                } finally {
                    cancelHandle.dispose()
                }

                if (nextUrl != null) {
                    currentUrl = nextUrl
                    redirects++
                } else {
                    break
                }
            }
            Result.failure(
                IllegalStateException(
                    lang.pick(
                        "Zbyt wiele przekierowań podczas ładowania artykułu. Wklej tekst ręcznie.",
                        "Too many redirects while loading article. Try pasting the text directly."
                    )
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: DisallowedHostException) {
            Result.failure(
                SecurityException(
                    lang.pick(
                        "Zablokowano niedozwolony lub prywatny adres URL. Użyj publicznego adresu https://.",
                        "Blocked disallowed or private URL. Use a public https:// article address."
                    )
                )
            )
        } catch (_: java.net.UnknownHostException) {
            Result.failure(
                java.net.UnknownHostException(
                    lang.pick(
                        "Nie udało się rozpoznać hosta. Sprawdź połączenie z internetem i adres URL.",
                        "Could not resolve host. Check your internet connection and URL."
                    )
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun readCapped(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            currentCoroutineContext().ensureActive()
            val read = stream.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    companion object {
        private const val MAX_HTML_BYTES = 1_500_000
        private const val MAX_BODY_CHARS = 12_000
        private const val MAX_REDIRECTS = 5

        private val STRIP_BLOCK_TAGS = setOf(
            "script", "style", "noscript", "svg", "nav", "footer", "header", "aside"
        )
        private val RAW_TEXT_STRIP_TAGS = setOf("script", "style")
        private val BLOCK_BREAK_TAGS = setOf(
            "div", "br", "p", "li", "h1", "h2", "h3", "h4", "h5", "h6", "tr", "blockquote",
            "article", "section", "main", "td", "th", "figcaption", "dd", "pre",
            "ul", "ol", "body", "html"
        )
        private val FLUSH_ON_OPEN_TAGS = setOf(
            "h1", "h2", "h3", "h4", "h5", "h6", "div", "section", "article", "ul", "ol",
            "header", "footer", "nav", "aside"
        )
        private val FLUSH_ON_CLOSE_TAGS = setOf(
            "div", "article", "section", "main", "body", "html", "li", "blockquote"
        )
        private val INLINE_TAGS = setOf(
            "a", "em", "strong", "b", "i", "span", "sup", "sub", "small", "code", "mark", "abbr", "u", "s", "time", "cite", "q"
        )
        private val whitespaceRegex = Regex("\\s+")
        private val numericEntityRegex = Regex("&#(\\d+);")
        private val hexEntityRegex = Regex("&#x([0-9a-fA-F]+);", RegexOption.IGNORE_CASE)
        private val charsetHeaderRegex = Regex("charset\\s*=\\s*[\"']?([A-Za-z0-9._-]+)[\"']?", RegexOption.IGNORE_CASE)
        private val metaCharsetRegex = Regex("<meta[^<>]+charset\\s*=\\s*[\"']?([A-Za-z0-9._-]+)", RegexOption.IGNORE_CASE)

        private fun defaultBaseHttpClient(): OkHttpClient = OkHttpClient.Builder().build()

        internal class DisallowedHostException(message: String) : java.net.UnknownHostException(message)

        private val DEFAULT_HOST_RESOLVER: (String) -> Array<InetAddress> = { InetAddress.getAllByName(it) }

        internal fun createValidatingDns(
            resolver: (String) -> Array<InetAddress> = DEFAULT_HOST_RESOLVER
        ): Dns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val addrs = resolver(hostname)
                if (addrs.isEmpty() || addrs.any { isDisallowedAddress(it) }) {
                    throw DisallowedHostException("Disallowed or private destination host.")
                }
                return addrs.toList()
            }
        }

        internal val validatingDns: Dns = createValidatingDns()

        internal fun validatePublicHttpsUrlSyntax(url: String): String? {
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.userInfo != null) return null
            if (uri.port != -1 && uri.port != 443) return null
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
            if (host.isBlank()) return null
            if (host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")) {
                return null
            }
            if (isDisallowedIpLiteral(host)) return null
            return uri.toString()
        }

        internal fun normalizeUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val withScheme = when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("http://", ignoreCase = true) -> return null
                trimmed.contains('.') && !trimmed.contains(' ') && !trimmed.contains("://") -> "https://$trimmed"
                else -> return null
            }
            val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            if (uri.host.isNullOrBlank()) return null
            if (uri.userInfo != null) return null
            if (uri.port != -1 && uri.port != 443) return null
            return uri.toString()
        }

        internal fun validatePublicHttpsUrl(
            url: String,
            resolver: (String) -> Array<InetAddress> = DEFAULT_HOST_RESOLVER
        ): String? {
            val checked = validatePublicHttpsUrlSyntax(url) ?: return null
            val host = URI(checked).host?.lowercase()?.trimEnd('.') ?: return null
            val addresses = runCatching { resolver(host) }.getOrNull() ?: return null
            if (addresses.isEmpty() || addresses.any { isDisallowedAddress(it) }) return null
            return checked
        }

        private fun isDisallowedIpLiteral(host: String): Boolean {
            val unbracketed = host.removePrefix("[").removeSuffix("]")
            val looksIpv4 = unbracketed.matches(Regex("^\\d{1,3}(\\.\\d{1,3}){3}$"))
            val looksIpv6 = unbracketed.contains(':')
            if (!looksIpv4 && !looksIpv6) return false
            val addr = runCatching { InetAddress.getByName(unbracketed) }.getOrNull() ?: return true
            return isDisallowedAddress(addr)
        }

        internal fun isDisallowedAddress(addr: InetAddress): Boolean {
            if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress || addr.isMulticastAddress
            ) {
                return true
            }
            if (addr is Inet4Address) {
                val b = addr.address
                val o0 = b[0].toInt() and 0xFF
                val o1 = b[1].toInt() and 0xFF
                val o2 = b[2].toInt() and 0xFF
                // 0.0.0.0/8, 100.64.0.0/10 (CGNAT), 169.254.0.0/16, 192.0.0.0/24, 192.0.2.0/24 (TEST-NET-1),
                // 192.88.99.0/24 (6to4 relay), 198.18.0.0/15, 198.51.100.0/24 (TEST-NET-2),
                // 203.0.113.0/24 (TEST-NET-3), 240.0.0.0/4 (reserved + 255.255.255.255)
                if (o0 == 0 || o0 >= 240) return true
                if (o0 == 100 && o1 in 64..127) return true
                if (o0 == 169 && o1 == 254) return true
                if (o0 == 192 && o1 == 0 && (o2 == 0 || o2 == 2)) return true
                if (o0 == 192 && o1 == 88 && o2 == 99) return true
                if (o0 == 198 && (o1 == 18 || o1 == 19)) return true
                if (o0 == 198 && o1 == 51 && o2 == 100) return true
                if (o0 == 203 && o1 == 0 && o2 == 113) return true
            }
            if (addr is Inet6Address) {
                val b = addr.address
                val b0 = b[0].toInt() and 0xFF
                val b1 = b[1].toInt() and 0xFF
                val b2 = b[2].toInt() and 0xFF
                val b3 = b[3].toInt() and 0xFF
                val b4 = b[4].toInt() and 0xFF
                val b5 = b[5].toInt() and 0xFF
                // Unique local fc00::/7
                if (b0 in 0xFC..0xFD) return true
                // Discard-only 100::/64 (RFC 6666)
                if (b0 == 0x01 && b1 == 0x00 && (2..7).all { b[it].toInt() == 0 }) return true
                // 6to4 (2002::/16) and Teredo (2001:0000::/32)
                if (b0 == 0x20 && b1 == 0x02) return true
                if (b0 == 0x20 && b1 == 0x01 && b2 == 0 && b3 == 0) return true
                // NAT64 (64:ff9b::/96 and local-use 64:ff9b:1::/48)
                if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B && b4 == 0 && b5 == 0) return true
                if (b0 == 0x00 && b1 == 0x64 && b2 == 0xFF && b3 == 0x9B && b4 == 0 && b5 == 1) return true
                // IPv4-mapped (::ffff:a.b.c.d), IPv4-translated (::ffff:0:a.b.c.d), IPv4-compatible (::a.b.c.d)
                val firstEightZero = (0..7).all { b[it].toInt() == 0 }
                val b8 = b[8].toInt() and 0xFF
                val b9 = b[9].toInt() and 0xFF
                val b10 = b[10].toInt() and 0xFF
                val b11 = b[11].toInt() and 0xFF
                val isV4Mapped = firstEightZero && b8 == 0 && b9 == 0 && b10 == 0xFF && b11 == 0xFF
                val isV4Compat = firstEightZero && b8 == 0 && b9 == 0 && b10 == 0 && b11 == 0
                val isV4Translated = firstEightZero && b8 == 0xFF && b9 == 0xFF && b10 == 0 && b11 == 0
                if (isV4Mapped || isV4Compat || isV4Translated) {
                    val v4 = InetAddress.getByAddress(b.copyOfRange(12, 16))
                    if (isDisallowedAddress(v4)) return true
                }
            }
            return false
        }

        private fun isReadableContentType(contentType: String): Boolean {
            val mime = contentType.substringBefore(';').trim().lowercase()
            return mime == "text/html" || mime == "application/xhtml+xml" || mime == "text/plain"
        }

        internal fun detectCharset(contentType: String, bytes: ByteArray): Charset {
            val fromHeader = charsetHeaderRegex.find(contentType)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { runCatching { Charset.isSupported(it) }.getOrDefault(false) }
            val fromMeta = if (fromHeader == null) {
                val head = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
                metaCharsetRegex.find(head)?.groupValues?.getOrNull(1)?.trim()
                    ?.takeIf { runCatching { Charset.isSupported(it) }.getOrDefault(false) }
            } else null
            val name = fromHeader ?: fromMeta ?: return Charsets.UTF_8
            return runCatching { Charset.forName(name) }.getOrDefault(Charsets.UTF_8)
        }

        private fun findRawTextCloseEnd(html: String, startIdx: Int, tagName: String): Int {
            val len = html.length
            val needleLen = tagName.length
            var pos = startIdx
            while (pos < len) {
                val lt = html.indexOf('<', pos)
                if (lt == -1) return len
                if (lt + 2 + needleLen <= len &&
                    html[lt + 1] == '/' &&
                    html.regionMatches(lt + 2, tagName, 0, needleLen, ignoreCase = true)
                ) {
                    val afterName = lt + 2 + needleLen
                    if (afterName < len &&
                        (html[afterName] == '>' || html[afterName] == '/' || html[afterName].isWhitespace())
                    ) {
                        val gt = html.indexOf('>', afterName)
                        return if (gt != -1) gt + 1 else len
                    }
                }
                pos = lt + 1
            }
            return len
        }

        private fun findTagEndQuoteAware(html: String, startIdx: Int): Int {
            val len = html.length
            var quote = '\u0000'
            var afterEquals = false
            var firstBareGt = -1
            var quoteStart = -1
            var p = startIdx
            while (p < len) {
                val c = html[p]
                if (quote != '\u0000') {
                    if (firstBareGt == -1 && c == '>') firstBareGt = p
                    if (c == quote) {
                        quote = '\u0000'
                        quoteStart = -1
                        firstBareGt = -1
                        afterEquals = false
                    } else if (p - quoteStart > 4096) {
                        // Very long or unclosed attribute quote: resume at first bare '>' or next '>'
                        return if (firstBareGt != -1) firstBareGt else html.indexOf('>', p)
                    }
                } else {
                    when {
                        c == '=' -> afterEquals = true
                        c.isWhitespace() -> Unit
                        (c == '"' || c == '\'') && afterEquals -> {
                            quote = c
                            quoteStart = p
                            afterEquals = false
                        }
                        c == '>' -> return p
                        else -> afterEquals = false
                    }
                }
                p++
            }
            return if (quote != '\u0000') firstBareGt else -1
        }

        /**
         * Linear O(N) single-pass HTML readable text extractor.
         * Immune to quadratic/exponential ReDoS on unclosed or malformed tags.
         */
        fun extractReadableTextFromHtml(html: String): Pair<String, String> {
            val len = html.length
            val titleBuf = StringBuilder()
            val paragraphs = ArrayList<String>()
            val paraBuf = StringBuilder()
            val fallbackBuf = StringBuilder()

            var inTitle = false
            var titleDone = false
            var skipTag: String? = null
            var skipDepth = 0
            var inParagraph = false
            val lastGt = html.lastIndexOf('>')
            var unclosedTagMisses = 0
            var truncatedMidTag = false

            var i = 0
            while (i < len) {
                // HTML5 raw-text elements (<script>, <style>) never nest and ignore comments/comparisons.
                if (skipTag != null && skipTag in RAW_TEXT_STRIP_TAGS) {
                    i = findRawTextCloseEnd(html, i, skipTag)
                    skipTag = null
                    skipDepth = 0
                    continue
                }

                val ch = html[i]
                if (ch == '<') {
                    // Handle HTML comments properly (comments can contain '>' before '-->')
                    if (i + 3 < len && html[i + 1] == '!' && html[i + 2] == '-' && html[i + 3] == '-') {
                        val commentEnd = html.indexOf("-->", i + 4)
                        if (commentEnd == -1) break
                        i = commentEnd + 3
                        continue
                    }
                    // Handle XHTML <![CDATA[...]]> sections as bogus comments in text/html
                    if (i + 8 < len && html.regionMatches(i, "<![CDATA[", 0, 9, ignoreCase = false)) {
                        val cdataEnd = html.indexOf("]]>", i + 9)
                        if (cdataEnd == -1) break
                        i = cdataEnd + 3
                        continue
                    }
                    // If '<' is not followed by a plausible tag start, emit literal '<'
                    if (unclosedTagMisses >= 4) {
                        break
                    }
                    val nextCh = if (i + 1 < len) html[i + 1] else ' '
                    val looksLikeTagStart = nextCh.isLetter() || nextCh == '/' || nextCh == '!' || nextCh == '?'
                    if (i >= lastGt && looksLikeTagStart) {
                        truncatedMidTag = true
                        break
                    }
                    if (!looksLikeTagStart) {
                        if (skipTag == null) {
                            if (inTitle && titleBuf.length < 300) titleBuf.append(ch)
                            else if (!inTitle) {
                                if (inParagraph) paraBuf.append(ch)
                                fallbackBuf.append(ch)
                            }
                        }
                        i++
                        continue
                    }
                    val gt = findTagEndQuoteAware(html, i + 1)
                    if (gt == -1) {
                        unclosedTagMisses++
                        if (skipTag == null) {
                            if (inTitle && titleBuf.length < 300) titleBuf.append(ch)
                            else if (!inTitle) {
                                if (inParagraph) paraBuf.append(ch)
                                fallbackBuf.append(ch)
                            }
                        }
                        i++
                        continue
                    }
                    // Parse tag name cleanly (O(tag length))
                    var pos = i + 1
                    val isClosing = pos < gt && html[pos] == '/'
                    if (isClosing) pos++
                    val isCommentOrDecl = pos < gt && (html[pos] == '!' || html[pos] == '?')
                    if (!isCommentOrDecl) {
                        val nameStart = pos
                        while (pos < gt) {
                            val tc = html[pos]
                            if (tc.isLetterOrDigit() || tc == '-' || tc == ':') {
                                pos++
                            } else {
                                break
                            }
                        }
                        if (pos > nameStart) {
                            val tagName = html.substring(nameStart, pos).lowercase()
                            val selfClosing = !isClosing && gt > i + 1 && html[gt - 1] == '/'

                            if (skipTag != null) {
                                if (tagName == skipTag) {
                                    if (isClosing) {
                                        skipDepth--
                                        if (skipDepth <= 0) {
                                            skipTag = null
                                            skipDepth = 0
                                        }
                                    } else if (!selfClosing) {
                                        skipDepth++
                                    }
                                }
                            } else {
                                if (inTitle && ((isClosing && tagName == "head") || (!isClosing && tagName == "body"))) {
                                    inTitle = false
                                    titleDone = true
                                }
                                if (!isClosing && !selfClosing && tagName in STRIP_BLOCK_TAGS) {
                                    skipTag = tagName
                                    skipDepth = 1
                                    if (inParagraph) {
                                        val cleanP = normalizeExtractedText(paraBuf.toString())
                                        if (cleanP.length >= 35) paragraphs.add(cleanP)
                                        paraBuf.setLength(0)
                                        inParagraph = false
                                    }
                                } else if (tagName == "title" && !titleDone) {
                                    if (!isClosing && !selfClosing) {
                                        inTitle = true
                                    } else if (isClosing && inTitle) {
                                        inTitle = false
                                        titleDone = true
                                    }
                                } else if (tagName == "p") {
                                    if (!isClosing && !selfClosing) {
                                        if (inParagraph) {
                                            val cleanP = normalizeExtractedText(paraBuf.toString())
                                            if (cleanP.length >= 35) paragraphs.add(cleanP)
                                            paraBuf.setLength(0)
                                        }
                                        inParagraph = true
                                        fallbackBuf.append('\n')
                                    } else if (isClosing) {
                                        if (inParagraph) {
                                            val cleanP = normalizeExtractedText(paraBuf.toString())
                                            if (cleanP.length >= 35) paragraphs.add(cleanP)
                                            paraBuf.setLength(0)
                                            inParagraph = false
                                        }
                                        fallbackBuf.append('\n')
                                    }
                                } else if (tagName in BLOCK_BREAK_TAGS) {
                                    if (inParagraph) {
                                        if ((isClosing && tagName in FLUSH_ON_CLOSE_TAGS) || (!isClosing && tagName in FLUSH_ON_OPEN_TAGS)) {
                                            val cleanP = normalizeExtractedText(paraBuf.toString())
                                            if (cleanP.length >= 35) paragraphs.add(cleanP)
                                            paraBuf.setLength(0)
                                            inParagraph = false
                                        } else if (paraBuf.isNotEmpty() && !paraBuf.last().isWhitespace()) {
                                            paraBuf.append(' ')
                                        }
                                    }
                                    fallbackBuf.append('\n')
                                } else if (tagName !in INLINE_TAGS) {
                                    if (inTitle && titleBuf.length < 300) titleBuf.append(' ')
                                    if (inParagraph && paraBuf.isNotEmpty() && !paraBuf.last().isWhitespace()) {
                                        paraBuf.append(' ')
                                    }
                                    fallbackBuf.append(' ')
                                }
                            }
                        }
                    }
                    i = gt + 1
                    continue
                }

                if (skipTag == null) {
                    if (inTitle) {
                        if (titleBuf.length < 300) titleBuf.append(ch)
                    } else {
                        if (inParagraph) paraBuf.append(ch)
                        fallbackBuf.append(ch)
                    }
                }
                i++
            }

            // Flush final HTML5 optional-closing <p> when EOF was reached cleanly (not truncated mid-tag)
            if (!truncatedMidTag && skipTag == null && inParagraph && unclosedTagMisses == 0 && paraBuf.isNotEmpty()) {
                val cleanP = normalizeExtractedText(paraBuf.toString())
                if (cleanP.length >= 35) paragraphs.add(cleanP)
                paraBuf.setLength(0)
            }
            val cleanedTitle = normalizeExtractedText(titleBuf.toString()).let { t ->
                val sepIdx = listOf(" | ", " — ", " - ").map { t.indexOf(it) }.filter { it > 16 }.minOrNull()
                if (sepIdx != null) t.substring(0, sepIdx).trim() else t
            }

            val distinctParagraphs = paragraphs.distinct()
            val body = if (distinctParagraphs.size >= 2) {
                distinctParagraphs.joinToString("\n\n")
            } else {
                decodeHtmlEntities(fallbackBuf.toString())
                    .lines()
                    .map { it.replace(whitespaceRegex, " ").trim() }
                    .filter { it.length >= 35 }
                    .distinct()
                    .joinToString("\n\n")
            }.take(MAX_BODY_CHARS)

            return cleanedTitle to body
        }

        private fun normalizeExtractedText(raw: String): String =
            decodeHtmlEntities(raw).replace(whitespaceRegex, " ").trim()

        fun decodeHtmlEntities(input: String): String {
            var s = input
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ")
                .replace("&rsquo;", "’")
                .replace("&lsquo;", "‘")
                .replace("&rdquo;", "”")
                .replace("&ldquo;", "“")
                .replace("&mdash;", "—")
                .replace("&ndash;", "–")
                .replace("&hellip;", "…")
                .replace("&pound;", "£")
                .replace("&euro;", "€")
                .replace("&bull;", "•")
                .replace("&middot;", "·")

            s = numericEntityRegex.replace(s) { m ->
                val cp = m.groupValues[1].toIntOrNull()
                if (cp != null && isSafeHtmlCodePoint(cp)) String(Character.toChars(cp)) else m.value
            }
            s = hexEntityRegex.replace(s) { m ->
                val cp = m.groupValues[1].toIntOrNull(16)
                if (cp != null && isSafeHtmlCodePoint(cp)) String(Character.toChars(cp)) else m.value
            }
            // Decode &amp; LAST to avoid double-decoding e.g. "&amp;lt;" -> "&lt;" (not "<")
            return s.replace("&amp;", "&")
        }

        private fun isSafeHtmlCodePoint(cp: Int): Boolean =
            cp in 0x09..0x10FFFF &&
                cp !in 0xD800..0xDFFF &&
                (cp >= 0x20 || cp == 0x09 || cp == 0x0A || cp == 0x0D)
    }
}
