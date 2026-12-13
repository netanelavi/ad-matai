package app.admatai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Custom(val id: String, val name: String, val minutes: Int)

/** All wording and waiting times, read from the JSON files in content/. */
class Content private constructor(
    val customs: List<Custom>,
    val durations: List<Int>,
    private val ui: JSONObject,
    private val lines: JSONObject,
) {
    fun text(key: String): String = ui.optString(key, key)

    fun custom(id: String?): Custom? = customs.firstOrNull { it.id == id }

    fun durationLabel(minutes: Int): String = when (minutes) {
        60 -> text("hour")
        180 -> text("hours3")
        360 -> text("hours6")
        else -> "$minutes " + text("minutes")
    }

    /** Which list of lines fits this point of the wait. */
    fun stage(fraction: Float): String = when {
        fraction < 0.35f -> "early"
        fraction < 0.7f -> "midway"
        fraction < 0.92f -> "near"
        else -> "final"
    }

    /** A line for this moment, never the same one twice in a row. */
    fun line(moment: String, customId: String?, previous: String? = null): String {
        val pool = lines.optJSONObject(moment) ?: return ""
        val all = pool.optJSONArray("all").strings() + pool.optJSONArray(customId ?: "").strings()
        return all.filter { it != previous }.randomOrNull() ?: previous.orEmpty()
    }

    companion object {
        @Volatile private var cached: Content? = null

        fun get(context: Context): Content = cached ?: load(context).also { cached = it }

        private fun load(context: Context): Content {
            val customs = JSONObject(context.readAsset("customs.json"))
            val copy = JSONObject(context.readAsset("copy.he.json"))
            val list = customs.getJSONArray("customs")
            val durations = customs.getJSONArray("durations")
            return Content(
                (0 until list.length()).map {
                    val c = list.getJSONObject(it)
                    Custom(c.getString("id"), c.getString("name"), c.getInt("minutes"))
                },
                (0 until durations.length()).map { durations.getInt(it) },
                copy.getJSONObject("ui"),
                copy.getJSONObject("lines"),
            )
        }
    }
}

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { getString(it) }

fun Context.readAsset(path: String): String = assets.open(path).bufferedReader().use { it.readText() }
