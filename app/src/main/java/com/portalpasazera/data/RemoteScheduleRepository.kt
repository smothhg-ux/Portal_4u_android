package com.portalpasazera.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit

data class BoardFetchResult(
    val status: DataSourceStatus,
    val entries: List<StationBoardEntry>,
    val diagnostics: String = ""
)

/**
 * Network source for the station board.
 *
 * The transport is format-agnostic: a [ScheduleAdapter] (contract JSON, GTFS /
 * MOTIS, ...) turns the request into entries, while this class owns headers,
 * timeouts, caching and the explicit data-source status.
 *
 * Nothing is labelled LIVE unless every response came from the network and
 * parsed successfully; otherwise the last successful cache is used (CACHE) or
 * the board reports OFFLINE.
 */
class RemoteScheduleRepository(
    private val baseUrl: String,
    private val apiToken: String = "",
    private val tokenHeader: String = "Authorization",
    private val userAgent: String = "",
    private val extraHeaders: Map<String, String> = emptyMap(),
    adapterId: String = ScheduleAdapters.CONTRACT_JSON,
    cacheDir: File,
    client: OkHttpClient = defaultClient()
) {

    val isConfigured: Boolean get() = baseUrl.isNotBlank()

    val adapter: ScheduleAdapter = ScheduleAdapters.byId(adapterId)

    private val http = ScheduleHttpClient(client, buildHeaders(), cacheDir)
    private val requestMutex = Mutex()

    private fun buildHeaders(): Map<String, String> = buildMap {
        put("Accept", "application/json")
        if (userAgent.isNotBlank()) put("User-Agent", userAgent)
        putAll(extraHeaders)
        if (apiToken.isNotBlank()) put(tokenHeader.ifBlank { "Authorization" }, apiToken)
    }

    suspend fun fetchBoard(
        station: Station,
        type: BoardType,
        date: LocalDate,
        fullDay: Boolean = false
    ): BoardFetchResult = requestMutex.withLock { fetchBoardLocked(station, type, date, fullDay) }

    private suspend fun fetchBoardLocked(
        station: Station,
        type: BoardType,
        date: LocalDate,
        fullDay: Boolean
    ): BoardFetchResult = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext BoardFetchResult(DataSourceStatus.NO_SOURCE, emptyList())
        }
        val diagnostics = ScheduleDiagnostics().apply {
            note("adapter", adapter.id)
            note("baseUrl", baseUrl)
            note("station", "${station.id} / ${station.name}")
            note("date", date.toString())
            note("direction", type.name)
        }
        http.diagnostics = diagnostics
        val request = ScheduleRequest(baseUrl = baseUrl, station = station, type = type, date = date, fullDay = fullDay)
        http.reset()
        try {
            val entries = adapter.fetch(http, request)
            val status = when {
                http.usedCache -> DataSourceStatus.CACHE
                http.usedNetwork -> DataSourceStatus.LIVE
                else -> DataSourceStatus.OFFLINE
            }
            // Never let an empty 200 OK erase a useful non-empty cache.
            if (entries.isEmpty() && status == DataSourceStatus.LIVE && http.pendingWouldOverwriteNonEmpty()) {
                http.discard()
                diagnostics.note("cache", "kept previous non-empty response (empty 200 OK)")
            } else {
                http.commit()
            }
            diagnostics.note("status", status.name)
            diagnostics.note("services", entries.size.toString())
            BoardFetchResult(status, enrich(entries, type, date, status), diagnostics.summary())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // A payload we cannot parse must never become LIVE data. Drop the
            // pending writes (the previous good cache stays) and retry from cache.
            http.discard()
            val cached = runCatching {
                http.reset()
                http.forceCacheOnly = true
                adapter.fetch(http, request)
            }.getOrNull()
            http.forceCacheOnly = false
            if (cached != null && cached.isNotEmpty()) {
                diagnostics.note("status", DataSourceStatus.CACHE.name)
                diagnostics.note("services", cached.size.toString())
                BoardFetchResult(
                    DataSourceStatus.CACHE,
                    enrich(cached, type, date, DataSourceStatus.CACHE),
                    diagnostics.summary()
                )
            } else {
                diagnostics.note("status", DataSourceStatus.OFFLINE.name)
                diagnostics.note("error", error.message ?: error::class.java.simpleName)
                BoardFetchResult(DataSourceStatus.OFFLINE, emptyList(), diagnostics.summary())
            }
        }
    }

    /**
     * Full stop list for one service (details screen). Returns null when the
     * adapter has no details support or the request fails.
     */
    suspend fun fetchStops(train: TrainService): List<Stop>? = requestMutex.withLock { fetchStopsLocked(train) }

    private suspend fun fetchStopsLocked(train: TrainService): List<Stop>? = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext null
        http.reset()
        try {
            val stops = adapter.fetchStops(http, baseUrl, train)
            http.commit()
            stops
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            http.discard()
            null
        }
    }

    private fun enrich(
        entries: List<StationBoardEntry>,
        type: BoardType,
        date: LocalDate,
        source: DataSourceStatus
    ): List<StationBoardEntry> = entries.map { entry ->
        entry.copy(
            train = entry.train.copy(
                serviceDate = date,
                dataSource = source,
                boardType = type
            )
        )
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        /** Parses a header list such as "X-Api-Key: abc; Accept-Language: pl". */
        fun parseHeaders(raw: String): Map<String, String> =
            raw.split(';')
                .mapNotNull { part ->
                    val separator = part.indexOf(':')
                    if (separator <= 0) {
                        null
                    } else {
                        part.substring(0, separator).trim() to part.substring(separator + 1).trim()
                    }
                }
                .filter { (name, value) -> name.isNotBlank() && value.isNotBlank() }
                .toMap()
    }
}
