package app.admatai

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File

/** Theme and wording handed to every screen. */
private class Look(context: Context) {
    val theme = Theme.get(context)
    val content = Content.get(context)
    val store = Store(context)
    val font = FontFamily(Typeface(theme.typeface(context)))
    val meat = Color(theme.meat)
    val dairy = Color(theme.dairy)
    val background = Color(theme.background)
    val surface = Color(theme.surface)
    val ink = Color(theme.ink)
    val inkSoft = Color(theme.inkSoft)
    val accent = Color(theme.accent)
    val onAccent = Color(theme.onAccent)
}

@Composable
fun App(version: Int) {
    val context = LocalContext.current
    var changes by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val look = remember(changes) { Look(context) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    val store = look.store
    // Reading version and changes here makes the screen recompose after a change or a resume.
    val screen = if (version + changes >= 0 && store.customId == null) "chooser"
    else store.phase(maxOf(now, System.currentTimeMillis())).name

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(look.background)) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    (fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.9f)) togetherWith
                        (fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 1.1f))
                },
                label = "screen",
            ) { target ->
                when (target) {
                    "chooser" -> Chooser(look) { look.store.customId = it; TimerWidget.updateAll(context); changes++ }
                    Phase.RUNNING.name -> Running(look, now) { Timer.cancel(context); changes++ }
                    Phase.RELEASED.name -> Released(look) { Timer.cancel(context); changes++ }
                    else -> Home(look) { Timer.start(context); changes++ }
                }
            }
            if (screen != "chooser") {
                Label(
                    look, "⚙️", 26,
                    Modifier.safeDrawingPadding().align(Alignment.TopEnd)
                        .clickable { settings = true }.padding(18.dp),
                )
            }
            if (settings) {
                BackHandler { settings = false }
                Settings(look, onClose = { settings = false }) { changes++ }
            }
        }
    }
}

@Composable
private fun Label(
    look: Look,
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = look.ink,
) = BasicText(
    text = text,
    modifier = modifier,
    style = TextStyle(color = color, fontSize = size.sp, fontFamily = look.font, textAlign = TextAlign.Center),
)

/** A pill that squishes when pressed. */
@Composable
private fun Squishy(look: Look, text: String, fill: Color, ink: Color, size: Int = 20, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.9f else 1f, spring(Spring.DampingRatioHighBouncy), label = "squish",
    )
    Box(
        Modifier.scale(scale).clip(RoundedCornerShape(look.theme.corner.dp)).background(fill)
            .clickable(source, null, onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
    ) { Label(look, text, size, color = ink) }
}

/** 0..1 looping, drives the wave and the bouncing mascot. */
@Composable
private fun loop(seconds: Float, reverse: Boolean = false): Float {
    val value by rememberInfiniteTransition(label = "loop").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween((seconds * 1000).toInt(), easing = LinearEasing),
            if (reverse) RepeatMode.Reverse else RepeatMode.Restart,
        ),
        label = "value",
    )
    return value
}

@Composable
private fun Liquid(look: Look, fraction: Float, modifier: Modifier) {
    val shift = loop(look.theme.waveSeconds)
    val density = LocalDensity.current.density
    Canvas(modifier) {
        drawIntoCanvas {
            it.nativeCanvas.save()
            it.nativeCanvas.clipRect(0f, 0f, size.width, size.height)
            Scene.liquid(it.nativeCanvas, size.width, size.height, fraction, shift, look.theme, density)
            it.nativeCanvas.restore()
        }
    }
}

@Composable
private fun Mascot(look: Look, size: Int, customId: String? = look.store.customId) {
    val bounce = loop(0.55f, reverse = true)
    Label(look, look.theme.mascot(customId), size, Modifier.offset(y = (-10 * bounce).dp).scale(1f + 0.06f * bounce))
}

@Composable
private fun Screen(content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)

@Composable
private fun Spread(content: @Composable () -> Unit) = Column(
    Modifier.safeDrawingPadding().fillMaxSize().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.SpaceEvenly,
) { content() }

@Composable
private fun Chooser(look: Look, onPick: (String) -> Unit) = Screen {
    Spread {
        Label(look, look.content.text("who"), 30)
        look.content.customs.forEachIndexed { index, custom ->
            val fill = listOf(look.meat, look.dairy, look.surface)[index % 3]
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(look.theme.corner.dp)).background(fill)
                    .border(3.dp, look.ink, RoundedCornerShape(look.theme.corner.dp))
                    .clickable { onPick(custom.id) }.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Mascot(look, 52, custom.id)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Label(look, custom.name, 30)
                    Label(look, look.content.durationLabel(look.store.minutes(custom)), 16, color = look.inkSoft)
                }
            }
        }
    }
}

@Composable
private fun Home(look: Look, onStart: () -> Unit) = Screen {
    Liquid(look, 0f, Modifier.fillMaxSize())
    Spread {
        Label(look, look.content.text("appName"), 32)
        Mascot(look, 90)
        val source = remember { MutableInteractionSource() }
        val pressed by source.collectIsPressedAsState()
        val breathe = loop(1.2f, reverse = true)
        val scale by animateFloatAsState(
            if (pressed) 0.85f else 1f, spring(Spring.DampingRatioHighBouncy), label = "press",
        )
        Box(
            Modifier.size(240.dp).scale(scale * (1f + 0.03f * breathe)).clip(CircleShape).background(look.accent)
                .border(8.dp, look.ink, CircleShape).clickable(source, null, onClick = onStart),
            contentAlignment = Alignment.Center,
        ) { Label(look, look.content.text("start"), 34, color = look.onAccent) }
    }
}

