package com.digiinn360.netlab.app.ui.screens.speedtest

import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.core.network.speedtest.LatencyStats
import com.digiinn360.netlab.core.network.speedtest.SpeedTestResult
import com.digiinn360.netlab.core.network.speedtest.ThroughputResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SpeedVerdictTest {
    private fun result(
        downMbps: Double,
        upMbps: Double,
        latencyMs: Double,
        jitterMs: Double,
    ) = SpeedTestResult(
        latency = LatencyStats(latencyMs.toLong(), latencyMs, latencyMs.toLong(), jitterMs, emptyList()),
        download = ThroughputResult(downMbps, downMbps, 0L, 0L, emptyList()),
        upload = ThroughputResult(upMbps, upMbps, 0L, 0L, emptyList()),
    )

    private fun List<SpeedVerdictRow>.levelOf(label: Int) = first { it.label == label }.level

    @Test
    fun `a fast, low-latency line handles everything`() {
        val rows = speedVerdicts(result(downMbps = 200.0, upMbps = 50.0, latencyMs = 12.0, jitterMs = 2.0))
        rows.forEach { assertEquals(VerdictLevel.OK, it.level, "row ${it.label}") }
    }

    @Test
    fun `a slow line struggles with 4K but is borderline for HD`() {
        val rows = speedVerdicts(result(downMbps = 6.0, upMbps = 1.0, latencyMs = 80.0, jitterMs = 10.0))
        assertEquals(VerdictLevel.NO, rows.levelOf(R.string.speed_verdict_4k_video))
        assertEquals(VerdictLevel.MARGINAL, rows.levelOf(R.string.speed_verdict_hd_video))
        assertEquals(VerdictLevel.OK, rows.levelOf(R.string.speed_verdict_browsing))
        assertEquals(VerdictLevel.MARGINAL, rows.levelOf(R.string.speed_verdict_gaming))
    }

    @Test
    fun `no loaded-latency samples means no bufferbloat row`() {
        val rows = speedVerdicts(result(downMbps = 50.0, upMbps = 10.0, latencyMs = 20.0, jitterMs = 3.0))
        assertNull(rows.firstOrNull { it.label == R.string.speed_verdict_bufferbloat })
    }
}
