package com.cnc.calculator.timers

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.cnc.calculator.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class WorkshopTimer(
    val id: String,
    val name: String,
    val durationMs: Long,
    val endsAt: Long,
    val pausedMs: Long = 0
) {
    val finished get() = endsAt == 0L && pausedMs == 0L

    fun remaining(now: Long): Long =
        if (endsAt == 0L) pausedMs else (endsAt - now).coerceAtLeast(0)
}

internal class WorkshopTimers private constructor(private val context: Context) {
    private val storage = context.getSharedPreferences("workshop_timers", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val mutableTimers = MutableStateFlow(readTimers())
    val timers = mutableTimers.asStateFlow()

    fun add(name: String, durationMs: Long) {
        val timer = WorkshopTimer(UUID.randomUUID().toString(), name, durationMs, System.currentTimeMillis() + durationMs)
        store(listOf(timer) + mutableTimers.value)
        schedule(timer)
    }

    fun pause(timer: WorkshopTimer) {
        val current = mutableTimers.value.firstOrNull { it.id == timer.id && it.endsAt > 0 } ?: return
        val remaining = current.remaining(System.currentTimeMillis())
        if (remaining == 0L) {
            finish(current.id)
            return
        }
        replace(current.copy(endsAt = 0, pausedMs = remaining))
        alarms.cancel(alarmIntent(current.id))
    }

    fun resumeOrRestart(timer: WorkshopTimer) {
        val current = mutableTimers.value.firstOrNull { it.id == timer.id && it.endsAt == 0L } ?: return
        val duration = if (current.finished) current.durationMs else current.pausedMs
        val running = current.copy(endsAt = System.currentTimeMillis() + duration, pausedMs = 0)
        notifications.cancel(current.id, NOTIFICATION_ID)
        replace(running)
        schedule(running)
    }

    fun remove(timer: WorkshopTimer) {
        store(mutableTimers.value.filterNot { it.id == timer.id })
        alarms.cancel(alarmIntent(timer.id))
        notifications.cancel(timer.id, NOTIFICATION_ID)
    }

    fun notificationsEnabled(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        return notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun ensureChannel() {
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Таймеры Мастерской", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    fun exactAlarmsEnabled(): Boolean = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    fun reconcile() {
        val now = System.currentTimeMillis()
        mutableTimers.value.filter { it.endsAt in 1..now }.forEach { finish(it.id) }
    }

    fun restoreAlarms() {
        reconcile()
        mutableTimers.value.filter { it.endsAt > 0 }.forEach(::schedule)
    }

    fun finish(id: String) {
        val current = mutableTimers.value.firstOrNull { it.id == id } ?: return
        if (current.endsAt == 0L || current.endsAt > System.currentTimeMillis()) return
        replace(current.copy(endsAt = 0))
        alarms.cancel(alarmIntent(id))
        if (!notificationsEnabled()) return
        ensureChannel()
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(current.name)
            .setContentText("Время вышло")
            .setContentIntent(openApp())
            .setCategory(Notification.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()
        notifications.notify(id, NOTIFICATION_ID, notification)
    }

    private fun schedule(timer: WorkshopTimer) {
        val action = alarmIntent(timer.id)
        if (exactAlarmsEnabled()) {
            try {
                alarms.setAlarmClock(AlarmManager.AlarmClockInfo(timer.endsAt, openApp()), action)
                return
            } catch (_: SecurityException) {
                // Access can be revoked between checking and scheduling.
            }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timer.endsAt, action)
    }

    private fun alarmIntent(id: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, WorkshopTimerReceiver::class.java).setData(Uri.fromParts("workshop-timer", id, null)),
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE
    )

    private fun replace(timer: WorkshopTimer) = store(mutableTimers.value.map { if (it.id == timer.id) timer else it })

    private fun store(timers: List<WorkshopTimer>) {
        val serialized = JSONArray()
        timers.forEach { timer ->
            serialized.put(JSONObject().put("id", timer.id).put("name", timer.name)
                .put("duration", timer.durationMs).put("endsAt", timer.endsAt).put("paused", timer.pausedMs))
        }
        storage.edit().putString("timers", serialized.toString()).apply()
        mutableTimers.value = timers
    }

    private fun readTimers(): List<WorkshopTimer> {
        val saved = runCatching { JSONArray(storage.getString("timers", "[]")) }.getOrNull() ?: return emptyList()
        return (0 until saved.length()).mapNotNull { index ->
            val item = saved.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            val duration = item.optLong("duration")
            if (id.isBlank() || duration <= 0) return@mapNotNull null
            WorkshopTimer(id, item.optString("name", "Таймер"), duration, item.optLong("endsAt"), item.optLong("paused"))
        }
    }

    companion object {
        const val CHANNEL_ID = "workshop_timer_complete"
        private const val NOTIFICATION_ID = 1
        private var instance: WorkshopTimers? = null

        @Synchronized
        fun get(context: Context): WorkshopTimers =
            instance ?: WorkshopTimers(context.applicationContext).also { instance = it }
    }
}

class WorkshopTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timers = WorkshopTimers.get(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> timers.restoreAlarms()
            else -> intent.data?.schemeSpecificPart?.let(timers::finish)
        }
    }
}
