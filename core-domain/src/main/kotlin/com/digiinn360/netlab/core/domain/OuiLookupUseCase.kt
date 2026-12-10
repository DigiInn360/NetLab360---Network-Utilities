package com.digiinn360.netlab.core.domain

import com.digiinn360.netlab.core.network.oui.MacInputParser
import com.digiinn360.netlab.core.network.oui.MacLookupDedupe
import com.digiinn360.netlab.core.network.oui.MacLookupEngine
import com.digiinn360.netlab.core.network.oui.MacLookupEntry
import com.digiinn360.netlab.core.network.oui.OuiRegistry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Result of one MAC Lookup. [truncated] is true when the paste held more entries than were analysed.
 * [entries] holds one entry per distinct address, with [MacLookupEntry.Address.occurrences] counting its pastes.
 */
data class OuiLookupReport(
    val entries: List<MacLookupEntry>,
    val truncated: Boolean,
)

/**
 * Analyses every entry in pasted text against the bundled OUI registry. The first registry read
 * loads the whole table, so the work runs off the main thread.
 */
class OuiLookupUseCase(
    registry: OuiRegistry,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : UseCase<String, OuiLookupReport> {
    private val engine = MacLookupEngine(registry)

    override suspend fun invoke(params: String): OuiLookupReport =
        withContext(dispatcher) {
            val pieces = MacInputParser.splitEntries(params)
            OuiLookupReport(
                // One card per address: the same MAC in several notations is merged and counted.
                entries = MacLookupDedupe.collapse(pieces.take(MAX_ENTRIES).map(engine::lookup)),
                truncated = pieces.size > MAX_ENTRIES,
            )
        }

    companion object {
        /** Keeps a huge paste from building an unbounded result list. */
        const val MAX_ENTRIES = 100
    }
}
