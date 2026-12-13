package app.admatai

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface

class MainActivity : ComponentActivity() {
    private val host by lazy { AndroidHost(this) }
    private var version by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyDemo(intent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && intent.getStringExtra("demo") == null) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        val platform = Platform(
            host = host,
            // In the APK the content and themes folders are the asset roots.
            read = { path -> assets.open(path.substringAfter('/')).use { it.readBytes() } },
            image = { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size).asImageBitmap() },
            font = FontFamily(Typeface(Theme.get(this).typeface(this))),
            back = { onBack -> BackHandler(onBack = onBack) },
        )
        setContent { App(platform, version) }
    }

    override fun onDestroy() {
        host.release()
        super.onDestroy()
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
