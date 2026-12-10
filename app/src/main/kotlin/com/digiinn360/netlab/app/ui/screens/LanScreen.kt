package com.digiinn360.netlab.app.ui.screens

import androidx.compose.runtime.Composable
import com.digiinn360.netlab.app.ui.screens.lan.LanScreen as LanScanScreen

/**
 * Top-level navigation target for the LAN Scanner.
 * Delegates to the full [LanScanScreen] implementation.
 */
@Composable
fun LanScreen(onNavigate: (String) -> Unit = {}) {
    LanScanScreen(onNavigate = onNavigate)
}
