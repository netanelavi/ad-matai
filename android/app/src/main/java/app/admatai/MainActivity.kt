package app.admatai

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var version by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyDemo(intent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && intent.getStringExtra("demo") == null) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        setContent { App(version) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        applyDemo(intent)
        version++
    }

    override fun onResume() {
        super.onResume()
        Timer.restore(this)
        version++
    }

    /** `--es demo <screen>` puts the app on one screen, for CI screenshots. */
    private fun applyDemo(intent: Intent) {
        val demo = intent.getStringExtra("demo") ?: return
        val store = Store(this)
        val now = System.currentTimeMillis()
        val hour = 60 * 60_000L
        if (demo == "pin" && AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported) {
            AppWidgetManager.getInstance(this)
                .requestPinAppWidget(ComponentName(this, TimerWidget::class.java), null, null)
        }
        store.customId = if (demo == "chooser") null else "sephardi"
        store.startLine = Content.get(this).line("start", "sephardi")
        store.start = when (demo) {
            "running" -> now - 3 * hour
            "near" -> now - hour * 11 / 2
            "released" -> now - 6 * hour - 60_000
            else -> 0L
        }
        store.end = if (store.start == 0L) 0L else store.start + 6 * hour
        Timer.restore(this)
    }
}
