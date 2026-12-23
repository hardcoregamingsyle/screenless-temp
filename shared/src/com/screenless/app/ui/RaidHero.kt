package com.screenless.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.Raid
import com.screenless.app.engine.Rules
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun callLabel(min: Int): String = if (min >= 60) "${min / 60} h" else "$min m"

/** Damage a lock of [minutes] would do for this player, target bonus included. */
fun previewDamage(s: GameState, minutes: Int): Int =
    (Raid.damage(minutes) * (1 + Raid.CALL_BONUS) * (1 + Raid.bonus(Raid.crew(s.col.cards)))).roundToInt()

/**
 * The top of Home: the valley, whoever is standing in it, and the button that sends Moss off.
 * Everything here points at one thing, which is putting the phone down.
 */
@Composable
fun RaidHero(
    s: GameState,
    now: Long,
    hour: Float,
    onCall: (Int) -> Unit,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clock = rememberClock()
    val fx = remember { Fx(13) }
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }
    val wins = s.raid.wins
    val boss = Raid.boss(wins)
    val hp = Raid.hp(wins)
    val first = s.adv.totalTrips == 0
    val night = s.track.shield
    // A call that would run past bedtime cannot be made, so it is not offered.
    val calls = Rules.CALLS.filter { Rules.callFits(it, hour) }
    val call = s.adv.callMin.takeIf { it in calls } ?: 0
    val home = Voice.line(s, now)
    var said by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var pokes by remember { mutableIntStateOf(0) }
    var hold by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(said) {
        if (said != null) {
            pause(4200)
            said = null
        }
    }

    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF1C2350))) {
        Box {
            LivingValley(
                Raid.restored(wins), hour, boss.id, if (hold > 0.02f) Mood.HYPE else Voice.mood(s, now), clock, fx,
                hat = s.meta.hat, leaf = leafFor(s.forge.charge), mossHop = hop.asState(),
                onMoss = {
                    pokes++
                    Feel.play("moss", rate = 0.92f + (pokes % 4) * 0.08f)
                    Feel.buzz(Buzz.CLICK, 0.8f)
                    fx.burst(7, 17f, fx.height * 0.66f, listOf(Color(0xFFFF8FC0), C.gold, Color.White), Bit.STAR, speed = 34f, size = 1.1f, life = 0.7f, up = 26f)
                    said = MOSS_LINES[pokes % MOSS_LINES.size] to false
                    scope.launch { hop(hop) }
                },
                onBoss = {
                    pokes++
                    Feel.play("pop", rate = 0.7f + (pokes % 3) * 0.08f, volume = 0.7f)
                    Feel.buzz(Buzz.SOFT)
                    fx.punch.floatValue = 0.42f
                    fx.word("0", 72f, fx.height * 0.46f, 8f, Color.White)
                    said = (if (pokes % 3 == 0) "Taps don't hurt me. A locked phone does." else boss.taunts[pokes % boss.taunts.size]) to true
                },
            )
            // A dark band behind the name keeps it readable at noon and at midnight.
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color(0xD0101436), 0.17f to Color(0x99101436), 0.34f to Color.Transparent)))
            BossHud(
                boss.name, hp, s.raid.hurt.toFloat(),
                Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                waiting = (s.raid.queued + if (call > 0 && !night) previewDamage(s, call) else 0).toFloat(),
            )
            BoxWithConstraints(Modifier.matchParentSize()) {
                val w = maxWidth
                AnimatedContent(
                    said ?: (home to false),
                    Modifier.offset(x = 10.dp, y = w * 0.17f).widthIn(max = w * 0.55f),
                    transitionSpec = { (fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = 500f), 0.85f)) togetherWith fadeOut(tween(90)) },
                    label = "said",
                ) { (text, fromBoss) -> Speech(text, fromBoss) }
            }
        }
        Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                first -> T("First mission: lock your phone for 60 seconds. That is all it takes to beat The Ping.", 15, Color.White, FontWeight.Bold, align = TextAlign.Center)
                night -> T(
                    if (Rules.dreamPossible(s)) "The valley is asleep. Leave the phone till morning: ${Raid.NIGHT_DAMAGE.toInt()} damage and a dream."
                    else "The valley is asleep and so is the boss. Fights start again with your first pick-up after 4 AM.",
                    14, Color(0xFFCBD3FF), FontWeight.Bold, align = TextAlign.Center,
                )
                calls.isEmpty() -> T("Almost bedtime. Lock it now and the night takes over at 10 PM.", 14, Color(0xFFCBD3FF), FontWeight.Bold, align = TextAlign.Center)
                else -> {
                    T("How long will you be gone?", 14, Color(0xFFCBD3FF), FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in calls) {
                            val on = m == call
                            Column(
                                Modifier.weight(1f)
                                    .background(if (on) C.gold else Color(0xFF2E3873), RoundedCornerShape(16.dp))
                                    .border(2.dp, if (on) Color.White else Color(0xFF46519A), RoundedCornerShape(16.dp))
                                    .bouncy({
                                        Feel.play("pop", rate = 0.9f + Rules.CALLS.indexOf(m) * 0.14f)
                                        onCall(if (on) 0 else m)
                                    })
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                T(callLabel(m), 17, if (on) C.ink else Color.White, FontWeight.Black)
                                T("${previewDamage(s, m)} dmg", 11, if (on) C.ink.copy(alpha = 0.75f) else Color(0xFFAEB8F0), FontWeight.ExtraBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    T(
                        if (call > 0) "Make it and hits land 25% harder. Miss it and you still get everything else." else "Call it before you lock. Making it adds 25% damage.",
                        12, Color(0xFFAEB8F0), FontWeight.Bold, align = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            HoldButton(
                if (night && !first) "HOLD TO SAY GOODNIGHT" else "HOLD TO SEND MOSS",
                "KEEP HOLDING...",
                onLaunch,
                Modifier.fillMaxWidth(),
                onProgress = {
                    hold = it
                    if (it > 0f) scope.launch { hop.snapTo(-it) }
                    if (it > 0.25f) fx.shake(it * 0.5f)
                    if (it == 0f) scope.launch { hop.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 400f)) }
                },
            )
        }
    }
}

private val MOSS_LINES = listOf(
    "Hey, that tickles.",
    "I do my best work when you're not looking.",
    "You + a locked phone = me with a big stick.",
    "Poke me later. Lock me in now.",
    "I'm fast. For a sloth.",
    "Every minute you're gone, I land a hit.",
)

@Composable
private fun Speech(text: String, boss: Boolean) {
    val bg = if (boss) Color(0xFF3A1745) else Color.White
    Box(
        Modifier
            .padding(bottom = 9.dp, end = 9.dp)
            .drawBehind {
                val d = density
                val p = Path()
                if (boss) {
                    p.moveTo(size.width - 1f, size.height * 0.5f - 8f * d); p.lineTo(size.width + 9f * d, size.height * 0.5f + 4f * d); p.lineTo(size.width - 1f, size.height * 0.5f + 10f * d)
                } else {
                    p.moveTo(30f * d, size.height - 1f); p.lineTo(40f * d, size.height + 9f * d); p.lineTo(50f * d, size.height - 1f)
                }
                p.close()
                drawPath(p, bg)
            }
            .background(bg, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) { T(text, 13, if (boss) Color.White else C.ink, FontWeight.Bold) }
}
