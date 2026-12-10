package com.digiinn360.netlab.core.network.watcher

import com.digiinn360.netlab.core.network.traceroute.ReservedRanges

/** Pure host classification for Watcher scheduling. No DNS lookups. */
object WatcherHosts {
    private val localNames = setOf("localhost", "localhost.localdomain")
    private val localSuffixes = listOf(".local", ".localhost")

    /**
     * True when [host] can only be reached on the local network: a private (RFC 1918), loopback,
     * link-local or unique-local literal, `localhost`, or an mDNS `.local` name. Such targets are
     * unreachable over mobile data, so a background check there would raise a false alert.
     */
    fun isPrivateHost(host: String): Boolean {
        val bare =
            host
                .trim()
                .removePrefix("[")
                .substringBefore(']')
                .substringBefore('%')
                .trimEnd('.')
                .lowercase()
        if (bare.isEmpty()) return false
        if (bare in localNames || localSuffixes.any { bare.endsWith(it) }) return true
        return ReservedRanges.isLocalNetworkLiteral(bare)
    }
}