@Composable
private fun Running(look: Look, now: Long, onCancel: () -> Unit) = Screen {
    val store = look.store
    var line by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val halfway = remember { look.content.line("midway", store.customId) }
    val left = ((store.end - now) / 1000).coerceAtLeast(0)
    Spread {
        Label(look, look.content.text("running"), 30)
        Box(
            Modifier.fillMaxWidth(0.92f).aspectRatio(1f).clip(CircleShape).border(8.dp, look.ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Liquid(look, store.fraction(now).coerceAtLeast(0.06f), Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label(look, "%d:%02d:%02d".format(left / 3600, left / 60 % 60, left % 60), 54)
                Label(look, look.content.text("until") + " " + Timer.clock(store.end), 18)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mascot(look, 50)
            Spacer(Modifier.width(12.dp))
            val said = line ?: if (store.fraction(now) < 0.5f) store.startLine else halfway
            AnimatedContent(
                targetState = said,
                transitionSpec = { scaleIn(spring(Spring.DampingRatioMediumBouncy)) togetherWith fadeOut() },
                label = "bubble",
            ) {
                Box(Modifier.clip(RoundedCornerShape(22.dp)).background(look.surface).padding(14.dp)) {
                    Label(look, it, 18)
                }
            }
        }
        Squishy(look, look.content.text("ask"), look.accent, look.onAccent, 24) {
            line = look.content.line("ask", store.customId, line)
        }
        Label(
            look, look.content.text(if (confirm) "cancelConfirm" else "cancel"), 15,
            Modifier.clickable { if (confirm) onCancel() else confirm = true }.padding(8.dp), look.inkSoft,
        )
    }
}

@Composable
private fun Released(look: Look, onAgain: () -> Unit) = Screen {
    Liquid(look, 1f, Modifier.fillMaxSize())
    Confetti(look)
    val line = remember { look.content.line("released", look.store.customId) }
    Spread {
        Label(look, look.content.text("releasedTitle"), 76)
        Mascot(look, 110)
        Label(look, line, 24)
        Label(look, look.content.text("releasedSub"), 18)
        Squishy(look, look.content.text("again"), look.accent, look.onAccent, onClick = onAgain)
    }
}

@Composable
private fun Confetti(look: Look) {
    val t = loop(3.5f)
    val colors = listOf(look.accent, look.ink, look.meat, look.inkSoft)
    Canvas(Modifier.fillMaxSize()) {
        for (i in 0 until 70) {
            val x = size.width * ((i * 0.6180339f) % 1f)
            val y = size.height * ((t + i * 0.137f) % 1f)
            drawCircle(colors[i % colors.size], (4 + i % 5) * density, Offset(x, y))
        }
    }
}

@Composable
private fun Settings(look: Look, onClose: () -> Unit, onChange: () -> Unit) {
    val context = LocalContext.current
    val store = look.store
    val content = look.content
    var note by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            note = if (importFont(context, uri)) "" else content.text("fontError")
            TimerWidget.updateAll(context)
            onChange()
        }
    }
    val current = content.custom(store.customId) ?: return
    Box(Modifier.fillMaxSize().background(look.background.copy(alpha = 0.6f)).clickable(onClick = onClose)) {
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = look.theme.corner.dp, topEnd = look.theme.corner.dp))
                .background(look.surface).clickable(enabled = false) {}.safeDrawingPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Label(look, content.text("settings"), 26)
            Spacer(Modifier.height(16.dp))
            Label(look, content.text("custom"), 16, color = look.inkSoft)
            Choices(look, content.customs.map { it.name }, content.customs.indexOf(current)) {
                store.customId = content.customs[it].id
                TimerWidget.updateAll(context)
                onChange()
            }
            Label(look, content.text("wait"), 16, color = look.inkSoft)
            Choices(
                look,
                content.durations.map { content.durationLabel(it) },
                content.durations.indexOf(store.minutes(current)),
            ) {
                val minutes = content.durations[it]
                if (minutes == 360 && store.minutes(current) != 360) note = content.line("switchedToSix", current.id)
                store.setMinutes(current, minutes)
                onChange()
            }
            Squishy(look, content.text("font"), look.accent, look.onAccent, 17) { picker.launch(arrayOf("*/*")) }
            Label(
                look, content.text("fontReset"), 15,
                Modifier.clickable {
                    Theme.userFont(context).delete()
                    TimerWidget.updateAll(context)
                    onChange()
                }.padding(10.dp),
                look.inkSoft,
            )
            if (note.isNotEmpty()) Label(look, note, 17, Modifier.padding(8.dp), look.accent)
            Squishy(look, content.text("close"), look.background, look.ink, 17, onClose)
        }
    }
}

@Composable
private fun Choices(look: Look, names: List<String>, selected: Int, onPick: (Int) -> Unit) =
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { i, name ->
            Box(
                Modifier.clip(RoundedCornerShape(18.dp)).background(if (i == selected) look.accent else look.background)
                    .clickable { onPick(i) }.padding(horizontal = 14.dp, vertical = 10.dp),
            ) { Label(look, name, 16, color = if (i == selected) look.onAccent else look.ink) }
        }
    }

private fun importFont(context: Context, uri: Uri): Boolean = runCatching {
    val temp = File(context.cacheDir, "picked-font")
    context.contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { input.copyTo(it) } }
    val valid = android.graphics.Typeface.Builder(temp).build() != null
    if (valid) temp.copyTo(Theme.userFont(context), overwrite = true)
    temp.delete()
    valid
}.getOrDefault(false)
