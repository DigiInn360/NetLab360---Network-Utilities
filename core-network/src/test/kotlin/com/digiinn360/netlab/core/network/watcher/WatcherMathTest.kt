package com.digiinn360.netlab.core.network.watcher

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("WatcherMath")
class WatcherMathTest {
    private fun up(
        t: Long,
        ms: Long = 10,
    ) = WatchCheck(timestampMillis = t, up = true, latencyMs = ms)

    private fun down(t: Long) = WatchCheck(timestampMillis = t, up = false, failure = WatchFailure.TIMEOUT)

    private fun target(
        id: String = "a",
        history: List<WatchCheck> = emptyList(),
        interval: WatchInterval = WatchInterval.FIVE_MINUTES,
        enabled: Boolean = true,
    ) = WatchTarget(
        id = id,
        name = "",
        host = "example.com",
        method = WatchMethod.ICMP,
        interval = interval,
        enabled = enabled,
        history = history,
    )

    @Test
    fun `state follows the latest check`() {
        assertEquals(WatchState.UNKNOWN, WatcherMath.stateOf(emptyList()))
        assertEquals(WatchState.UP, WatcherMath.stateOf(listOf(down(1), up(2))))
        assertEquals(WatchState.DOWN, WatcherMath.stateOf(listOf(up(1), down(2))))
    }

    @Test
    fun `uptime is the share of passing checks`() {
        assertNull(WatcherMath.uptimePercent(emptyList()))
        assertEquals(75.0, WatcherMath.uptimePercent(listOf(up(1), up(2), up(3), down(4)))!!, 0.0001)
        assertEquals(0.0, WatcherMath.uptimePercent(listOf(down(1)))!!, 0.0001)
    }

    @Test
    fun `average latency ignores failed checks`() {
        assertNull(WatcherMath.averageLatencyMs(listOf(down(1))))
        assertEquals(20L, WatcherMath.averageLatencyMs(listOf(up(1, 10), down(2), up(3, 30))))
    }

    @Test
    fun `first check never counts as a transition`() {
        assertNull(WatcherMath.transition(emptyList(), down(1)))
        assertNull(WatcherMath.transition(emptyList(), up(1)))
    }

    @Test
    fun `transitions are reported only on a flip`() {
        assertEquals(WatchTransition.WENT_DOWN, WatcherMath.transition(listOf(up(1)), down(2)))
        assertEquals(WatchTransition.CAME_UP, WatcherMath.transition(listOf(up(1), down(2)), up(3)))
        assertNull(WatcherMath.transition(listOf(down(1)), down(2)))
        assertNull(WatcherMath.transition(listOf(up(1)), up(2)))
    }

    @Test
    fun `append keeps only the newest entries`() {
        val history = (1L..50L).map { up(it) }
        val appended = WatcherMath.append(history, down(51))
        assertEquals(WatchTarget.MAX_HISTORY, appended.size)
        assertEquals(2L, appended.first().timestampMillis)
        assertEquals(51L, appended.last().timestampMillis)
        assertEquals(1, WatcherMath.append(history, down(51), max = 0).size)
    }

    @Test
    fun `never checked enabled targets are due immediately`() {
        assertTrue(WatcherMath.isDue(target(), nowMillis = 0))
        assertEquals(0L, WatcherMath.nextDueAtMillis(target()))
    }

    @Test
    fun `targets are due once their interval has passed`() {
        val t = target(history = listOf(up(1_000)), interval = WatchInterval.ONE_MINUTE)
        assertEquals(61_000L, WatcherMath.nextDueAtMillis(t))
        assertFalse(WatcherMath.isDue(t, nowMillis = 60_999))
        assertTrue(WatcherMath.isDue(t, nowMillis = 61_000))
        assertTrue(WatcherMath.isDue(t, nowMillis = 50_000, graceMillis = 11_000))
        assertFalse(WatcherMath.isDue(t, nowMillis = 50_000, graceMillis = -20_000))
    }

    @Test
    fun `disabled targets are never due`() {
        assertFalse(WatcherMath.isDue(target(enabled = false), nowMillis = Long.MAX_VALUE / 2))
    }

