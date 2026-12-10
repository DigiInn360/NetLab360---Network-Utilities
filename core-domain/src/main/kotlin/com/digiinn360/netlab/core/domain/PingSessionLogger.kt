package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ping.PingPacketResult
import com.digiinn360.netlab.core.network.ping.PingStatus
import java.io.File
import java.util.Locale

class PingSessionLogger(
    internal val file: File,
) {
    fun init() {
        file.writeText("seq,timestamp_ms,latency_ms,status,ttl,bytes\n")
    }

    fun append(
        seq: Int,
        packet: PingPacketResult,
    ) {
        val status =
            when (packet.status) {
                PingStatus.SUCCESS -> "ok"
                PingStatus.TIMEOUT -> "timeout"
                PingStatus.UNREACHABLE -> "unreachable"
                PingStatus.ERROR -> "error"
            }
        file.appendText(
            "$seq,${System.currentTimeMillis()},${latency(packet)},$status," +
                "${packet.replyTtl ?: ""},${packet.bytes ?: ""}\n",
        )
    }

    /** Decimal milliseconds when the engine measured microseconds, so sub-ms replies are not logged as 0. */
    private fun latency(packet: PingPacketResult): String =
        packet.rtTimeMicros?.let { String.format(Locale.ROOT, "%.3f", it / MICROS_PER_MILLI) }
            ?: packet.rtTimeMs?.toString().orEmpty()

    private companion object {
        const val MICROS_PER_MILLI = 1_000.0
    }
}
