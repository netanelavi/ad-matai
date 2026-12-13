package app.admatai

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin

internal fun DrawScope.cloth(base: Color, look: Palette) {
    val cell = look.checkerSize * density
    val stripe = look.ink.copy(alpha = look.stripeAlpha)
    val w = size.width
    val h = size.height
    drawRect(base)
    rotate(11f) {
        var x = -cell * 8
        while (x < w + cell * 8) {
            drawRect(stripe, Offset(x, -h), Size(cell, 3 * h))
            x += cell * 2
        }
        var y = -cell * 8
        while (y < h + cell * 8) {
            drawRect(stripe, Offset(-w, y), Size(3 * w, cell))
            y += cell * 2
        }
    }
}

/** Meat on top, dairy rising from the bottom; [shift] in 0..1 moves the wave. */
fun DrawScope.liquid(fraction: Float, shift: Float, look: Palette, ripple: FloatArray?) {
    val w = size.width
    val h = size.height
    val scale = density
    cloth(look.meat, look)
    if (fraction <= 0f) return
    val amplitude = minOf(look.waveAmplitude * scale, h * fraction * .53f, h * (1-fraction) * .53f)
    val length = look.waveLength * scale
    val level = if (fraction >= 1f) 0f else h * (1f - fraction)
    fun height(x: Float): Float {
        val angle = (x / length + shift) * 2 * PI
        val sample = (x / w * 96).coerceIn(0f,95.999f)
        val index = sample.toInt()
        val displacement = if (ripple == null) 0f else
            ripple[index] + (sample-index)*(ripple[index+1]-ripple[index])
        return level + amplitude * (sin(angle) + .22 * sin(2*angle-6*PI*shift)).toFloat() + displacement
    }
    val surface = Path()
    surface.moveTo(0f, height(0f))
    var x = 0f
    while (x <= w + 8f) {
        surface.lineTo(x, height(x))
        x += 4f
    }
    val body = Path().apply {
        addPath(surface)
        lineTo(w + 8f, h)
        lineTo(0f, h)
        close()
    }
    val back = Path().apply {
        moveTo(0f,h)
        for (i in 0..100) {
            val sx = w*i/100
            lineTo(sx,level+amplitude*(.68f*sin(2*PI*(sx/length-shift)).toFloat()-.5f))
        }
        lineTo(w,h)
        close()
    }
    drawPath(back,look.foam.copy(alpha=.37f))
    clipPath(body) {
        cloth(look.dairy,look)
        drawRect(Brush.verticalGradient(listOf(look.foam,look.dairy),
            startY=level-amplitude,endY=level+h*.40f),alpha=.49f)
    }
    if (fraction < 1f) {
        for (i in 0..6) {
            val dx = w * (i + .5f) / 7
            val age = (shift + i / 7f) % 1f
            val surfaceAtDrop = height(dx)
            if (age < .8f) {
                val dy = surfaceAtDrop * age * age / .64f
                drawOval(look.ink.copy(alpha = 0.69f), Offset(dx - 3 * scale, dy - 7 * scale), Size(6 * scale, 12 * scale))
            } else {
                val r = (age - .8f) * 135 * scale
                drawOval(
                    look.ink.copy(alpha = ((1 - age) * 3.1f).coerceIn(0f, 1f)),
                    Offset(dx - r, surfaceAtDrop - r * .24f), Size(2 * r, r * .48f), style = Stroke(scale),
                )
            }
        }
    }
    for (i in 0..5) {
        val rise = (shift + i * 0.17f) % 1f
        drawCircle(look.ink.copy(alpha = 0.43f), (3f + i % 3 * 2f) * scale, Offset(w * (0.12f + 0.15f * i), h - rise * (h - level)))
    }
}
