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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.engine.Nest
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
 * [onNest] opens the pet book.
 */
@Composable
fun RaidHero(
    s: GameState,
    now: Long,
    hour: Float,
    onCall: (Int) -> Unit,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier,
    onNest: (() -> Unit)? = null,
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
    val pulled = remember { floatArrayOf(0f) }
    // How far down the health bar reaches. It grows with the size of the letters.
    var bar by remember { mutableIntStateOf(0) }
    val family = remember(s.nest, s.meta.createdAt) { familyOf(s) }
    val eggLeft = Nest.left(s.nest)

    LaunchedEffect(said) {
        if (said != null) {
            pause(4200)
            said = null
        }
    }

    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Color(0xFF1C2350))) {
        Box(Modifier.clipToBounds()) {
            LivingValley(
                Raid.restored(wins), hour, boss.id, if (hold > 0.02f) Mood.HYPE else Voice.mood(s, now), clock, fx,
                Modifier.graphicsLayer {
                    // The picture leans in on Moss while he charges up.
                    val z = 1f + hold * 0.09f
                    transformOrigin = TransformOrigin(0.17f, 0.85f)
                    scaleX = z
                    scaleY = z
                },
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
                family = family,
                onPet = { k, at ->
                    family.pets.getOrNull(k)?.let { pet ->
                        greet(pet.id, fx, at.x, at.y, pokes++)
                        fx.word(Cards.byId.getValue(pet.id).name, at.x.coerceIn(20f, 78f), at.y - 3f, 4.6f, Color.White)
                    }
                },
                onEgg = { at ->
                    pokes++
                    Feel.play("pop", rate = 1.3f + (pokes % 3) * 0.1f, volume = 0.6f)
                    Feel.buzz(Buzz.SOFT)
                    fx.burst(6, at.x, at.y, listOf(family.egg.main().lighten(0.4f), Color.White), Bit.STAR, speed = 24f, size = 1f, life = 0.6f, up = 16f)
                    said = EGG_LINES[pokes % EGG_LINES.size] to false
                },
            )
            // A dark band behind the name keeps it readable at noon and at midnight.
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color(0xD0101436), 0.17f to Color(0x99101436), 0.34f to Color.Transparent)))
            BossHud(
                boss.name, hp, s.raid.hurt.toFloat(),
                Modifier.onSizeChanged { bar = it.height }.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                waiting = (s.raid.queued + if (call > 0 && !night) previewDamage(s, call) else 0).toFloat(),
            )
            BoxWithConstraints(Modifier.matchParentSize()) {
                val w = maxWidth
                val under = with(LocalDensity.current) { bar.toDp() } + 5.dp
                AnimatedContent(
                    said ?: (home to false),
                    Modifier.offset(x = 10.dp, y = maxOf(w * 0.17f, under)).widthIn(max = w * 0.55f),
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
                                val hits = previewDamage(s, m)
                                T("$hits dmg", 11, if (on) C.ink.copy(alpha = 0.75f) else Color(0xFFAEB8F0), FontWeight.ExtraBold)
                                // What this lock would finish: the egg, the boss, or both.
                                Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    if (m >= eggLeft) EggArt(family.egg, clock, Modifier.height(18.dp))
                                    if (s.raid.hurt + s.raid.queued + hits >= hp) Icon("trophy", 17.dp)
                                }
                            }
                        }
                    }
                }
            }
            // The button comes right after the choice, so it is on screen without scrolling even on a small phone.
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
                    if (it < pulled[0]) pulled[0] = 0f
                    if (it > pulled[0] + 0.05f) {
                        pulled[0] = it
                        fx.gather(2 + (it * 5).toInt(), 17f, fx.height * 0.76f, 20f + it * 16f, listOf(Color(0xFFB9F27C), C.gold, Color.White), Bit.LEAF, 0.4f, 1f + it * 0.5f)
                    }
                    if (it == 0f) scope.launch { hop.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 400f)) }
                },
            )
            Spacer(Modifier.height(12.dp))
            EggRow(s, extra = if (night) 0 else call, onOpen = onNest)
            if (!first && !night && calls.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                T(
                    when {
                        call == 0 -> "Call it before you lock. Making it adds 25% damage."
                        s.raid.hurt + s.raid.queued + previewDamage(s, call) >= hp -> "Make it and ${boss.name} goes down. Miss it and you still keep every minute."
                        else -> "Make it and hits land 25% harder. Miss it and you still keep every minute."
                    },
                    12, Color(0xFFAEB8F0), FontWeight.Bold, align = TextAlign.Center,
                )
            }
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

private val EGG_LINES = listOf(
    "It moved. Did you see that?",
    "It only gets warm while your phone is locked.",
    "I'm guarding it. You go outside.",
    "Shh. It can hear notifications.",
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
