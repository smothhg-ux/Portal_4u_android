package com.portalpasazera.data

/** One HTTP exchange recorded while resolving a board. */
data class HttpExchange(
    val url: String,
    val httpCode: Int?,
    val bytes: Int,
    val fromCache: Boolean
)

/**
 * Lightweight, copyable diagnostics for a schedule request: adapter notes
 * (stop id, time window, ...) plus every HTTP exchange with its status,
 * payload size and whether it came from the network or the file cache.
 */
class ScheduleDiagnostics {

    private val notes = linkedMapOf<String, String>()
    private val exchanges = mutableListOf<HttpExchange>()

    fun note(key: String, value: String) {
        notes[key] = value
    }

    fun recordExchange(url: String, httpCode: Int?, bytes: Int, fromCache: Boolean) {
        exchanges += HttpExchange(url, httpCode, bytes, fromCache)
    }

    fun summary(): String = buildString {
        notes.forEach { (key, value) -> appendLine("$key: $value") }
        exchanges.forEach { exchange ->
            appendLine("GET ${exchange.url}")
            appendLine(
                "  http=${exchange.httpCode ?: "-"} bytes=${exchange.bytes} " +
                    "source=${if (exchange.fromCache) "cache" else "network"}"
            )
        }
    }.trim()
}
