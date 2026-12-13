package app.admatai

import android.content.Context

@Volatile private var cached: Content? = null

/** The shared wording, loaded from the assets for the widget, notifications and receivers. */
fun Content.Companion.get(context: Context): Content = cached
    ?: parse(context.readAsset("customs.json"), context.readAsset("copy.he.json")).also { cached = it }

fun Context.readAsset(path: String): String = assets.open(path).bufferedReader().use { it.readText() }
