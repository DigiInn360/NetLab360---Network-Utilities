package com.digiinn360.netlab.core.network.upnp

import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.net.NoOpNetworkBinder
import com.digiinn360.netlab.core.network.net.newTcpSocket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.Charset

/** Fetches a device description. Implementations must only contact the given LAN location. */
fun interface UpnpDescriptionFetcher {
    /** Returns the response body as text; throws an IOException on any failure. */
    suspend fun fetch(location: UpnpLocation): String
}

/**
 * Minimal HTTP/1.1 GET over a plain socket, bounded at every step: connect and read timeouts,
 * a 64 KB body cap, no redirects, and a hard refusal of anything [UpnpUrlPolicy] does not accept.
 * The socket is bound to the selected local network when the destination is on it.
 */
class SocketUpnpDescriptionFetcher(
    private val networkBinder: NetworkBinder = NoOpNetworkBinder,
    private val socketFactory: () -> Socket = { Socket() },
) : UpnpDescriptionFetcher {
    override suspend fun fetch(location: UpnpLocation): String {
        // Defence in depth: the accumulator already filtered, but never trust a caller-built location.
        if (!UpnpUrlPolicy.isLanAddress(location.host)) {
            throw UpnpFetchException(UpnpFetchException.Reason.NON_LOCAL, "Refusing non-local description host")
        }
        val socket = networkBinder.newTcpSocket(location.host, socketFactory)
        val raw =
            try {
                coroutineScope {
                    // Blocking socket reads ignore thread interrupts; closing the socket is what
                    // unblocks them, so a watcher closes it as soon as this fetch is cancelled.
                    val closer = launch { closeWhenCancelled(socket) }
                    try {
                        runInterruptible(Dispatchers.IO) { exchange(socket, location) }
                    } finally {
                        closer.cancel()
                    }
                }
            } finally {
                runCatching { socket.close() }
            }
        return UpnpHttpResponse.decodeBody(raw, UpnpLimits.MAX_DESCRIPTION_BYTES)
    }

    private suspend fun closeWhenCancelled(socket: Socket) {
        try {
            awaitCancellation()
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun exchange(
        socket: Socket,
        location: UpnpLocation,
    ): ByteArray {
        socket.soTimeout = UpnpLimits.READ_TIMEOUT_MS
        socket.connect(InetSocketAddress(location.host, location.port), UpnpLimits.CONNECT_TIMEOUT_MS)
        socket.getOutputStream().apply {
            write(UpnpHttpResponse.buildRequest(location))
            flush()
        }
        return readBounded(socket.getInputStream(), UpnpLimits.MAX_DESCRIPTION_BYTES + HEADER_ALLOWANCE_BYTES)
    }

    /**
     * Reads until the response is complete or the peer closes. The head is parsed once, when its
     * end first arrives; after that each read only checks the framing it declared.
     */
    private fun readBounded(
        input: InputStream,
        limit: Int,
    ): ByteArray {
        val out = ExposedByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        var framing: UpnpHttpResponse.Framing? = null
        var complete = false
        while (!complete) {
            val before = out.size()
            val read = input.read(buffer)
            if (read < 0) break
            if (before + read > limit) {
                throw UpnpFetchException(UpnpFetchException.Reason.TOO_LARGE, "Description exceeds $limit bytes")
            }
            out.write(buffer, 0, read)
            if (framing == null) framing = UpnpHttpResponse.framingOf(out.bytes(), out.size())
            // Servers that ignore "Connection: close" would otherwise hold the read until timeout.
            complete = framing?.let { UpnpHttpResponse.isComplete(out.bytes(), out.size(), it, before) } == true
        }
        return out.toByteArray()
    }

    /** Lets the read loop inspect what has arrived without copying it on every read. */
    private class ExposedByteArrayOutputStream : ByteArrayOutputStream() {
        fun bytes(): ByteArray = buf
    }

    private companion object {
        const val BUFFER_BYTES = 4_096
        const val HEADER_ALLOWANCE_BYTES = 8_192
    }
}

/** Pure HTTP/1.1 request building and response decoding for description fetches. */
object UpnpHttpResponse {
    private const val HTTP_OK = 200
    private const val MAX_HEAD_BYTES = 8_192
    private const val RADIX_HEX = 16
    private val headerEnd = "\r\n\r\n".toByteArray(Charsets.ISO_8859_1)
    private val charsetPattern = Regex("charset=\"?([A-Za-z0-9._-]+)\"?", RegexOption.IGNORE_CASE)
    private val prologEncodingPattern =
        Regex("^\\s*<\\?xml[^>]*?encoding\\s*=\\s*[\"']([A-Za-z0-9._-]+)[\"']")
    private const val PROLOG_SNIFF_BYTES = 200
    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    fun buildRequest(location: UpnpLocation): ByteArray {
        val hostHeader = if (location.host.contains(':')) "[${location.host}]" else location.host
        val request =
            "GET ${location.requestTarget} HTTP/1.1\r\n" +
                "Host: $hostHeader:${location.port}\r\n" +
                "User-Agent: Android UPnP/1.1 NetLab360/1.0\r\n" +
                "Accept: text/xml, application/xml\r\n" +
                "Connection: close\r\n" +
                "\r\n"
        return request.toByteArray(Charsets.US_ASCII)
    }

    /** How the body of a response ends, read once from its head. */
    class Framing(
        /** Index of the first body byte. */
        val bodyStart: Int,
        val contentLength: Long?,
        val chunked: Boolean,
    )

    /** The framing of the first [length] bytes of [raw], or null until the whole head has arrived. */
    fun framingOf(
        raw: ByteArray,
        length: Int = raw.size,
    ): Framing? {
        val split = indexOf(raw, headerEnd, end = length)
        if (split < 0) return null
        val lines = String(raw, 0, split, Charsets.ISO_8859_1).lowercase().split("\r\n")
        val contentLength =
            lines
                .firstOrNull { it.startsWith("content-length:") }
                ?.substringAfter(':')
                ?.trim()
                ?.toLongOrNull()
        // Only the Transfer-Encoding header itself decides chunking, not "chunked" anywhere in the head.
        val chunked =
            lines.any { it.startsWith("transfer-encoding:") && it.substringAfter(':').contains("chunked") }
        return Framing(split + headerEnd.size, contentLength, chunked)
    }

    /**
     * True once the first [length] bytes of [raw] hold the whole response. [searchFrom] is how many
     * bytes were already checked, so a chunked body is not scanned from the start on every read.
     */
    fun isComplete(
        raw: ByteArray,
        length: Int,
        framing: Framing,
        searchFrom: Int = 0,
    ): Boolean =
        when {
            framing.chunked -> {
                // The last chunk may follow the head directly, sharing its final CRLF.
                val from = maxOf(framing.bodyStart - CRLF.size, searchFrom - lastChunk.size)
                indexOf(raw, lastChunk, from, length) >= 0
            }

            framing.contentLength != null -> {
                length - framing.bodyStart >= framing.contentLength
            }

            else -> {
                false
            }
        }

    /** True once [raw] holds the whole response: Content-Length reached, or the last chunk seen. */
    fun isComplete(raw: ByteArray): Boolean = framingOf(raw)?.let { isComplete(raw, raw.size, it) } == true

    /** Decodes a full HTTP response: status 200 only, chunked or plain, at most [maxBodyBytes]. */
    fun decodeBody(
        raw: ByteArray,
        maxBodyBytes: Int,
    ): String {
        val split = indexOf(raw, headerEnd).takeIf { it in 0..MAX_HEAD_BYTES } ?: malformed("No HTTP header end")
        val head = String(raw, 0, split, Charsets.ISO_8859_1).split("\r\n")
        val status =
            head
                .first()
                .split(' ')
                .getOrNull(1)
                ?.toIntOrNull()
        if (status != HTTP_OK) {
            throw UpnpFetchException(UpnpFetchException.Reason.HTTP_STATUS, "HTTP status $status")
        }
        val headers =
            head
                .drop(1)
                .filter { it.indexOf(':') > 0 }
                .associate { line -> line.substringBefore(':').trim().lowercase() to line.substringAfter(':').trim() }
        val payload = raw.copyOfRange(split + headerEnd.size, raw.size)
        val chunked = headers["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true
        val body = if (chunked) dechunk(payload, maxBodyBytes) else payload
        val declared = headers["content-length"]?.toLongOrNull()
        val useDeclaredLength = !chunked && declared != null && declared in 0..body.size.toLong()
        val trimmed = if (useDeclaredLength) body.copyOf(requireNotNull(declared).toInt()) else body
        if (trimmed.size > maxBodyBytes) {
            throw UpnpFetchException(UpnpFetchException.Reason.TOO_LARGE, "Description exceeds $maxBodyBytes bytes")
        }
        return decodeText(trimmed, headers["content-type"])
    }

    /**
     * Decodes body bytes: the Content-Type charset when given, else the XML prolog's encoding,
     * else UTF-8. A UTF-8 byte order mark is dropped.
     */
    fun decodeText(
        body: ByteArray,
        contentType: String?,
    ): String {
        val hasBom = body.size >= UTF8_BOM.size && UTF8_BOM.indices.all { body[it] == UTF8_BOM[it] }
        val bytes = if (hasBom) body.copyOfRange(UTF8_BOM.size, body.size) else body
        val charset = declaredCharset(contentType) ?: prologCharset(bytes) ?: Charsets.UTF_8
        return String(bytes, charset)
    }

    private fun dechunk(
        payload: ByteArray,
        maxBodyBytes: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        var pos = 0
        while (pos < payload.size) {
            val lineEnd = indexOf(payload, CRLF, pos).takeIf { it >= 0 } ?: malformed("Truncated chunk header")
            val sizeText = String(payload, pos, lineEnd - pos, Charsets.ISO_8859_1).substringBefore(';').trim()
            val size = sizeText.toIntOrNull(RADIX_HEX)?.takeIf { it >= 0 } ?: malformed("Bad chunk size")
            if (size == 0) break
            val start = lineEnd + CRLF.size
            if (start + size > payload.size) malformed("Truncated chunk")
            if (out.size() + size > maxBodyBytes) {
                throw UpnpFetchException(UpnpFetchException.Reason.TOO_LARGE, "Description exceeds $maxBodyBytes bytes")
            }
            out.write(payload, start, size)
            pos = start + size + CRLF.size
        }
        return out.toByteArray()
    }

    private fun declaredCharset(contentType: String?): Charset? = contentType?.let { charsetPattern.find(it)?.groupValues?.get(1) }?.let(::charsetNamed)

    /** Reads `<?xml ... encoding="..."?>` from the first bytes; ASCII-compatible encodings only. */
    private fun prologCharset(body: ByteArray): Charset? {
        val head = String(body, 0, minOf(body.size, PROLOG_SNIFF_BYTES), Charsets.ISO_8859_1)
        return prologEncodingPattern
            .find(head)
            ?.groupValues
            ?.get(1)
            ?.let(::charsetNamed)
    }

    private fun charsetNamed(name: String): Charset? = runCatching { Charset.forName(name) }.getOrNull()

    private fun indexOf(
        haystack: ByteArray,
        needle: ByteArray,
        from: Int = 0,
        end: Int = haystack.size,
    ): Int {
        val last = minOf(end, haystack.size) - needle.size
        var i = from.coerceAtLeast(0)
        while (i <= last) {
            var match = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    match = false
                    break
                }
            }
            if (match) return i
            i++
        }
        return -1
    }

    private fun malformed(message: String): Nothing = throw UpnpFetchException(UpnpFetchException.Reason.MALFORMED, message)

    private val CRLF = "\r\n".toByteArray(Charsets.ISO_8859_1)
    private val lastChunk = "\r\n0\r\n\r\n".toByteArray(Charsets.ISO_8859_1)
}
