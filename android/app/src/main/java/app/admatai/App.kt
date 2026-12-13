package app.admatai

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
    var settings by remember(version) { mutableStateOf(opensSettings(context)) }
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
    val firstRun = version + changes >= 0 && store.customId == null
    val phase = store.phase(maxOf(now, System.currentTimeMillis()))

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(look.background)) {
            if (firstRun || settings) {
                if (!firstRun) BackHandler { settings = false }
                Settings(look, firstRun, onClose = { settings = false }) { changes++ }
            } else {
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        (fadeIn(tween(350)) + scaleIn(tween(350), initialScale = 0.9f)) togetherWith
                            (fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 1.1f))
                    },
                    label = "main",
                ) { target ->
                    when (target) {
                        Phase.IDLE -> Home(look) { Timer.start(context); changes++ }
                        Phase.RUNNING -> Running(look, now) { Timer.cancel(context); changes++ }
                        Phase.RELEASED -> Released(look) { Timer.cancel(context); changes++ }
                    }
                }
                Label(
                    look, "⚙️", 26,
                    Modifier.safeDrawingPadding().align(Alignment.TopEnd)
                        .clickable { settings = true }.padding(18.dp),
                )
            }
        }
    }
}

private fun opensSettings(context: Context) =
    (context as? Activity)?.intent?.getStringExtra("demo") == "settings"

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
    style = TextStyle(
        color = color, fontSize = size.sp, fontFamily = look.font, textAlign = TextAlign.Center,
        shadow = if (color == look.onAccent) null else Shadow(look.background, Offset(0f, 4f), 10f),
    ),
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
private fun Mascot(
    look: Look,
    size: Int,
    customId: String? = look.store.customId,
    nudge: Int = 0,
    onPoke: (() -> Unit)? = null,
) {
    val bounce = loop(0.55f, reverse = true)
    val shake = remember { Animatable(0f) }
    val spin = remember { Animatable(0f) }
    var pokes by remember { mutableIntStateOf(0) }
    LaunchedEffect(nudge) {
        if (nudge > 0) for (angle in listOf(-25f, 25f, -18f, 18f, -9f, 0f)) shake.animateTo(angle, tween(70))
    }
    LaunchedEffect(pokes) {
        if (pokes > 0) spin.animateTo(pokes * 360f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
    }
    val touch = if (onPoke == null) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null) {
        pokes++
        onPoke()
    }
    Label(
        look, look.theme.mascot(customId), size,
        touch.offset(y = (-10 * bounce).dp).scale(1f + 0.06f * bounce).rotate(shake.value + spin.value),
    )
}

/** Food drifting up behind the screen, taken from the theme. */
@Composable
private fun Floaters(look: Look, side: String, count: Int = 9) {
    val t = loop(9f)
    val icons = remember(side) { look.theme.floaters(side) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        for (i in 0 until count) {
            val rise = (t + i * 0.618f) % 1f
            Label(
                look, icons[i % icons.size], 22 + (i % 3) * 9,
                Modifier.offset(x = maxWidth * ((i * 0.381f) % 0.9f), y = maxHeight * (1.05f - 1.15f * rise))
                    .rotate(rise * 360f * (if (i % 2 == 0) 1 else -1)).alpha(0.55f),
            )
        }
    }
}

/** A line that rolls over every few seconds. */
@Composable
private fun Ticker(look: Look, moment: String, size: Int) {
    var line by remember { mutableStateOf(look.content.line(moment, look.store.customId)) }
    LaunchedEffect(moment) {
        while (true) {
            delay(3500)
            line = look.content.line(moment, look.store.customId, line)
        }
    }
    AnimatedContent(
        targetState = line,
        transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
        label = "ticker",
    ) { Label(look, it, size) }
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
private fun Home(look: Look, onStart: () -> Unit) = Screen {
    var said by remember { mutableStateOf<String?>(null) }
    Liquid(look, 0f, Modifier.fillMaxSize())
    Floaters(look, "meat")
    Spread {
        Label(look, look.content.text("appName"), 32)
        Mascot(look, 90) { said = look.content.line("poke", look.store.customId, said) }
        val poke = said
        if (poke == null) Ticker(look, "idle", 20) else Label(look, poke, 20)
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
    var nudge by remember { mutableIntStateOf(0) }
    val stage = look.content.stage(store.fraction(now))
    val stageLine = remember(stage) { look.content.line(stage, store.customId) }
    val left = ((store.end - now) / 1000).coerceAtLeast(0)
    Floaters(look, "meat", 6)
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
            Mascot(look, 50, nudge = nudge) { line = look.content.line("poke", store.customId, line) }
            Spacer(Modifier.width(12.dp))
            val said = line ?: if (store.fraction(now) < 0.05f) store.startLine else stageLine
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
            nudge++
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
    Floaters(look, "dairy", 14)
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
        for (i in 0 until 36) {
            val x = size.width * ((i * 0.6180339f) % 1f)
            val y = size.height * ((t + i * 0.137f) % 1f)
            drawCircle(colors[i % colors.size], (4 + i % 5) * density, Offset(x, y))
        }
    }
}

@Composable
private fun Settings(look: Look, firstRun: Boolean, onClose: () -> Unit, onChange: () -> Unit) {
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
    val current = content.custom(store.customId)
    Column(
        Modifier.safeDrawingPadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Label(look, content.text(if (firstRun) "who" else "settings"), 30)
        content.customs.forEachIndexed { index, custom ->
            val fill = listOf(look.meat, look.dairy, look.surface)[index % 3]
            val chosen = custom.id == store.customId
            val enter = remember { Animatable(1f) }
            LaunchedEffect(Unit) {
                delay(index * 110L)
                enter.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
            }
            Row(
                Modifier.fillMaxWidth().offset(x = (420 * enter.value).dp)
                    .clip(RoundedCornerShape(look.theme.corner.dp)).background(fill)
                    .border(if (chosen) 6.dp else 2.dp, if (chosen) look.accent else look.ink,
                        RoundedCornerShape(look.theme.corner.dp))
                    .clickable {
                        store.customId = custom.id
                        TimerWidget.updateAll(context)
                        onChange()
                    }
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Mascot(look, 46, custom.id)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Label(look, custom.name, 28)
                    Label(look, content.durationLabel(store.minutes(custom)), 15, color = look.inkSoft)
                }
            }
        }
        if (firstRun || current == null) return@Column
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
        Squishy(look, content.text("font"), look.surface, look.ink, 17) { picker.launch(arrayOf("*/*")) }
        Label(
            look, content.text("fontReset"), 15,
            Modifier.clickable {
                Theme.userFont(context).delete()
                TimerWidget.updateAll(context)
                onChange()
            }.padding(6.dp),
            look.inkSoft,
        )
        if (note.isNotEmpty()) Label(look, note, 17, color = look.accent)
        Squishy(look, content.text("close"), look.accent, look.onAccent, 20, onClose)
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
