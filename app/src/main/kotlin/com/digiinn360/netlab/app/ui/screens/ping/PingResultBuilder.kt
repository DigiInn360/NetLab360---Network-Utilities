package com.digiinn360.netlab.app.ui.screens.ping

import com.digiinn360.netlab.core.network.ping.PingEngineKind
import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingResult
import com.digiinn360.netlab.core.network.ping.PingStats
import com.digiinn360.netlab.core.network.ping.PingStatus

/**
 * Builds the finished [PingResult] for a run, including its ping(8)-style raw output.
 *
 * The raw header describes the run with the [PingRunConfig] captured when it started. Without
 * one, [payloadBytes], [ttl] and [port] are read when the result is built. [observedEngine] is
 * only consulted when no packet names the engine.
 */
internal class PingResultBuilder(
    private val payloadBytes: () -> Int,
    private val ttl: () -> Int,
    private val observedEngine: () -> PingEngineKind?,
    /** TCP port of the run, shown in the raw header of TCP results. */
    private val port: () -> Int? = { null },
) {
    fun build(
        host: String,
        packets: List<PingPacketResult>,
        statsOverride: PingStats? = null,
        config: PingRunConfig? = null,
    ): PingResult {
        val stats = statsOverride ?: PingStats.compute(packets)
        val raw = rawOutput(host, packets, stats, config)
        return PingResult(
            host = host,
            packets = packets,
            stats = stats,
            rawOutput = raw,
            engine =
                packets.firstNotNullOfOrNull { it.engine }
                    ?: observedEngine()
                    ?: PingEngineKind.REACHABILITY,
            resolvedIp = packets.firstNotNullOfOrNull { it.fromIp },
        )
    }

    private fun rawOutput(
        host: String,
        packets: List<PingPacketResult>,
        stats: PingStats,
        config: PingRunConfig?,
    ): String =
        buildString {
            val firstPacket = packets.firstOrNull()
            val resolvedIp = firstPacket?.fromIp
            val engine = firstPacket?.engine ?: observedEngine() ?: PingEngineKind.REACHABILITY
            appendLine(
                pingRawHeader(
                    host = host,
                    resolvedIp = resolvedIp,
                    payloadBytes = config?.payloadBytes ?: payloadBytes(),
                    ttl = config?.ttl ?: ttl(),
                    engine = engine,
                    port = (if (config != null) config.port else port())?.takeIf { engine == PingEngineKind.TCP },
                    url = config?.url,
                    httpMethod = pingHttpMethodOf(packets),
                ),
            )
            appendLine()
            packets.forEach { p -> appendLine(rawPacketLine(p)) }
            appendLine()
            appendLine("--- $host ping statistics ---")
            appendLine(
                "${stats.sent} packets transmitted, ${stats.received} packets received, " +
                    "${"%.1f".format(stats.lossPercent)}% packet loss",
            )
            if (stats.received > 0) {
                appendLine(
                    "round-trip min/avg/max/jitter = ${stats.minMs}/${"%.3f".format(stats.avgMs)}/" +
                        "${stats.maxMs}/${"%.3f".format(stats.jitterMs)} ms",
                )
            }
        }

    private fun rawPacketLine(p: PingPacketResult): String =
        when (p.status) {
            PingStatus.SUCCESS -> {
                "${p.host}: probe_seq=${p.sequence} time=${pingRawRtt(p)} ms" +
                    (p.httpStatus?.let { " status=$it" } ?: "")
            }

            PingStatus.TIMEOUT -> {
                "Request timeout for probe_seq ${p.sequence}"
            }

            PingStatus.UNREACHABLE -> {
                "Destination unreachable for probe_seq ${p.sequence}: " +
                    (p.errorMessage ?: "unknown reason")
            }

            PingStatus.ERROR -> {
                "Error for probe_seq ${p.sequence}: ${p.errorMessage}"
            }
        }
}
