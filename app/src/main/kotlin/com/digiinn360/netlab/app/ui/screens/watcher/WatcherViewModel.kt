package com.digiinn360.netlab.app.ui.screens.watcher

import android.annotation.SuppressLint
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.data.WatcherSettingsStore
import com.digiinn360.netlab.app.platform.LinkInfoProvider
import com.digiinn360.netlab.app.watcher.WatcherWorkScheduler
import com.digiinn360.netlab.core.domain.WatcherUseCase
import com.digiinn360.netlab.core.network.watcher.WatchSummary
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import com.digiinn360.netlab.core.network.watcher.WatcherMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException
import javax.inject.Inject

/** Which top-level view the screen shows. */
enum class WatcherPhase { LOADING, EMPTY, LIST, ERROR }

/** Short confirmation after the form is saved. */
enum class WatcherNotice {
    /** A new target was added and its first check started. */
    ADDED_CHECKING,

    /** An edited target was saved and re-checked. */
    SAVED_CHECKING,

    /** A target was saved switched off, so nothing is checked. */
    SAVED,
}

data class WatcherUiState(
    val phase: WatcherPhase = WatcherPhase.LOADING,
    val targets: List<WatchTarget> = emptyList(),
    /** Ids of targets with a check in flight. */
    val checking: Set<String> = emptySet(),
    /** Clock reading for "checked 2 min ago" labels; refreshed on every live tick. */
    val nowMillis: Long = 0L,
    val summary: WatchSummary = WatchSummary(up = 0, down = 0, unknown = 0, paused = 0),
    val lastBackgroundRunMillis: Long? = null,
    val alertsPromptDismissed: Boolean = false,
    val batteryNoteDismissed: Boolean = false,
) {
    /** The background job runs while at least one target is switched on. */
    val backgroundActive: Boolean get() = targets.any { it.enabled }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WatcherViewModel internal constructor(
    private val useCase: WatcherUseCase,
    private val settings: WatcherSettingsStore,
    private val scheduler: WatcherWorkScheduler,
    private val gatewayLookup: () -> String?,
    private val nowMillis: () -> Long,
    private val ioDispatcher: CoroutineDispatcher,
    // Hilt passes the navigation-backed handle; the empty default serves direct unit tests.
    @param:SuppressLint("VisibleForTests")
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    @Inject
    constructor(
        useCase: WatcherUseCase,
        settings: WatcherSettingsStore,
        scheduler: WatcherWorkScheduler,
        linkInfoProvider: LinkInfoProvider,
        savedStateHandle: SavedStateHandle,
    ) : this(
        useCase = useCase,
        settings = settings,
        scheduler = scheduler,
        gatewayLookup = { linkInfoProvider.getLinkInfo()?.gatewayIp },
        nowMillis = System::currentTimeMillis,
        ioDispatcher = Dispatchers.IO,
        savedStateHandle = savedStateHandle,
    )

    private data class WatcherSettingsSnapshot(
        val lastRun: Long?,
        val alertsPromptDismissed: Boolean,
        val batteryNoteDismissed: Boolean,
    )

    /** The add/edit form. The screen reads [WatcherFormController.form] and edits through it. */
    val formController = WatcherFormController()

    private sealed interface TargetsLoad {
        data object Loading : TargetsLoad

        data class Loaded(
            val targets: List<WatchTarget>,
        ) : TargetsLoad

        data object Failed : TargetsLoad
    }

    private val reload = MutableStateFlow(0)
    private val checking = MutableStateFlow<Set<String>>(emptySet())
    private val clock = MutableStateFlow(nowMillis())
    private val checkPermits = Semaphore(MAX_PARALLEL_CHECKS)
    private var liveJob: Job? = null
    private val noticeState = MutableStateFlow<WatcherNotice?>(null)

    /** Confirmation to show after a save; the screen calls [consumeNotice] once it has shown it. */
    val notice: StateFlow<WatcherNotice?> = noticeState.asStateFlow()

    private val settingsSnapshot: Flow<WatcherSettingsSnapshot> =
        combine(
            settings.lastBackgroundRunMillis.catch { emit(null) },
            settings.alertsPromptDismissed.catch { emit(false) },
            settings.batteryNoteDismissed.catch { emit(false) },
        ) { lastRun, alertsDismissed, batteryDismissed ->
            WatcherSettingsSnapshot(lastRun, alertsDismissed, batteryDismissed)
        }

    private val targetsLoad: Flow<TargetsLoad> =
        reload.flatMapLatest {
            useCase.targets
                .map<List<WatchTarget>, TargetsLoad> { TargetsLoad.Loaded(it) }
                .onStart { emit(TargetsLoad.Loading) }
                .catch { emit(TargetsLoad.Failed) }
        }

    val uiState: StateFlow<WatcherUiState> =
        combine(
            targetsLoad,
            checking,
            clock,
            settingsSnapshot,
        ) { load, checkingIds, now, prefs ->
            val targets = (load as? TargetsLoad.Loaded)?.targets.orEmpty()
            WatcherUiState(
                phase =
                    when (load) {
                        TargetsLoad.Loading -> WatcherPhase.LOADING
                        TargetsLoad.Failed -> WatcherPhase.ERROR
                        is TargetsLoad.Loaded -> if (targets.isEmpty()) WatcherPhase.EMPTY else WatcherPhase.LIST
                    },
                targets = targets,
                checking = checkingIds,
                nowMillis = now,
                summary = WatcherMath.summary(targets),
                lastBackgroundRunMillis = prefs.lastRun,
                alertsPromptDismissed = prefs.alertsPromptDismissed,
                batteryNoteDismissed = prefs.batteryNoteDismissed,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, WatcherUiState(nowMillis = clock.value))

    /** The default gateway, offered as the "Add your router" quick target. Null when unknown. */
    val gateway: StateFlow<String?> =
        flow { emit(runCatching { gatewayLookup() }.getOrNull()) }
            .flowOn(ioDispatcher)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        openHandoffForm()
        // Schedule the background job when the first target is switched on; cancel it with the last.
        viewModelScope.launch {
            useCase.targets
                .map { list -> list.any { it.enabled } }
                .distinctUntilChanged()
                .catch { /* The load error is shown by uiState; scheduling waits for a good read. */ }
                .collect { anyEnabled -> scheduler.sync(anyEnabled) }
        }
    }

    /**
     * Live checks run only while the screen is visible: due targets are checked on their own
     * intervals, polled every [TICK_MILLIS]. In the background the worker takes over.
     */
    fun onScreenVisible(visible: Boolean) {
        if (!visible) {
            liveJob?.cancel()
            liveJob = null
            return
        }
        if (liveJob?.isActive == true) return
        liveJob =
            viewModelScope.launch {
                while (isActive) {
                    tick()
                    delay(TICK_MILLIS)
                }
            }
    }

    /** One live pass: refresh the clock and start checks for every due target. */
    internal fun tick() {
        val now = nowMillis()
        clock.value = now
        val state = uiState.value
        if (state.phase != WatcherPhase.LIST) return
        WatcherMath.dueTargets(state.targets, now).forEach(::launchCheck)
    }

    /** "Check all now": every switched-on target, whatever its interval. */
    fun checkAllNow() {
        uiState.value.targets
            .filter { it.enabled }
            .forEach(::launchCheck)
    }

    /** "Check now" in the detail sheet; works for paused targets too. */
    fun checkNow(id: String) {
        uiState.value.targets
            .firstOrNull { it.id == id }
            ?.let(::launchCheck)
    }

    /**
     * A "Watch this" handoff opens the add form pre-filled, once: the route argument survives
     * recreation, so consumption is remembered in the saved state.
     */
    private fun openHandoffForm() {
        if (savedStateHandle.get<Boolean>(HANDOFF_CONSUMED_KEY) == true) return
        savedStateHandle[HANDOFF_CONSUMED_KEY] = true
        watcherHandoffDraft(savedStateHandle.get<String>(INTENT_ARGUMENT))?.let(formController::openAdd)
    }

    /**
     * Saves the open form when it is valid, then checks the target straight away and confirms
     * with a short notice, so the user is not left wondering when the first result arrives.
     */
    fun saveForm() {
        val adding = formController.form.value?.editingId == null
        val target = formController.submit() ?: return
        viewModelScope.launch {
            try {
                useCase.save(target)
            } catch (_: IOException) {
                // The list flow reports storage failures; nothing to check if the save did not land.
                return@launch
            }
            noticeState.value =
                when {
                    !target.enabled -> WatcherNotice.SAVED
                    adding -> WatcherNotice.ADDED_CHECKING
                    else -> WatcherNotice.SAVED_CHECKING
                }
            if (target.enabled) launchCheck(target)
        }
    }

    fun consumeNotice() {
        noticeState.value = null
    }

    fun deleteTarget(id: String) {
        viewModelScope.launch { runStorageAction { useCase.delete(id) } }
    }

    fun setEnabled(
        id: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch { runStorageAction { useCase.setEnabled(id, enabled) } }
    }

    fun setAlertsEnabled(
        id: String,
        enabled: Boolean,
    ) {
        viewModelScope.launch { runStorageAction { useCase.setAlertsEnabled(id, enabled) } }
    }

    fun dismissBatteryNote() {
        viewModelScope.launch { runStorageAction { settings.setBatteryNoteDismissed(true) } }
    }

    fun retryLoad() {
        reload.update { it + 1 }
    }

    fun dismissAlertsPrompt() {
        viewModelScope.launch { runStorageAction { settings.setAlertsPromptDismissed(true) } }
    }

    private fun launchCheck(target: WatchTarget) {
        // All callers run on the main thread, so this read-then-add cannot race.
        if (target.id in checking.value) return
        checking.update { it + target.id }
        viewModelScope.launch(ioDispatcher) {
            try {
                checkPermits.withPermit { runStorageAction { useCase.check(target) } }
            } finally {
                checking.update { it - target.id }
                clock.value = nowMillis()
            }
        }
    }

    /** Storage failures surface through the list flow's error state, so a single write just stops. */
    private suspend fun runStorageAction(action: suspend () -> Unit) {
        try {
            action()
        } catch (_: IOException) {
            // Reported by uiState's ERROR phase on the next read.
        }
    }

    override fun onCleared() {
        liveJob?.cancel()
        super.onCleared()
    }

    companion object {
        /** How often the live loop looks for due targets and refreshes relative times. */
        const val TICK_MILLIS = 5_000L
        private const val MAX_PARALLEL_CHECKS = 4
        private const val INTENT_ARGUMENT = "intent"
        private const val HANDOFF_CONSUMED_KEY = "watcher_handoff_consumed"
    }
}
