package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.watcher.InMemoryWatcherRepository
import com.digiinn360.netlab.core.network.watcher.WatchCheck
import com.digiinn360.netlab.core.network.watcher.WatchFailure
import com.digiinn360.netlab.core.network.watcher.WatchInterval
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatchTransition
import com.digiinn360.netlab.core.network.watcher.WatcherProbe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("WatcherUseCase")
class WatcherUseCaseTest {
    private val now = 10_000_000L

    private fun target(
        id: String,
        history: List<WatchCheck> = emptyList(),
        enabled: Boolean = true,
        host: String = "example.com",
    ) = WatchTarget(
        id = id,
        name = id,
        host = host,
        method = WatchMethod.ICMP,
        interval = WatchInterval.FIVE_MINUTES,
        enabled = enabled,
        history = history,
    )

    @Test
    fun `check records the result and reports the flip`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a", listOf(WatchCheck(1, up = true)))))
            val probe = WatcherProbe { WatchCheck(now, up = false, failure = WatchFailure.TIMEOUT) }
            val useCase = WatcherUseCase(repo, probe, nowMillis = { now })

            val outcome = useCase.check(repo.current.value.single())

            assertEquals(WatchTransition.WENT_DOWN, outcome.transition)
            assertEquals(
                2,
                repo.current.value
                    .single()
                    .history.size,
            )
            assertFalse(
                repo.current.value
                    .single()
                    .history
                    .last()
                    .up,
            )
        }

    @Test
    fun `a second identical result is not a transition`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a", listOf(WatchCheck(1, up = true)))))
            val useCase = WatcherUseCase(repo, { WatchCheck(now, up = false) }, nowMillis = { now })
            val stale = repo.current.value.single()

            val first = useCase.check(stale)
            // The worker read the list before the screen recorded; it must not report the flip again.
            val second = useCase.check(stale)

            assertEquals(WatchTransition.WENT_DOWN, first.transition)
            assertNull(second.transition)
        }

    @Test
    fun `a failure followed by a pass records up`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a", listOf(WatchCheck(1, up = true)))))
            val results =
                ArrayDeque(
                    listOf(
                        WatchCheck(now, up = false, failure = WatchFailure.TIMEOUT),
                        WatchCheck(now + 1, up = true, latencyMs = 8),
                    ),
                )
            val probe = WatcherProbe { results.removeFirst() }
            val useCase = WatcherUseCase(repo, probe, nowMillis = { now }, retryDelayMs = 0)

            val outcome = useCase.check(repo.current.value.single())

            assertTrue(outcome.check.up)
            assertNull(outcome.transition)
            assertTrue(results.isEmpty())
            assertEquals(
                listOf(true, true),
                repo.current.value
                    .single()
                    .history
                    .map { it.up },
            )
        }

    @Test
    fun `two failures record down`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a", listOf(WatchCheck(1, up = true)))))
            var calls = 0
            val probe =
                WatcherProbe {
                    calls++
                    WatchCheck(now, up = false, failure = WatchFailure.REFUSED)
                }
            val useCase = WatcherUseCase(repo, probe, nowMillis = { now }, retryDelayMs = 0)

            val outcome = useCase.check(repo.current.value.single())

            assertEquals(2, calls)
            assertEquals(WatchTransition.WENT_DOWN, outcome.transition)
            assertEquals(
                2,
                repo.current.value
                    .single()
                    .history.size,
            )
            assertEquals(
                WatchFailure.REFUSED,
                repo.current.value
                    .single()
                    .history
                    .last()
                    .failure,
            )
        }

    @Test
    fun `a passing first probe is not retried`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a")))
            var calls = 0
            val probe =
                WatcherProbe {
                    calls++
                    WatchCheck(now, up = true)
                }
            val useCase = WatcherUseCase(repo, probe, nowMillis = { now }, retryDelayMs = 0)
            useCase.check(repo.current.value.single())
            assertEquals(1, calls)
        }

    @Test
    fun `a probe that overruns the deadline records a timeout`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a")))
            val hanging =
                WatcherProbe {
                    awaitCancellation()
                }
            val useCase = WatcherUseCase(repo, hanging, nowMillis = { now }, retryDelayMs = 0, checkDeadlineMs = 1_000)

            val outcome = useCase.check(repo.current.value.single())

            assertFalse(outcome.check.up)
            assertEquals(WatchFailure.TIMEOUT, outcome.check.failure)
            assertEquals(now, outcome.check.timestampMillis)
            assertEquals(
                1,
                repo.current.value
                    .single()
                    .history.size,
            )
        }

    @Test
    fun `a result for a target edited during its check is dropped`() =
        runTest {
            val original = target("a", listOf(WatchCheck(1, up = true)))
            val repo = InMemoryWatcherRepository(listOf(original))
            lateinit var useCase: WatcherUseCase
            val probe =
                WatcherProbe {
                    // The user saves a new host while this check is in flight.
                    useCase.save(original.copy(host = "other.example"))
                    WatchCheck(now, up = false, failure = WatchFailure.TIMEOUT)
                }
            useCase = WatcherUseCase(repo, probe, nowMillis = { now }, retryDelayMs = 0)

            val outcome = useCase.check(original)

            assertFalse(outcome.recorded)
            assertNull(outcome.transition)
            val stored = repo.current.value.single()
            assertEquals("other.example", stored.host)
            assertTrue(stored.history.isEmpty())
        }

    @Test
    fun `a rename during a check still records the result`() =
        runTest {
            val original = target("a", listOf(WatchCheck(1, up = true)))
            val repo = InMemoryWatcherRepository(listOf(original))
            lateinit var useCase: WatcherUseCase
            val probe =
                WatcherProbe {
                    useCase.save(original.copy(name = "Renamed"))
                    WatchCheck(now, up = true, latencyMs = 4)
                }
            useCase = WatcherUseCase(repo, probe, nowMillis = { now }, retryDelayMs = 0)

            val outcome = useCase.check(original)

            assertTrue(outcome.recorded)
            assertEquals(
                2,
                repo.current.value
                    .single()
                    .history.size,
            )
        }

    @Test
    fun `runDueChecks leaves out targets the caller excludes`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("lan", host = "192.168.1.1"), target("web")))
            val checked = mutableListOf<String>()
            val probe =
                WatcherProbe { t ->
                    checked += t.id
                    WatchCheck(now, up = true)
                }
            val useCase = WatcherUseCase(repo, probe, nowMillis = { now })

            val outcomes = useCase.runDueChecks(include = { it.host != "192.168.1.1" })

            assertEquals(listOf("web"), outcomes.map { it.target.id })
            assertEquals(listOf("web"), checked)
            assertTrue(
                repo.current.value
                    .first { it.id == "lan" }
                    .history
                    .isEmpty(),
            )
        }

    @Test
    fun `setAlertsEnabled mutes one target and save keeps it muted`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a"), target("b")))
            val useCase = WatcherUseCase(repo, { WatchCheck(0, up = true) })
            useCase.setAlertsEnabled("a", false)
            assertFalse(
                repo.current.value
                    .first { it.id == "a" }
                    .alertsEnabled,
            )
            assertTrue(
                repo.current.value
                    .first { it.id == "b" }
                    .alertsEnabled,
            )
            val draft = WatchDraftValidator.fromTarget(repo.current.value.first { it.id == "a" })
            useCase.save(WatchDraftValidator.toTarget(draft.copy(name = "x"), "a")!!)
            assertFalse(
                repo.current.value
                    .first { it.id == "a" }
                    .alertsEnabled,
            )
        }

    @Test
    fun `runDueChecks only checks due enabled targets`() =
        runTest {
            val fresh = target("fresh", listOf(WatchCheck(now - 1_000, up = true)))
            val due = target("due", listOf(WatchCheck(now - 400_000, up = true)))
            val never = target("never")
            val paused = target("paused", enabled = false)
            val repo = InMemoryWatcherRepository(listOf(fresh, due, never, paused))
            val probe = mockk<WatcherProbe>()
            coEvery { probe.check(any()) } returns WatchCheck(now, up = true, latencyMs = 5)
            val useCase = WatcherUseCase(repo, probe, nowMillis = { now })

            val outcomes = useCase.runDueChecks()

            assertEquals(listOf("due", "never"), outcomes.map { it.target.id })
            coVerify(exactly = 2) { probe.check(any()) }
        }

    @Test
    fun `grace lets an early wake up still count`() =
        runTest {
            val almost = target("almost", listOf(WatchCheck(now - 290_000, up = true)))
            val repo = InMemoryWatcherRepository(listOf(almost))
            val useCase = WatcherUseCase(repo, { WatchCheck(now, up = true) }, nowMillis = { now })
            assertTrue(useCase.runDueChecks().isEmpty())
            assertEquals(1, useCase.runDueChecks(graceMillis = 60_000).size)
        }

    @Test
    fun `checkAll of nothing does nothing`() =
        runTest {
            val useCase = WatcherUseCase(InMemoryWatcherRepository(), { error("not called") })
            assertTrue(useCase.checkAll(emptyList()).isEmpty())
        }

    @Test
    fun `save adds new targets without history`() =
        runTest {
            val repo = InMemoryWatcherRepository()
            val useCase = WatcherUseCase(repo, { WatchCheck(0, up = true) })
            useCase.save(target("a", listOf(WatchCheck(1, up = true))))
            assertEquals(listOf("a"), repo.current.value.map { it.id })
            assertTrue(
                repo.current.value
                    .single()
                    .history
                    .isEmpty(),
            )
        }

    @Test
    fun `save keeps history for a rename and resets it for a new check`() =
        runTest {
            val history = listOf(WatchCheck(1, up = true))
            val repo = InMemoryWatcherRepository(listOf(target("a", history)))
            val useCase = WatcherUseCase(repo, { WatchCheck(0, up = true) })

            useCase.save(target("a").copy(name = "Renamed", interval = WatchInterval.ONE_MINUTE))
            assertEquals(
                history,
                repo.current.value
                    .single()
                    .history,
            )
            assertEquals(
                "Renamed",
                repo.current.value
                    .single()
                    .name,
            )

            useCase.save(target("a", host = "other.example"))
            assertTrue(
                repo.current.value
                    .single()
                    .history
                    .isEmpty(),
            )
        }

    @Test
    fun `delete and setEnabled edit the list`() =
        runTest {
            val repo = InMemoryWatcherRepository(listOf(target("a"), target("b")))
            val useCase = WatcherUseCase(repo, { WatchCheck(0, up = true) })
            useCase.setEnabled("a", false)
            assertFalse(
                repo.current.value
                    .first { it.id == "a" }
                    .enabled,
            )
            useCase.delete("a")
            assertEquals(listOf("b"), repo.current.value.map { it.id })
        }

    @Test
    fun `sameCheck compares the fields each method uses`() {
        val tcp = target("a").copy(method = WatchMethod.TCP, port = 22)
        assertTrue(WatcherUseCase.sameCheck(tcp, tcp.copy(name = "x")))
        assertFalse(WatcherUseCase.sameCheck(tcp, tcp.copy(port = 23)))
        assertFalse(WatcherUseCase.sameCheck(tcp, tcp.copy(method = WatchMethod.ICMP)))
        val http = target("h").copy(method = WatchMethod.HTTP, url = "https://example.com")
        assertTrue(WatcherUseCase.sameCheck(http, http.copy(interval = WatchInterval.ONE_MINUTE)))
        assertFalse(WatcherUseCase.sameCheck(http, http.copy(bodyContains = "ok")))
        assertFalse(WatcherUseCase.sameCheck(http, http.copy(statusMax = 299)))
    }
}
