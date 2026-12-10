package com.digiinn360.netlab.core.network.ping

/**
 * How a ping probe measures a reply.
 *
 * - [ICMP]: ICMP echo (or the reachability fallback). Many networks and hosts block it.
 * - [TCP]: time to complete a TCP connect to [PingRequest.port], DNS lookup excluded. Works where
 *   ICMP is blocked.
 * - [HTTP]: time to the first HTTP(S) response to [PingRequest.url], TCP connect and TLS handshake
 *   included, DNS lookup excluded; each reply carries its status code.
 */
enum class PingMethod {
    ICMP,
    TCP,
    HTTP,
    ;

    companion object {
        const val DEFAULT_TCP_PORT = 443
        const val MIN_PORT = 1
        const val MAX_PORT = 65_535
    }
}
