package com.digiinn360.netlab.core.network.upnp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UpnpHttpResponseTest {
    private val location = UpnpUrlPolicy.parseLocation("http://192.168.1.1:5000/rootDesc.xml")!!

    @Test
    fun `request is a bounded HTTP 1_1 GET with Host and Connection close`() {
        val request = String(UpnpHttpResponse.buildRequest(location), Charsets.US_ASCII)

        assertTrue(request.startsWith("GET /rootDesc.xml HTTP/1.1\r\n"))
        assertTrue(request.contains("Host: 192.168.1.1:5000\r\n"))
        assertTrue(request.contains("Connection: close\r\n"))
        assertTrue(request.endsWith("\r\n\r\n"))
    }

    @Test
    fun `IPv6 hosts are bracketed in the Host header`() {
        val v6 = UpnpUrlPolicy.parseLocation("http://[fe80::2]:49152/d.xml")!!

        assertTrue(String(UpnpHttpResponse.buildRequest(v6)).contains("Host: [fe80::2]:49152\r\n"))
    }

    @Test
    fun `plain body is returned and trimmed to Content-Length`() {
        val body = UpnpHttpResponse.decodeBody(UpnpFixtures.httpResponse("<root/>") + "junk".toByteArray(), 1_000)

        assertEquals("<root/>", body)
    }

    @Test
    fun `chunked bodies are reassembled`() {
        val raw = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n4\r\n<roo\r\n3;x=1\r\nt/>\r\n0\r\n\r\n"

        assertEquals("<root/>", UpnpHttpResponse.decodeBody(raw.toByteArray(), 1_000))
    }

    @Test
    fun `non-200 status is an HTTP_STATUS failure`() {
        val error =
            assertThrows(UpnpFetchException::class.java) {
                UpnpHttpResponse.decodeBody("HTTP/1.1 404 Not Found\r\n\r\n".toByteArray(), 1_000)
            }
        assertEquals(UpnpFetchException.Reason.HTTP_STATUS, error.reason)
    }

    @Test
    fun `bodies over the cap are TOO_LARGE, plain or chunked`() {
        val plain =
            assertThrows(UpnpFetchException::class.java) {
                UpnpHttpResponse.decodeBody(UpnpFixtures.httpResponse("x".repeat(50)), 10)
            }
        assertEquals(UpnpFetchException.Reason.TOO_LARGE, plain.reason)

        val chunked = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n20\r\n${"y".repeat(32)}\r\n0\r\n\r\n"
        val chunkError =
            assertThrows(UpnpFetchException::class.java) {
                UpnpHttpResponse.decodeBody(chunked.toByteArray(), 10)
            }
        assertEquals(UpnpFetchException.Reason.TOO_LARGE, chunkError.reason)
    }

    @Test
    fun `missing header end or broken chunks are MALFORMED`() {
        val noHead =
            assertThrows(UpnpFetchException::class.java) {
                UpnpHttpResponse.decodeBody("HTTP/1.1 200 OK\r\nX: y".toByteArray(), 1_000)
            }
        assertEquals(UpnpFetchException.Reason.MALFORMED, noHead.reason)

        val badChunk = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\nzz\r\nabc\r\n"
        val chunkError =
            assertThrows(UpnpFetchException::class.java) {
                UpnpHttpResponse.decodeBody(badChunk.toByteArray(), 1_000)
            }
        assertEquals(UpnpFetchException.Reason.MALFORMED, chunkError.reason)
    }

    @Test
    fun `declared charset is honoured`() {
        val body = "<r>café</r>"
        val raw =
            "HTTP/1.1 200 OK\r\nContent-Type: text/xml; charset=ISO-8859-1\r\n\r\n".toByteArray(Charsets.ISO_8859_1) +
                body.toByteArray(Charsets.ISO_8859_1)

        assertEquals(body, UpnpHttpResponse.decodeBody(raw, 1_000))
    }

    @Test
    fun `the socket fetcher refuses a hand-built non-local location before opening a socket`() {
        var socketsOpened = 0
        val fetcher =
            SocketUpnpDescriptionFetcher(socketFactory = {
                socketsOpened++
                java.net.Socket()
            })
        val publicLocation = UpnpLocation("http://8.8.8.8/d.xml", host = "8.8.8.8", port = 80, requestTarget = "/d.xml")

        val error =
            assertThrows(UpnpFetchException::class.java) {
                kotlinx.coroutines.runBlocking { fetcher.fetch(publicLocation) }
            }

        assertEquals(UpnpFetchException.Reason.NON_LOCAL, error.reason)
        assertEquals(0, socketsOpened)
    }

    @Test
    fun `isComplete detects Content-Length and the final chunk`() {
        val full = UpnpFixtures.httpResponse("<root/>")

        assertTrue(UpnpHttpResponse.isComplete(full))
        assertFalse(UpnpHttpResponse.isComplete(full.copyOf(full.size - 2)))
        assertFalse(UpnpHttpResponse.isComplete("HTTP/1.1 200 OK\r\nContent-Length: 4".toByteArray()))
        val chunked = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n3\r\nabc\r\n"
        assertFalse(UpnpHttpResponse.isComplete(chunked.toByteArray()))
        assertTrue(UpnpHttpResponse.isComplete((chunked + "0\r\n\r\n").toByteArray()))
    }

    @Test
    fun `without a declared charset the XML prolog encoding is used`() {
        val body = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><r>M\u00fcller</r>"
        val raw =
            "HTTP/1.1 200 OK\r\nContent-Type: text/xml\r\n\r\n".toByteArray(Charsets.ISO_8859_1) +
                body.toByteArray(Charsets.ISO_8859_1)

        assertTrue(UpnpHttpResponse.decodeBody(raw, 1_000).endsWith("<r>M\u00fcller</r>"))
    }

    @Test
    fun `without any declaration the body is UTF-8 and a byte order mark is dropped`() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val body = bom + "<r>M\u00fcller</r>".toByteArray(Charsets.UTF_8)

        assertEquals("<r>M\u00fcller</r>", UpnpHttpResponse.decodeText(body, contentType = null))
        assertEquals("<r>M\u00fcller</r>", UpnpHttpResponse.decodeText(body, contentType = "text/xml"))
    }

    @Test
    fun `framing is read from the Transfer-Encoding header only`() {
        val head = "HTTP/1.1 200 OK\r\nX-Note: chunked\r\nContent-Length: 3\r\n\r\nabc".toByteArray()
        val framing = UpnpHttpResponse.framingOf(head)!!

        assertFalse(framing.chunked)
        assertEquals(3L, framing.contentLength)
        assertTrue(UpnpHttpResponse.isComplete(head, head.size, framing))
        assertEquals(null, UpnpHttpResponse.framingOf("HTTP/1.1 200 OK\r\nContent-Length: 3".toByteArray()))
    }

    @Test
    fun `an empty chunked body completes straight after the head`() {
        val raw = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n0\r\n\r\n".toByteArray()

        assertTrue(UpnpHttpResponse.isComplete(raw))
    }
}
