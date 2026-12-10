package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.watcher.WatchInterval
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("WatchDraftValidator")
class WatchDraftValidatorTest {
    @Test
    fun `icmp needs a valid host`() {
        assertEquals(setOf(WatchDraftProblem.HOST_BLANK), WatchDraftValidator.problems(WatchTargetDraft()))
        assertEquals(
            setOf(WatchDraftProblem.HOST_INVALID),
            WatchDraftValidator.problems(WatchTargetDraft(host = "not a host")),
        )
        assertTrue(WatchDraftValidator.problems(WatchTargetDraft(host = "192.168.1.1")).isEmpty())
    }

    @Test
    fun `tcp needs a host and a port`() {
        val draft = WatchTargetDraft(method = WatchMethod.TCP, host = "nas.local", port = "70000")
        assertEquals(setOf(WatchDraftProblem.PORT_INVALID), WatchDraftValidator.problems(draft))
        assertTrue(WatchDraftValidator.problems(draft.copy(port = " 22 ")).isEmpty())
    }

    @Test
    fun `http needs a usable url and status range`() {
        val draft = WatchTargetDraft(method = WatchMethod.HTTP)
        assertEquals(setOf(WatchDraftProblem.URL_BLANK), WatchDraftValidator.problems(draft))
        assertEquals(
            setOf(WatchDraftProblem.URL_INVALID),
            WatchDraftValidator.problems(draft.copy(url = "ftp://example.com")),
        )
        assertEquals(
            setOf(WatchDraftProblem.STATUS_RANGE_INVALID),
            WatchDraftValidator.problems(draft.copy(url = "example.com", statusMin = "400", statusMax = "200")),
        )
        assertTrue(WatchDraftValidator.problems(draft.copy(url = "example.com/health")).isEmpty())
    }

    @Test
    fun `urls get https when no scheme is typed`() {
        assertEquals("https://example.com/health", WatchDraftValidator.normalizeUrl(" example.com/health "))
        assertEquals("http://10.0.0.1:8080/", WatchDraftValidator.normalizeUrl("http://10.0.0.1:8080/"))
        assertNull(WatchDraftValidator.normalizeUrl("https://exa mple.com"))
        assertNull(WatchDraftValidator.normalizeUrl("https://"))
        assertNull(WatchDraftValidator.normalizeUrl(""))
        assertEquals("example.com", WatchDraftValidator.urlHost("https://Example.com/x"))
        assertNull(WatchDraftValidator.urlHost("::bad"))
    }

    @Test
    fun `status range must be ordered status codes`() {
        assertEquals(200..399, WatchDraftValidator.statusRange("200", "399"))
        assertEquals(204..204, WatchDraftValidator.statusRange("204", "204"))
        assertNull(WatchDraftValidator.statusRange("99", "200"))
        assertNull(WatchDraftValidator.statusRange("200", "600"))
        assertNull(WatchDraftValidator.statusRange("abc", "200"))
    }

    @Test
    fun `toTarget builds each method`() {
        val icmp = WatchDraftValidator.toTarget(WatchTargetDraft(name = " Router\n", host = "192.168.001.1"), "id1")
        assertNotNull(icmp)
        assertEquals("Router", icmp!!.name)
        assertEquals("192.168.1.1", icmp.host)

        val tcp =
            WatchDraftValidator.toTarget(
                WatchTargetDraft(
                    method = WatchMethod.TCP,
                    host = "NAS.local",
                    port = "22",
                    interval = WatchInterval.ONE_MINUTE,
                ),
                "id2",
            )
        assertEquals(22, tcp!!.port)
        assertEquals("nas.local", tcp.host)
        assertEquals(WatchInterval.ONE_MINUTE, tcp.interval)

        val http =
            WatchDraftValidator.toTarget(
                WatchTargetDraft(
                    method = WatchMethod.HTTP,
                    url = "example.com",
                    statusMax = "299",
                    bodyContains = "  ok  ",
                ),
                "id3",
            )
        assertEquals("https://example.com", http!!.url)
        assertEquals("example.com", http.host)
        assertEquals(299, http.statusMax)
        assertEquals("ok", http.bodyContains)

        assertNull(WatchDraftValidator.toTarget(WatchTargetDraft(), "bad"))
    }

    @Test
    fun `fromTarget round trips through toTarget`() {
        val target =
            WatchTarget(
                id = "x",
                name = "Site",
                host = "example.com",
                method = WatchMethod.HTTP,
                url = "https://example.com",
                statusMin = 200,
                statusMax = 204,
                bodyContains = "ok",
                interval = WatchInterval.THIRTY_MINUTES,
                enabled = false,
                alertsEnabled = false,
            )
        val draft = WatchDraftValidator.fromTarget(target)
        assertEquals("", draft.host)
        assertEquals(target, WatchDraftValidator.toTarget(draft, "x"))
    }

    @Test
    fun `urls with user info are refused`() {
        assertNull(WatchDraftValidator.normalizeUrl("https://user:pass@example.com/"))
        assertNull(WatchDraftValidator.normalizeUrl("user@example.com"))
        assertNull(WatchDraftValidator.normalizeUrl("http://@example.com"))
        val draft = WatchTargetDraft(method = WatchMethod.HTTP, url = "https://admin:secret@192.168.1.1/")
        assertEquals(setOf(WatchDraftProblem.URL_INVALID), WatchDraftValidator.problems(draft))
    }

    @Test
    fun `names are single line and capped`() {
        assertEquals("a b", WatchDraftValidator.sanitizeName("a\tb"))
        assertEquals(WatchDraftValidator.MAX_NAME_LENGTH, WatchDraftValidator.sanitizeName("x".repeat(100)).length)
    }
}
