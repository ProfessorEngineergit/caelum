package com.professorengineergit.caelum.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.professorengineergit.caelum.container
import com.professorengineergit.caelum.core.DailyPicker
import com.professorengineergit.caelum.data.DailyResult
import com.professorengineergit.caelum.widget.SkipWidgetState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Sets the day's picture of the chosen collections as the wallpaper (see [DailyPicker]) —
 * but only when it changed.
 *
 * Three things wake it, because phone makers (ColorOS especially) defer background
 * work of apps that are rarely opened, sometimes for a whole day:
 *  1. an alarm a few minutes after the picture changes (NASA's midnight in New York for
 *     APOD alone, local midnight for mixed collections),
 *  2. a periodic job every three hours as a safety net,
 *  3. opening the app.
 */
class DailyWallpaperWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = applicationContext.container
        val settings = container.settings.current()
        if (!settings.dailyEnabled) return Result.success()

        return try {
            // In registry order, so the day's seeded draw doesn't depend on how the set was stored.
            val selected = container.sources.all.filter { it.id in settings.dailySources }
                .ifEmpty { listOf(container.sources.byId(DailyPicker.APOD)) }
            val pick = DailyPicker.daily(selected, settings.recentDailyIds, LocalDate.now())
            if (pick != null && pick.key != settings.lastDailyKey) {
                container.wallpaper.apply(pick.image, settings.dailyTarget, settings.wallpaperScrolling)
                container.settings.recordDaily(pick.key, pick.image, settings.dailyTarget)
            } else {
                container.settings.recordDailyRun(DailyResult.UP_TO_DATE)
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 4) {
                Result.retry()
            } else {
                container.settings.recordDailyRun(DailyResult.FAILED)
                Result.failure()
            }
        }
    }
}

/**
 * Replaces the wallpaper with a random picture from the daily collections (APOD left
 * out), when today's picture doesn't please — started by the widget or the app. The
 * daily key stays, so the next new picture of the day takes over as usual.
 */
class SkipWallpaperWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = applicationContext.container
        val settings = container.settings.current()
        val ok = try {
            val pool = DailyPicker.skipPool(container.sources.all, settings.dailySources)
            val image = DailyPicker.skip(pool, settings.lastApplied?.id, settings.recentDailyIds)
                ?: error("No other picture available")
            container.wallpaper.apply(image, settings.skipTarget, settings.wallpaperScrolling)
            container.settings.recordSkip(image, settings.skipTarget)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        // Outside the app (widget, shortcut) the worker gives the feedback; inside, the app does.
        val fromWidget = inputData.getBoolean(FROM_WIDGET, false)
        SkipWidgetState.finish(applicationContext, ok, haptics = fromWidget && settings.hapticsEnabled)
        return if (ok) Result.success() else Result.failure()
    }

    companion object {
        const val FROM_WIDGET = "from_widget"
    }
}

/** Fired by the publish-time alarm and after a reboot: runs the job and sets the next alarm. */
class DailyAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val settings = context.container.settings.current()
                if (settings.dailyEnabled) {
                    DailyWallpaper.runNow(context)
                    DailyWallpaper.scheduleAlarm(context, DailyPicker.isApodOnly(settings.dailySources))
                }
            } finally {
                pending.finish()
            }
        }
    }
}

object DailyWallpaper {
    private const val WORK_NAME = "daily-wallpaper"

    fun schedule(context: Context, enabled: Boolean, unmeteredOnly: Boolean, apodOnly: Boolean) {
        val work = WorkManager.getInstance(context)
        if (!enabled) {
            work.cancelUniqueWork(WORK_NAME)
            cancelAlarm(context)
            return
        }
        val request = PeriodicWorkRequestBuilder<DailyWallpaperWorker>(3, TimeUnit.HOURS, 1, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        scheduleAlarm(context, apodOnly)
    }

    /** Runs the job once soon, e.g. right after it was switched on, the source changed, or the app opened. */
    fun runNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<DailyWallpaperWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("$WORK_NAME-now", ExistingWorkPolicy.REPLACE, request)
    }

    /**
     * Replaces the wallpaper with another picture right away (the widget's tap). Expedited
     * where that needs no notification (Android 12+); a second tap while it runs is ignored.
     */
    fun skipNow(context: Context, fromWidget: Boolean) {
        val request = OneTimeWorkRequestBuilder<SkipWallpaperWorker>()
            .setInputData(workDataOf(SkipWallpaperWorker.FROM_WIDGET to fromWidget))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                }
            }
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("$WORK_NAME-skip", ExistingWorkPolicy.KEEP, request)
    }

    /** Whether a skip is waiting or running, for the app's own "Another picture" button. */
    fun skipRunning(context: Context): Flow<Boolean> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow("$WORK_NAME-skip")
            .map { infos -> infos.any { !it.state.isFinished } }
            .distinctUntilChanged()

    /**
     * An alarm for just after the picture changes, allowed to fire in Doze: ten minutes
     * after the next APOD goes up (00:00 America/New_York) for APOD alone, else just after
     * local midnight. Inexact by a few minutes, which needs no special permission.
     */
    fun scheduleAlarm(context: Context, apodOnly: Boolean) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val zone = if (apodOnly) ZoneId.of("America/New_York") else ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        var next = now.toLocalDate().atTime(LocalTime.of(0, if (apodOnly) 10 else 5)).atZone(zone)
        if (!next.isAfter(now)) next = next.plusDays(1)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), alarmIntent(context))
    }

    private fun cancelAlarm(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent(context))
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, DailyAlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Whether the system leaves Caelum's background work alone (battery optimisation off). */
    fun isUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true
}
