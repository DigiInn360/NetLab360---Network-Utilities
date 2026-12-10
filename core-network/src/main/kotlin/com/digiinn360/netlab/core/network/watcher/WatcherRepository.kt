package com.digiinn360.netlab.core.network.watcher

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Persistence boundary for the watch list. [update] must be atomic: the screen and the background
 * worker both record checks, and each write must see the other's.
 */
interface WatcherRepository {
    val targets: Flow<List<WatchTarget>>

    suspend fun update(transform: (List<WatchTarget>) -> List<WatchTarget>)
}

/** Process-local repository for tests and previews. Production persists to DataStore. */
class InMemoryWatcherRepository(
    initial: List<WatchTarget> = emptyList(),
) : WatcherRepository {
    private val state = MutableStateFlow(initial)
    private val mutex = Mutex()

    val current: StateFlow<List<WatchTarget>> get() = state

    override val targets: Flow<List<WatchTarget>> get() = state

    override suspend fun update(transform: (List<WatchTarget>) -> List<WatchTarget>) {
        mutex.withLock { state.value = transform(state.value) }
    }
}
