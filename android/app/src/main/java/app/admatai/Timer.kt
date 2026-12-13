package app.admatai

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Phase { IDLE, RUNNING, RELEASED }

/** The single source of truth for the app, the widget and the receivers. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("state", Context.MODE_PRIVATE)

    var customId: String?
        get() = prefs.getString("custom", "sephardi")?.takeUnless { it == "chooser" }
        set(value) = prefs.edit().putString("custom", value ?: "chooser").apply()

    var alerts: Boolean
        get() = prefs.getBoolean("alerts", true)
        set(value) = prefs.edit().putBoolean("alerts", value).apply()

    var start: Long
        get() = prefs.getLong("start", 0)
        set(value) = prefs.edit().putLong("start", value).apply()

    var end: Long
        get() = prefs.getLong("end", 0)
        set(value) = prefs.edit().putLong("end", value).apply()

    var startLine: String
        get() = prefs.getString("startLine", "").orEmpty()
        set(value) = prefs.edit().putString("startLine", value).apply()

    fun minutes(custom: Custom): Int = prefs.getInt("minutes_${custom.id}", custom.minutes)

    fun setMinutes(custom: Custom, value: Int) = prefs.edit().putInt("minutes_${custom.id}", value).apply()

    fun phase(now: Long = System.currentTimeMillis()): Phase = when {
        start == 0L -> Phase.IDLE
        now < end -> Phase.RUNNING
        now < end + RELEASED_FOR -> Phase.RELEASED
        else -> Phase.IDLE
    }

    fun fraction(now: Long = System.currentTimeMillis()): Float =
        if (end <= start) 0f else ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f)

    private companion object {
        const val RELEASED_FOR = 60 * 60_000L
    }
}

/** Starting, stopping and everything scheduled around the countdown. */
object Timer {
    const val ACTION_START = "app.admatai.START"
    const val ACTION_TICK = "app.admatai.TICK"
    const val ACTION_END = "app.admatai.END"

    private const val CHANNEL_RUNNING = "running"
    private const val CHANNEL_DONE = "done"
    private const val ID_RUNNING = 1
    private const val ID_DONE = 2
    private const val TICK = 5 * 60_000L

    fun start(context: Context) {
        val store = Store(context)
        val content = Content.get(context)
        val custom = content.custom(store.customId) ?: return
        if (store.phase() == Phase.RUNNING) return
        val now = System.currentTimeMillis()
        store.start = now
        store.end = now + store.minutes(custom) * 60_000L
        store.startLine = content.line("start", custom.id, store.startLine)
        notifications(context).cancel(ID_DONE)
        Toast.makeText(context, store.startLine, Toast.LENGTH_LONG).show()
        restore(context)
    }

    fun cancel(context: Context) {
        val store = Store(context)
        store.start = 0
        store.end = 0
        alarms(context).cancel(pending(context, ACTION_END))
        alarms(context).cancel(pending(context, ACTION_TICK))
        notifications(context).cancel(ID_RUNNING)
        notifications(context).cancel(ID_DONE)
        TimerWidget.updateAll(context)
    }

    /** Re-creates alarms, notification and widget from the stored state (also after reboot). */
    fun restore(context: Context) {
        if (Store(context).phase() == Phase.RUNNING) {
            scheduleEnd(context)
            showRunning(context)
            scheduleTick(context)
        }
        TimerWidget.updateAll(context)
    }

    fun finish(context: Context) {
        notifications(context).cancel(ID_RUNNING)
        val store = Store(context)
        if (store.phase() == Phase.RUNNING || store.start == 0L) return
        if (!store.alerts) { TimerWidget.updateAll(context); return }
        val content = Content.get(context)
        channels(context)
        notifications(context).notify(
            ID_DONE,
            Notification.Builder(context, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(content.text("doneNotification"))
                .setContentText(content.line("released", store.customId))
                .setContentIntent(open(context))
                .setAutoCancel(true)
                .build(),
        )
        TimerWidget.updateAll(context)
    }

    fun scheduleTick(context: Context) {
        val store = Store(context)
        if (store.phase() != Phase.RUNNING) return
        val at = System.currentTimeMillis() + TICK
        if (at < store.end) {
            alarms(context).setAndAllowWhileIdle(AlarmManager.RTC, at, pending(context, ACTION_TICK))
        }
    }

    fun clock(time: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(time))

    private fun scheduleEnd(context: Context) {
        val manager = alarms(context)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        val end = Store(context).end
        val intent = pending(context, ACTION_END)
        if (exact) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, intent)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, intent)
    }

    private fun showRunning(context: Context) {
        val store = Store(context)
        val content = Content.get(context)
        channels(context)
        notifications(context).notify(
            ID_RUNNING,
            Notification.Builder(context, CHANNEL_RUNNING)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(content.text("running") + " · " + content.text("until") + " " + clock(store.end))
                .setContentText(store.startLine)
                .setContentIntent(open(context))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(true)
                .setWhen(store.end)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setTimeoutAfter(store.end - System.currentTimeMillis())
                .build(),
        )
    }

    private fun channels(context: Context) {
        val content = Content.get(context)
        notifications(context).createNotificationChannel(
            NotificationChannel(CHANNEL_RUNNING, content.text("running"), NotificationManager.IMPORTANCE_LOW),
        )
        notifications(context).createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, content.text("releasedTitle"), NotificationManager.IMPORTANCE_HIGH)
                .apply { enableVibration(true) },
        )
    }

    fun pending(context: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        action.hashCode(),
        Intent(context, TimerReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun open(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun notifications(context: Context) = context.getSystemService(NotificationManager::class.java)
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Timer.ACTION_START -> Timer.start(context)
            Timer.ACTION_END -> Timer.finish(context)
            Timer.ACTION_TICK -> {
                TimerWidget.updateAll(context)
                Timer.scheduleTick(context)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Timer.restore(context)
}
