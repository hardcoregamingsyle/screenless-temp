package com.screenless.desktop

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.engine.DeskText
import com.screenless.app.ui.Tone
import com.screenless.app.ui.Buzz
import com.screenless.app.ui.C
import com.screenless.app.ui.Choice
import com.screenless.app.ui.Solid
import com.screenless.app.ui.Corner
import com.screenless.app.ui.CountText
import com.screenless.app.ui.Feel
import com.screenless.app.ui.Fx
import com.screenless.app.ui.FxLayer
import com.screenless.app.ui.HoldButton
import com.screenless.app.ui.InfoDot
import com.screenless.app.ui.LivingValley
import com.screenless.app.ui.Mood
import com.screenless.app.ui.Moss
import com.screenless.app.ui.Quiet
import com.screenless.app.ui.Rule
import com.screenless.app.ui.T
import com.screenless.app.ui.ValleyScene
import com.screenless.app.ui.appear
import com.screenless.app.ui.hop
import com.screenless.app.ui.pause
import com.screenless.app.ui.rememberClock
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun DeskScreen(
    s: DeskState,
    ended: Step?,
    seesSites: Boolean,
    onPick: (Int) -> Unit,
    onStart: () -> Unit,
    onHide: () -> Unit,
    onStop: () -> Unit,
    onDone: () -> Unit,
    onFlip: (String) -> Unit,
    onSound: () -> Unit,
    onCalm: () -> Unit,
    hour: Float = LocalTime.now().let { it.hour + it.minute / 60f },
) {
    when {
        ended != null -> Finished(ended, hour, onDone)
        s.block != null -> Running(s, s.block, onHide, onStop)
        else -> Ready(s, seesSites, hour, onPick, onStart, onFlip, onSound, onCalm)
    }
}

@Composable
private fun Ready(
    s: DeskState, seesSites: Boolean, hour: Float,
    onPick: (Int) -> Unit, onStart: () -> Unit, onFlip: (String) -> Unit, onSound: () -> Unit, onCalm: () -> Unit,
) {
    val clock = rememberClock()
    val fx = remember { Fx(5) }
    val hop = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var rules by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(C.bg).verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.clip(RoundedCornerShape(Corner.card))) {
                LivingValley(
                    s.blocks.coerceAtMost(8), hour, null, Mood.HAPPY, clock, fx, mossHop = hop.asState(), ghosts = false,
                    onMoss = {
                        Feel.play("moss")
                        scope.launch { hop(hop) }
                    },
                )
            }
            Spacer(Modifier.height(16.dp))
            T("Focus block", 28, C.ink, FontWeight.ExtraBold)
            T(if (s.blocks == 0) "Each block you finish colours in the valley." else "${s.blocks} ${if (s.blocks == 1) "block" else "blocks"} finished today", 14, C.sub, align = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (m in Desk.GOALS) Choice("$m min", m == s.pick, { onPick(m) }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            HoldButton("Hold to start a block", "Keep holding...", onStart, Modifier.fillMaxWidth())
        }
        Part { CodeSection(s) }
        Part {
            Heading("Distractions") { rules = !rules }
            T(
                if (seesSites) "Tap one to switch it off, like YouTube for a lesson."
                else "Tap to switch off. Websites inside a browser can't be seen here.",
                14, C.sub,
            )
            if (rules) {
                Spacer(Modifier.height(8.dp))
                T("In front for ${Desk.GRACE_SEC.toInt()} seconds during a block and the block ends.", 14, C.sub)
                T("Screenless looks at the name of the window in front and forgets it at once. It keeps minutes, nothing else, and never goes online.", 14, C.sub)
            }
            Spacer(Modifier.height(12.dp))
            for (row in Distractions.ALL.chunked(2)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (d in row) Choice(d.name, Desk.counts(s, d.id), { onFlip(d.id) }, Modifier.weight(1f), toggle = true)
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        Part {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Sound", s.sound, onSound, Modifier.weight(1f), toggle = true)
                Choice("Less motion", s.calm, onCalm, Modifier.weight(1f), toggle = true)
            }
        }
    }
}

/** One stretch of the page, set apart by a line and room rather than a box. */
@Composable
private fun Part(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.widthIn(max = 620.dp).fillMaxWidth()) {
        Spacer(Modifier.height(24.dp))
        Rule()
        Spacer(Modifier.height(16.dp))
        content()
    }
}

@Composable
private fun Heading(title: String, onWhy: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(title, 22, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
        InfoDot(onWhy)
    }
}

@Composable
private fun CodeSection(s: DeskState) {
    var how by remember { mutableStateOf(false) }
    Heading("Code for your phone") { how = !how }
    T("${s.focusMin.toInt()} focus minutes today, ${s.distractMin.toInt()} distracted", 14, C.sub)
    if (how) {
        Spacer(Modifier.height(8.dp))
        T("${DeskText.HOW} One code a day is enough: it always holds the whole day.", 14, C.sub)
    }
    Spacer(Modifier.height(8.dp))
    if (s.focusMin >= 1.0) {
        // Something to read and copy, not to press: a flat tint with no edge.
        Column(Modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(16.dp)) {
            SelectionContainer { T(Desk.code(s), 34, C.ink, FontWeight.Black, spacing = 2f) }
            T("Type it on your phone under You. Worth ${Desk.hits(s)} damage.", 14, C.sub)
        }
    } else {
        T("Finish some focus time to get one.", 14, C.sub)
    }
    val old = Desk.yesterdaysCode(s)
    if (old != null) {
        Spacer(Modifier.height(16.dp))
        T("Yesterday's, if you haven't typed it in", 14, C.sub, FontWeight.Bold)
        SelectionContainer { T(old, 22, C.sub, FontWeight.Black, spacing = 2f) }
        T("Worth ${Desk.yesterdaysHits(s)} damage until midnight.", 12, C.faint)
    }
}

