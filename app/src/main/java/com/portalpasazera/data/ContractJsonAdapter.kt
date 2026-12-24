package com.portalpasazera.data

import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Adapter for the documented Portal Pasażera schedule contract
 * (docs/SCHEDULE_API.md):
 *
 * GET {base}/api/v1/stations/{stationId}/board?date=YYYY-MM-DD&direction=departures|arrivals
 */
object ContractJsonAdapter : ScheduleAdapter {

    override val id: String = ScheduleAdapters.CONTRACT_JSON

    override suspend fun fetch(
        http: ScheduleHttpClient,
        request: ScheduleRequest
    ): List<StationBoardEntry> {
        val direction = when (request.type) {
            BoardType.DEPARTURES -> "departures"
            BoardType.ARRIVALS -> "arrivals"
        }
        val url = "${request.baseUrl.trimEnd('/')}/api/v1/stations/${request.station.id}/board"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("date", request.date.toString())
            .addQueryParameter("direction", direction)
            .build()
            .toString()
        val body = http.get(url)
        return ScheduleJsonParser.parseBoard(body, request.type)
    }

    override suspend fun fetchStops(
        http: ScheduleHttpClient,
        baseUrl: String,
        train: TrainService
    ): List<Stop>? {
        val url = "${baseUrl.trimEnd('/')}/api/v1/services/${train.id}".toHttpUrl().toString()
        val body = http.get(url)
        return ScheduleJsonParser.parseServiceStops(body).takeIf { it.isNotEmpty() }
    }
}
