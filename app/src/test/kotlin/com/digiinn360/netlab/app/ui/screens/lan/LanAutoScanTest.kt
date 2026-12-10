package com.digiinn360.netlab.app.ui.screens.lan

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LanAutoScanTest {
    private val eligible =
        LanAutoScanConditions(
            settingEnabled = true,
            formRestored = false,
            userEditedSubnet = false,
            subnetFromNetwork = true,
            onLocalLan = true,
            vpnActive = false,
            permissionAllowed = true,
            idle = true,
            fitsScanLimit = true,
        )

    @Test
    fun `own wifi or ethernet network with everything allowed starts`() {
        assertTrue(shouldAutoStartLanScan(eligible))
    }

    @Test
    fun `setting turned off does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(settingEnabled = false)))
    }

    @Test
    fun `restored form does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(formRestored = true)))
    }

    @Test
    fun `user typed subnet does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(userEditedSubnet = true)))
    }

    @Test
    fun `fallback subnet does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(subnetFromNetwork = false)))
    }

    @Test
    fun `mobile data or unknown link does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(onLocalLan = false)))
    }

    @Test
    fun `active vpn does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(vpnActive = true)))
    }

    @Test
    fun `denied local network permission does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(permissionAllowed = false)))
    }

    @Test
    fun `something already on screen does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(idle = false)))
    }

    @Test
    fun `network too large for the scan limit does not start`() {
        assertFalse(shouldAutoStartLanScan(eligible.copy(fitsScanLimit = false)))
    }
}
