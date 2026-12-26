package io.github.upperpanda1.urltoolbox.core.network

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The object in [body], or null for anything else: a login page, half an answer, nothing. The parser calls itself for
 * every level, so an answer nested thousands deep could use up the stack and stop the app; it isn't parsed at all.
 */
internal fun jsonObject(body: String): JsonObject? {
    if (isDeeperThan(MAX_DEPTH, body)) return null
    return try {
        Json.parseToJsonElement(body) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
}

/** Whether objects and lists lie more than [limit] deep in each other. Brackets inside a text aren't any. */
private fun isDeeperThan(
    limit: Int,
    json: String,
): Boolean {
    var depth = 0
    var inText = false
    var escaped = false
    for (c in json) {
        when {
            escaped -> escaped = false
            inText ->
                if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inText = false
                }
            c == '"' -> inText = true
            c == '{' || c == '[' -> if (++depth > limit) return true
            c == '}' || c == ']' -> depth--
        }
    }
    return false
}

/** The services' answers are a handful of levels deep. */
private const val MAX_DEPTH = 32

internal fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.contentOrNull
