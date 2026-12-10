package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.upnp.UpnpCategory
import com.digiinn360.netlab.core.network.upnp.UpnpDevice
import com.digiinn360.netlab.core.network.upnp.UpnpLimits
import com.digiinn360.netlab.core.network.upnp.UpnpRepository
import com.digiinn360.netlab.core.network.upnp.UpnpUpdate
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class UpnpScanUseCaseTest {
    private val repository = mockk<UpnpRepository>()
    private val useCase = UpnpScanUseCase(repository)

    @Test
    fun `delegates to the repository with the default window`() =
        runTest {
            val device = UpnpDevice(id = "uuid:a", ipAddress = "192.168.1.2")
            every { repository.scan(UpnpLimits.DEFAULT_SCAN_WINDOW_MS) } returns
                flowOf(UpnpUpdate.DeviceUpdated(device, isNew = true), UpnpUpdate.ScanComplete(1))

            val updates = useCase().toList()

            assertEquals(2, updates.size)
            verify(exactly = 1) { repository.scan(UpnpLimits.DEFAULT_SCAN_WINDOW_MS) }
        }

    @Test
    fun `rejects windows outside the supported range without touching the repository`() {
        assertThrows(IllegalArgumentException::class.java) { useCase(UpnpLimits.MIN_SCAN_WINDOW_MS - 1) }
        assertThrows(IllegalArgumentException::class.java) { useCase(UpnpLimits.MAX_SCAN_WINDOW_MS + 1) }
        verify(exactly = 0) { repository.scan(any()) }
    }
}

class UpnpResultsTest {
    private fun device(
        id: String,
        category: UpnpCategory,
        name: String? = null,
        ip: String = "192.168.1.10",
        portMapping: Boolean = false,
    ) = UpnpDevice(
        id = id,
        ipAddress = ip,
        friendlyName = name,
        category = category,
        portMappingAvailable = portMapping,
    )

    @Test
    fun `merge replaces by id and appends new devices`() {
        val tv = device("tv", UpnpCategory.MEDIA_RENDERER, "TV")
        val renamed = tv.copy(friendlyName = "Living Room TV")
        val nas = device("nas", UpnpCategory.MEDIA_SERVER, "NAS")

        val merged = UpnpResults.merge(UpnpResults.merge(listOf(tv), renamed), nas)

        assertEquals(listOf(renamed, nas), merged)
    }

    @Test
    fun `summary groups in category order, sorts by name, and lists port-mapping routers`() {
        val router = device("r", UpnpCategory.ROUTER, "Gateway", ip = "192.168.1.1", portMapping = true)
        val tvB = device("b", UpnpCategory.MEDIA_RENDERER, "bedroom")
        val tvA = device("a", UpnpCategory.MEDIA_RENDERER, "Attic")
        val unknown = device("x", UpnpCategory.OTHER, ip = "192.168.1.99")

        val summary = UpnpResults.summarize(listOf(unknown, tvB, router, tvA))

        assertEquals(
            listOf(UpnpCategory.ROUTER, UpnpCategory.MEDIA_RENDERER, UpnpCategory.OTHER),
            summary.groups.map { it.category },
        )
        assertEquals(listOf("Attic", "bedroom"), summary.groups[1].devices.map { it.friendlyName })
        assertEquals(listOf(router), summary.portMappingRouters)
        assertEquals(4, summary.totalDevices)
    }

    @Test
    fun `display name falls back to model then address`() {
        assertEquals("192.168.1.10", UpnpResults.displayName(device("x", UpnpCategory.OTHER)))
        assertEquals(
            "XR-500",
            UpnpResults.displayName(device("x", UpnpCategory.OTHER).copy(modelName = "XR-500")),
        )
    }

    @Test
    fun `inside a group names sort first, then addresses numerically`() {
        val nine = device("9", UpnpCategory.MEDIA_SERVER, ip = "192.168.1.9")
        val ten = device("10", UpnpCategory.MEDIA_SERVER, ip = "192.168.1.10")
        val named = device("n", UpnpCategory.MEDIA_SERVER, "Zed NAS", ip = "192.168.1.200")

        val summary = UpnpResults.summarize(listOf(ten, nine, named))

        assertEquals(
            listOf("n", "9", "10"),
            summary.groups
                .single()
                .devices
                .map { it.id },
        )
    }

    @Test
    fun `routers that allow port mapping come first in their group`() {
        val quiet = device("a", UpnpCategory.ROUTER, "Alpha", ip = "192.168.1.1")
        val open = device("b", UpnpCategory.ROUTER, "Beta", ip = "192.168.1.2", portMapping = true)

        val summary = UpnpResults.summarize(listOf(quiet, open))

        assertEquals(
            listOf("b", "a"),
            summary.groups
                .single()
                .devices
                .map { it.id },
        )
    }

    @Test
    fun `a live summary keeps arrival order so rows do not jump`() {
        val first = device("1", UpnpCategory.OTHER, "Zulu", ip = "192.168.1.30")
        val second = device("2", UpnpCategory.OTHER, "Alpha", ip = "192.168.1.4")

        val live = UpnpResults.summarize(listOf(first, second), live = true)
        val final = UpnpResults.summarize(listOf(first, second))

        assertEquals(
            listOf("1", "2"),
            live.groups
                .single()
                .devices
                .map { it.id },
        )
        assertEquals(
            listOf("2", "1"),
            final.groups
                .single()
                .devices
                .map { it.id },
        )
    }

    @Test
    fun `address order puts IPv4 numerically before other addresses`() {
        val sorted = listOf("fe80::1", "10.0.0.10", "10.0.0.9", "1.2.3").sortedWith(UpnpResults.addressOrder)

        assertEquals(listOf("10.0.0.9", "10.0.0.10", "1.2.3", "fe80::1"), sorted)
    }
}
