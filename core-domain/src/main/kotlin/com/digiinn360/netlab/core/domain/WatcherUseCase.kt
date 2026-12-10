package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.watcher.WATCH_TIMEOUT_MS
import com.digiinn360.netlab.core.network.watcher.WatchCheck
import com.digiinn360.netlab.core.network.watcher.WatchFailure
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatchTransition
import com.digiinn360.netlab.core.network.watcher.WatcherMath
import com.digiinn360.netlab.core.network.watcher.WatcherProbe
import com.digiinn360.netlab.core.network.watcher.WatcherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One check and the state flip it caused, if any. [recorded] is false when the target was edited
 * or removed while the check ran, so the result was dropped (and [transition] is null).
 */
data class WatchOutcome(
    val target: WatchTarget,
    val check: WatchCheck,
    val transition: WatchTransition?,
    val recorded: Boolean = true,
)

/**
 * Watcher orchestration shared by the screen and the background worker: list edits, checks, and
 * recording each check with its transition. Transitions are computed inside the repository's
 * atomic update, so a flip is reported once even when both callers check the same target.
 *
 * @param retryDelayMs pause before the one re-check of a failed probe (flap protection)
 * @param checkDeadlineMs hard limit for one probe, however its own timeouts behave
 */
class WatcherUseCase(
    private val repository: WatcherRepository,
    private val probe: WatcherProbe,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val maxParallelChecks: Int = DEFAULT_PARALLEL_CHECKS,
    private val retryDelayMs: Long = DEFAULT_RETRY_DELAY_MS,
    private val checkDeadlineMs: Long = DEFAULT_CHECK_DEADLINE_MS,
) {
    val targets: Flow<List<WatchTarget>> get() = repository.targets

    /**
     * Checks [target] now and records the result. A failed probe is retried once after
     * [retryDelayMs], so a single dropped answer does not flip the state and raise an alert; the
     * target is recorded down only when both attempts fail. The result is dropped when the stored
     * target no longer probes what [target] described (it was edited or removed meanwhile).
     */
    suspend fun check(target: WatchTarget): WatchOutcome {
        val first = probeWithDeadline(target)
        val check =
            if (first.up) {
                first
            } else {
                delay(retryDelayMs.coerceAtLeast(0L))
                probeWithDeadline(target)
            }
        var transition: WatchTransition? = null
        var recorded = false
        repository.update { current ->
            val result = WatcherMath.recordIfUnchanged(current, target, check)
            transition = result.transition
            recorded = result.found
            result.targets
        }
        return WatchOutcome(target, check, transition, recorded)
    }

    /** One probe, cut off at [checkDeadlineMs]; a probe that overruns counts as a timeout. */
    private suspend fun probeWithDeadline(target: WatchTarget): WatchCheck {
        val startedAt = nowMillis()
        return withTimeoutOrNull(checkDeadlineMs) { probe.check(target) }
            ?: WatchCheck(timestampMillis = startedAt, up = false, failure = WatchFailure.TIMEOUT)
    }

    /** Checks [targets] with bounded parallelism; outcomes keep the input order. */
    suspend fun checkAll(targets: List<WatchTarget>): List<WatchOutcome> {
        if (targets.isEmpty()) return emptyList()
        val permits = Semaphore(maxParallelChecks.coerceAtLeast(1))
        return coroutineScope {
            targets.map { target -> async { permits.withPermit { check(target) } } }.awaitAll()
        }
    }

    /**
     * Checks every enabled target that is due, allowing [graceMillis] of early wake-up. Targets
     * [include] rejects are left alone: not checked, not recorded, so they stay due.
     */
    suspend fun runDueChecks(
        graceMillis: Long = 0L,
        include: (WatchTarget) -> Boolean = { true },
    ): List<WatchOutcome> {
        val due = WatcherMath.dueTargets(repository.targets.first(), nowMillis(), graceMillis).filter(include)
        return checkAll(due)
    }

    /**
     * Adds [target], or replaces the target with the same id. History is kept when only the name,
     * interval or enabled flag changed; a changed check definition starts a fresh history, since
     * old results would describe a different check.
     */
    suspend fun save(target: WatchTarget) {
        repository.update { current ->
            val existing = current.firstOrNull { it.id == target.id }
            if (existing == null) {
                current + target.copy(history = emptyList())
            } else {
                val history = if (sameCheck(existing, target)) existing.history else emptyList()
                current.map { if (it.id == target.id) target.copy(history = history) else it }
            }
        }
    }

    suspend fun delete(id: String) {
        repository.update { current -> current.filterNot { it.id == id } }
    }

    suspend fun setEnabled(
        id: String,
        enabled: Boolean,
    ) {
        repository.update { current -> current.map { if (it.id == id) it.copy(enabled = enabled) else it } }
    }

    /** Mutes or unmutes alerts for one target; checks and history carry on either way. */
    suspend fun setAlertsEnabled(
        id: String,
        enabled: Boolean,
    ) {
        repository.update { current -> current.map { if (it.id == id) it.copy(alertsEnabled = enabled) else it } }
    }

    companion object {
        const val DEFAULT_PARALLEL_CHECKS = 4
        const val DEFAULT_RETRY_DELAY_MS = 2_000L

        /** Three per-check timeouts: room for an ICMP run of several echoes, never unbounded. */
        const val DEFAULT_CHECK_DEADLINE_MS = 3L * WATCH_TIMEOUT_MS

        /** Whether two targets run the same check, so their histories are comparable. */
        fun sameCheck(
            a: WatchTarget,
            b: WatchTarget,
        ): Boolean =
            a.method == b.method &&
                when (a.method) {
                    WatchMethod.ICMP -> {
                        a.host == b.host
                    }

                    WatchMethod.TCP -> {
                        a.host == b.host && a.port == b.port
                    }

                    WatchMethod.HTTP -> {
                        a.url == b.url && a.statusMin == b.statusMin && a.statusMax == b.statusMax &&
                            a.bodyContains == b.bodyContains
                    }
                }
    }
}
