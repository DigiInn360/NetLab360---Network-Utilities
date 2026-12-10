package com.digiinn360.netlab.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.digiinn360.netlab.core.network.watcher.WatchMethod
import com.digiinn360.netlab.core.network.watcher.WatchTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("WatcherDataStore")
class WatcherDataStoreTest {
    @TempDir
    lateinit var tempDir: File

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var testScope: TestScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var store: WatcherDataStore

    private val target = WatchTarget(id = "a", name = "", host = "example.com", method = WatchMethod.ICMP)

    @BeforeEach
    fun setUp() {
        testScope = TestScope(testDispatcher + Job())
        dataStore =
            PreferenceDataStoreFactory.create(
                scope = testScope,
                produceFile = { File(tempDir, "watcher_test.preferences_pb") },
            )
        store = WatcherDataStore(dataStore)
    }

    @AfterEach
    fun tearDown() {
        testScope.cancel()
    }

    @Test
    fun `targets round trip and an empty list removes the value`() =
        testScope.runTest {
            store.update { listOf(target) }
            assertEquals(listOf(target), store.targets.first())
            store.update { emptyList() }
            assertTrue(store.targets.first().isEmpty())
            assertEquals(null, dataStore.data.first()[WatcherPreferenceKeys.TARGETS])
        }

    @Test
    fun `a damaged stored list is an error and is never overwritten`() =
        testScope.runTest {
            dataStore.edit { it[WatcherPreferenceKeys.TARGETS] = "{not json" }

            val readFailure = runCatching { store.targets.first() }.exceptionOrNull()
            assertTrue(readFailure is IOException, "read should fail with IOException, got $readFailure")
            var transformed = false
            val failure =
                runCatching {
                    store.update {
                        transformed = true
                        listOf(target)
                    }
                }.exceptionOrNull()

            assertTrue(failure is IOException, "update should fail with IOException, got $failure")
            assertEquals(false, transformed)
            assertEquals("{not json", dataStore.data.first()[WatcherPreferenceKeys.TARGETS])
        }

    @Test
    fun `decoding treats only a non-blank unreadable value as damaged`() {
        assertTrue(decodeStoredWatchList(null).isEmpty())
        assertTrue(decodeStoredWatchList("").isEmpty())
        assertThrows(IOException::class.java) { decodeStoredWatchList("""{"v":1,"targets":[]}""") }
    }
}
