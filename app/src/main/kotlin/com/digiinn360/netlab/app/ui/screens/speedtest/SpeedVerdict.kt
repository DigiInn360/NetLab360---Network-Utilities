package com.digiinn360.netlab.app.ui.screens.speedtest

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.core.network.speedtest.SpeedTestResult

internal enum class VerdictLevel { OK, MARGINAL, NO }

internal data class SpeedVerdictRow(
    @StringRes val label: Int,
    val level: VerdictLevel,
)

/**
 * Turns raw Mbps and ms into "what can I do with this connection". Thresholds are the
 * commonly published minimums for each activity, kept deliberately simple.
 */
internal fun speedVerdicts(result: SpeedTestResult): List<SpeedVerdictRow> {
    val down = result.download.avgMbps
    val up = result.upload.avgMbps
    val latency = result.latency.avgMs
    val jitter = result.latency.jitterMs

    fun level(
        ok: Boolean,
        marginal: Boolean,
    ) = when {
        ok -> VerdictLevel.OK
        marginal -> VerdictLevel.MARGINAL
        else -> VerdictLevel.NO
    }

    val rows =
        mutableListOf(
            SpeedVerdictRow(R.string.speed_verdict_browsing, level(down >= 5.0, down >= 1.5)),
            SpeedVerdictRow(R.string.speed_verdict_hd_video, level(down >= 8.0, down >= 5.0)),
            SpeedVerdictRow(R.string.speed_verdict_4k_video, level(down >= 25.0, down >= 15.0)),
            SpeedVerdictRow(
                R.string.speed_verdict_video_calls,
                level(
                    down >= 3.0 && up >= 3.0 && latency < 150.0 && jitter < 30.0,
                    down >= 1.5 && up >= 1.0 && latency < 300.0,
                ),
            ),
            SpeedVerdictRow(
                R.string.speed_verdict_gaming,
                level(latency < 50.0 && jitter < 15.0, latency < 100.0 && jitter < 30.0),
            ),
        )
    val loaded = result.loadedLatencyDown
    if (loaded.samples.isNotEmpty() && latency > 0.0) {
        val ratio = loaded.avgMs / latency
        rows += SpeedVerdictRow(R.string.speed_verdict_bufferbloat, level(ratio < 2.0, ratio < 4.0))
    }
    return rows
}

@Composable
internal fun SpeedVerdictCard(
    result: SpeedTestResult,
    modifier: Modifier = Modifier,
) {
    val rows = speedVerdicts(result)
    ElevatedCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.speed_verdict_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            rows.forEach { row ->
                val (icon, tint, state) =
                    when (row.level) {
                        VerdictLevel.OK -> {
                            Triple(Icons.Default.CheckCircle, MaterialTheme.colorScheme.tertiary, R.string.speed_verdict_ok)
                        }

                        VerdictLevel.MARGINAL -> {
                            Triple(Icons.Default.Warning, MaterialTheme.colorScheme.secondary, R.string.speed_verdict_marginal)
                        }

                        VerdictLevel.NO -> {
                            Triple(Icons.Default.Error, MaterialTheme.colorScheme.error, R.string.speed_verdict_no)
                        }
                    }
                Row(
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    Text(
                        text = stringResource(row.label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(state),
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                    )
                }
            }
        }
    }
}