    @Test
    fun `dueTargets keeps list order and filters`() {
        val due = target(id = "due")
        val notDue = target(id = "later", history = listOf(up(100)))
        val paused = target(id = "paused", enabled = false)
        assertEquals(listOf("due"), WatcherMath.dueTargets(listOf(notDue, due, paused), nowMillis = 200).map { it.id })
    }

    @Test
    fun `summary counts enabled states and paused targets apart`() {
        val summary =
            WatcherMath.summary(
                listOf(
                    target(id = "1", history = listOf(up(1))),
                    target(id = "2", history = listOf(down(1))),
                    target(id = "3"),
                    target(id = "4", history = listOf(down(1)), enabled = false),
                ),
            )
        assertEquals(WatchSummary(up = 1, down = 1, unknown = 1, paused = 1), summary)
    }

    @Test
    fun `record appends to the matching target and reports its flip`() {
        val list = listOf(target(id = "a", history = listOf(up(1))), target(id = "b"))
        val result = WatcherMath.record(list, "a", down(2))
        assertTrue(result.found)
        assertEquals(WatchTransition.WENT_DOWN, result.transition)
        assertEquals(
            2,
            result.targets
                .first { it.id == "a" }
                .history.size,
        )
        assertTrue(
            result.targets
                .first { it.id == "b" }
                .history
                .isEmpty(),
        )
    }

    @Test
    fun `record of an unknown target changes nothing`() {
        val list = listOf(target(id = "a", history = listOf(up(1))))
        val result = WatcherMath.record(list, "missing", down(2))
        assertFalse(result.found)
        assertNull(result.transition)
        assertEquals(list, result.targets)
    }

    @Test
    fun `recordIfUnchanged records against an unchanged target`() {
        val snapshot = target(id = "a", history = listOf(up(1)))
        val renamed = snapshot.copy(name = "Renamed", interval = WatchInterval.ONE_MINUTE)
        val result = WatcherMath.recordIfUnchanged(listOf(renamed), snapshot, down(2))
        assertTrue(result.found)
        assertEquals(WatchTransition.WENT_DOWN, result.transition)
        assertEquals(
            2,
            result.targets
                .single()
                .history.size,
        )
    }

    @Test
    fun `recordIfUnchanged skips a target edited while its check ran`() {
        val snapshot = target(id = "a", history = listOf(up(1)))
        val edits =
            listOf(
                snapshot.copy(host = "other.example", history = emptyList()),
                snapshot.copy(method = WatchMethod.TCP, history = emptyList()),
                snapshot.copy(port = 22, history = emptyList()),
                snapshot.copy(url = "https://example.com", history = emptyList()),
            )
        edits.forEach { edited ->
            val result = WatcherMath.recordIfUnchanged(listOf(edited), snapshot, down(2))
            assertFalse(result.found)
            assertNull(result.transition)
            assertEquals(listOf(edited), result.targets)
        }
        val removed = WatcherMath.recordIfUnchanged(emptyList(), snapshot, down(2))
        assertFalse(removed.found)
        assertTrue(removed.targets.isEmpty())
    }

    @Test
    fun `interval lookup falls back to the default`() {
        assertEquals(WatchInterval.THIRTY_MINUTES, WatchInterval.fromMinutes(30))
        assertEquals(WatchInterval.DEFAULT, WatchInterval.fromMinutes(7))
        assertEquals(WatchInterval.FIFTEEN_MINUTES, WatchInterval.DEFAULT)
        assertEquals(300_000L, WatchInterval.FIVE_MINUTES.millis)
    }

    @Test
    fun `only intervals under the background floor are foreground only`() {
        assertEquals(
            listOf(WatchInterval.ONE_MINUTE, WatchInterval.FIVE_MINUTES),
            WatchInterval.entries.filter { it.foregroundOnly },
        )
    }

    @Test
    fun `display name falls back to host`() {
        assertEquals("example.com", target().displayName)
        assertEquals("Router", target().copy(name = "Router").displayName)
    }
}
