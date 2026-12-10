package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.NetworkResult
import com.digiinn360.netlab.core.network.netinfo.IpFamily
import com.digiinn360.netlab.core.network.netinfo.NetworkInfoOperation
import com.digiinn360.netlab.core.network.netinfo.PublicAddressInfo
import com.digiinn360.netlab.core.network.netinfo.PublicIpReport
import com.digiinn360.netlab.core.network.netinfo.PublicIpRepository
import com.digiinn360.netlab.core.network.operation.OperationRunner
import com.digiinn360.netlab.core.network.traceroute.GeoIpRepository
import com.digiinn360.netlab.core.network.traceroute.TracerouteReverseDnsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Looks up both public address families, then adds reverse DNS and approximate geo/ASN for
 * each address found. The enrichment is optional: its failure drops that detail and keeps the
 * address. Call this only from an explicit user action.
 */
class PublicIpLookupUseCase(
    private val publicIp: PublicIpRepository,
    private val geoIp: GeoIpRepository,
    private val reverseDns: TracerouteReverseDnsRepository,
) : UseCase<Unit, PublicIpReport> {
    override suspend fun invoke(params: Unit): PublicIpReport =
        coroutineScope {
            val ipv4 = async { lookupFamily(IpFamily.IPV4) }
            val ipv6 = async { lookupFamily(IpFamily.IPV6) }
            PublicIpReport(ipv4 = ipv4.await(), ipv6 = ipv6.await())
        }

    private suspend fun lookupFamily(family: IpFamily): NetworkResult<PublicAddressInfo> =
        when (val fetched = publicIp.fetch(family)) {
            is NetworkResult.Success -> NetworkResult.Success(enrich(fetched.data, family))
            is NetworkResult.Error -> fetched
        }

    private suspend fun enrich(
        address: String,
        family: IpFamily,
    ): PublicAddressInfo =
        coroutineScope {
            val hostname = async { reverseLookup(address) }
            val geo = async { optional { geoIp.lookup(address) } }
            val name = hostname.await()
            PublicAddressInfo(
                address = address,
                family = family,
                hostname = name.getOrNull(),
                geo = geo.await(),
                reverseDnsFailed = name.isFailure,
            )
        }

    /**
     * The reverse DNS name, null when the address has none, or a failure when the lookup failed or timed out.
     * A cancellation of this lookup alone is a failure; cancelling the whole check still propagates.
     */
    private suspend fun reverseLookup(address: String): Result<String?> {
        val result =
            runCatching {
                val session = NetworkInfoOperation.newSession()
                OperationRunner.run(session) { reverseDns.lookup(address, session) }
            }
        if (result.isFailure) currentCoroutineContext().ensureActive()
        return result
    }

    /** Runs an optional enrichment; any failure yields null, but cancellation still propagates. */
    private suspend fun <T> optional(block: suspend () -> T?): T? =
        runCatching { block() }.getOrElse {
            if (it is CancellationException) throw it
            null
        }
}
