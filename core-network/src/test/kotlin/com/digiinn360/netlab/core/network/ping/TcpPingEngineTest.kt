package com.digiinn360.netlab.core.network.ping

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TcpPingEngineTest {
    private val request =
        PingRequest(
            host = "example.com",
            resolvedIp = "192.0.2.10",
            count = 1,
            timeoutMs = 1_500,
            intervalMs = 0,
            method = PingMethod.TCP,
            port = 8443,
        )

    @Test
    fun `successful connect is a reply timed in milliseconds`() =
        runTest {
            val socket = FakeSocket()
            val packet = TcpPingEngine { socket }.ping(request).toList().single()

            assertEquals(PingStatus.SUCCESS, packet.status)
            assertNotNull(packet.rtTimeMs)
            assertEquals("192.0.2.10", packet.fromIp)
            assertNull(packet.httpStatus)
        }

    @Test
    fun `connects to the resolved address and port with the request timeout`() =
        runTest {
            val socket = FakeSocket()
            TcpPingEngine { socket }.ping(request).toList()

            val endpoint = socket.endpoint as InetSocketAddress
            assertEquals("192.0.2.10", endpoint.address.hostAddress)
            assertEquals(8443, endpoint.port)
            assertEquals(1_500, socket.timeout)
            assertTrue(socket.closedFlag)
        }

    @Test
    fun `time covers the connect and the address is built before it`() =
        runBlocking {
            val socket = FakeSocket(onConnect = { Thread.sleep(25) })
            val packet = TcpPingEngine { socket }.ping(request).toList().single()

            val endpoint = socket.endpoint as InetSocketAddress
            assertTrue(!endpoint.isUnresolved)
            assertTrue((packet.rtTimeMs ?: -1L) >= 25L)
            assertTrue((packet.rtTimeMicros ?: -1) >= 25_000)
        }

    @Test
    fun `connect timeout is a timeout`() =
        runTest {
            val packet =
                TcpPingEngine { FakeSocket { throw SocketTimeoutException("connect timed out") } }
                    .ping(request)
                    .toList()
                    .single()

            assertEquals(PingStatus.TIMEOUT, packet.status)
            assertNull(packet.rtTimeMs)
        }

    @Test
    fun `refused connection is unreachable and counts as lost`() =
        runTest {
            val packet =
                TcpPingEngine { FakeSocket { throw ConnectException("Connection refused") } }
                    .ping(request)
                    .toList()
                    .single()

            assertEquals(PingStatus.UNREACHABLE, packet.status)
            assertEquals("Connection refused", packet.errorMessage)
            assertNull(packet.rtTimeMs)
        }

    @Test
    fun `no route to host is unreachable`() =
        runTest {
            val packet =
                TcpPingEngine { FakeSocket { throw NoRouteToHostException("No route to host") } }
                    .ping(request)
                    .toList()
                    .single()

            assertEquals(PingStatus.UNREACHABLE, packet.status)
        }

    @Test
    fun `non network failure is an error`() =
        runTest {
            val packet =
                TcpPingEngine { FakeSocket { throw IllegalStateException("bad socket") } }
                    .ping(request)
                    .toList()
                    .single()

            assertEquals(PingStatus.ERROR, packet.status)
            assertEquals("bad socket", packet.errorMessage)
        }

    @Test
    fun `count sets the number of probes and each uses a fresh socket`() =
        runTest {
            val sockets = mutableListOf<FakeSocket>()
            val packets =
                TcpPingEngine { FakeSocket().also(sockets::add) }
                    .ping(request.copy(count = 3))
                    .toList()

            assertEquals(listOf(1, 2, 3), packets.map { it.sequence })
            assertEquals(3, sockets.size)
            assertTrue(sockets.all { it.closedFlag })
        }

    @Test
    fun `cancellation closes a socket blocked in connect`() =
        runBlocking {
            val connectStarted = CountDownLatch(1)
            val closed = CountDownLatch(1)
            val socket =
                FakeSocket(
                    onClose = { closed.countDown() },
                    onConnect = {
                        connectStarted.countDown()
                        // A real connect ignores interruption; only closing the socket ends it.
                        if (!closed.await(5, TimeUnit.SECONDS)) error("socket was not closed")
                        throw SocketException("Socket closed")
                    },
                )
            val job =
                launch(Dispatchers.Default) {
                    TcpPingEngine { socket }.ping(request.copy(timeoutMs = 30_000)).collect()
                }
            assertTrue(connectStarted.await(5, TimeUnit.SECONDS))

            withTimeout(5_000) { job.cancelAndJoin() }

            assertTrue(socket.closedFlag)
            assertTrue(job.isCancelled)
        }

    private class FakeSocket(
        private val onClose: () -> Unit = {},
        private val onConnect: () -> Unit = {},
    ) : Socket() {
        @Volatile var closedFlag = false

        @Volatile var endpoint: SocketAddress? = null

        @Volatile var timeout: Int = -1

        override fun connect(
            endpoint: SocketAddress?,
            timeout: Int,
        ) {
            this.endpoint = endpoint
            this.timeout = timeout
            onConnect()
        }

        override fun close() {
            closedFlag = true
            onClose()
            super.close()
        }
    }
}
