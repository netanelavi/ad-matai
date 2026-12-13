package app.admatai

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** themes/<id>/theme.json for the shared screens. Code holds no colors of its own. */
class Palette(source: String) {
    private val json = Json.parseToJsonElement(source).jsonObject

    val foam = color("foam")
    val meat = color("meat")
    val dairy = color("dairy")
    val background = color("background")
    val surface = color("surface")
    val ink = color("ink")
    val inkSoft = color("inkSoft")
    val accent = color("accent")
    val onAccent = color("onAccent")

    val checkerSize = number("checker", "size")
    val stripeAlpha = number("checker", "stripeAlpha")
    val waveAmplitude = number("wave", "amplitude")
    val waveLength = number("wave", "length")
    val waveSeconds = number("wave", "seconds")
    val corner = json.getValue("corner").jsonPrimitive.int
    val font = json.getValue("font").jsonPrimitive.content

    fun mascot(customId: String?): String =
        (json.section("mascots")[customId ?: ""] as? JsonObject)?.get("emoji")?.jsonPrimitive?.content ?: "🥛"

    fun floaters(side: String): List<String> =
        json.section("floaters").getValue(side).jsonArray.map { it.jsonPrimitive.content }

    private fun number(section: String, key: String) = json.section(section).getValue(key).jsonPrimitive.float

    private fun color(name: String): Color =
        Color(json.section("colors").getValue(name).jsonPrimitive.content.removePrefix("#").toLong(16) or OPAQUE)

    private fun JsonObject.section(name: String) = getValue(name).jsonObject

    private companion object {
        const val OPAQUE = 0xFF000000L
    }
}
