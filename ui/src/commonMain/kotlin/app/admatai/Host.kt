package app.admatai

/** What the shared screens ask of the phone. Timer, widget and alerts stay native behind this. */
interface Host {
    var gameAudio: Boolean
    fun playCue(name: String, pitch: Float = 1f)
    fun now(): Long
    fun state(): AppState
    fun minutes(customId: String, fallback: Int): Int

    fun choose(customId: String)
    fun setMinutes(customId: String, minutes: Int)
    fun setAlerts(enabled: Boolean)
    fun start()
    fun cancel()

    /** Asks the launcher to add the widget; false when the user has to do it by hand. */
    fun pinWidget(): Boolean
    fun canPinWidget(): Boolean

    fun clock(time: Long): String
    fun opensSettings(): Boolean
    fun reducedMotion(): Boolean
}

/** Times are epoch milliseconds. */
data class AppState(
    val customId: String?,
    val start: Long,
    val end: Long,
    val startLine: String,
    val alerts: Boolean,
) {
    fun phase(now: Long): Phase = when {
        start == 0L -> Phase.IDLE
        now < end -> Phase.RUNNING
        now < end + RELEASED_FOR -> Phase.RELEASED
        else -> Phase.IDLE
    }

    fun fraction(now: Long): Float =
        if (end <= start) 0f else ((now - start).toFloat() / (end - start)).coerceIn(0f, 1f)

    private companion object {
        const val RELEASED_FOR = 60 * 60_000L
    }
}

enum class Phase { IDLE, RUNNING, RELEASED }
