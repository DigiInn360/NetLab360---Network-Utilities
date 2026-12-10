package com.digiinn360.netlab.app.ui.screens.ping

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.data.ToolSessionMemory
import com.digiinn360.netlab.core.network.HostValidator
import com.digiinn360.netlab.core.network.ping.PingEngineKind
import com.digiinn360.netlab.core.network.ping.PingHttpTarget
import com.digiinn360.netlab.core.network.ping.PingMethod
import kotlinx.coroutines.flow.MutableStateFlow

// SavedStateHandle keys for the probe method and TCP port; they survive process death and rotation.
internal const val METHOD_KEY = "pingMethod"
internal const val PORT_KEY = "pingPortText"

/** [ToolSessionMemory] slot for the method and port when the tool is left. */
internal const val METHOD_SESSION_KEY = "pingMethodSettings"

/** Longest port text the field accepts ("65535"). */
internal const val PING_PORT_MAX_DIGITS = 5

/** Method and port kept when the tool is left. [portText] is kept as typed, so an edit in progress survives. */
internal data class PingMethodSnapshot(
    val method: PingMethod,
    val portText: String,
)

/**
 * The Ping probe method (ICMP, TCP, HTTP) and the TCP port. Restored like the sliders: the
 * SavedStateHandle (rotation, process death) wins over the values kept when the tool was left.
 */
internal class PingMethodSettings(
    private val savedStateHandle: SavedStateHandle,
    memory: ToolSessionMemory,
) {
    private val restored: PingMethodSnapshot? = memory.get<PingMethodSnapshot>(METHOD_SESSION_KEY)

    val method =
        MutableStateFlow(
            savedStateHandle.get<String>(METHOD_KEY)?.let(::pingMethodOrNull)
                ?: restored?.method
                ?: PingMethod.ICMP,
        )

    val portText =
        MutableStateFlow(
            savedStateHandle.get<String>(PORT_KEY)
                ?: restored?.portText
                ?: PingMethod.DEFAULT_TCP_PORT.toString(),
        )

    fun setMethod(value: PingMethod) {
        method.value = value
        savedStateHandle[METHOD_KEY] = value.name
    }

    /** Keeps digits only, at most [PING_PORT_MAX_DIGITS]; range is checked by [pingPortOrNull]. */
    fun setPortText(value: String) {
        val digits = value.filter { it in '0'..'9' }.take(PING_PORT_MAX_DIGITS)
        portText.value = digits
        savedStateHandle[PORT_KEY] = digits
    }

    fun snapshot(): PingMethodSnapshot = PingMethodSnapshot(method.value, portText.value)
}

internal fun pingMethodOrNull(name: String): PingMethod? = PingMethod.entries.firstOrNull { it.name == name }

/** The port typed in the field, or null when it is empty or outside 1–65535. */
internal fun pingPortOrNull(text: String): Int? = text.toIntOrNull()?.takeIf { it in PingMethod.MIN_PORT..PingMethod.MAX_PORT }

/** True when the port field shows an error: something is typed and it is not a usable port. */
internal fun pingPortInvalid(text: String): Boolean = text.isNotEmpty() && pingPortOrNull(text) == null

/**
 * The host a ping of [input] targets with [method], or null when the input is not usable. HTTP
 * accepts an http(s) URL as well as a plain host; ICMP and TCP accept a host or IP only.
 */
internal fun pingTargetHost(
    input: String,
    method: PingMethod,
): String? =
    if (method == PingMethod.HTTP) {
        PingHttpTarget.parse(input)?.host
    } else {
        HostValidator.normalize(input)
    }

/**
 * The host a run started now would target. For TCP a typed `host:port` counts as its host part,
 * because the port is split off into the port field when the run starts.
 */
internal fun pingStartTarget(
    input: String,
    method: PingMethod,
): String? =
    pingTargetHost(input, method)
        ?: pingSplitHostPort(input)?.takeIf { method == PingMethod.TCP }?.let { HostValidator.normalize(it.first) }

/** The method a finished result was measured with, read from the engine that produced it. */
internal fun PingEngineKind.pingMethod(): PingMethod =
    when (this) {
        PingEngineKind.ICMP, PingEngineKind.REACHABILITY -> PingMethod.ICMP
        PingEngineKind.TCP -> PingMethod.TCP
        PingEngineKind.HTTP -> PingMethod.HTTP
    }

@StringRes
internal fun PingMethod.labelRes(): Int =
    when (this) {
        PingMethod.ICMP -> R.string.ping_method_icmp
        PingMethod.TCP -> R.string.ping_method_tcp
        PingMethod.HTTP -> R.string.ping_method_http
    }

/** One plain-language line under the method selector. */
@StringRes
internal fun PingMethod.hintRes(): Int =
    when (this) {
        PingMethod.ICMP -> R.string.ping_method_icmp_hint
        PingMethod.TCP -> R.string.ping_method_tcp_hint
        PingMethod.HTTP -> R.string.ping_method_http_hint
    }

/** Footnote under the stats saying how replies were measured. */
@StringRes
internal fun PingEngineKind.engineLabelRes(): Int =
    when (this) {
        PingEngineKind.ICMP -> R.string.ping_engine_icmp
        PingEngineKind.REACHABILITY -> R.string.ping_engine_reachability
        PingEngineKind.TCP -> R.string.ping_method_engine_tcp
        PingEngineKind.HTTP -> R.string.ping_method_engine_http
    }
