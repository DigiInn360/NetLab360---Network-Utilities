package com.digiinn360.netlab.app.ui.screens.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digiinn360.netlab.app.data.AppPreferenceDefaults
import com.digiinn360.netlab.app.data.AppPreferenceKeys
import com.digiinn360.netlab.app.ui.screens.wifi.WifiScanViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val dataStore: DataStore<Preferences>,
    ) : ViewModel() {
        val themeOverride: StateFlow<String> =
            dataStore.data
                .map { it[AppPreferenceKeys.THEME_OVERRIDE] ?: "SYSTEM" }
                .stateIn(viewModelScope, SharingStarted.Eagerly, "SYSTEM")

        val dynamicColor: StateFlow<Boolean> =
            dataStore.data
                .map { it[AppPreferenceKeys.DYNAMIC_COLOR] ?: false }
                .stateIn(viewModelScope, SharingStarted.Eagerly, true)

        val defaultPingCount: StateFlow<Int> =
            dataStore.data
                .map { it[AppPreferenceKeys.DEFAULT_PING_COUNT] ?: 10 }
                .stateIn(viewModelScope, SharingStarted.Eagerly, 10)

        val defaultTimeoutMs: StateFlow<Int> =
            dataStore.data
                .map { it[AppPreferenceKeys.DEFAULT_TIMEOUT_MS] ?: 2000 }
                .stateIn(viewModelScope, SharingStarted.Eagerly, 2000)

        val defaultConcurrency: StateFlow<Int> =
            dataStore.data
                .map { (it[AppPreferenceKeys.DEFAULT_CONCURRENCY] ?: 50).coerceIn(1, 500) }
                .stateIn(viewModelScope, SharingStarted.Eagerly, 50)

        val wifiRefreshIntervalMs: StateFlow<Long?> =
            dataStore.data
                .map { preferences ->
                    when (val stored = preferences[AppPreferenceKeys.WIFI_REFRESH_INTERVAL_MS]) {
                        null -> WifiScanViewModel.DEFAULT_REFRESH_INTERVAL_MS
                        WifiScanViewModel.DISABLED_REFRESH_INTERVAL_MS -> null
                        in WifiScanViewModel.REFRESH_INTERVAL_OPTIONS -> stored
                        else -> WifiScanViewModel.DEFAULT_REFRESH_INTERVAL_MS
                    }
                }.stateIn(viewModelScope, SharingStarted.Eagerly, WifiScanViewModel.DEFAULT_REFRESH_INTERVAL_MS)

        /** "Scan my network when LAN Scanner opens"; on unless the user turned it off. */
        val lanAutoScan: StateFlow<Boolean> =
            dataStore.data
                .map { it[AppPreferenceKeys.LAN_AUTO_SCAN] ?: AppPreferenceDefaults.LAN_AUTO_SCAN }
                .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferenceDefaults.LAN_AUTO_SCAN)

        fun setLanAutoScan(enabled: Boolean) {
            viewModelScope.launch {
                dataStore.edit { it[AppPreferenceKeys.LAN_AUTO_SCAN] = enabled }
            }
        }

        fun setThemeOverride(value: String) {
            viewModelScope.launch {
                dataStore.edit { it[AppPreferenceKeys.THEME_OVERRIDE] = value }
            }
        }

        fun setDynamicColor(enabled: Boolean) {
            viewModelScope.launch {
                dataStore.edit { it[AppPreferenceKeys.DYNAMIC_COLOR] = enabled }
            }
        }

        fun setDefaultPingCount(value: Int) {
            viewModelScope.launch {
                dataStore.edit { it[AppPreferenceKeys.DEFAULT_PING_COUNT] = SettingSteps.PING_COUNT.nearest(value) }
            }
        }

        fun setDefaultTimeoutMs(value: Int) {
            viewModelScope.launch {
                dataStore.edit { it[AppPreferenceKeys.DEFAULT_TIMEOUT_MS] = SettingSteps.TIMEOUT_MS.nearest(value) }
            }
        }

        fun setDefaultConcurrency(value: Int) {
            viewModelScope.launch {
                dataStore.edit { it[AppPreferenceKeys.DEFAULT_CONCURRENCY] = SettingSteps.CONCURRENCY.nearest(value) }
            }
        }

        fun setWifiRefreshInterval(intervalMs: Long?) {
            viewModelScope.launch {
                dataStore.edit { preferences ->
                    preferences[AppPreferenceKeys.WIFI_REFRESH_INTERVAL_MS] =
                        intervalMs ?: WifiScanViewModel.DISABLED_REFRESH_INTERVAL_MS
                }
            }
        }

        fun resetOnboarding() {
            viewModelScope.launch {
                dataStore.edit { it[AppPreferenceKeys.ONBOARDING_COMPLETED] = false }
            }
        }

        fun clearAllRecentHosts() {
            viewModelScope.launch {
                dataStore.edit { prefs ->
                    AppPreferenceKeys.ALL_RECENT_HOST_KEYS.forEach { prefs.remove(it) }
                }
            }
        }
    }
