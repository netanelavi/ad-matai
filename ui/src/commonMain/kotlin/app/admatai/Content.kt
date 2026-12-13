package app.admatai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class Custom(val id: String, val name: String, val minutes: Int)

/** All wording and waiting times, read from the JSON files in content/. */
class Content private constructor(
    val customs: List<Custom>,
    val durations: List<Int>,
    private val ui: JsonObject,
    private val lines: JsonObject,
) {
    fun text(key: String): String = ui[key]?.jsonPrimitive?.content ?: key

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
        val pool = lines[moment] as? JsonObject ?: return ""
        val all = pool["all"].strings() + pool[customId ?: ""].strings()
        return all.filter { it != previous }.randomOrNull() ?: previous.orEmpty()
    }

    companion object {
        fun parse(customsJson: String, copyJson: String): Content {
            val customs = Json.parseToJsonElement(customsJson).jsonObject
            val copy = Json.parseToJsonElement(copyJson).jsonObject
            return Content(
                customs.getValue("customs").jsonArray.map {
                    val c = it.jsonObject
                    Custom(
                        c.getValue("id").jsonPrimitive.content,
                        c.getValue("name").jsonPrimitive.content,
                        c.getValue("minutes").jsonPrimitive.int,
                    )
                },
                customs.getValue("durations").jsonArray.map { it.jsonPrimitive.int },
                copy.getValue("ui").jsonObject,
                copy.getValue("lines").jsonObject,
            )
        }
    }
}

private fun JsonElement?.strings(): List<String> =
    (this as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()
