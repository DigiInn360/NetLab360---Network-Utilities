package com.digiinn360.netlab.core.network.ping

/**
 * Fully specified ping session request. [count] == 0 means continuous.
 *
 * [method] selects the probe. [port] is used by [PingMethod.TCP] only. [url] is used by
 * [PingMethod.HTTP] only; when null the probe targets `https://<host>/`.
 */
data class PingRequest(
    val host: String,
    val resolvedIp: String? = null,
    val count: Int,
    val timeoutMs: Int,
    val intervalMs: Int = 1_000,
    val payloadBytes: Int = 56,
    val ttl: Int = 64,
    val method: PingMethod = PingMethod.ICMP,
    val port: Int = PingMethod.DEFAULT_TCP_PORT,
    val url: String? = null,
)
