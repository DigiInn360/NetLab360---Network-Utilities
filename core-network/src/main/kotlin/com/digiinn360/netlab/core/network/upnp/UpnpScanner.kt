package com.digiinn360.netlab.core.network.upnp

import com.digiinn360.netlab.core.network.MonotonicClock
import com.digiinn360.netlab.core.network.SystemMonotonicClock
import com.digiinn360.netlab.core.network.elapsedMillisSince
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import java.io.IOException

/** One received SSDP datagram and the address it came from. */
class SsdpDatagram(
    val payload: ByteArray,
    val sourceIp: String,
)

/** Platform seam for the SSDP socket, so the scan loop is testable without a network. */
interface SsdpTransport {
    /** Sends [payload] to the SSDP multicast group; throws [UpnpSocketIoException] on failure. */
    fun send(payload: ByteArray)

    /** Blocks for at most [timeoutMs]; returns null when nothing arrived in time. */
    fun receive(timeoutMs: Int): SsdpDatagram?
}

interface UpnpRepository {
    /** Runs one bounded SSDP scan; the flow ends with [UpnpUpdate.ScanComplete]. */
    fun scan(scanWindowMs: Long = UpnpLimits.DEFAULT_SCAN_WINDOW_MS): Flow<UpnpUpdate>
}

/**
 * The SSDP scan loop, free of Android: sends M-SEARCH rounds for `ssdp:all` and
 * `upnp:rootdevice`, listens for the scan window, merges responses per device, and fetches each
 * device description once (at most [UpnpLimits.MAX_PARALLEL_FETCHES] at a time). Every update
 * for a device is sent under one lock, so a newer state is never overtaken by an older one.
 */
class UpnpScanner(
    private val fetcher: UpnpDescriptionFetcher,
    private val clock: MonotonicClock = SystemMonotonicClock,
    private val receiveSliceMs: Int = DEFAULT_RECEIVE_SLICE_MS,
) {
    fun scan(
        transport: SsdpTransport,
        scanWindowMs: Long,
    ): Flow<UpnpUpdate> =
        channelFlow {
            val session = Session(this)
            session.listen(transport, scanWindowMs)
            session.finishFetches()
            send(UpnpUpdate.ScanComplete(session.accumulator.size, session.accumulator.truncated))
        }

    private inner class Session(
        private val producer: ProducerScope<UpnpUpdate>,
    ) {
        val accumulator = UpnpDeviceAccumulator()
        private val lock = Mutex()
        private val fetchSlots = Semaphore(UpnpLimits.MAX_PARALLEL_FETCHES)
        private val fetchJobs = mutableListOf<Job>()
        private val pendingFetches = mutableSetOf<String>()

        /** True once a whole M-SEARCH round was sent. */
        private var roundSent = false

        suspend fun listen(
            transport: SsdpTransport,
            scanWindowMs: Long,
        ) {
            val start = clock.nowNanos()
            var nextRound = 0
            while (true) {
                producer.ensureActive()
                val elapsed = clock.elapsedMillisSince(start)
                if (elapsed >= scanWindowMs) break
                while (nextRound < ROUND_OFFSETS.size && elapsed >= ROUND_OFFSETS[nextRound]) {
                    sendRound(transport)
                    nextRound++
                }
                val wait = minOf(receiveSliceMs.toLong(), scanWindowMs - elapsed).coerceAtLeast(1L).toInt()
                transport.receive(wait)?.let { handle(it) }
                // Lets description fetches progress even on a single-threaded dispatcher.
                yield()
            }
        }

        /**
         * Sends one M-SEARCH round. A failure before any round went out ends the scan, because
         * nothing could ever answer; a later failure (Wi-Fi blip, interface flap) is ignored and
         * the scan keeps listening for answers to the rounds already sent.
         */
        private fun sendRound(transport: SsdpTransport) {
            try {
                SEARCH_TARGETS.forEach { target -> transport.send(SsdpMessageParser.buildMSearch(target)) }
                roundSent = true
            } catch (failure: IOException) {
                if (!roundSent) throw failure
            }
        }

        /** Waits briefly for outstanding fetches, then marks whatever is left as failed. */
        suspend fun finishFetches() {
            withTimeoutOrNull(UpnpLimits.FETCH_GRACE_MS) { fetchJobs.joinAll() }
            fetchJobs.forEach { it.cancel() }
            fetchJobs.joinAll()
            lock.withLock {
                pendingFetches.toList().forEach { id ->
                    val failed = accumulator.onDescriptionFailed(id) ?: return@forEach
                    producer.send(UpnpUpdate.DeviceUpdated(failed, isNew = false))
                }
                pendingFetches.clear()
            }
        }

        private suspend fun handle(datagram: SsdpDatagram) {
            val message = SsdpMessageParser.parse(datagram.payload) ?: return
            val change = lock.withLock { accumulator.onMessage(message, datagram.sourceIp)?.also { record(it) } }
            val location = change?.fetch ?: return
            val id = change.device.id
            fetchJobs += producer.launch { fetchSlots.withPermit { describe(id, location) } }
        }

        /** Publishes a change and remembers a requested fetch; called with [lock] held. */
        private suspend fun record(change: UpnpDeviceAccumulator.Change) {
            producer.send(UpnpUpdate.DeviceUpdated(change.device, change.isNew))
            if (change.fetch != null) pendingFetches += change.device.id
        }

        @Suppress("TooGenericExceptionCaught") // Any fetch failure only marks that one device as failed.
        private suspend fun describe(
            id: String,
            location: UpnpLocation,
        ) {
            val description =
                try {
                    withTimeout(UpnpLimits.FETCH_DEADLINE_MS) { fetcher.fetch(location) }
                        .let(UpnpDescriptionParser::parse)
                } catch (ignoredTimeout: TimeoutCancellationException) {
                    null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (ignoredFailure: Exception) {
                    null
                }
            lock.withLock {
                pendingFetches -= id
                val updated =
                    if (description != null) {
                        accumulator.onDescription(id, location, description)
                    } else {
                        accumulator.onDescriptionFailed(id)
                    }
                updated?.let { producer.send(UpnpUpdate.DeviceUpdated(it, isNew = false)) }
            }
        }
    }

    companion object {
        const val DEFAULT_RECEIVE_SLICE_MS = 250
        private val ROUND_OFFSETS = UpnpLimits.SEARCH_ROUND_OFFSETS_MS
        private val SEARCH_TARGETS = listOf(SsdpMessageParser.TARGET_ALL, SsdpMessageParser.TARGET_ROOT_DEVICE)
    }
}
