package com.portalpasazera.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.ImageProvider
import com.portalpasazera.MainActivity
import com.portalpasazera.R
import com.portalpasazera.data.BoardType
import com.portalpasazera.data.DataSourceStatus
import com.portalpasazera.data.MockData
import com.portalpasazera.data.RailwayClock
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.data.Station
import com.portalpasazera.data.StationBoardEntry
import com.portalpasazera.data.UserTrips
import com.portalpasazera.data.scheduleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import java.time.Instant
import java.time.format.DateTimeFormatter

private data class WidgetData(val station: Station, val entries: List<StationBoardEntry>,
    val source: DataSourceStatus, val updated: Long)

class NextDepartureWidget : GlanceAppWidget() {
    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val localized = SettingsRepository.localizedContext(context)
        val store = UserTrips(context)
        val remote = scheduleRepository(context)
        val data = combine(store.home.distinctUntilChanged(), store.widgetRefresh.distinctUntilChanged()) { home, _ ->
            home ?: MockData.stationById("waw-c")
        }.mapLatest { station ->
            val result = remote.fetchBoard(station, BoardType.DEPARTURES, RailwayClock.today())
            if (result.status == DataSourceStatus.LIVE) store.markWidgetUpdated()
            val entries = result.entries.filter { !it.actualTime.isBefore(RailwayClock.now()) }
                .sortedBy { it.actualTime }.take(3)
            WidgetData(station, entries, result.status, store.widgetUpdated.first())
        }
        provideContent {
            val state by data.collectAsState(initial = null)
            val open = Intent(context, MainActivity::class.java).putExtra("widget_board", true)
            val mint = ColorProvider(Color(0xFF34D399))
            val white = ColorProvider(Color(0xFFF1F5F9))
            val muted = ColorProvider(Color(0xFFADBAC4))
            Column(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_explorer)).padding(14.dp)) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(state?.station?.name ?: localized.getString(R.string.app_name),
                        GlanceModifier.defaultWeight().clickable(actionStartActivity(open)),
                        style = TextStyle(color = mint, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    Text("↻", GlanceModifier.clickable(actionRunCallback<RefreshWidgetAction>()).padding(6.dp),
                        style = TextStyle(color = mint, fontSize = 20.sp))
                }
                Spacer(GlanceModifier.height(4.dp))
                if (state == null || state?.entries?.isEmpty() == true) {
                    Text(localized.getString(if (state?.source == DataSourceStatus.OFFLINE) R.string.widget_offline else R.string.widget_no_departures),
                        style = TextStyle(color = muted, fontSize = 12.sp))
                }
                state?.entries?.forEach { entry ->
                    val intent = Intent(context, MainActivity::class.java)
                        .putExtra("widget_trip_id", entry.train.id)
                    Row(GlanceModifier.fillMaxWidth().clickable(actionStartActivity(intent)).padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(entry.actualTime.format(DateTimeFormatter.ofPattern("HH:mm")),
                            style = TextStyle(color = if(entry.delayMinutes>0) ColorProvider(Color(0xffffbf66)) else white, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                        Text("  ${entry.destinationLabel}", GlanceModifier.defaultWeight(),
                            style = TextStyle(color = white, fontSize = 13.sp))
                        Text(if (entry.delayMinutes > 0) localized.getString(R.string.delay_plus_min, entry.delayMinutes)
                            else localized.getString(R.string.status_on_time),
                            style = TextStyle(color = muted, fontSize = 11.sp))
                    }
                }
                if ((state?.updated ?: 0L) > 0L) {
                    val time = Instant.ofEpochMilli(state!!.updated).atZone(RailwayClock.zone)
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
                    Text(localized.getString(R.string.widget_updated, time), style = TextStyle(color = muted, fontSize = 10.sp))
                }
                if (state?.source == DataSourceStatus.CACHE) {
                    Text(localized.getString(R.string.data_source_cache), style = TextStyle(color = muted, fontSize = 10.sp))
                }
            }
        }
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        UserTrips(context).refreshWidget()
        NextDepartureWidget().updateAll(context)
    }
}

class NextDepartureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextDepartureWidget()
}
