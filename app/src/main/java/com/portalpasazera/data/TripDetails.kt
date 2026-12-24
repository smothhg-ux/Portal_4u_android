package com.portalpasazera.data

import com.portalpasazera.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object TripDetails {
    private val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
    suspend fun enrich(train: TrainService): TrainService = withContext(Dispatchers.IO) {
        val url = (BuildConfig.SCHEDULE_API_BASE_URL.trimEnd('/') + "/api/v6/trip").toHttpUrl()
            .newBuilder().addQueryParameter("tripId", train.id).build()
        client.newCall(Request.Builder().url(url).header("User-Agent", BuildConfig.SCHEDULE_API_USER_AGENT).build())
            .execute().use { response ->
                check(response.isSuccessful)
                val root = org.json.JSONObject(response.body?.string() ?: "{}")
                val legs = root.optJSONArray("legs") ?: return@use train
                val leg = (0 until legs.length()).mapNotNull { legs.optJSONObject(it) }
                    .firstOrNull { it.optString("tripId") == train.id } ?: return@use train
                val stops = buildList {
                    GtfsAdapter.parsePlace(leg.optJSONObject("from"))?.let { add(it) }
                    leg.optJSONArray("intermediateStops")?.let { array ->
                        for (i in 0 until array.length()) GtfsAdapter.parsePlace(array.optJSONObject(i))?.let { add(it) }
                    }
                    GtfsAdapter.parsePlace(leg.optJSONObject("to"))?.let { add(it) }
                }
                val agency = leg.optString("agencyName")
                train.copy(stops = stops.takeIf { it.size >= 2 } ?: train.stops,
                    carrier = if (agency.isBlank()) train.carrier else GtfsAdapter.carrierFor(agency))
            }
    }


}