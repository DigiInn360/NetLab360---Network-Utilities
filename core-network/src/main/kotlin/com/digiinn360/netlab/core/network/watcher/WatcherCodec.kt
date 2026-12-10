package com.digiinn360.netlab.core.network.watcher

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * JSON form of the watch list, built on the JSON tree API so this module needs no compiler plugin.
 * Decoding is forgiving: a malformed document is an empty list, and a malformed target or check is
 * skipped rather than losing the rest of the list.
 */
object WatcherCodec {
    private const val VERSION = 1
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(targets: List<WatchTarget>): String =
        buildJsonObject {
            put("v", VERSION)
            put(
                "targets",
                buildJsonArray { targets.forEach { add(encodeTarget(it)) } },
            )
        }.toString()

    fun decode(raw: String?): List<WatchTarget> {
        if (raw.isNullOrBlank()) return emptyList()
        // SerializationException extends IllegalArgumentException.
        val parsed =
            try {
                json.parseToJsonElement(raw)
            } catch (_: IllegalArgumentException) {
                null
            }
        val root = parsed as? JsonObject ?: return emptyList()
        val array = root["targets"] as? JsonArray ?: return emptyList()
        return array.mapNotNull { (it as? JsonObject)?.let(::decodeTarget) }.distinctBy { it.id }
    }

    private fun encodeTarget(target: WatchTarget): JsonObject =
        buildJsonObject {
            put("id", target.id)
            put("name", target.name)
            put("host", target.host)
            put("method", target.method.name)
            put("port", target.port)
            put("url", target.url)
            put("statusMin", target.statusMin)
            put("statusMax", target.statusMax)
            put("body", target.bodyContains)
            put("interval", target.interval.minutes)
            put("enabled", target.enabled)
            put("alerts", target.alertsEnabled)
            put(
                "history",
                buildJsonArray { target.history.forEach { add(encodeCheck(it)) } },
            )
        }

    private fun encodeCheck(check: WatchCheck): JsonObject =
        buildJsonObject {
            put("t", check.timestampMillis)
            put("up", check.up)
            check.latencyMs?.let { put("ms", it) }
            check.failure?.let { put("f", it.name) }
            check.httpStatus?.let { put("s", it) }
        }

    private fun decodeTarget(obj: JsonObject): WatchTarget? {
        val id = obj.string("id")?.takeIf { it.isNotBlank() } ?: return null
        val host = obj.string("host")?.takeIf { it.isNotBlank() } ?: return null
        val methodName = obj.string("method")
        val method = WatchMethod.entries.firstOrNull { it.name == methodName } ?: return null
        val history =
            (obj["history"] as? JsonArray)
                ?.mapNotNull { (it as? JsonObject)?.let(::decodeCheck) }
                ?.sortedBy { it.timestampMillis }
                ?.takeLast(WatchTarget.MAX_HISTORY)
                .orEmpty()
        return WatchTarget(
            id = id,
            name = obj.string("name").orEmpty(),
            host = host,
            method = method,
            port = obj.int("port")?.takeIf { it in 1..MAX_PORT } ?: WatchTarget.DEFAULT_TCP_PORT,
            url = obj.string("url").orEmpty(),
            statusMin = obj.int("statusMin") ?: WatchTarget.DEFAULT_STATUS_MIN,
            statusMax = obj.int("statusMax") ?: WatchTarget.DEFAULT_STATUS_MAX,
            bodyContains = obj.string("body").orEmpty(),
            interval = WatchInterval.fromMinutes(obj.int("interval") ?: WatchInterval.DEFAULT.minutes),
            enabled = obj.primitive("enabled")?.booleanOrNull ?: true,
            history = history,
            // Added after the first release: a missing field means alerts stay on.
            alertsEnabled = obj.primitive("alerts")?.booleanOrNull ?: true,
        )
    }

    private fun decodeCheck(obj: JsonObject): WatchCheck? {
        val timestamp = obj.primitive("t")?.longOrNull ?: return null
        val up = obj.primitive("up")?.booleanOrNull ?: return null
        return WatchCheck(
            timestampMillis = timestamp,
            up = up,
            latencyMs = obj.primitive("ms")?.longOrNull?.takeIf { it >= 0 },
            failure = obj.string("f")?.let { name -> WatchFailure.entries.firstOrNull { it.name == name } },
            httpStatus = obj.int("s"),
        )
    }

    private fun JsonObject.primitive(key: String): JsonPrimitive? = this[key] as? JsonPrimitive

    private fun JsonObject.string(key: String): String? = primitive(key)?.takeIf { it.isString }?.contentOrNull

    private fun JsonObject.int(key: String): Int? = primitive(key)?.intOrNull

    private const val MAX_PORT = 65_535
}
