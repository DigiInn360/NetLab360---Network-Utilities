package com.digiinn360.netlab.core.network.watcher

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("WatcherCodec")
class WatcherCodecTest {
    private val targets =
        listOf(
            WatchTarget(
                id = "router",
                name = "Router",
                host = "192.168.1.1",
                method = WatchMethod.ICMP,
                interval = WatchInterval.ONE_MINUTE,
                history =
                    listOf(
                        WatchCheck(1_000, up = true, latencyMs = 3),
                        WatchCheck(2_000, up = false, failure = WatchFailure.TIMEOUT),
                    ),
            ),
            WatchTarget(
                id = "site",
                name = "",
                host = "example.com",
                method = WatchMethod.HTTP,
                url = "https://example.com/health",
                statusMin = 200,
                statusMax = 299,
                bodyContains = "ok \"quoted\"",
                interval = WatchInterval.SIXTY_MINUTES,
                enabled = false,
                history =
                    listOf(
                        WatchCheck(
                            timestampMillis = 3_000,
                            up = false,
                            latencyMs = 120,
                            failure = WatchFailure.HTTP_STATUS,
                            httpStatus = 503,
                        ),
                    ),
            ),
            WatchTarget(
                id = "ssh",
                name = "NAS",
                host = "nas.local",
                method = WatchMethod.TCP,
                port = 22,
                alertsEnabled = false,
            ),
        )

    @Test
    fun `round trips every field`() {
        assertEquals(targets, WatcherCodec.decode(WatcherCodec.encode(targets)))
    }

    @Test
    fun `empty and malformed input decode to an empty list`() {
        assertTrue(WatcherCodec.decode(null).isEmpty())
        assertTrue(WatcherCodec.decode("").isEmpty())
        assertTrue(WatcherCodec.decode("not json").isEmpty())
        assertTrue(WatcherCodec.decode("[1,2]").isEmpty())
        assertTrue(WatcherCodec.decode("""{"targets":5}""").isEmpty())
    }

    @Test
    fun `malformed entries are skipped and the rest kept`() {
        val raw =
            """
            {"v":1,"targets":[
              {"id":"","host":"a","method":"ICMP"},
              {"id":"x","host":"a","method":"SMTP"},
              {"id":"ok","host":"example.com","method":"TCP","port":99999,"interval":7,
               "history":[{"t":5,"up":true,"ms":-3},{"up":true},{"t":1,"up":false,"f":"NOPE"}]},
              {"id":"ok","host":"dup.example","method":"ICMP"}
            ]}
            """.trimIndent()
        val decoded = WatcherCodec.decode(raw)
        assertEquals(1, decoded.size)
        val target = decoded.single()
        assertEquals(WatchTarget.DEFAULT_TCP_PORT, target.port)
        assertEquals(WatchInterval.DEFAULT, target.interval)
        assertTrue(target.enabled)
        assertEquals(listOf(1L, 5L), target.history.map { it.timestampMillis })
        assertEquals(null, target.history.last().latencyMs)
        assertEquals(null, target.history.first().failure)
    }

    @Test
    fun `lists saved before the alerts field keep alerts on`() {
        val raw = """{"v":1,"targets":[{"id":"a","host":"example.com","method":"ICMP","enabled":true}]}"""
        assertTrue(WatcherCodec.decode(raw).single().alertsEnabled)
    }

    @Test
    fun `history is capped on decode`() {
        val long = targets.first().copy(history = (1L..80L).map { WatchCheck(it, up = true) })
        val decoded = WatcherCodec.decode(WatcherCodec.encode(listOf(long))).single()
        assertEquals(WatchTarget.MAX_HISTORY, decoded.history.size)
        assertEquals(80L, decoded.history.last().timestampMillis)
    }
}
