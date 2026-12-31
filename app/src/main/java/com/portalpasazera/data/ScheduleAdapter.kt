package com.portalpasazera.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate

/** Everything an adapter needs to answer one board request. */
data class ScheduleRequest(
    val baseUrl: String,
    val station: Station,
    val type: BoardType,
    val date: LocalDate,
    val fullDay: Boolean = false
)

/**
 * Pluggable source format. Implementations turn a [ScheduleRequest] into
 * station board entries using [ScheduleHttpClient] for network/cache access.
 */
interface ScheduleAdapter {
    val id: String

    suspend fun fetch(http: ScheduleHttpClient, request: ScheduleRequest): List<StationBoardEntry>

    /**
     * Optional: full stop list for one service, used by the details screen
     * when the board response only carries a summary.
     */
    suspend fun fetchStops(
        http: ScheduleHttpClient,
        baseUrl: String,
        train: TrainService
    ): List<Stop>? = null
}

object ScheduleAdapters {
    const val CONTRACT_JSON = "contract-json"
    const val GTFS = "gtfs"

    private val adapters: List<ScheduleAdapter> = listOf(ContractJsonAdapter, GtfsAdapter)

    val ids: List<String> get() = adapters.map { it.id }

    fun byId(id: String): ScheduleAdapter =
        adapters.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ContractJsonAdapter
}

/**
 * OkHttp wrapper with per-URL file cache.
 *
 * Responses are only written to the cache when [commit] is called, i.e. after
 * the adapter parsed them successfully. On a network error the last committed
 * response for the URL is returned and [usedCache] is set.
 */
class ScheduleHttpClient(
    private val client: OkHttpClient,
    private val headers: Map<String, String>,
    private val cacheDir: File
) {

    var usedCache: Boolean = false
        private set
    var usedNetwork: Boolean = false
        private set

    /** When true the client never touches the network (used for cache retries). */
    var forceCacheOnly: Boolean = false

    /** Collects stop ids, windows, HTTP codes and payload sizes for debugging. */
    var diagnostics: ScheduleDiagnostics? = null

    private val pendingWrites = mutableMapOf<File, String>()

    fun reset() {
        usedCache = false
        usedNetwork = false
        pendingWrites.clear()
    }

    fun commit() {
        pendingWrites.forEach { (file, body) -> writeCache(file, body) }
        pendingWrites.clear()
    }

    fun discard() {
        pendingWrites.clear()
    }

    suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val cacheFile = cacheFileFor(url)
        if (forceCacheOnly) {
            val cached = readCache(cacheFile) ?: throw IOException("No cached response for $url")
            usedCache = true
            diagnostics?.recordExchange(url, httpCode = null, bytes = cached.length, fromCache = true)
            return@withContext cached
        }
        try {
            val builder = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
            headers.forEach { (name, value) -> builder.header(name, value) }
            client.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                diagnostics?.recordExchange(url, response.code, body.length, fromCache = false)
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                if (body.isEmpty()) throw IOException("Empty response body")
                pendingWrites[cacheFile] = body
                usedNetwork = true
                body
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val cached = readCache(cacheFile)
            if (cached != null) {
                usedCache = true
                diagnostics?.recordExchange(url, httpCode = null, bytes = cached.length, fromCache = true)
                cached
            } else {
                throw IOException("Request failed: $url", error)
            }
        }
    }

    /** True when committing would replace an existing, non-empty cached response. */
    fun pendingWouldOverwriteNonEmpty(): Boolean = pendingWrites.keys.any { file ->
        file.isFile && file.length() > 0L
    }

    private fun cacheFileFor(url: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        val name = digest.joinToString("") { "%02x".format(it) }
        return File(cacheDir, "response-$name.json")
    }

    private fun writeCache(file: File, body: String) {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(body)
            if (!temp.renameTo(file)) {
                file.writeText(body)
                temp.delete()
            }
        }
    }

    private fun readCache(file: File): String? =
        runCatching { if (file.isFile) file.readText() else null }.getOrNull()
}
