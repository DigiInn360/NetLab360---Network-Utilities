package com.digiinn360.netlab.app.ui.screens.watcher

import androidx.lifecycle.SavedStateHandle
import com.digiinn360.netlab.app.data.InMemoryWatcherSettingsStore
import com.digiinn360.netlab.app.ui.navigation.HostTool
import com.digiinn360.netlab.app.ui.navigation.ToolDestination
import com.digiinn360.netlab.app.ui.navigation.ToolHost
import com.digiinn360.netlab.app.ui.navigation.ToolIntent
import com.digiinn360.netlab.app.ui.navigation.ToolIntentCodec
import com.digiinn360.netlab.app.ui.navigation.ToolSource
import com.digiinn360.netlab.app.watcher.WatcherWorkScheduler
import com.digiinn360.netlab.core.domain.WatchDraftProblem
import com.digiinn360.netlab.core.domain.WatchTargetDraft
import com.digiinn360.netlab.core.domain.WatcherUseCase
import com.digiinn360.netlab.core.network.watcher.InMemoryWatcherRepository
import com.digiinn360.netlab.core.network.watcher.WatchCheck
import com.digiinn360.netlab.core.network.watcher.WatchInterval
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatcherProbe
import com.digiinn360.netlab.core.network.watcher.WatcherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("WatcherViewModel")
class WatcherViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val now = 50_000_000L
    private val probeCalls = mutableListOf<String>()
    private val scheduled = mutableListOf<Boolean>()
    private val probe =
        WatcherProbe { target ->
            probeCalls += target.id
            WatchCheck(now, up = true, latencyMs = 12)
        }
    private val scheduler = WatcherWorkScheduler { scheduled += it }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun target(
        id: String,
        history: List<WatchCheck> = emptyList(),
        enabled: Boolean = true,
    ) = WatchTarget(
        id = id,
        name = "",
        host = "$id.example",
        method = WatchMethod.ICMP,
        interval = WatchInterval.FIVE_MINUTES,
        enabled = enabled,
        history = history,
    )

    private fun viewModel(
        repository: WatcherRepository,
        gateway: String? = null,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ) = WatcherViewModel(
        useCase = WatcherUseCase(repository, probe, nowMillis = { now }),
        settings = InMemoryWatcherSettingsStore(),
        scheduler = scheduler,
        gatewayLookup = { gateway },
        nowMillis = { now },
        ioDispatcher = dispatcher,
        savedStateHandle = savedStateHandle,
    )

    private fun watchIntent(host: String): String =
        ToolIntentCodec.encode(
            ToolIntent(ToolDestination.HostTarget(HostTool.WATCHER, ToolHost(host)), ToolSource.PING),
        )

    @Test
    fun `empty list shows the empty phase and keeps background work off`() {
        val vm = viewModel(InMemoryWatcherRepository(), gateway = "192.168.1.1")
        assertEquals(WatcherPhase.EMPTY, vm.uiState.value.phase)
        assertEquals("192.168.1.1", vm.gateway.value)
        assertEquals(listOf(false), scheduled)
    }

    @Test
    fun `targets show the list with a summary and schedule background work`() {
        val repo =
            InMemoryWatcherRepository(
                listOf(
                    target("up", listOf(WatchCheck(now - 1_000, up = true))),
                    target("down", listOf(WatchCheck(now - 1_000, up = false))),
                    target("paused", enabled = false),
                ),
            )
        val vm = viewModel(repo)
        val state = vm.uiState.value
        assertEquals(WatcherPhase.LIST, state.phase)
        assertEquals(1, state.summary.up)
        assertEquals(1, state.summary.down)
        assertEquals(1, state.summary.paused)
        assertTrue(state.backgroundActive)
        assertEquals(listOf(true), scheduled)
    }

    @Test
    fun `disabling the last target cancels background work`() {
        val repo = InMemoryWatcherRepository(listOf(target("a")))
        val vm = viewModel(repo)
        vm.setEnabled("a", false)
        assertEquals(listOf(true, false), scheduled)
        assertFalse(vm.uiState.value.backgroundActive)
    }

    @Test
    fun `tick checks only due targets`() {
        val repo =
            InMemoryWatcherRepository(
                listOf(
                    target("fresh", listOf(WatchCheck(now - 1_000, up = true))),
                    target("due", listOf(WatchCheck(now - 600_000, up = true))),
                ),
            )
        val vm = viewModel(repo)
        vm.tick()
        assertEquals(listOf("due"), probeCalls)
        assertEquals(
            2,
            repo.current.value
                .first { it.id == "due" }
                .history.size,
        )
        assertTrue(
            vm.uiState.value.checking
                .isEmpty(),
        )
    }

    @Test
    fun `check all checks every enabled target and check now works when paused`() {
        val repo = InMemoryWatcherRepository(listOf(target("a"), target("b"), target("p", enabled = false)))
        val vm = viewModel(repo)
        vm.checkAllNow()
        assertEquals(listOf("a", "b"), probeCalls)
        vm.checkNow("p")
        assertEquals(listOf("a", "b", "p"), probeCalls)
        vm.checkNow("missing")
        assertEquals(3, probeCalls.size)
    }

    @Test
    fun `saving a valid form stores the target and checks it`() {
        val repo = InMemoryWatcherRepository()
        val vm = viewModel(repo)
        vm.formController.openAdd(WatchTargetDraft(name = "Router", host = "192.168.1.1"))
        vm.saveForm()
        assertNull(vm.formController.form.value)
        val saved = repo.current.value.single()
        assertTrue(saved.id.isNotBlank())
        assertEquals("Router", saved.name)
        assertEquals(listOf(saved.id), probeCalls)
        assertEquals(1, saved.history.size)
        assertEquals(WatcherNotice.ADDED_CHECKING, vm.notice.value)
        vm.consumeNotice()
        assertNull(vm.notice.value)
    }

    @Test
    fun `saving an edit re-checks it and confirms`() {
        val repo = InMemoryWatcherRepository(listOf(target("a", listOf(WatchCheck(now - 1_000, up = true)))))
        val vm = viewModel(repo)
        vm.formController.openEdit(repo.current.value.single())
        vm.formController.update { it.copy(name = "Renamed") }
        vm.saveForm()
        assertEquals(listOf("a"), probeCalls)
        assertEquals(WatcherNotice.SAVED_CHECKING, vm.notice.value)
    }

    @Test
    fun `a watch handoff opens the add form once with the host filled in`() {
        val handle = SavedStateHandle(mapOf("intent" to watchIntent("192.168.1.10")))
        val vm = viewModel(InMemoryWatcherRepository(), savedStateHandle = handle)
        val form = vm.formController.form.value
        assertNotNull(form)
        assertNull(form!!.editingId)
        assertEquals("192.168.1.10", form.draft.host)

        vm.formController.dismiss()
        // Recreated with the same route argument: the form must not reopen.
        val again = viewModel(InMemoryWatcherRepository(), savedStateHandle = handle)
        assertNull(again.formController.form.value)
    }

    @Test
    fun `an intent for another tool does not open the form`() {
        val other =
            ToolIntentCodec.encode(
                ToolIntent(ToolDestination.HostTarget(HostTool.PING, ToolHost("example.com"))),
            )
        val vm = viewModel(InMemoryWatcherRepository(), savedStateHandle = SavedStateHandle(mapOf("intent" to other)))
        assertNull(vm.formController.form.value)
        val junk = viewModel(InMemoryWatcherRepository(), savedStateHandle = SavedStateHandle(mapOf("intent" to "junk")))
        assertNull(junk.formController.form.value)
    }

    @Test
    fun `alerts can be muted per target and the battery note dismissed`() {
        val repo = InMemoryWatcherRepository(listOf(target("a")))
        val vm = viewModel(repo)
        vm.setAlertsEnabled("a", false)
        assertFalse(
            repo.current.value
                .single()
                .alertsEnabled,
        )
        assertTrue(
            repo.current.value
                .single()
                .enabled,
        )
        assertFalse(vm.uiState.value.batteryNoteDismissed)
        vm.dismissBatteryNote()
        assertTrue(vm.uiState.value.batteryNoteDismissed)
    }

    @Test
    fun `presets fill name, method and address`() {
        val form = WatcherFormController(newId = { "x" })
        form.openAdd()
        form.applyPreset(WatcherPresets.GOOGLE_WEB, "google.com")
        val draft = form.form.value!!.draft
        assertEquals("google.com", draft.name)
        assertEquals(WatchMethod.HTTP, draft.method)
        assertEquals("https://www.google.com", draft.url)
        val saved = form.submit()
        assertNotNull(saved)
        assertEquals("www.google.com", saved!!.host)
        assertEquals(WatchInterval.FIFTEEN_MINUTES, saved.interval)
    }

    @Test
    fun `saving an invalid form keeps it open and shows problems`() {
        val repo = InMemoryWatcherRepository()
        val vm = viewModel(repo)
        vm.formController.openAdd()
        assertNull(
            vm.formController.form.value!!
                .visibleProblem(WatchDraftProblem.HOST_BLANK),
        )
        vm.saveForm()
        val form = vm.formController.form.value
        assertNotNull(form)
        assertTrue(form!!.submitted)
        assertEquals(WatchDraftProblem.HOST_BLANK, form.visibleProblem(WatchDraftProblem.HOST_BLANK))
        assertTrue(repo.current.value.isEmpty())
    }

    @Test
    fun `editing keeps the id and delete removes the target`() {
        val repo = InMemoryWatcherRepository(listOf(target("a", listOf(WatchCheck(now - 1_000, up = true)))))
        val vm = viewModel(repo)
        vm.formController.openEdit(repo.current.value.single())
        vm.formController.update { it.copy(name = "Renamed", enabled = false) }
        vm.saveForm()
        val edited = repo.current.value.single()
        assertEquals("a", edited.id)
        assertEquals("Renamed", edited.name)
        assertEquals(1, edited.history.size)
        assertTrue(probeCalls.isEmpty())

        vm.deleteTarget("a")
        assertTrue(repo.current.value.isEmpty())
        assertEquals(WatcherPhase.EMPTY, vm.uiState.value.phase)
    }

    @Test
    fun `a failing store shows the error phase and retry recovers`() {
        var fail = true
        val backing = InMemoryWatcherRepository(listOf(target("a")))
        val repo =
            object : WatcherRepository {
                override val targets: Flow<List<WatchTarget>> =
                    flow {
                        if (fail) throw IOException("disk")
                        backing.targets.collect { emit(it) }
                    }

                override suspend fun update(transform: (List<WatchTarget>) -> List<WatchTarget>) {
                    backing.update(transform)
                }
            }
        val vm = viewModel(repo)
        assertEquals(WatcherPhase.ERROR, vm.uiState.value.phase)
        fail = false
        vm.retryLoad()
        assertEquals(WatcherPhase.LIST, vm.uiState.value.phase)
    }

    @Test
    fun `dismissing the alerts prompt is remembered`() {
        val vm = viewModel(InMemoryWatcherRepository(listOf(target("a"))))
        assertFalse(vm.uiState.value.alertsPromptDismissed)
        vm.dismissAlertsPrompt()
        assertTrue(vm.uiState.value.alertsPromptDismissed)
    }

    @Test
    fun `screen visibility starts and stops the live loop`() {
        val repo = InMemoryWatcherRepository(listOf(target("a")))
        val vm = viewModel(repo)
        vm.onScreenVisible(true)
        assertEquals(listOf("a"), probeCalls)
        vm.onScreenVisible(true)
        assertEquals(1, probeCalls.size)
        vm.onScreenVisible(false)
    }

    @Test
    fun `switching method carries the host into the url and back`() {
        val form = WatcherFormController(newId = { "x" })
        form.openAdd(WatchTargetDraft(host = "example.com"))
        form.setMethod(WatchMethod.HTTP)
        assertEquals(
            "example.com",
            form.form.value!!
                .draft.url,
        )
        form.update { it.copy(host = "") }
        form.setMethod(WatchMethod.TCP)
        assertEquals(
            "example.com",
            form.form.value!!
                .draft.host,
        )
        form.dismiss()
        assertNull(form.form.value)
        assertNull(form.submit())
    }

    @Test
    fun `typed but invalid values show their problem before submitting`() {
        val state = WatcherFormState(editingId = null, draft = WatchTargetDraft(host = "bad host"))
        assertEquals(WatchDraftProblem.HOST_INVALID, state.visibleProblem(WatchDraftProblem.HOST_INVALID))
        assertNull(state.visibleProblem(WatchDraftProblem.PORT_INVALID))
        assertFalse(state.canSave)
    }
}