@Composable
private fun Running(s: DeskState, b: Block, onHide: () -> Unit, onStop: () -> Unit) {
    val clock = rememberClock()
    var sure by remember { mutableStateOf(false) }
    val left = (b.goalMin * 60 - b.doneSec).coerceAtLeast(0.0).toInt()
    Column(
        Modifier.fillMaxSize().background(C.night900).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 16.dp.toPx()
                val r = Size(size.width - w, size.height - w)
                drawArc(C.nightSoft, 0f, 360f, false, Offset(w / 2, w / 2), r, style = Stroke(w))
                drawArc(C.green, -90f, (360 * b.doneSec / (b.goalMin * 60)).toFloat(), false, Offset(w / 2, w / 2), r, style = Stroke(w, cap = StrokeCap.Round))
            }
            Moss(Mood.HAPPY, 130.dp, Modifier.graphicsLayer { translationX = kotlin.math.sin(clock.value * 1.4f) * 4f * density })
        }
        Spacer(Modifier.height(16.dp))
        T("${left / 60}:${(left % 60).toString().padStart(2, '0')}", 44, Color.White, FontWeight.Black)
        T("Go do the thing. I'll be down in the corner.", 16, C.nightText, align = TextAlign.Center)
        if (b.offSec > 1.0) T(
            "${(Desk.GRACE_SEC - b.offSec).toInt().coerceAtLeast(0)} seconds of distraction left in this block", 14, C.redDk, FontWeight.Bold,
            Modifier.padding(top = 8.dp).background(C.redTint, RoundedCornerShape(Corner.card)).padding(horizontal = 16.dp, vertical = 8.dp), TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Solid("Hide this", onHide, Modifier.widthIn(max = 420.dp).fillMaxWidth(), tone = Tone.LIGHT)
        Spacer(Modifier.height(8.dp))
        Quiet(
            if (sure) "Tap again to stop and keep half (${(b.doneSec / 120).toInt()} min)" else "Stop early",
            { if (sure) onStop() else sure = true },
            color = C.nightText,
        )
    }
}

@Composable
private fun Finished(st: Step, hour: Float, onDone: () -> Unit) {
    // The day as it was when the block ended, so a window left open past midnight still shows the right code.
    val s = st.state
    val won = st.ended == Ended.FINISHED
    val clock = rememberClock()
    val fx = remember { Fx(17) }
    val bloom = remember { Animatable(if (won) 0f else 1f) }
    var shown by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        pause(250)
        shown = st.keptMin
        if (won) {
            Feel.play("ko")
            Feel.buzz(Buzz.WIN)
            fx.flash(0.4f)
            fx.shake(2.5f)
            fx.ring(50f, 40f, 60f, C.gold, 0.7f)
            pause(450)
            Feel.play("grow")
            bloom.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 120f))
        } else {
            Feel.play("slip", volume = 0.6f)
        }
    }
    Box(Modifier.fillMaxSize().background(C.night900)) {
        Column(
            fx.shaken(Modifier.fillMaxSize()).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            T(if (won) "Block finished" else "Block over", 28, Color.White, FontWeight.ExtraBold)
            Spacer(Modifier.height(16.dp))
            Box(Modifier.widthIn(max = 520.dp).clip(RoundedCornerShape(Corner.card))) {
                ValleyScene(s.blocks.coerceAtMost(8), hour, clock, bloom = bloom.asState())
            }
            Spacer(Modifier.height(16.dp))
            CountText(shown, 44, Color.White, suffix = " min")
            T(if (won) "All of it counts." else "Half of it still counts. Go again when you're ready.", 16, C.nightText, align = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().appear(8).background(C.nightSoft, RoundedCornerShape(Corner.card)).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                T("Code for your phone", 14, C.nightText, FontWeight.Bold)
                SelectionContainer { T(Desk.code(s), 34, Color.White, FontWeight.Black, spacing = 2f) }
                T("Whole day so far: ${Desk.hits(s)} damage", 12, C.nightText)
            }
            Spacer(Modifier.height(24.dp))
            Solid("Done", onDone, Modifier.widthIn(max = 520.dp).fillMaxWidth(), tone = Tone.LIGHT)
        }
        FxLayer(fx)
    }
}

/** Comes up over a distraction during a block. */
@Composable
fun StepOut(name: String, canPutAway: Boolean, onBack: () -> Unit, onStay: () -> Unit) {
    val up = remember { Animatable(1f) }
    LaunchedEffect(Unit) { up.animateTo(0f, tween(420, easing = FastOutSlowInEasing)) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(C.night900).border(2.dp, C.nightSoft),
        contentAlignment = Alignment.Center,
    ) {
        val tall = maxHeight
        Column(Modifier.padding(horizontal = 16.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Moss(Mood.HAPPY, 120.dp, Modifier.offset(y = tall * up.value), wave = true)
            Spacer(Modifier.height(8.dp))
            T("Did you mean to open $name?", 22, Color.White, FontWeight.ExtraBold, align = TextAlign.Center)
            T("You're in a block. A quick look is fine.", 14, C.nightText, align = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Solid(if (canPutAway) "Take me back" else "OK, I'll close it", onBack, Modifier.fillMaxWidth(), tone = Tone.LIGHT)
            Spacer(Modifier.height(8.dp))
            Quiet("End block, keep half", onStay, color = C.nightText)
        }
    }
}
