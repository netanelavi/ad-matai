package app.admatai

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.exp
import kotlin.math.abs
import kotlin.math.cos

/** The tablecloth-and-liquid drawing, shared by the app and the widget bitmap. */
object Scene {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun cloth(canvas: Canvas, w: Float, h: Float, base: Int, theme: Theme, cell: Float) {
        paint.style = Paint.Style.FILL
        paint.color = base
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.color = theme.ink
        paint.alpha = (theme.stripeAlpha * 255).toInt()
        canvas.save()
        canvas.rotate(11f, w / 2, h / 2)
        var x = -cell * 8
        while (x < w + cell * 8) {
            canvas.drawRect(x, -h, x + cell, 2*h, paint)
            x += cell * 2
        }
        var y = -cell * 8
        while (y < h + cell * 8) {
            canvas.drawRect(-w, y, 2*w, y + cell, paint)
            y += cell * 2
        }
        canvas.restore()
        paint.alpha = 255
    }

    /** Meat on top, dairy rising from the bottom; [shift] in 0..1 moves the wave. */
    fun liquid(canvas: Canvas, w: Float, h: Float, fraction: Float, shift: Float, theme: Theme, scale: Float, ripple: FloatArray? = null) {
        val cell = theme.checkerSize * scale
        cloth(canvas, w, h, theme.meat, theme, cell)
        if (fraction <= 0f) return
        val amplitude = if (fraction >= 1f) 0f else theme.waveAmplitude * scale
        val length = theme.waveLength * scale
        val level = if (fraction >= 1f) 0f else h * (1f - fraction)
        val surface = Path()
        fun height(x: Float): Float {
            val angle = (x / length + shift) * 2 * PI
            val index = (x / w * 96).toInt().coerceIn(0, 96)
            return level + amplitude * (sin(angle) + 0.45 * sin(2 * angle - 6 * PI * shift)).toFloat() +
                (ripple?.get(index) ?: 0f)
        }
        var x = 0f
        surface.moveTo(0f, height(0f))
        while (x <= w + 8f) {
            surface.lineTo(x, height(x))
            x += 4f
        }
        val body = Path(surface).apply {
            lineTo(w + 8f, h)
            lineTo(0f, h)
            close()
        }
        canvas.save()
        canvas.clipPath(body)
        cloth(canvas, w, h, theme.dairy, theme, cell)
        canvas.restore()
        if (fraction < 1f) {
            paint.style = Paint.Style.STROKE
            paint.color = theme.foam
            paint.alpha = 135
            paint.strokeWidth = 12f * scale
            canvas.drawPath(surface, paint)
            paint.strokeWidth = 3f * scale
            paint.color = theme.ink
            canvas.drawPath(surface, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = theme.ink
        if (fraction < 1f) {
            for (i in 0..6) {
                val dx = w * (i + .5f) / 7
                val age = (shift + i / 7f) % 1f
                val levelAtDrop = height(dx)
                paint.color = theme.ink
                paint.alpha = 175
                if (age < .8f) {
                    val dy = levelAtDrop * age * age / .64f
                    canvas.drawOval(dx-3*scale, dy-7*scale, dx+3*scale, dy+5*scale, paint)
                } else {
                    val r = (age-.8f)*135*scale
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = scale
                    paint.alpha = ((1-age)*800).toInt()
                    canvas.drawOval(dx-r,levelAtDrop-r*.24f,dx+r,levelAtDrop+r*.24f,paint)
                    paint.style = Paint.Style.FILL
                }
            }
        }
        paint.alpha = 110
        for (i in 0..5) {
            val rise = (shift + i * 0.17f) % 1f
            val y = h - rise * (h - level)
            canvas.drawCircle(w * (0.12f + 0.15f * i), y, (3f + i % 3 * 2f) * scale, paint)
        }
        paint.alpha = 255
    }
}

/** The live home-screen widget: one tap starts, then it counts down while blue rises. */
class TimerWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        ids.forEach { render(context, manager, it) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        render(context, manager, id)

    companion object {
        private const val MAX_PX = 560

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, TimerWidget::class.java))
                .forEach { render(context, manager, it) }
        }

