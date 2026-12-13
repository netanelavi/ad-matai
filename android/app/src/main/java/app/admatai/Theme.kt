package app.admatai

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import org.json.JSONObject
import java.io.File

/** Everything visual comes from themes/<id>/theme.json. Code holds no colors of its own. */
class Theme private constructor(private val json: JSONObject, private val dir: String) {
    val meat = color("meat")
    val dairy = color("dairy")
    val background = color("background")
    val surface = color("surface")
    val ink = color("ink")
    val inkSoft = color("inkSoft")
    val accent = color("accent")
    val onAccent = color("onAccent")

    val checkerSize = json.getJSONObject("checker").getDouble("size").toFloat()
    val stripeAlpha = json.getJSONObject("checker").getDouble("stripeAlpha").toFloat()
    val waveAmplitude = json.getJSONObject("wave").getDouble("amplitude").toFloat()
    val waveLength = json.getJSONObject("wave").getDouble("length").toFloat()
    val waveSeconds = json.getJSONObject("wave").getDouble("seconds").toFloat()
    val corner = json.getInt("corner")

    fun mascot(customId: String?): String =
        json.getJSONObject("mascots").optJSONObject(customId ?: "")?.optString("emoji") ?: "🥛"

    fun floaters(side: String): List<String> =
        json.getJSONObject("floaters").getJSONArray(side).let { list -> (0 until list.length()).map(list::getString) }

    private fun color(name: String) = Color.parseColor(json.getJSONObject("colors").getString(name))

    /** The user's own font file if one was picked, otherwise the theme font. */
    fun typeface(context: Context, weight: Int = 800): Typeface {
        val own = userFont(context)
        if (own.exists()) Typeface.Builder(own).build()?.let { return it }
        return Typeface.Builder(context.assets, "$dir/${json.getString("font")}")
            .setFontVariationSettings("'wght' $weight")
            .build() ?: Typeface.DEFAULT_BOLD
    }

    companion object {
        @Volatile private var cached: Theme? = null

        fun get(context: Context, id: String = "tablecloth"): Theme = cached
            ?: Theme(JSONObject(context.readAsset("$id/theme.json")), id).also { cached = it }

        fun userFont(context: Context) = File(context.filesDir, "user-font")
    }
}
