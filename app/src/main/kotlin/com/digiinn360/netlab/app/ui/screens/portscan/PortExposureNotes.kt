package com.digiinn360.netlab.app.ui.screens.portscan

import androidx.annotation.StringRes
import com.digiinn360.netlab.app.R

/**
 * Plain-language notes for open ports that commonly expose a risk (DigiInn360's security angle).
 * Pure so it can be unit tested; returns null for ports with nothing worth flagging.
 */
internal object PortExposureNotes {
    private val notes: Map<Int, Int> =
        mapOf(
            21 to R.string.ports_note_ftp,
            23 to R.string.ports_note_telnet,
            135 to R.string.ports_note_smb,
            139 to R.string.ports_note_smb,
            445 to R.string.ports_note_smb,
            1433 to R.string.ports_note_database,
            2375 to R.string.ports_note_docker,
            3306 to R.string.ports_note_database,
            3389 to R.string.ports_note_rdp,
            5432 to R.string.ports_note_database,
            5900 to R.string.ports_note_vnc,
            6379 to R.string.ports_note_nosql,
            9200 to R.string.ports_note_nosql,
            11211 to R.string.ports_note_nosql,
            27017 to R.string.ports_note_nosql,
        )

    @StringRes
    fun noteFor(port: Int): Int? = notes[port]

    /** How many of [openPorts] carry a note. */
    fun reviewCount(openPorts: List<Int>): Int = openPorts.count { it in notes }
}
