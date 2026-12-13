package app.admatai

import android.app.Activity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.runtime.withFrameNanos
import kotlin.math.*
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
private class Look(context: Context, val fx: GameSounds) {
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
    var settings by remember { mutableStateOf(opensSettings(context)) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val fx = remember { GameSounds(context.applicationContext) }
    DisposableEffect(fx) { onDispose { fx.close() } }
    val look = remember(changes) { Look(context,fx) }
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
                Settings(look, firstRun, onClose = { settings = false }) { settings = true; changes++ }
            } else {
                Disco(look, now, phase) {
                    fx.play(if(phase==Phase.RUNNING) "back" else "start")
                    if (phase == Phase.RUNNING) Timer.cancel(context) else Timer.start(context)
                    changes++
                }
                Label(
                    look, "⚙︎", 28,
                    Modifier.safeDrawingPadding().align(Alignment.TopEnd)
                        .clickable { fx.play("slide"); settings = true }.padding(18.dp),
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
private fun Sea(look: Look, level: Float) {
    val density = LocalDensity.current.density
    val h = remember { FloatArray(97) }
    val v = remember { FloatArray(97) }
    var tick by remember { mutableLongStateOf(0L) }
    fun splash(index: Int, force: Float) {
        for (j in -4..4) {
            val i = (index+j).coerceIn(1,95)
            v[i] = (v[i]+force*density*(1-abs(j)/5f)).coerceIn(-18*density,18*density)
        }
    }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        var debt = 0.0
        var drop = -1
        while (true) {
            val now = withFrameNanos { it }
            debt += min(.08, (now-last)/1e9)
            last = now
            val phase = (now/1e9/look.theme.waveSeconds) % 1
            val n = floor((phase-.8)*7).toInt()
            if (n != drop) { splash((((-n+14)%7+.5)*96/7).toInt(), 4f); drop=n }
            while (debt >= 1.0/120) {
                for (i in 1..95) v[i] = (v[i]+.24f*(h[i-1]+h[i+1]-2*h[i])-.003f*h[i])*.979f
                for (i in 1..95) h[i] = (h[i]+v[i]).coerceIn(-54*density,54*density)
                h[0]=h[1]; h[96]=h[95]
                debt -= 1.0/120
            }
            tick = now
        }
    }
    val shade = Brush.verticalGradient(listOf(look.background.copy(.23f),look.background.copy(0f),look.background.copy(.72f)))
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
        detectDragGestures { change, amount ->
            splash((change.position.x*96/size.width).toInt(),amount.y/density*.45f+amount.x/density*.2f)
        }
    }) {
        val shift = ((tick/1e9/look.theme.waveSeconds)%1).toFloat()
        drawIntoCanvas {
            Scene.liquid(it.nativeCanvas,size.width,size.height,level,shift,look.theme,density,if(level<1) h else null)
        }
        drawRect(shade)
        for(i in 0..8) {
            val x = size.width * (if(i%2==0) .055f else .945f)
            val y = size.height * (1-(shift + i*.137f)%1)
            val radius = (5+i%3*4)*density
            drawCircle(look.ink.copy(.42f),radius,Offset(x,y),style=Stroke(density))
            drawCircle(look.ink.copy(.8f),radius*.2f,Offset(x-radius*.4f,y-radius*.4f))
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
    var line by remember(moment) { mutableStateOf(look.content.line(moment, look.store.customId)) }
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
private fun Disco(look: Look, now: Long, phase: Phase, action: () -> Unit) {
    val context = LocalContext.current
    val store = look.store
    val running = phase == Phase.RUNNING
    val done = phase == Phase.RELEASED
    val progress = if (running) store.fraction(now) else 1f
    val water by animateFloatAsState(if (running) progress.coerceIn(.035f,.965f) else progress, tween(760), label="fill")
    val left = ((store.end-now+999)/1000).coerceAtLeast(0)
    val time = "%d:%02d:%02d".format(java.util.Locale.US,left/3600,left/60%60,left%60)
    val custom = look.content.custom(store.customId)
    val status = when {
        running -> look.content.text("running")+"  ·  "+look.content.text("until")+" "+Timer.clock(store.end)
        done -> look.content.text("releasedSub")
        custom != null -> look.content.durationLabel(store.minutes(custom))
        else -> ""
    }
    var confirm by remember(phase) { mutableStateOf(false) }
    var joke by remember(phase) { mutableStateOf<String?>(null) }
    LaunchedEffect(joke,confirm) { delay(3800); joke=null; confirm=false }
    var pair by remember { mutableIntStateOf(0) }
    LaunchedEffect(pair) {
        delay(16000)
        pair = (pair+1)%4
    }
    val duos = remember {
        List(4) { row ->
            val sheet=context.assets.open("tablecloth/pair$row.png").use { android.graphics.BitmapFactory.decodeStream(it) }
            List(4) { i -> android.graphics.Bitmap.createBitmap(sheet,256*i,0,256,256).asImageBitmap() }
        }
    }
    val wobble = loop(2.8f)*6.283185f
    val pop = remember { Animatable(.6f) }
    LaunchedEffect(phase,joke) {
        pop.snapTo(if(done) .35f else .87f)
        pop.animateTo(1f,spring(dampingRatio=.42f,stiffness=170f))
    }
    Sea(look,water)
    LaunchedEffect(done) {
        if (done && now-store.end in 0L..1600L) look.fx.play("win")
    }
    if (done) Confetti(look)
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val d = minOf(maxWidth*.94f,maxHeight*.53f,420.dp)
        Column(Modifier.fillMaxSize().padding(horizontal=12.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.SpaceEvenly) {
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Label(look,look.content.text("appName"),34)
                Label(look,status,17)
            }
            Box(Modifier.size(d),contentAlignment=Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r=size.minDimension/2
                    val foam=Color(look.theme.foam)
                    for(i in 0 until 80) {
                        val angle=i*2*PI/80-PI/2
                        val dir=Offset(cos(angle).toFloat(),sin(angle).toFloat())
                        val length=.035f+.052f*abs(sin(wobble*2+i*.47f))
                        drawLine(if(i<progress*80) foam else look.ink.copy(.58f),center+dir*(r*.875f),
                            center+dir*(r*(.875f+length)),r*.015f,StrokeCap.Round)
                    }
                    drawCircle(Brush.verticalGradient(listOf(look.ink.copy(.36f),look.ink.copy(.04f),look.background.copy(.42f))),r*.83f)
                    drawCircle(Brush.linearGradient(listOf(look.ink,look.ink.copy(.26f),foam,look.ink)),r*.83f,style=Stroke(r*.036f))
                    drawCircle(look.ink.copy(.66f),r*.79f,style=Stroke(r*.007f))
                    drawArc(look.ink,212f+sin(wobble)*6,31f,false,topLeft=center-Offset(r*.76f,r*.76f),
                        size=androidx.compose.ui.geometry.Size(r*1.52f,r*1.52f),style=Stroke(r*.024f,cap=StrokeCap.Round))
                }
                AnimatedContent(targetState=pair to running,transitionSpec={
                    (scaleIn(spring(.48f,235f),initialScale=.55f)+fadeIn(tween(220))) togetherWith
                    (scaleOut(tween(160),targetScale=.6f)+fadeOut(tween(120)))
                },label="duel") { (row,meat) ->
                    Box(Modifier.size(d*.71f,d*.50f).offset(y=-d*.124f).scale(pop.value).clickable {
                        look.fx.play("pop")
                        pair=(pair+1)%4
                        joke=look.content.line("duel$pair",if(running) "meat" else "dairy",joke)
                    },contentAlignment=Alignment.Center) {
                        Image(duos[row][if(meat) 3 else 1],null,Modifier.size(d*.285f)
                            .offset(x=-d*.202f,y=d*(.054f+.008f*sin(wobble))).rotate(-6f+3f*sin(wobble)))
                        Image(duos[row][if(meat) 0 else 2],null,Modifier.size(d*.403f)
                            .offset(x=d*.116f,y=d*(-.005f-.04f*abs(sin(wobble*2)))).rotate(8*sin(wobble*2)))
                    }
                }
                Label(look,when { running -> time; done -> look.content.text("releasedTitle"); else -> look.content.text("releasedTitle") },
                    (d.value*(if(running) .134f else .105f)/LocalDensity.current.fontScale).toInt(),Modifier.offset(y=d*.19f))
            }
            Box(Modifier.height(68.dp).padding(horizontal=12.dp),contentAlignment=Alignment.Center) {
                val moment=if(running) look.content.stage(progress) else if(done) "released" else "idle"
                when {
                    joke!=null -> Label(look,joke.orEmpty(),18)
                    running && now-store.start<4000 -> Label(look,store.startLine,18)
                    else -> androidx.compose.runtime.key(moment) { Ticker(look,moment,18) }
                }
            }
            AnimatedContent(targetState=phase,transitionSpec={
                (androidx.compose.animation.slideInHorizontally(spring(.63f,280f)) { it*2 }+fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutHorizontally(tween(165)) { -it*2 }+fadeOut(tween(155)))
            },label="action") { shown ->
            val active = shown == Phase.RUNNING
            Squishy(look,look.content.text(if(confirm) "cancelConfirm" else if(active) "cancel" else "start"),
                if(running) look.surface.copy(.72f) else look.accent,if(running) look.ink else look.onAccent,if(running) 18 else 24) {
                if(shown==phase) {
                    if(running && !confirm) { look.fx.play("pop"); confirm=true } else action()
                }
            }
            }
        }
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
private fun SlideControl(index: Int, closing: Boolean, content: @Composable () -> Unit) {
    val slide = remember { Animatable(1f) }
    LaunchedEffect(closing) {
        delay(if(closing) (4-index)*24L else index*58L)
        if (closing) slide.animateTo(-1f,tween(210))
        else slide.animateTo(0f,spring(.64f,260f))
    }
    Box(Modifier.graphicsLayer { translationX = slide.value*900.dp.toPx() },contentAlignment=Alignment.Center) {
        content()
    }
}

@Composable
private fun Settings(look: Look, firstRun: Boolean, onClose: () -> Unit, onChange: () -> Unit) {
    val context = LocalContext.current
    val store = look.store
    val content = look.content
    var note by remember { mutableStateOf("") }
    val current = content.custom(store.customId)
    var closing by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    if (!firstRun) BackHandler { closing=true }
    LaunchedEffect(closing) {
        if (closing) {
            look.fx.play("back")
            delay(375)
            onClose()
        }
    }
    var reaction by remember { mutableStateOf("") }
    val bounce = loop(3.6f) * 6.283185f
    Canvas(Modifier.fillMaxSize()) {
        drawIntoCanvas {
            Scene.cloth(it.nativeCanvas,size.width,size.height,look.theme.background,look.theme,34.dp.toPx())
        }
        drawRect(Brush.verticalGradient(listOf(look.dairy.copy(.32f),look.background.copy(.84f))))
        for(i in 0..10) {
            val x = size.width * (i*.618f%1)
            val y = size.height*(1-(bounce/6.283185f+i*.173f)%1)
            drawCircle(look.ink.copy(.18f),(4+i%4*3).dp.toPx(),Offset(x,y),style=Stroke(1.dp.toPx()))
        }
    }
    Column(
        Modifier.safeDrawingPadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Label(look, content.text(if (firstRun) "who" else "settings"), 30)
        Label(look,if(current==null) content.text("choose") else content.text("wait")+"  ·  "+content.durationLabel(store.minutes(current)),17,color=look.accent)
        if (store.phase()==Phase.RUNNING) Label(look,content.text("next"),14)
        content.customs.forEachIndexed { index, custom ->
            val fill = listOf(look.meat, look.dairy,look.surface,Color(look.theme.foam))[index%4]
            val character = remember(index) {
                val file = listOf("hotdog","fish","steak","dj")[index%4]
                context.assets.open("tablecloth/$file.png").use { android.graphics.BitmapFactory.decodeStream(it).asImageBitmap() }
            }
            val phrase = remember(custom.id) { content.line("choice", custom.id) }
            val chosen = custom.id == store.customId
            val scale by animateFloatAsState(if(chosen) 1.13f else .94f,spring(.42f,220f),label="pick")
            val enter = remember { Animatable(1f) }
            var hits by remember { mutableIntStateOf(0) }
            val jump = remember { Animatable(1f) }
            LaunchedEffect(hits) {
                if (hits > 0) { jump.snapTo(0f); jump.animateTo(1f,tween(620,easing=LinearEasing)) }
            }
            LaunchedEffect(closing) {
                delay(if(closing) (3-index)*40L else index*72L)
                if (closing) enter.animateTo(-1f,tween(225))
                else enter.animateTo(0f,spring(.62f,270f))
            }
            Row(
                Modifier.fillMaxWidth().graphicsLayer { translationX = enter.value*(size.width+80.dp.toPx()) }
                    .clip(RoundedCornerShape(look.theme.corner.dp))
                    .background(Brush.linearGradient(listOf(fill.copy(.72f),look.background.copy(.90f))))
                    .border(if (chosen) 3.dp else 1.dp, if (chosen) look.accent else look.ink.copy(.44f),
                        RoundedCornerShape(look.theme.corner.dp))
                    .clickable {
                        hits++
                        look.fx.play("pick",.88f+index*.095f)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        reaction = content.line("choice",custom.id,if(chosen && reaction.isNotEmpty()) reaction else phrase)
                        note = ""
                        store.customId = custom.id
                        TimerWidget.updateAll(context)
                        onChange()
                    }
                    .padding(horizontal=14.dp,vertical=7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(72.dp)) {
                    Image(character,null,Modifier.fillMaxSize().graphicsLayer {
                        val u=jump.value
                        val lift=abs(sin(u*PI*2)).toFloat()*(1-u)
                        translationY=(sin(bounce+index)*3-11*lift).dp.toPx()
                        rotationZ=sin(bounce+index)*5+sin(u*PI*5).toFloat()*(1-u)*29
                        scaleX=scale*(1+.14f*lift)
                        scaleY=scale*(1+.22f*lift)
                    })
                    Canvas(Modifier.fillMaxSize()) {
                        val u=jump.value
                        if (u<1f) for(i in 0..8) {
                            val a=i*2*PI/9+u*.6
                            val dir=Offset(cos(a).toFloat(),sin(a).toFloat())
                            val r=size.width*(.28f+.43f*sqrt(u))
                            drawLine((if(i%2==0)look.accent else look.ink).copy(1-u),center+dir*r,
                                center+dir*(r+size.width*.13f*(1-u)),3.dp.toPx(),StrokeCap.Round)
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Label(look,custom.name,21)
                        Spacer(Modifier.weight(1f))
                        Label(look,content.durationLabel(store.minutes(custom)),14,color=look.accent)
                    }
                    val quote = if(chosen && reaction.isNotEmpty()) reaction else phrase
                    AnimatedContent(targetState=quote,label="reaction") { Label(look,it,13,color=look.inkSoft) }
                }
            }
        }
        if (firstRun || current == null) return@Column
        SlideControl(0,closing) { Choices(
            look,
            content.durations.map { content.durationLabel(it) },
            content.durations.indexOf(store.minutes(current)),
        ) {
            look.fx.play("pop",.9f+it*.13f)
            val minutes = content.durations[it]
            note = ""
            if (minutes == 360 && store.minutes(current) != 360) note = content.line("switchedToSix", current.id)
            store.setMinutes(current, minutes)
            onChange()
        } }
        if (current.id == "other") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (step in listOf(-10,-1,1,10)) {
                    Label(look, if(step>0) "+$step" else step.toString(), 20, Modifier.clickable {
                        look.fx.play("pop")
                        store.setMinutes(current,(store.minutes(current)+step).coerceIn(1,1440))
                        onChange()
                    }.padding(14.dp))
                }
            }
        }
        SlideControl(1,closing) {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Label(look,content.text("sounds") + if(look.fx.enabled) " ✓" else " ○",15,
                    Modifier.clip(RoundedCornerShape(22.dp)).background(look.surface).clickable {
                        look.fx.enabled = !look.fx.enabled
                        look.fx.play("pop")
                        onChange()
                    }.padding(12.dp))
        Label(look,content.text("alerts") + if(store.alerts) " ✓" else " ○",15, Modifier.clip(RoundedCornerShape(22.dp)).background(look.surface).clickable {
            look.fx.play("pop")
            store.alerts = !store.alerts
            note = content.text(if(store.alerts) "alertsOn" else "alertsOff")
            if (store.alerts && android.os.Build.VERSION.SDK_INT >= 33)
                (context as? Activity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),1)
            onChange()
        }.padding(12.dp))
            }
        }
        Label(look,content.text("pinNote"),14,color=look.inkSoft)
        SlideControl(2,closing) { Squishy(look,content.text("pin"),look.surface,look.ink,16) {
            look.fx.play("pop")
            val manager = android.appwidget.AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(
                android.content.ComponentName(context,TimerWidget::class.java),null,null)) note = content.text("pinHelp")
        } }
        if (note.isNotEmpty()) Label(look, note, 17, color = look.accent)
        SlideControl(3,closing) { Squishy(look, content.text("close"), look.accent, look.onAccent, 20) { closing=true } }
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
