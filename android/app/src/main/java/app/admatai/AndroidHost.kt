package app.admatai

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build

/** The shared screens' view of the Android timer, widget and alerts. */
class AndroidHost(private val activity: Activity) : Host {
    private val fx = GameSounds(activity.applicationContext)
    override var gameAudio: Boolean
        get() = fx.enabled
        set(value) { fx.enabled = value }
    override fun playCue(name: String, pitch: Float) = fx.play(name,pitch)
    fun release() = fx.close()

    private val store = Store(activity)

    override fun now(): Long = System.currentTimeMillis()

    override fun state() = AppState(store.customId, store.start, store.end, store.startLine, store.alerts)

    override fun minutes(customId: String, fallback: Int) = store.minutes(Custom(customId, "", fallback))

    override fun choose(customId: String) {
        store.customId = customId
        TimerWidget.updateAll(activity)
    }

    override fun setMinutes(customId: String, minutes: Int) {
        store.setMinutes(Custom(customId, "", minutes), minutes)
        TimerWidget.updateAll(activity)
    }

    override fun setAlerts(enabled: Boolean) {
        store.alerts = enabled
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun start() = Timer.start(activity)

    override fun cancel() = Timer.cancel(activity)

    override fun canPinWidget() = true

    override fun pinWidget(): Boolean {
        val manager = AppWidgetManager.getInstance(activity)
        return manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(activity, TimerWidget::class.java), null, null)
    }

    override fun clock(time: Long) = Timer.clock(time)

    override fun opensSettings() = activity.intent?.getStringExtra("demo") == "settings"

    override fun reducedMotion() = false
}
