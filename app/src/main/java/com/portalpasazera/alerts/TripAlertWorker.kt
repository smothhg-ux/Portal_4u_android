package com.portalpasazera.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.portalpasazera.MainActivity
import com.portalpasazera.R
import com.portalpasazera.data.BoardType
import com.portalpasazera.data.DataSourceStatus
import com.portalpasazera.data.RailwayClock
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.data.TrackedTrip
import com.portalpasazera.data.UserTrips
import com.portalpasazera.data.scheduleRepository
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class TripAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        if (context.getSharedPreferences("rail_vision",0).getString("quiet","0")=="1" &&
            java.time.LocalTime.now().hour !in 7..21) return Result.success()
        val store = UserTrips(context)
        val trips = store.tracked.first()
        if (trips.isEmpty()) return Result.success()
        val remote = scheduleRepository(context)
        val localized = SettingsRepository.localizedContext(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, localized.getString(R.string.alert_channel),
                NotificationManager.IMPORTANCE_DEFAULT))
        }
        val allowed = (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) && manager.areNotificationsEnabled()
        if (!allowed) return Result.success()
        val updates = mutableListOf<TrackedTrip>()
        for ((key, group) in trips.filter { !it.date.isBefore(RailwayClock.today()) }.groupBy {
            Triple(it.station, it.date, it.boardType)
        }) {
            val result = remote.fetchBoard(key.first, key.third, key.second)
            if (result.status != DataSourceStatus.LIVE) continue
            for (trip in group) {
                val train = result.entries.find { it.train.id == trip.id }?.train ?: continue
                val minutesToDeparture = if (trip.boardType == BoardType.DEPARTURES) {
                    val departure = ZonedDateTime.of(trip.date, train.actualTime, RailwayClock.zone)
                    val remaining = Duration.between(ZonedDateTime.now(RailwayClock.zone), departure)
                    if (remaining.isNegative) null else remaining.toMinutes()
                } else null
                val events = TripAlertRules.events(trip.delay, train.delayMinutes, trip.platform, train.platform, minutesToDeparture, train.status == com.portalpasazera.data.ServiceStatus.CANCELLED)
                val delivered = trip.notified.toMutableSet()
                for ((kind, event) in events) {
                    if (event in delivered) continue
                    val message = when (kind) {
                        TripEventKind.CANCELLED -> localized.getString(R.string.status_cancelled)
                        TripEventKind.DELAY -> localized.getString(R.string.delay_plus_min, train.delayMinutes)
                        TripEventKind.PLATFORM -> localized.getString(R.string.alert_platform, train.platform)
                        TripEventKind.DEPARTURE -> localized.getString(R.string.alert_departure)
                    }
                    val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    val pending = PendingIntent.getActivity(context, 0, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    val notification = NotificationCompat.Builder(context, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle(trip.title).setContentText(message)
                        .setContentIntent(pending).setAutoCancel(true).build()
                    manager.notify((trip.id + event + trip.date).hashCode(), notification)
                    delivered += event
                }
                updates += trip.copy(delay = train.delayMinutes, platform = train.platform.ifBlank { trip.platform }, notified = delivered)
            }
        }
        store.updateTracked { current -> current.map { old ->
            updates.find { it.id == old.id && it.date == old.date && it.station.id == old.station.id } ?: old
        }.filter { !it.date.isBefore(RailwayClock.today().minusDays(1)) } }
        return Result.success()
    }

    companion object {
        private const val CHANNEL = "trip_updates"
        private const val WORK = "tracked_trip_updates"
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<TripAlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        }
        fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }
}
