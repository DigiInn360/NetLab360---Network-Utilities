package com.digiinn360.netlab.core.network.upnp

import com.digiinn360.netlab.core.network.MonotonicClock
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class UpnpScannerTest {
    /** A fake clock that the fake transport advances as it "waits". */
    private class FakeClock : MonotonicClock {
        var nowMs = 0L

        override fun nowNanos(): Long = nowMs * 1_000_000L
    }

    private class FakeTransport(
        private val clock: FakeClock,
        scheduled: List<Pair<Long, SsdpDatagram>>,
        private val failSend: Boolean = false,
        /** Sends from this 0-based attempt on fail (two sends per round). */
        private val failSendFrom: Int = Int.MAX_VALUE,
    ) : SsdpTransport {
        private val queue = ArrayDeque(scheduled.sortedBy { it.first })
        val sent = mutableListOf<String>()
        var attempts = 0

        override fun send(payload: ByteArray) {
            val attempt = attempts++
            if (failSend || attempt >= failSendFrom) {
                throw UpnpSocketIoException("send failed", IOException("ENETUNREACH"))
            }
            sent += String(payload, Charsets.US_ASCII)
        }

        override fun receive(timeoutMs: Int): SsdpDatagram? {
            val next = queue.firstOrNull()
            return if (next != null && next.first <= clock.nowMs + timeoutMs) {
                queue.removeFirst()
                clock.nowMs = maxOf(clock.nowMs, next.first)
                next.second
            } else {
                clock.nowMs += timeoutMs
                null
            }
        }
    }

    private fun datagram(
        raw: String,
        from: String,
    ) = SsdpDatagram(raw.toByteArray(), from)

    @Test
    fun `sends three M-SEARCH rounds for ssdp all and rootdevice within the window`() =
        runTest {
            val clock = FakeClock()
            val transport = FakeTransport(clock, emptyList())

            val updates = UpnpScanner(fetcher = { error("not called") }, clock = clock).scan(transport, 6_000L).toList()

            assertEquals(6, transport.sent.size)
            assertEquals(3, transport.sent.count { it.contains("ST: ssdp:all\r\n") })
            assertEquals(3, transport.sent.count { it.contains("ST: upnp:rootdevice\r\n") })
            assertEquals(listOf(UpnpUpdate.ScanComplete(totalFound = 0)), updates)
            assertTrue(clock.nowMs >= 6_000L)
        }

    @Test
    fun `a responding router is listed, described once and flagged for port mapping`() =
        runTest {
            val clock = FakeClock()
            val transport =
                FakeTransport(
                    clock,
                    listOf(
                        100L to datagram(UpnpFixtures.ROUTER_RESPONSE, "192.168.1.1"),
                        300L to datagram(UpnpFixtures.ROUTER_ROOT_RESPONSE, "192.168.1.1"),
                    ),
                )
            var fetches = 0
            val fetcher =
                UpnpDescriptionFetcher { location ->
                    fetches++
                    assertEquals("192.168.1.1", location.host)
                    UpnpFixtures.ROUTER_DESCRIPTION
                }

            val updates = UpnpScanner(fetcher, clock).scan(transport, 3_000L).toList()

            assertEquals(1, fetches)
            val final = updates.filterIsInstance<UpnpUpdate.DeviceUpdated>().last().device
            assertEquals("Home Router & Gateway", final.friendlyName)
            assertEquals(UpnpDescriptionStatus.LOADED, final.descriptionStatus)
            assertTrue(final.portMappingAvailable)
            assertTrue(updates.filterIsInstance<UpnpUpdate.DeviceUpdated>().first().isNew)
            assertEquals(UpnpUpdate.ScanComplete(totalFound = 1), updates.last())
        }

    @Test
    fun `a failing description fetch marks only that device as failed`() =
        runTest {
            val clock = FakeClock()
            val transport = FakeTransport(clock, listOf(50L to datagram(UpnpFixtures.TV_NOTIFY, "192.168.1.42")))

            val updates =
                UpnpScanner(fetcher = { throw IOException("connection refused") }, clock = clock)
                    .scan(transport, 2_000L)
                    .toList()

            val final = updates.filterIsInstance<UpnpUpdate.DeviceUpdated>().last().device
            assertEquals(UpnpDescriptionStatus.FAILED, final.descriptionStatus)
            assertEquals(UpnpCategory.MEDIA_RENDERER, final.category)
            assertEquals(UpnpUpdate.ScanComplete(totalFound = 1), updates.last())
        }

    @Test
    fun `a hanging fetch is cut off after the grace period and the scan still completes`() =
        runTest {
            val clock = FakeClock()
            val transport = FakeTransport(clock, listOf(50L to datagram(UpnpFixtures.TV_NOTIFY, "192.168.1.42")))

            val updates = UpnpScanner(fetcher = { awaitCancellation() }, clock = clock).scan(transport, 2_000L).toList()

            val final = updates.filterIsInstance<UpnpUpdate.DeviceUpdated>().last().device
            assertEquals(UpnpDescriptionStatus.FAILED, final.descriptionStatus)
            assertEquals(UpnpUpdate.ScanComplete(totalFound = 1), updates.last())
        }

    @Test
    fun `garbage datagrams and non-local locations never trigger a fetch`() =
        runTest {
            val clock = FakeClock()
            val transport =
                FakeTransport(
                    clock,
                    listOf(
                        10L to datagram("not ssdp", "192.168.1.9"),
                        20L to datagram(UpnpFixtures.PUBLIC_LOCATION_RESPONSE, "192.168.1.66"),
                    ),
                )

            val scanner = UpnpScanner(fetcher = { error("must not fetch") }, clock = clock)
            val updates = scanner.scan(transport, 2_000L).toList()

            val device = updates.filterIsInstance<UpnpUpdate.DeviceUpdated>().single().device
            assertEquals(UpnpDescriptionStatus.REFUSED_NON_LOCAL, device.descriptionStatus)
        }

    @Test
    fun `transport send failure surfaces as an error`() {
        val clock = FakeClock()
        val transport = FakeTransport(clock, emptyList(), failSend = true)

        assertThrows(UpnpSocketIoException::class.java) {
            kotlinx.coroutines.runBlocking {
                UpnpScanner(fetcher = { "" }, clock = clock).scan(transport, 2_000L).toList()
            }
        }
    }

    @Test
    fun `a send failure after the first round is ignored and the scan keeps listening`() =
        runTest {
            val clock = FakeClock()
            val transport =
                FakeTransport(
                    clock,
                    listOf(2_000L to datagram(UpnpFixtures.TV_NOTIFY, "192.168.1.42")),
                    failSendFrom = 2,
                )

            val updates = UpnpScanner(fetcher = { error("offline") }, clock = clock).scan(transport, 3_000L).toList()

            assertEquals(2, transport.sent.size)
            // Round two stops at its first failed send; round three still tries once.
            assertEquals(4, transport.attempts)
            val device = updates.filterIsInstance<UpnpUpdate.DeviceUpdated>().last().device
            assertEquals(UpnpCategory.MEDIA_RENDERER, device.category)
            assertEquals(UpnpUpdate.ScanComplete(totalFound = 1), updates.last())
        }

    @Test
    fun `a LOCATION pointing at another host is never fetched`() =
        runTest {
            val clock = FakeClock()
            val transport = FakeTransport(clock, listOf(50L to datagram(UpnpFixtures.ROUTER_RESPONSE, "192.168.1.66")))

            val scanner = UpnpScanner(fetcher = { error("must not fetch") }, clock = clock)
            val updates = scanner.scan(transport, 2_000L).toList()

            val device = updates.filterIsInstance<UpnpUpdate.DeviceUpdated>().last().device
            assertEquals(UpnpDescriptionStatus.LOCATION_MISMATCH, device.descriptionStatus)
            assertEquals("192.168.1.66", device.ipAddress)
        }
}