        private fun render(context: Context, manager: AppWidgetManager, id: Int) {
            val store = Store(context)
            val phase = store.phase()
            val options = manager.getAppWidgetOptions(id)
            val density = context.resources.displayMetrics.density
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150).coerceAtLeast(110)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150).coerceAtLeast(110)
            val shrink = minOf(1f, MAX_PX / (maxOf(width, height) * density))
            val unit = density * shrink

            val views = RemoteViews(context.packageName, R.layout.widget)
            views.setImageViewBitmap(R.id.scene, draw(context, store, phase, width * unit, height * unit, unit))
            if (phase == Phase.RUNNING) {
                val base = SystemClock.elapsedRealtime() + (store.end - System.currentTimeMillis())
                views.setViewVisibility(R.id.chrono, View.VISIBLE)
                views.setChronometerCountDown(R.id.chrono, true)
                views.setChronometer(R.id.chrono, base, null, true)
                views.setTextColor(R.id.chrono, Theme.get(context).ink)
            } else {
                views.setViewVisibility(R.id.chrono, View.GONE)
            }
            val startsOnTap = phase != Phase.RUNNING && store.customId != null
            views.setOnClickPendingIntent(
                R.id.root,
                if (startsOnTap) Timer.pending(context, Timer.ACTION_START) else Timer.open(context),
            )
            manager.updateAppWidget(id, views)
        }

        private fun draw(context: Context, store: Store, phase: Phase, w: Float, h: Float, unit: Float): Bitmap {
            val theme = Theme.get(context)
            val content = Content.get(context)
            val bitmap = Bitmap.createBitmap(w.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val round = theme.corner * unit
            canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w, h), round, round, Path.Direction.CW) })

            val fraction = when (phase) {
                Phase.IDLE -> 0f
                Phase.RUNNING -> store.fraction().coerceAtLeast(0.06f)
                Phase.RELEASED -> 1f
            }
            Scene.liquid(canvas, w, h, fraction, fraction * 7f % 1f, theme, unit * 0.7f)

            val art = if (phase == Phase.RELEASED) "milk" else "schnitzel"
            val sprite = context.assets.open("tablecloth/$art.png").use { android.graphics.BitmapFactory.decodeStream(it) }
            val side = minOf(h * (if (phase == Phase.RUNNING) .31f else .48f), w * .65f)
            val top = h * (if (phase == Phase.RUNNING) .045f else .07f)
            canvas.drawBitmap(sprite, null, RectF((w-side)/2, top, (w+side)/2, top+side), Paint(Paint.FILTER_BITMAP_FLAG))
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = theme.typeface(context)
                textAlign = Paint.Align.CENTER
                color = theme.ink
                setShadowLayer(4f * unit, 0f, 2f * unit, theme.background)
            }
            fun write(value: String, y: Float, size: Float) {
                text.textSize = size * unit
                val max = w - 16f * unit
                val measured = text.measureText(value)
                if (measured > max) text.textSize *= max / measured
                canvas.drawText(value, w / 2, y, text)
            }

            when (phase) {
                Phase.IDLE -> {
                    val pillHeight = minOf(h*.30f, 55f*unit)
                    val pill = RectF(10f * unit, h*.735f-pillHeight/2, w - 10f * unit, h*.735f+pillHeight/2)
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accent }
                    canvas.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, fill)
                    text.clearShadowLayer()
                    text.color = theme.onAccent
                    write(content.text("start"), pill.centerY() + 6f * unit, 17f)
                }
                Phase.RUNNING -> {
                    val endLabel = content.text("until") + " " + Timer.clock(store.end)
                    val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.background; alpha = 135 }
                    val footer = RectF(7*unit,h*.625f,w-7*unit,h*.89f)
                    canvas.drawRoundRect(footer,14*unit,14*unit,shade)
                    write(endLabel, h * (if (h > 150*unit) .73f else .80f), 14f)
                    val line = content.line(content.stage(store.fraction()), store.customId)
                    if (h > 150*unit) write(line, h * .845f, 12f)
                }
                Phase.RELEASED -> {
                    write(content.text("releasedTitle"), h * 0.71f, 24f)
                    write(content.text("start"), h * 0.89f, 13f)
                }
            }
            return bitmap
        }
    }
}
