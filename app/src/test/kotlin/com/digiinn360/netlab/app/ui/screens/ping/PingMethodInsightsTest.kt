package com.digiinn360.netlab.app.ui.screens.ping

import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.core.network.ping.PingEngineKind
import com.digiinn360.netlab.core.network.ping.PingMethod
import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingResult
import com.digiinn360.netlab.core.network.ping.PingStats
import com.digiinn360.netlab.core.network.ping.PingStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.Locale

@DisplayName("Ping method insights")
class PingMethodInsightsTest {
    private fun stats(
        avgMs: Double,
        jitterMs: Double = 0.0,
        received: Int = 10,
        sent: Int = 10,
    ) = PingStats(
        sent = sent,
        received = received,
        lossPercent = if (sent == 0) 0f else (sent - received) * 100f / sent,
        minMs = 0,
        maxMs = 0,
        avgMs = avgMs,
        jitterMs = jitterMs,
    )

    private fun reply(
        sequence: Int,
        code: Int? = null,
    ) = PingPacketResult(
        sequence = sequence,
        host = "example.com",
        rtTimeMs = 20L,
        status = PingStatus.SUCCESS,
        httpStatus = code,
    )

    private val silent = stats(avgMs = 0.0, received = 0, sent = 4)

    // ── Verdict thresholds per method ─────────────────────────────────────────

    @Test
    fun `icmp keeps its limits`() {
        assertEquals(PingVerdictLevel.GOOD, pingVerdict(stats(avgMs = 90.0), false)?.level)
        assertEquals(PingVerdictLevel.FAIR, pingVerdict(stats(avgMs = 120.0), false)?.level)
        assertEquals(PingVerdictLevel.POOR, pingVerdict(stats(avgMs = 260.0), false)?.level)
        assertEquals(PingVerdictLevel.POOR, pingVerdict(stats(avgMs = 20.0, jitterMs = 31.0), false)?.level)
    }

    @Test
    fun `tcp is slightly looser than icmp`() {
        assertEquals(PingVerdictLevel.GOOD, pingVerdict(stats(avgMs = 120.0), false, PingMethod.TCP)?.level)
        assertEquals(PingVerdictLevel.FAIR, pingVerdict(stats(avgMs = 260.0), false, PingMethod.TCP)?.level)
        val slow = pingVerdict(stats(avgMs = 400.0), false, PingMethod.TCP)
        assertEquals(PingVerdictLevel.POOR, slow?.level)
        assertEquals(R.string.ping_method_tcp_verdict_slow_advice, slow?.advice)
        assertEquals(PingVerdictLevel.FAIR, pingVerdict(stats(avgMs = 20.0, jitterMs = 20.0), false, PingMethod.TCP)?.level)
    }

    @Test
    fun `http judges average at 300 and 800 ms and jitter at 50 and 150 ms`() {
        val http = PingMethod.HTTP
        assertEquals(PingVerdictLevel.GOOD, pingVerdict(stats(avgMs = 290.0), false, http)?.level)
        assertEquals(PingVerdictLevel.FAIR, pingVerdict(stats(avgMs = 310.0), false, http)?.level)
        val slow = pingVerdict(stats(avgMs = 810.0), false, http)
        assertEquals(PingVerdictLevel.POOR, slow?.level)
        assertEquals(R.string.ping_method_http_verdict_slow_advice, slow?.advice)
        assertEquals(PingVerdictLevel.GOOD, pingVerdict(stats(avgMs = 100.0, jitterMs = 45.0), false, http)?.level)
        assertEquals(PingVerdictLevel.FAIR, pingVerdict(stats(avgMs = 100.0, jitterMs = 60.0), false, http)?.level)
        assertEquals(PingVerdictLevel.POOR, pingVerdict(stats(avgMs = 100.0, jitterMs = 160.0), false, http)?.level)
    }

    @Test
    fun `http with mostly 5xx replies is poor with its own wording`() {
        val packets = (1..3).map { reply(it, 503) } + reply(4, 200)
        val verdict = pingVerdict(stats(avgMs = 50.0, received = 4, sent = 4), false, PingMethod.HTTP, packets)

        assertEquals(PingVerdictLevel.POOR, verdict?.level)
        assertEquals(R.string.ping_method_http_verdict_server_errors, verdict?.headline)
        assertEquals(R.string.ping_method_http_verdict_server_errors_advice, verdict?.advice)
    }

