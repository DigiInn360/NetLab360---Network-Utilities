package com.digiinn360.netlab.app.ui.screens.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.digiinn360.netlab.app.data.AppPreferenceKeys
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** "Scan my network when LAN Scanner opens" is on by default and is stored when changed. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsLanAutoScanTest {
    private val prefsFlow = MutableStateFlow(emptyPreferences())
    private lateinit var viewModel: SettingsViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val dataStore =
            mockk<DataStore<Preferences>> {
                every { data } answers { prefsFlow }
                coEvery { updateData(any()) } coAnswers {
                    val transform = firstArg<suspend (Preferences) -> Preferences>()
                    transform(prefsFlow.value).also { prefsFlow.value = it }
                }
            }
        viewModel = SettingsViewModel(dataStore)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `on by default`() {
        assertTrue(viewModel.lanAutoScan.value)
    }

    @Test
    fun `turning it off is stored and shown`() {
        viewModel.setLanAutoScan(false)

        assertEquals(false, prefsFlow.value[AppPreferenceKeys.LAN_AUTO_SCAN])
        assertFalse(viewModel.lanAutoScan.value)
    }
}
