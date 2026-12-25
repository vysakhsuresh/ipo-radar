package com.layerbit.iporadar

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Watchlist reminders: once a day (at the reminder hour the person picked, or
 * 09:00 IST when only the alert switches are on), refresh the data, then post
 * ONE notification combining every due alert for watched IPOs — bidding opens
 * today, last bidding day, allotment day, listing on the next trading day — and
 * any verdict changes. Separately, for IPOs the person marked "I applied", one
 * "Allotment for <IPO> is out today, tap to check" notification on result day
 * that opens the in-app check. That one runs as its own work at 19:00 IST,
 * because registrars publish results in the evening: at 09:00 the check would
 * mostly say "not found". Each run re-schedules itself for the next day.
 */
class ReminderWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val ctx = applicationContext
        val allot = inputData.getBoolean(KEY_KIND_ALLOT, false)
        try {
            DataFeed.refresh(ctx)   // best effort; the cached copy is used either way
            if (allot) Alerts.postAllotments(ctx, Alerts.takeAppliedAllotments(ctx))
            else {
                val dates = Alerts.takeDateLines(ctx)
                val verdicts = Alerts.takeVerdictLines(ctx)
                Alerts.post(ctx, dates, verdicts, null)
            }
        } finally {
            if (allot) scheduleAllotment(ctx) else schedule(ctx, hour(ctx))
        }
        return Result.success()
    }

    companion object {
        const val NAME = "ipo-radar-reminder"
        const val NAME_ALLOT = "ipo-radar-allotment"
        private const val KEY_KIND_ALLOT = "allotment_run"
        private const val ALLOT_HOUR = 19
        const val KEY_HOUR = "reminder_hour"      // -1 = off
        const val KEY_WATCH = "watchlist"         // JSON array of IPO ids
        const val KEY_APPLIED = "applied"         // JSON array of {id, name, allot} awaiting a result
        private const val DEFAULT_HOUR = 9

        fun hour(ctx: Context): Int = DataFeed.prefs(ctx).getInt(KEY_HOUR, -1)
        fun watchlist(ctx: Context): Set<String> = runCatching {
            val a = JSONArray(DataFeed.prefs(ctx).getString(KEY_WATCH, "[]") ?: "[]")
            (0 until a.length()).map { a.getString(it) }.toSet()
        }.getOrDefault(emptySet())

        fun applied(ctx: Context): List<org.json.JSONObject> = runCatching {
            val a = JSONArray(DataFeed.prefs(ctx).getString(KEY_APPLIED, "[]") ?: "[]")
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        }.getOrDefault(emptyList())

        /** The hour the daily run happens at, or -1 when nothing needs it. */
        fun effectiveHour(ctx: Context, hour: Int): Int = when {
            hour in 0..23 -> hour
            Alerts.anyDateAlert(ctx) || Alerts.prefs(ctx)["verdict"] == true -> DEFAULT_HOUR
            else -> -1
        }

        /** Off when neither a reminder hour nor any alert is set; otherwise one-shot work at the next hour:00 IST. */
        fun schedule(ctx: Context, hour: Int) {
            val wm = WorkManager.getInstance(ctx)
            val h = effectiveHour(ctx, hour)
            if (h < 0) wm.cancelUniqueWork(NAME)
            else wm.enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, at(h, false))
            scheduleAllotment(ctx)
        }

        /** The evening result-day run: only while the alert is on and something awaits a result. */
        fun scheduleAllotment(ctx: Context) {
            val wm = WorkManager.getInstance(ctx)
            if (Alerts.prefs(ctx)["allotment"] != true || applied(ctx).isEmpty()) { wm.cancelUniqueWork(NAME_ALLOT); return }
            wm.enqueueUniqueWork(NAME_ALLOT, ExistingWorkPolicy.REPLACE, at(ALLOT_HOUR, true))
        }

        private fun at(h: Int, allot: Boolean): androidx.work.OneTimeWorkRequest {
            val now = LocalDateTime.now(Alerts.IST)
            var next = LocalDateTime.of(LocalDate.now(Alerts.IST), LocalTime.of(h, 0))
            if (!next.isAfter(now.plusMinutes(1))) next = next.plusDays(1)
            val delay = Duration.between(now, next).toMillis()
            return OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(androidx.work.Data.Builder().putBoolean(KEY_KIND_ALLOT, allot).build()).build()
        }
    }
}
