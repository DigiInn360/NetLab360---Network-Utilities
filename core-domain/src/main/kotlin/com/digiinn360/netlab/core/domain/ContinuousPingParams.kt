package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ping.PingMethod

data class ContinuousPingParams(
    val host: String,
    val timeoutMs: Int = 3_000,
    val intervalMs: Int = 1_000,
    val payloadBytes: Int = 56,
    val ttl: Int = 64,
    /** Probe method; for [PingMethod.HTTP], [host] may also be an http(s) URL. */
    val method: PingMethod = PingMethod.ICMP,
    /** TCP port (1-65535), used by [PingMethod.TCP] only. */
    val port: Int = PingMethod.DEFAULT_TCP_PORT,
)
