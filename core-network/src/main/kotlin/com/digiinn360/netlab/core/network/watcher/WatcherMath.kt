package com.digiinn360.netlab.core.network.watcher

/** Pure Watcher rules: state, uptime, transitions, scheduling. No I/O, no clocks. */
object WatcherMath {
    /** The state given by the most recent check. */
    fun stateOf(history: List<WatchCheck>): WatchState =
        when (history.lastOrNull()?.up) {
            null -> WatchState.UNKNOWN
            true -> WatchState.UP
            false -> WatchState.DOWN
        }

    /** Share of passing checks in [history], 0..100, or null when nothing has been checked. */
    fun uptimePercent(history: List<WatchCheck>): Double? {
        if (history.isEmpty()) return null
        return history.count { it.up } * PERCENT / history.size
    }

    /** Mean latency of the passing checks, or null when none passed. */
    fun averageLatencyMs(history: List<WatchCheck>): Long? {
        val latencies = history.filter { it.up }.mapNotNull { it.latencyMs }
        if (latencies.isEmpty()) return null
        return latencies.sum() / latencies.size
    }

    /**
     * Whether [next] flips the state recorded by [previous]. The first check of a target is not a
     * flip: there is nothing to compare against, so it never raises an alert.
     */
    fun transition(
        previous: List<WatchCheck>,
        next: WatchCheck,
    ): WatchTransition? {
        val last = previous.lastOrNull() ?: return null
        return when {
            last.up && !next.up -> WatchTransition.WENT_DOWN
            !last.up && next.up -> WatchTransition.CAME_UP
            else -> null
        }
    }

    /** Appends [check], keeping only the newest [max] entries. */
    fun append(
        history: List<WatchCheck>,
        check: WatchCheck,
        max: Int = WatchTarget.MAX_HISTORY,
    ): List<WatchCheck> = (history + check).takeLast(max.coerceAtLeast(1))

    /** When [target] is next due (epoch millis); 0 when it has never been checked. */
    fun nextDueAtMillis(target: WatchTarget): Long = target.lastCheck?.let { it.timestampMillis + target.interval.millis } ?: 0L

    /**
     * Whether [target] should be checked at [nowMillis]. Disabled targets are never due.
     * [graceMillis] lets a periodic runner that wakes slightly early still count a target as due.
     */
    fun isDue(
        target: WatchTarget,
        nowMillis: Long,
        graceMillis: Long = 0L,
    ): Boolean = target.enabled && nowMillis + graceMillis.coerceAtLeast(0L) >= nextDueAtMillis(target)

    /** The targets due at [nowMillis], in list order. */
    fun dueTargets(
        targets: List<WatchTarget>,
        nowMillis: Long,
        graceMillis: Long = 0L,
    ): List<WatchTarget> = targets.filter { isDue(it, nowMillis, graceMillis) }

    /** Counts of up, down and never-checked targets among the enabled ones. */
    fun summary(targets: List<WatchTarget>): WatchSummary {
        val states = targets.filter { it.enabled }.map { stateOf(it.history) }
        return WatchSummary(
            up = states.count { it == WatchState.UP },
            down = states.count { it == WatchState.DOWN },
            unknown = states.count { it == WatchState.UNKNOWN },
            paused = targets.count { !it.enabled },
        )
    }

    /**
     * Records [check] against the target with [targetId] in [targets]. Returns the updated list and
     * the transition the check caused, computed against the stored history at write time so two
     * writers (screen and background worker) cannot both report the same flip.
     */
    fun record(
        targets: List<WatchTarget>,
        targetId: String,
        check: WatchCheck,
    ): RecordResult {
        var flip: WatchTransition? = null
        var found = false
        val updated =
            targets.map { target ->
                if (target.id != targetId) {
                    target
                } else {
                    found = true
                    flip = transition(target.history, check)
                    target.copy(history = append(target.history, check))
                }
            }
        return RecordResult(updated, if (found) flip else null, found)
    }

    /**
     * Records [check], taken against [snapshot], only when the stored target with the same id still
     * probes the same thing (see [sameProbe]). A target edited or removed while its check was in
     * flight is left untouched and no transition is reported: the result describes a check the user
     * no longer has.
     */
    fun recordIfUnchanged(
        targets: List<WatchTarget>,
        snapshot: WatchTarget,
        check: WatchCheck,
    ): RecordResult {
        val stored = targets.firstOrNull { it.id == snapshot.id }
        if (stored == null || !sameProbe(stored, snapshot)) return RecordResult(targets, null, false)
        return record(targets, snapshot.id, check)
    }

    /** Whether [a] and [b] send the same probe: same method, host, port and URL. */
    fun sameProbe(
        a: WatchTarget,
        b: WatchTarget,
    ): Boolean = a.method == b.method && a.host == b.host && a.port == b.port && a.url == b.url

    data class RecordResult(
        val targets: List<WatchTarget>,
        val transition: WatchTransition?,
        val found: Boolean,
    )

    private const val PERCENT = 100.0
}

/** Up / down / unchecked counts for the summary strip. Paused targets are counted apart. */
data class WatchSummary(
    val up: Int,
    val down: Int,
    val unknown: Int,
    val paused: Int,
)
