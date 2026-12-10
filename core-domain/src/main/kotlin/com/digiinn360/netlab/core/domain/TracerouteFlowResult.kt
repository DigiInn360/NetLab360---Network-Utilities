package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.ErrorCode
import com.digiinn360.netlab.core.network.ErrorInfo
import com.digiinn360.netlab.core.network.traceroute.HopGeoLocation
import com.digiinn360.netlab.core.network.traceroute.HopResult

sealed interface TracerouteFlowResult {
    /** The probe result, emitted before any optional reverse-DNS or GeoIP work. */
    data class Hop(
        val hop: HopResult,
    ) : TracerouteFlowResult

    /** Optional enrichment for a previously emitted hop, identified by [hopNumber]. */
    data class HopEnriched(
        val hopNumber: Int,
        val hostname: String?,
        val geoLocation: HopGeoLocation?,
    ) : TracerouteFlowResult

    /** Emitted once, after the hops, when every reply came from this device: the host is unreachable from here. */
    data object UnreachableFromThisDevice : TracerouteFlowResult

    data class ValidationError(
        val info: ErrorInfo,
    ) : TracerouteFlowResult {
        val message: String get() = info.developerCopy()
        constructor(message: String) : this(ErrorInfo(ErrorCode.UNKNOWN, developerMessage = message))
    }
}