    @Test
    fun `http with half or fewer 5xx replies is judged on timing`() {
        val packets = listOf(reply(1, 503), reply(2, 200))
        val verdict = pingVerdict(stats(avgMs = 50.0, received = 2, sent = 2), false, PingMethod.HTTP, packets)

        assertEquals(PingVerdictLevel.GOOD, verdict?.level)
    }

    @Test
    fun `icmp unreachable advice points at tcp`() {
        assertEquals(R.string.ping_method_icmp_verdict_unreachable_advice, pingVerdict(silent, false)?.advice)
    }

    // ── Suggested next method ─────────────────────────────────────────────────

    @Test
    fun `icmp with no reply suggests tcp port 443 on the same host`() {
        assertEquals(
            PingSuggestion(PingMethod.TCP, 443, "example.com"),
            pingSuggestion(silent, false, PingMethod.ICMP, null, "example.com"),
        )
    }

    @Test
    fun `no suggestion when stopped early or when replies came back`() {
        assertNull(pingSuggestion(silent, true, PingMethod.ICMP, null, "example.com"))
        assertNull(pingSuggestion(stats(avgMs = 10.0), false, PingMethod.ICMP, null, "example.com"))
    }

    @Test
    fun `tcp on a web port with no reply suggests http`() {
        assertEquals("example.com", pingSuggestion(silent, false, PingMethod.TCP, 443, "example.com")?.hostText)
        assertEquals("http://example.com/", pingSuggestion(silent, false, PingMethod.TCP, 80, "example.com")?.hostText)
        assertEquals(
            "http://[2001:db8::1]:8080/",
            pingSuggestion(silent, false, PingMethod.TCP, 8080, "2001:db8::1")?.hostText,
        )
        assertEquals(PingMethod.HTTP, pingSuggestion(silent, false, PingMethod.TCP, 80, "example.com")?.method)
    }

    @Test
    fun `tcp on other ports and http get no suggestion`() {
        assertNull(pingSuggestion(silent, false, PingMethod.TCP, 22, "example.com"))
        assertNull(pingSuggestion(silent, false, PingMethod.HTTP, null, "example.com"))
    }

    @Test
    fun `suggestion labels`() {
        assertEquals(R.string.ping_method_try_tcp_443, PingSuggestion(PingMethod.TCP, 443, "h").labelRes())
        assertEquals(R.string.ping_method_try_http, PingSuggestion(PingMethod.HTTP, null, "h").labelRes())
    }

    // ── host:port ─────────────────────────────────────────────────────────────

    @Test
    fun `host and port are split`() {
        assertEquals("example.com" to 8443, pingSplitHostPort(" example.com:8443 "))
        assertEquals("192.0.2.1" to 22, pingSplitHostPort("192.0.2.1:22"))
        assertEquals("2001:db8::1" to 443, pingSplitHostPort("[2001:db8::1]:443"))
    }

    @Test
    fun `inputs without a usable port are not split`() {
        assertNull(pingSplitHostPort("example.com"))
        assertNull(pingSplitHostPort("2001:db8::1"))
        assertNull(pingSplitHostPort("example.com:"))
        assertNull(pingSplitHostPort("example.com:70000"))
        assertNull(pingSplitHostPort("example.com:http"))
        assertNull(pingSplitHostPort("https://example.com:443"))
        assertNull(pingSplitHostPort("[2001:db8::1]"))
    }

    @Test
    fun `start target accepts a tcp host with a port`() {
        assertEquals("example.com", pingStartTarget("example.com:22", PingMethod.TCP))
        assertNull(pingStartTarget("example.com:22", PingMethod.ICMP))
    }

    // ── HTTP status ───────────────────────────────────────────────────────────

    @Test
    fun `status phrases name common codes and fall back to the class`() {
        assertEquals(R.string.ping_http_status_ok, httpStatusPhraseRes(200))
        assertEquals(R.string.ping_http_status_moved, httpStatusPhraseRes(301))
        assertEquals(R.string.ping_http_status_forbidden, httpStatusPhraseRes(403))
        assertEquals(R.string.ping_http_status_not_found, httpStatusPhraseRes(404))
        assertEquals(R.string.ping_http_status_unavailable, httpStatusPhraseRes(503))
        assertEquals(R.string.ping_http_status_success, httpStatusPhraseRes(204))
        assertEquals(R.string.ping_http_status_redirect, httpStatusPhraseRes(302))
        assertEquals(R.string.ping_http_status_client_error, httpStatusPhraseRes(418))
        assertEquals(R.string.ping_http_status_server_error, httpStatusPhraseRes(500))
        assertEquals(R.string.ping_http_status_informational, httpStatusPhraseRes(101))
    }

