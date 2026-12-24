package com.portalpasazera.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val Context.tripStore by preferencesDataStore(name = "portal_trips")

data class TrackedTrip(
    val id: String,
    val title: String,
    val station: Station,
    val date: LocalDate,
    val delay: Int,
    val platform: String,
    val notified: Set<String> = emptySet(),
    val boardType: BoardType = BoardType.DEPARTURES
)

class UserTrips(private val context: Context) {
    private val trackedKey = stringPreferencesKey("tracked_trips")
    private val routesKey = stringPreferencesKey("saved_routes")
    private val homeKey = stringPreferencesKey("home_station")
    private val refreshKey = longPreferencesKey("widget_refresh")
    private val updatedKey = longPreferencesKey("widget_updated")
    val widgetRefresh: Flow<Long> = context.tripStore.data.map { it[refreshKey] ?: 0L }
    val widgetUpdated: Flow<Long> = context.tripStore.data.map { it[updatedKey] ?: 0L }

    val tracked: Flow<List<TrackedTrip>> = context.tripStore.data.map { decodeList(it[trackedKey], ::readTrip) }
    val routes: Flow<List<FavoriteRoute>> = context.tripStore.data.map { decodeList(it[routesKey], ::readRoute) }
    val home: Flow<Station?> = context.tripStore.data.map {
        runCatching { it[homeKey]?.let { json -> readStation(JSONObject(json)) } }.getOrNull()
    }

    suspend fun updateTracked(change: (List<TrackedTrip>) -> List<TrackedTrip>) {
        context.tripStore.edit { prefs ->
            prefs[trackedKey] = encodeList(change(decodeList(prefs[trackedKey], ::readTrip)), ::writeTrip)
        }
    }

    suspend fun toggleRoute(origin: Station, destination: Station) {
        context.tripStore.edit { prefs ->
            val routes = decodeList(prefs[routesKey], ::readRoute)
            val existing = routes.find { it.origin.id == origin.id && it.destination.id == destination.id }
            val next = if (existing != null) routes - existing else routes +
                FavoriteRoute("${origin.id}→${destination.id}", origin, destination)
            prefs[routesKey] = encodeList(next, ::writeRoute)
        }
    }

    suspend fun setHome(station: Station) {
        context.tripStore.edit {
            it[homeKey] = writeStation(station).toString()
            it.remove(updatedKey)
        }
    }

    suspend fun refreshWidget() {
        context.tripStore.edit { it[refreshKey] = (it[refreshKey] ?: 0L) + 1L }
    }

    suspend fun markWidgetUpdated() {
        context.tripStore.edit { it[updatedKey] = System.currentTimeMillis() }
    }

    private fun writeStation(s: Station) = JSONObject().apply {
        put("id", s.id); put("name", s.name); put("city", s.city)
        s.latitude?.let { put("lat", it) }; s.longitude?.let { put("lon", it) }
    }
    private fun readStation(o: JSONObject) = Station(
        o.getString("id"), o.getString("name"), o.optString("city"),
        latitude = if (o.has("lat")) o.optDouble("lat") else null,
        longitude = if (o.has("lon")) o.optDouble("lon") else null
    )
    private fun writeTrip(t: TrackedTrip) = JSONObject().apply {
        put("id", t.id); put("title", t.title); put("station", writeStation(t.station))
        put("date", t.date.toString()); put("delay", t.delay); put("platform", t.platform)
        put("boardType", t.boardType.name)
        put("notified", JSONArray(t.notified.toList()))
    }
    private fun readTrip(o: JSONObject): TrackedTrip {
        val events = o.optJSONArray("notified") ?: JSONArray()
        return TrackedTrip(o.getString("id"), o.getString("title"), readStation(o.getJSONObject("station")),
            LocalDate.parse(o.getString("date")), o.optInt("delay"), o.optString("platform"),
            (0 until events.length()).map { events.getString(it) }.toSet(),
            runCatching { BoardType.valueOf(o.optString("boardType")) }.getOrDefault(BoardType.DEPARTURES))
    }
    private fun writeRoute(r: FavoriteRoute) = JSONObject().apply {
        put("id", r.id); put("origin", writeStation(r.origin)); put("destination", writeStation(r.destination))
    }
    private fun readRoute(o: JSONObject) = FavoriteRoute(o.getString("id"),
        readStation(o.getJSONObject("origin")), readStation(o.getJSONObject("destination")))
    private fun <T> decodeList(raw: String?, read: (JSONObject) -> T): List<T> = runCatching {
        val array = JSONArray(raw ?: "[]")
        (0 until array.length()).mapNotNull { i -> runCatching { read(array.getJSONObject(i)) }.getOrNull() }
    }.getOrDefault(emptyList())
    private fun <T> encodeList(items: List<T>, write: (T) -> JSONObject): String =
        JSONArray().apply { items.forEach { put(write(it)) } }.toString()
}
