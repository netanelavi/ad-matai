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
import android.graphics.RadialGradient
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.BitmapFactory
import kotlin.math.abs
import kotlin.math.sqrt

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
        val amplitude = minOf(theme.waveAmplitude * scale, h * fraction * .53f, h * (1-fraction) * .53f)
        val length = theme.waveLength * scale
        val level = if (fraction >= 1f) 0f else h * (1f - fraction)
        val surface = Path()
        fun height(x: Float): Float {
            val angle = (x / length + shift) * 2 * PI
            val sample = (x / w * 96).coerceIn(0f,95.999f)
            val index = sample.toInt()
            val displacement = if (ripple == null) 0f else
                ripple[index] + (sample-index)*(ripple[index+1]-ripple[index])
            return level + amplitude * (sin(angle) + 0.22 * sin(2 * angle - 6 * PI * shift)).toFloat() +
                displacement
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
        // The far side of the water runs out of phase with the foreground swell.
        val back = Path()
        back.moveTo(0f,h)
        for (ix in 0..100) {
            val sx = ix*w/100
            val sy = level + amplitude*(.68f*sin(2*PI*(sx/length-shift)).toFloat()-.50f)
            back.lineTo(sx,sy)
        }
        back.lineTo(w,h)
        back.close()
        paint.color = theme.foam
        paint.alpha = 95
        canvas.drawPath(back,paint)
        canvas.save()
        canvas.clipPath(body)
        cloth(canvas, w, h, theme.dairy, theme, cell)
        val tint = Paint(Paint.ANTI_ALIAS_FLAG)
        tint.shader = LinearGradient(0f,level-amplitude,0f,level+maxOf(h*.40f,1f),
            theme.foam,theme.dairy,Shader.TileMode.CLAMP)
        tint.alpha = 126
        canvas.drawRect(0f,0f,w,h,tint)
        canvas.restore()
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
        paint.alpha = 115
        for (i in 0..5) {
            val rise = (shift + i * 0.17f) % 1f
            val y = h - rise * (h - level)
            val bx = w * (.11f + .15f*i + .023f*sin(shift*2*PI+i).toFloat())
            val radius = (3f+i%3*2f)*scale
            if (y < height(bx)+radius) continue
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = scale
            canvas.drawCircle(bx,y,radius,paint)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(bx-radius*.32f,y-radius*.35f,radius*.22f,paint)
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
        private val frames = intArrayOf(R.id.sea0, R.id.sea1, R.id.sea2, R.id.sea3, R.id.sea4, R.id.sea5, R.id.sea6, R.id.sea7, R.id.sea8, R.id.sea9, R.id.sea10, R.id.sea11)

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
            val views = RemoteViews(context.packageName, R.layout.widget)
            val edge = minOf(width,height)
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                for (item in intArrayOf(R.id.orb)) {
                    views.setViewLayoutWidth(item,edge.toFloat(),android.util.TypedValue.COMPLEX_UNIT_DIP)
                    views.setViewLayoutHeight(item,edge.toFloat(),android.util.TypedValue.COMPLEX_UNIT_DIP)
                }
            }
            // Only the water is repeated. Keep text, artwork and the live clock above it.
            val screen = context.resources.displayMetrics
            val limit = sqrt(screen.widthPixels.toDouble()*screen.heightPixels*.72 / frames.size).toInt()
            val dim = minOf(288, limit, (edge*density).toInt())
            val progress = when (phase) {
                Phase.IDLE -> 1f
                Phase.RUNNING -> store.fraction().coerceIn(.075f,.945f)
                Phase.RELEASED -> 1f
            }
            val theme = Theme.get(context)
            for ((n,viewId) in frames.withIndex()) {
                val image = Bitmap.createBitmap(dim,dim,Bitmap.Config.ARGB_8888)
                val layer = Canvas(image)
                val d = dim.toFloat()
                layer.clipPath(Path().apply { addCircle(d/2,d/2,d*.481f,Path.Direction.CW) })
                val t = n.toFloat()/frames.size
                Scene.liquid(layer,d,d,progress,t,theme,d/184)
                val pearl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.ink }
                for (j in 0..6) {
                    val u = (t+j*.143f)%1
                    val x = d*((if(j%2==0) .16f else .84f)+.032f*sin(2*PI*u+j).toFloat())
                    val y = d*(.87f-.74f*u)
                    val r = d*(.013f+.006f*(j%3))
                    pearl.style = Paint.Style.STROKE
                    pearl.strokeWidth=d*.005f
                    pearl.alpha = (180*sin(PI*u)).toInt()
                    layer.drawCircle(x,y,r,pearl)
                    pearl.style=Paint.Style.FILL
                    layer.drawCircle(x-r*.28f,y-r*.4f,r*.27f,pearl)
                }
                views.setImageViewBitmap(viewId,image)
            }
            views.setImageViewBitmap(R.id.scene, glass(context,store,phase,minOf(492,(edge*density).toInt())))
            views.setTextViewTextSize(R.id.chrono,android.util.TypedValue.COMPLEX_UNIT_DIP,edge*.155f)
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

        private fun glass(context: Context, store: Store, phase: Phase, size: Int): Bitmap {
            val theme = Theme.get(context)
            val content = Content.get(context)
            val b = Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
            val canvas = Canvas(b)
            canvas.scale(size/200f,size/200f)
            fun alpha(color: Int, a: Int) = (color and 0xffffff) or (a shl 24)
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            p.shader = RadialGradient(100f,100f,98f,
                intArrayOf(alpha(theme.background,5),alpha(theme.background,12),alpha(theme.background,80),
                    alpha(theme.ink,120),alpha(theme.ink,20)),
                floatArrayOf(0f,.72f,.89f,.966f,1f),Shader.TileMode.CLAMP)
            canvas.drawCircle(100f,100f,98f,p)
            p.style=Paint.Style.STROKE
            p.strokeWidth=5f
            p.shader=LinearGradient(30f,12f,162f,181f,intArrayOf(theme.ink,alpha(theme.ink,105),
                theme.ink,theme.foam,theme.ink),null,Shader.TileMode.CLAMP)
            canvas.drawCircle(100f,100f,96f,p)
            p.shader=null
            p.color=theme.ink
            p.strokeCap=Paint.Cap.ROUND
            p.strokeWidth=1f
            p.alpha=155
            canvas.drawCircle(100f,100f,90f,p)
            p.alpha=245
            p.strokeWidth=4.5f
            canvas.drawArc(14f,14f,186f,186f,210f,37f,false,p)
            p.strokeWidth=2.5f
            canvas.drawArc(13f,13f,187f,187f,31f,27f,false,p)
            p.style=Paint.Style.FILL
            p.alpha=255
            val running = phase == Phase.RUNNING
            val pair = if(running) (store.fraction()*4).toInt().coerceIn(0,3) else 0
            val sprite=context.assets.open("tablecloth/pair$pair.png").use { BitmapFactory.decodeStream(it) }
            fun character(frame:Int, rect:RectF) {
                val src=android.graphics.Rect(256*frame,0,256*(frame+1),256)
                canvas.drawBitmap(sprite,src,rect,p)
            }
            character(if(running) 3 else 1, if(running) RectF(105f,36f,146f,77f) else RectF(110f,42f,162f,94f))
            character(if(running) 0 else 2, if(running) RectF(49f,17f,111f,79f) else RectF(35f,17f,116f,98f))
            p.typeface=theme.typeface(context)
            p.textAlign=Paint.Align.CENTER
            fun caption(s:String, cy:Float, maxWidth:Float, font:Float) {
                p.textSize=font
                val measured=p.measureText(s)
                if(measured>maxWidth) p.textSize*=maxWidth/measured
                canvas.drawText(s,100f,cy-(p.ascent()+p.descent())/2,p)
            }
            if (running) {
                p.color=theme.background
                p.alpha=108
                canvas.drawRoundRect(RectF(23f,80f,177f,120f),20f,20f,p)
                p.color=theme.ink
                p.setShadowLayer(4f,0f,2f,theme.background)
                caption(content.text("until")+" "+Timer.clock(store.end),136f,135f,16f)
                caption(content.line(content.stage(store.fraction()),store.customId),157f,110f,12f)
            } else {
                p.color=theme.ink
                caption(content.text("releasedTitle"),110f,115f,19f)
                p.color=theme.accent
                canvas.drawRoundRect(RectF(34f,124f,166f,160f),18f,18f,p)
                p.color=theme.onAccent
                caption(content.text("start"),142f,118f,19f)
            }
            return b
        }
    }
}
