package com.digiinn360.netlab.app.platform

/**
 * Pure IPv4 helpers that turn this device's link into ready-to-use tool inputs, so a tool can
 * start from the user's own network instead of asking them to look up and type an address.
 */
object OwnNetwork {
    private const val IPV4_BITS = 32
    private const val OCTET_COUNT = 4
    private const val OCTET_MAX = 255
    private const val OCTET_MAX_DIGITS = 3
    private const val BITS_PER_OCTET = 8
    private const val ALL_ONES = 0xFFFFFFFFL

    /** /31 and /32 networks have no broadcast address (RFC 3021). */
    private const val MAX_BROADCAST_PREFIX = 30

    /**
     * This device's address with its network's prefix, for example `192.168.1.23/24` from
     * `192.168.1.23` and `192.168.1.0/24`. Null when either value is missing or not IPv4.
     */
    fun deviceCidr(
        localIp: String?,
        networkCidr: String?,
    ): String? {
        val ip = localIp?.trim()?.takeIf { ipv4ToLong(it) != null } ?: return null
        val prefix = prefixOf(networkCidr) ?: return null
        return "$ip/$prefix"
    }

    /**
     * The directed broadcast address of [networkCidr], for example `192.168.1.255` for
     * `192.168.1.0/24`. Null for /31 and /32 (no broadcast) and for anything that is not IPv4.
     */
    fun directedBroadcast(networkCidr: String?): String? {
        val prefix = prefixOf(networkCidr) ?: return null
        if (prefix > MAX_BROADCAST_PREFIX) return null
        val address = ipv4ToLong(networkCidr.orEmpty().substringBefore('/').trim()) ?: return null
        val hostMask = (1L shl (IPV4_BITS - prefix)) - 1
        return longToIpv4((address or hostMask) and ALL_ONES)
    }

    private fun prefixOf(cidr: String?): Int? {
        val value = cidr?.trim() ?: return null
        if (value.count { it == '/' } != 1) return null
        val prefixText = value.substringAfter('/')
        if (prefixText.isEmpty() || !prefixText.all(Char::isDigit)) return null
        return prefixText.toIntOrNull()?.takeIf { it in 0..IPV4_BITS }
    }

    private fun ipv4ToLong(address: String): Long? {
        val octets = address.split('.')
        if (octets.size != OCTET_COUNT) return null
        return octets.fold(0L) { acc, octet ->
            if (octet.isEmpty() || octet.length > OCTET_MAX_DIGITS || !octet.all(Char::isDigit)) return null
            val value = octet.toInt()
            if (value > OCTET_MAX) return null
            (acc shl BITS_PER_OCTET) or value.toLong()
        }
    }

    private fun longToIpv4(value: Long): String =
        (OCTET_COUNT - 1 downTo 0).joinToString(".") { index ->
            ((value ushr (index * BITS_PER_OCTET)) and OCTET_MAX.toLong()).toString()
        }
}
