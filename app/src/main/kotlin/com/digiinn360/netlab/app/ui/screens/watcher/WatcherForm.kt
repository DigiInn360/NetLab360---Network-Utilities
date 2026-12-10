package com.digiinn360.netlab.app.ui.screens.watcher

import com.digiinn360.netlab.core.domain.WatchDraftProblem
import com.digiinn360.netlab.core.domain.WatchDraftValidator
import com.digiinn360.netlab.core.domain.WatchTargetDraft
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * The open add/edit form. [editingId] is null when adding. Problems are shown for a field once it
 * has text, and for every field after the first save attempt ([submitted]), so an empty form does
 * not open covered in red.
 */
data class WatcherFormState(
    val editingId: String?,
    val draft: WatchTargetDraft,
    val submitted: Boolean = false,
) {
    val problems: Set<WatchDraftProblem> get() = WatchDraftValidator.problems(draft)

    val canSave: Boolean get() = problems.isEmpty()

    /** The problem to show under a field, or null. */
    fun visibleProblem(problem: WatchDraftProblem): WatchDraftProblem? {
        if (problem !in problems) return null
        val typed =
            when (problem) {
                WatchDraftProblem.HOST_BLANK, WatchDraftProblem.URL_BLANK -> false
                WatchDraftProblem.HOST_INVALID -> draft.host.isNotBlank()
                WatchDraftProblem.URL_INVALID -> draft.url.isNotBlank()
                WatchDraftProblem.PORT_INVALID, WatchDraftProblem.STATUS_RANGE_INVALID -> true
            }
        return if (submitted || typed) problem else null
    }
}

/** Pure form controller owned by [WatcherViewModel]; no coroutines, so it is trivially testable. */
class WatcherFormController(
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val state = MutableStateFlow<WatcherFormState?>(null)
    val form: StateFlow<WatcherFormState?> = state.asStateFlow()

    fun openAdd(prefill: WatchTargetDraft = WatchTargetDraft()) {
        state.value = WatcherFormState(editingId = null, draft = prefill)
    }

    fun openEdit(target: WatchTarget) {
        state.value = WatcherFormState(editingId = target.id, draft = WatchDraftValidator.fromTarget(target))
    }

    fun update(transform: (WatchTargetDraft) -> WatchTargetDraft) {
        state.update { current -> current?.copy(draft = transform(current.draft)) }
    }

    /** Fills name, method and address from [preset]; [name] is the preset's resolved label. */
    fun applyPreset(
        preset: WatcherPreset,
        name: String,
    ) {
        update { draft -> preset.applyTo(draft, name) }
    }

    /** Switching method carries the host into the URL field and back, so nothing is retyped. */
    fun setMethod(method: WatchMethod) {
        update { draft ->
            when {
                method == WatchMethod.HTTP && draft.url.isBlank() && draft.host.isNotBlank() -> {
                    draft.copy(method = method, url = draft.host.trim())
                }

                method != WatchMethod.HTTP && draft.host.isBlank() && draft.url.isNotBlank() -> {
                    val url = WatchDraftValidator.normalizeUrl(draft.url)
                    val host = url?.let(WatchDraftValidator::urlHost).orEmpty()
                    draft.copy(method = method, host = host)
                }

                else -> {
                    draft.copy(method = method)
                }
            }
        }
    }

    /**
     * Validates and closes the form, returning the target to save, or marks the form submitted
     * (showing every problem) and returns null.
     */
    fun submit(): WatchTarget? {
        val current = state.value ?: return null
        val target = WatchDraftValidator.toTarget(current.draft, current.editingId ?: newId())
        if (target == null) {
            state.value = current.copy(submitted = true)
            return null
        }
        state.value = null
        return target
    }

    fun dismiss() {
        state.value = null
    }
}
