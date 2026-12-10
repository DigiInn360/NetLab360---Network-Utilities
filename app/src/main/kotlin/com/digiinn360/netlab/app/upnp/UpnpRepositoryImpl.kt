package com.digiinn360.netlab.app.upnp

import android.content.Context
import android.net.wifi.WifiManager
import com.digiinn360.netlab.core.network.net.LocalNetworkPermissionDeniedException
import com.digiinn360.netlab.core.network.net.NetworkBinder
import com.digiinn360.netlab.core.network.upnp.SocketUpnpDescriptionFetcher
import com.digiinn360.netlab.core.network.upnp.SsdpDatagram
import com.digiinn360.netlab.core.network.upnp.SsdpMessageParser
import com.digiinn360.netlab.core.network.upnp.SsdpTransport
import com.digiinn360.netlab.core.network.upnp.UpnpLimits
import com.digiinn360.netlab.core.network.upnp.UpnpNoLocalNetworkException
import com.digiinn360.netlab.core.network.upnp.UpnpRepository
import com.digiinn360.netlab.core.network.upnp.UpnpScanner
import com.digiinn360.netlab.core.network.upnp.UpnpSocketIoException
import com.digiinn360.netlab.core.network.upnp.UpnpUpdate
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.IOException
import java.net.DatagramPacket
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.SocketAddress
import java.net.SocketTimeoutException
import javax.inject.Inject

/**
 * Android side of the UPnP scan: holds a Wi-Fi multicast lock for the scan, binds one UDP socket
 * to the selected Wi-Fi/Ethernet network, and hands it to the pure [UpnpScanner].
 *
 * M-SEARCH responses are unicast back to the socket's ephemeral port, so no multicast group is
 * joined; the lock only keeps the Wi-Fi driver from filtering SSDP traffic while the scan runs.
 * The socket, lock and any description fetches are released when the flow completes, fails or
 * is cancelled.
 */
class UpnpRepositoryImpl
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val networkBinder: NetworkBinder,
    ) : UpnpRepository {
        private val scanner = UpnpScanner(SocketUpnpDescriptionFetcher(networkBinder))

        override fun scan(scanWindowMs: Long): Flow<UpnpUpdate> =
            flow {
                val window = UpnpLimits.requireValidScanWindow(scanWindowMs)
                // Devices without Wi-Fi (Ethernet-only boxes, some emulators) have no WifiManager and need no lock.
                val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val lock =
                    wifiManager?.createMulticastLock(MULTICAST_LOCK_TAG)?.apply { setReferenceCounted(false) }
                var socket: MulticastSocket? = null
                try {
                    lock?.acquire()
                    // Cellular and VPN-only paths cannot reach LAN multicast.
                    if (!networkBinder.supportsLocalMulticast()) throw UpnpNoLocalNetworkException()
                    socket = openSocket()
                    emitAll(scanner.scan(PlatformSsdpTransport(socket), window))
                } finally {
                    socket?.close()
                    lock?.takeIf { it.isHeld }?.release()
                }
            }.flowOn(Dispatchers.IO)

        private fun openSocket(): MulticastSocket {
            val socket = MulticastSocket(null as SocketAddress?)
            var opened = false
            try {
                socket.reuseAddress = true
                try {
                    networkBinder.bind(socket)
                } catch (denied: SecurityException) {
                    throw LocalNetworkPermissionDeniedException(denied)
                }
                networkBinder.localInterface()?.let { socket.networkInterface = it }
                socket.timeToLive = SSDP_TTL
                socket.bind(InetSocketAddress(0))
                opened = true
                return socket
            } finally {
                if (!opened) socket.close()
            }
        }

        private class PlatformSsdpTransport(
            private val socket: MulticastSocket,
        ) : SsdpTransport {
            private val group = InetSocketAddress(SsdpMessageParser.MULTICAST_ADDRESS, SsdpMessageParser.PORT)
            private val buffer = ByteArray(UpnpLimits.MAX_DATAGRAM_BYTES)

            override fun send(payload: ByteArray) {
                try {
                    socket.send(DatagramPacket(payload, payload.size, group))
                } catch (failure: IOException) {
                    throw UpnpSocketIoException("SSDP search send failed", failure)
                }
            }

            override fun receive(timeoutMs: Int): SsdpDatagram? =
                try {
                    socket.soTimeout = timeoutMs.coerceAtLeast(1)
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket.receive(packet)
                    val source = packet.address?.hostAddress?.substringBefore('%')
                    source?.let { SsdpDatagram(buffer.copyOf(packet.length), it) }
                } catch (expected: SocketTimeoutException) {
                    null
                } catch (failure: IOException) {
                    throw UpnpSocketIoException("SSDP receive failed", failure)
                }
        }

        private companion object {
            const val MULTICAST_LOCK_TAG = "netlab_upnp_discovery"

            /** SSDP's recommended TTL: stay on the local link and one router hop at most. */
            const val SSDP_TTL = 2
        }
    }
