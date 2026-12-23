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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.engine.DeskText
import com.screenless.app.ui.Bit
import com.screenless.app.ui.Buzz
import com.screenless.app.ui.C
import com.screenless.app.ui.Card
import com.screenless.app.ui.Chunky
import com.screenless.app.ui.CountText
import com.screenless.app.ui.Feel
import com.screenless.app.ui.Fx
import com.screenless.app.ui.FxLayer
import com.screenless.app.ui.HoldButton
import com.screenless.app.ui.LivingValley
import com.screenless.app.ui.Mood
import com.screenless.app.ui.Moss
import com.screenless.app.ui.T
import com.screenless.app.ui.ValleyScene
import com.screenless.app.ui.appear
import com.screenless.app.ui.bouncy
import com.screenless.app.ui.hop
import com.screenless.app.ui.pause
import com.screenless.app.ui.rememberClock
import kotlinx.coroutines.launch
import java.time.LocalTime

private val NIGHT = Color(0xFF1C2350)
private val MIST = Color(0xFFCBD3FF)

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
    Column(
        Modifier.fillMaxSize().background(C.bg).verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.widthIn(max = 620.dp).clip(RoundedCornerShape(28.dp)).background(NIGHT)) {
            LivingValley(
                s.blocks.coerceAtMost(8), hour, null, Mood.HAPPY, clock, fx, mossHop = hop.asState(),
                onMoss = {
                    Feel.play("moss")
                    scope.launch { hop(hop) }
                },
            )
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                T(if (s.blocks == 0) "Every block you finish today colours in a piece of the valley." else "${s.blocks} ${if (s.blocks == 1) "block" else "blocks"} finished today", 14, MIST, FontWeight.Bold, align = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (m in Desk.GOALS) {
                        val on = m == s.pick
                        Box(
                            Modifier.weight(1f)
                                .background(if (on) C.gold else Color(0xFF2E3873), RoundedCornerShape(16.dp))
                                .border(2.dp, if (on) Color.White else Color(0xFF46519A), RoundedCornerShape(16.dp))
                                .bouncy({ onPick(m) }).padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) { T("$m min", 16, if (on) C.ink else Color.White, FontWeight.Black) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                HoldButton("HOLD TO START A BLOCK", "KEEP HOLDING...", onStart, Modifier.fillMaxWidth())
            }
        }
        CodeCard(s)
        Card(Modifier.widthIn(max = 620.dp)) {
            T("What counts as a distraction", 17, C.ink, FontWeight.Black)
            T(
                if (seesSites) "In front for ${Desk.GRACE_SEC.toInt()} seconds during a block and the block ends. Tap one to switch it off, like YouTube for a lesson."
                else "On this system only apps can be seen, not websites inside a browser. Tap one to switch it off.",
                13, C.sub,
            )
            Spacer(Modifier.height(10.dp))
            for (row in Distractions.ALL.chunked(2)) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (d in row) Switch(d.name, Desk.counts(s, d.id), Modifier.weight(1f)) { onFlip(d.id) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            T("Screenless looks at the name of the window in front and forgets it at once. It keeps minutes, nothing else, and never goes online.", 12, C.faint)
        }
        Row(Modifier.widthIn(max = 620.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch("Sound", s.sound, Modifier.weight(1f), onSound)
            Switch("Less motion", s.calm, Modifier.weight(1f), onCalm)
        }
    }
}

@Composable
private fun Switch(name: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.background(if (on) C.green else C.bgSoft, RoundedCornerShape(14.dp)).bouncy(onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { T(name, 13, if (on) Color.White else C.faint, FontWeight.ExtraBold, maxLines = 1) }
}

@Composable
private fun CodeCard(s: DeskState) {
    Card(Modifier.widthIn(max = 620.dp)) {
        T("Today on this laptop", 17, C.ink, FontWeight.Black)
        T("${s.focusMin.toInt()} focus minutes, ${s.distractMin.toInt()} distracted", 13, C.sub, FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        if (s.focusMin >= 1.0) {
            Box(Modifier.fillMaxWidth().background(C.purpleTint, RoundedCornerShape(16.dp)).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                SelectionContainer { T(Desk.code(s), 30, C.purpleDk, FontWeight.Black, spacing = 2f) }
            }
            Spacer(Modifier.height(8.dp))
            T("Next time you pick up the phone, type this in under You. It is worth ${Desk.hits(s)} damage. One code a day is enough: it always holds the whole day.", 13, C.sub)
        } else {
            T(DeskText.HOW, 13, C.sub)
        }
        val old = Desk.yesterdaysCode(s)
        if (old != null) {
            Spacer(Modifier.height(12.dp))
            T("Yesterday's code, if you haven't typed it in yet", 13, C.sub, FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(16.dp)).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                SelectionContainer { T(old, 22, C.sub, FontWeight.Black, spacing = 2f) }
            }
            T("Worth ${Desk.yesterdaysHits(s)} damage. It works until midnight.", 12, C.faint)
        }
    }
}

@Composable
private fun Running(s: DeskState, b: Block, onHide: () -> Unit, onStop: () -> Unit) {
    val clock = rememberClock()
    var sure by remember { mutableStateOf(false) }
    val left = (b.goalMin * 60 - b.doneSec).coerceAtLeast(0.0).toInt()
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B0E22), NIGHT))).verticalScroll(rememberScrollState()).padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 16.dp.toPx()
                val r = Size(size.width - w, size.height - w)
                drawArc(Color(0xFF2E3873), 0f, 360f, false, Offset(w / 2, w / 2), r, style = Stroke(w))
                drawArc(C.green, -90f, (360 * b.doneSec / (b.goalMin * 60)).toFloat(), false, Offset(w / 2, w / 2), r, style = Stroke(w, cap = StrokeCap.Round))
            }
            Moss(Mood.HAPPY, 130.dp, Modifier.graphicsLayer { translationX = kotlin.math.sin(clock.value * 1.4f) * 4f * density })
        }
        Spacer(Modifier.height(18.dp))
        T("${left / 60}:${(left % 60).toString().padStart(2, '0')}", 52, Color.White, FontWeight.Black)
        T("Go do the thing. I'll be down in the corner.", 16, MIST, FontWeight.Bold, align = TextAlign.Center)
        if (b.offSec > 1.0) T("${(Desk.GRACE_SEC - b.offSec).toInt().coerceAtLeast(0)} seconds of distraction left in this block", 13, C.gold, FontWeight.Bold, Modifier.padding(top = 8.dp), TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        Chunky("HIDE THIS", onHide, Modifier.fillMaxWidth().widthIn(max = 420.dp))
        T(
            if (sure) "Tap again to stop and keep half (${(b.doneSec / 120).toInt()} min)" else "Stop early",
            14, Color(0xFF8D97C9), FontWeight.Bold, Modifier.bouncy({ if (sure) onStop() else sure = true }).padding(14.dp),
        )
        if (s.blocks > 0) T("${s.blocks} finished today", 12, Color(0xFF6B76AE), FontWeight.Bold)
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
            fx.burst(70, 50f, 40f, listOf(C.green, C.gold, C.blue, C.purple, C.orange), Bit.PAPER, speed = 130f, size = 2f, life = 1.7f, up = 40f)
            pause(450)
            Feel.play("grow")
            bloom.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 120f))
        } else {
            Feel.play("slip", volume = 0.6f)
        }
    }
    Box(Modifier.fillMaxSize().background(NIGHT)) {
        Column(
            fx.shaken(Modifier.fillMaxSize()).verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            T(if (won) "Block finished" else "Block over", 34, Color.White, FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.widthIn(max = 520.dp).clip(RoundedCornerShape(26.dp))) {
                ValleyScene(s.blocks.coerceAtMost(8), hour, clock, bloom = bloom.asState())
            }
            Spacer(Modifier.height(14.dp))
            CountText(shown, 56, Color.White, suffix = " min")
            T(if (won) "All of it counts." else "Half of it still counts. Go again when you're ready.", 15, MIST, FontWeight.Bold, align = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().appear(8).background(Color(0xFF2E3873), RoundedCornerShape(18.dp)).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                T("Code for your phone", 13, MIST, FontWeight.Bold)
                SelectionContainer { T(Desk.code(s), 28, Color.White, FontWeight.Black, spacing = 2f) }
                T("Whole day so far: ${Desk.hits(s)} damage", 12, MIST, FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))
            Chunky("DONE", onDone, Modifier.widthIn(max = 520.dp).fillMaxWidth())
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
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF14204A), Color(0xFF2B5B57)))).border(3.dp, C.gold),
        contentAlignment = Alignment.Center,
    ) {
        val tall = maxHeight
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Moss(Mood.HAPPY, 120.dp, Modifier.offset(y = tall * up.value), wave = true)
            Spacer(Modifier.height(8.dp))
            T("Did you mean to open $name?", 24, Color.White, FontWeight.Black, align = TextAlign.Center)
            T("You're in the middle of a block. A quick look and out again is fine.", 14, Color(0xFFCBE8DF), FontWeight.Bold, align = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Chunky(if (canPutAway) "TAKE ME BACK" else "OK, I'LL CLOSE IT", onBack, Modifier.fillMaxWidth(), size = 17)
            T("End the block, keep half", 14, Color(0xFF9DB8C4), FontWeight.Bold, Modifier.bouncy(onStay).padding(12.dp))
        }
    }
}