    @Test
    fun `status tone follows the class`() {
        assertEquals(PingHttpStatusTone.HEALTHY, httpStatusTone(200))
        assertEquals(PingHttpStatusTone.NEUTRAL, httpStatusTone(301))
        assertEquals(PingHttpStatusTone.ERROR, httpStatusTone(404))
        assertEquals(PingHttpStatusTone.ERROR, httpStatusTone(503))
    }

    @Test
    fun `status mix lists the most frequent code first`() {
        val packets = (1..9).map { reply(it, 200) } + reply(10, 503)
        assertEquals("200 ×9 · 503 ×1", pingHttpStatusMix(packets))
        assertNull(pingHttpStatusMix(listOf(reply(1))))
    }

    // ── Result header chip and stale line ─────────────────────────────────────

    @Test
    fun `method chip text`() {
        assertEquals("ICMP", pingMethodChipText(PingMethod.ICMP, null, null))
        assertEquals("TCP · 443", pingMethodChipText(PingMethod.TCP, 443, null))
        assertEquals("HTTP · HEAD", pingMethodChipText(PingMethod.HTTP, null, null))
        assertEquals("HTTP · GET", pingMethodChipText(PingMethod.HTTP, null, "GET"))
        assertEquals("HTTP", pingMethodTargetText(PingMethod.HTTP, null))
    }

    @Test
    fun `http method of a run is the last one used`() {
        val packets = listOf(reply(1).copy(httpMethod = "HEAD"), reply(2).copy(httpMethod = "GET"), reply(3))
        assertEquals("GET", pingHttpMethodOf(packets))
        assertNull(pingHttpMethodOf(listOf(reply(1))))
    }

    @Test
    fun `method change after a run is detected`() {
        val tcp = PingRunConfig(PingMethod.TCP, port = 443)
        assertFalse(pingMethodChanged(tcp, PingMethod.TCP, "443"))
        assertTrue(pingMethodChanged(tcp, PingMethod.TCP, "22"))
        assertTrue(pingMethodChanged(tcp, PingMethod.ICMP, "443"))
        assertFalse(pingMethodChanged(PingRunConfig(PingMethod.ICMP), PingMethod.ICMP, "22"))
    }

    @Test
    fun `run config keeps the url for http and the port for tcp only`() {
        val http = pingRunConfig("example.com", PingMethod.HTTP, 443, 56, 64)
        assertEquals("https://example.com/", http.url)
        assertNull(http.port)
        val tcp = pingRunConfig("example.com", PingMethod.TCP, 22, 56, 64)
        assertEquals(22, tcp.port)
        assertNull(tcp.url)
    }

    // ── Sub-millisecond times ─────────────────────────────────────────────────

    @Test
    fun `raw time uses microseconds when known`() {
        assertEquals("0.412", pingRawRtt(reply(1).copy(rtTimeMs = 0L, rtTimeMicros = 412)))
        assertEquals("12.345", pingRawRtt(reply(1).copy(rtTimeMs = 12L, rtTimeMicros = 12_345)))
        assertEquals("20", pingRawRtt(reply(1)))
    }

    @Test
    fun `row time shows decimals below one millisecond only`() {
        assertEquals("0.41", pingRowRtt(0L, 412, Locale.ROOT))
        assertEquals("12", pingRowRtt(12L, 12_345, Locale.ROOT))
        assertNull(pingRowRtt(0L, null, Locale.ROOT))
        assertNull(pingRowRtt(null, null, Locale.ROOT))
    }

    @Test
    fun `csv keeps sub-millisecond decimals in the rtt column`() {
        val packet = reply(1).copy(rtTimeMs = 0L, rtTimeMicros = 412, engine = PingEngineKind.TCP)
        val result =
            PingResult(
                host = "example.com",
                packets = listOf(packet),
                stats = PingStats.compute(listOf(packet)),
                rawOutput = "",
            )
        val packetRow = PingCsvSerializer.serialize(result).lines()[1].split(",")
        assertEquals("0.412", packetRow[3])
    }
}
