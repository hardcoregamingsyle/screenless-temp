package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.engine.Pull
import com.screenless.app.engine.Raid
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private enum class Act { FIGHT, LAST_WORDS, RESTORE, STANDING }

private val LEAVES = listOf(Color(0xFF7DE08A), Color(0xFF4FC36B), Color(0xFFB9F27C))
private val PARTY = listOf(C.green, C.gold, C.blue, C.purple, C.orange, Color(0xFFFF8FC0))

/** How many separate hits a stretch of damage is shown as. More damage, longer flurry, but never a slog. */
fun hitsFor(damage: Int): Int = (4f + sqrt(damage.toFloat()) * 0.9f).roundToInt().coerceIn(4, 22)

/**
 * The fight Moss had while the phone was locked, played back in a few seconds. Hits come faster and climb a
 * scale, the last one lands heavy. Beating a boss brings a piece of the valley back and hands over a card.
 *
 * Tap to skip ahead. It ends on its own and never asks you to stay.
 * [inset] keeps the words clear of the phone's own bars; the picture still fills the screen.
 */
@Composable
fun BattleScreen(
    battle: Raid.Battle,
    hour: Float,
    headline: String,
    notes: List<String>,
    hat: String = "none",
    inset: Modifier = Modifier,
    trophyCard: @Composable (Pull) -> Unit = {},
    onDone: () -> Unit,
) {
    val fx = remember { Fx() }
    val clock = rememberClock()
    val taps = remember { Channel<Unit>(Channel.CONFLATED) }
    var skip by remember { mutableStateOf(false) }
    var act by remember { mutableStateOf(Act.FIGHT) }
    var at by remember { mutableIntStateOf(0) }
    var hurt by remember { mutableFloatStateOf(battle.blows.first().from.toFloat()) }
    var dealt by remember { mutableIntStateOf(0) }
    val enter = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val bloom = remember { Animatable(0f) }
    val lunge = remember { Animatable(0f) }

    val blow = battle.blows[at]
    val boss = Raid.boss(blow.wins)
    val sky = skyAt(hour)

    LaunchedEffect(Unit) {
        for ((i, b) in battle.blows.withIndex()) {
            at = i
            val who = Raid.boss(b.wins)
            val tint = bossColor(who.id)
            hurt = b.from.toFloat()
            act = Act.FIGHT
            skip = false
            leave.snapTo(0f)
            enter.snapTo(0f)
            Feel.play("roar", rate = if (who.id == "feed") 0.7f else 1f, volume = 0.8f)
            Feel.buzz(Buzz.SOFT, 0.6f)
            enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
            pause(120)

            val n = hitsFor(b.dealt)
            var gap = 250f
            val bossY = fx.height * BOSS_Y
            val mossY = fx.height * 0.68f
            for (h in 1..n) {
                if (skip) break
                val last = h == n
                val share = b.dealt * h / n - b.dealt * (h - 1) / n
                val upTo = b.from + b.dealt * h / n
                if (last) {
                    pause(180)
                    lunge.snapTo(0f)
                }
                val kind = if (last) Bit.STAR else if (h % 3 == 0) Bit.STAR else Bit.LEAF
                Feel.play("swish", rate = 0.9f + (h % 4) * 0.12f, volume = 0.35f)
                fx.shoot(27f, mossY, 56f + (h * 7 % 19) - 9f, bossY + (h * 11 % 21) - 10f, if (last) 0.30f else 0.2f, if (last) 6.5f else 3.4f, if (last) C.gold else LEAVES[h % 3], kind) {
                    hurt = upTo.toFloat()
                    dealt += share
                    fx.punch.floatValue = if (last) 1f else 0.72f
                    if (last) {
                        Feel.play("crit")
                        Feel.buzz(Buzz.HEAVY)
                        fx.freeze(90)
                        fx.shake(3.4f)
                        fx.ring(56f, bossY, 44f, Color.White)
                        fx.burst(46, 56f, bossY, listOf(tint, Color.White, C.gold), Bit.SPARK, speed = 120f, size = 1.7f)
                        fx.word("$share!", 58f, bossY - 16f, 13f, C.gold)
                    } else {
                        Feel.play("hit", rate = Feel.step(h * 9 / n), volume = 0.75f)
                        // Buzzes closer than this blur into one long drone.
                        if (gap > 95f || h % 2 == 0) Feel.buzz(Buzz.HIT, 0.35f + 0.5f * h / n)
                        fx.shake(0.9f)
                        fx.burst(9, 56f, bossY, listOf(tint, Color.White), Bit.DOT, speed = 62f, size = 1.1f, life = 0.45f)
                        fx.word("$share", 40f + (h * 13 % 33), bossY - 6f - (h * 5 % 14), 6.4f, Color.White)
                    }
                }
                lunge.snapTo(1f)
                withContext(RealTime) { lunge.animateTo(0f, tween(gap.toInt().coerceIn(60, 160))) }
                pause((gap - 160).toInt())
                gap = (gap * 0.86f).coerceAtLeast(62f)
            }
            if (skip) {
                fx.clearShots()
                hurt = b.to.toFloat()
                dealt = battle.blows.take(i + 1).sumOf { it.dealt }
                Feel.play("crit", volume = 0.8f)
                Feel.buzz(Buzz.HEAVY)
                fx.punch.floatValue = 1f
            } else {
                while (fx.busy) pause(16)
            }
            pause(260)

            if (!b.beaten) {
                act = Act.STANDING
                taps.tryReceive()
                taps.receive()
                break
            }

            act = Act.LAST_WORDS
            Feel.play("nope", rate = 0.7f, volume = 0.6f)
            taps.tryReceive()
            skip = false
            var waited = 0
            while (waited < 1500 && !skip) { pause(50); waited += 50 }
            Feel.play("ko")
            Feel.buzz(Buzz.MYTHIC)
            fx.flash(0.5f)
            fx.shake(4.5f)
            fx.ring(56f, bossY, 70f, tint, 0.7f)
            fx.burst(80, 56f, bossY, PARTY, Bit.PAPER, speed = 150f, size = 2.2f, life = 1.5f, up = 30f)
            leave.animateTo(1f, tween(760, easing = FastOutLinearInEasing))

            act = Act.RESTORE
            // "Tap to go on" is up from here, so a tap from here on counts.
            taps.tryReceive()
            bloom.snapTo(0f)
            pause(260)
            Feel.play("grow")
            Feel.buzz(Buzz.WIN)
            bloom.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 120f))
            taps.receive()
            Feel.tap()
        }
        onDone()
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(sky.top.darken(0.35f), sky.low.darken(0.18f), Color(0xFF3E9A5C), Color(0xFF2A7A46))))
            .pointerInput(Unit) { detectTapGestures { skip = true; taps.trySend(Unit) } },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (act == Act.RESTORE) {
            Restored(blow, boss, hour, clock, bloom.asState(), battle.trophies.firstOrNull { it.wins == blow.wins }, inset, trophyCard)
        } else {
            Arena(Raid.restored(blow.wins), hour, clock)
            BoxWithConstraints(fx.shaken(inset.widthIn(max = 560.dp).fillMaxSize())) {
                val w = maxWidth
                val h = maxHeight
                Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = h * 0.045f), horizontalAlignment = Alignment.CenterHorizontally) {
                    T(headline, 15, Color.White.copy(alpha = 0.92f), FontWeight.ExtraBold, align = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    BossHud(boss.name, blow.hp, hurt)
                }
                Box(
                    Modifier.offset(x = w * 0.33f, y = h * BOSS_Y + w * 0.26f).size(w * 0.46f, w * 0.07f)
                        .graphicsLayer { alpha = enter.value.coerceIn(0f, 1f) * (1f - leave.value) }
                        .drawBehind { drawOval(Color.Black.copy(alpha = 0.2f), Offset.Zero, Size(size.width, size.height)) },
                )
                BossArt(
                    boss.id, w * 0.62f, clock,
                    Modifier.offset(x = w * 0.25f, y = h * BOSS_Y - w * 0.31f).graphicsLayer {
                        val e = enter.value
                        val l = leave.value
                        translationX = (1f - e) * size.width * 1.2f + l * size.width * 1.1f
                        translationY = -l * size.height * 2.1f
                        rotationZ = l * 900f
                        scaleX = 1f - l * 0.85f
                        scaleY = 1f - l * 0.85f
                    },
                    fx, hurt = act == Act.LAST_WORDS,
                )
                Moss(
                    if (act == Act.FIGHT) Mood.HAPPY else Mood.HYPE, w * 0.42f,
                    Modifier.offset(x = w * 0.03f, y = h * 0.66f - w * 0.2f).graphicsLayer {
                        translationX = lunge.value * size.width * 0.16f
                        rotationZ = lunge.value * 7f
                    },
                    hat = hat, wave = act == Act.STANDING,
                )
                Row(
                    Modifier.offset(x = w * 0.46f, y = h * 0.70f),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for ((k, id) in battle.crew.withIndex()) {
                        CreatureArt(id, Modifier.size(w * 0.17f).graphicsLayer {
                            translationY = -kotlin.math.abs(sin(clock.value * 7f + k * 1.1f)) * size.height * 0.16f
                        })
                    }
                }
                if (act == Act.LAST_WORDS) {
                    Quote(boss.lastWords, Modifier.align(Alignment.TopCenter).offset(y = h * BOSS_Y - w * 0.43f))
                }
                // On a short screen the words step back so they do not cover the fight.
                val short = maxHeight < 640.dp || maxHeight < maxWidth * 1.5f
                Column(
                    Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 14.dp).fillMaxWidth()
                        .then(if (act == Act.STANDING) Modifier.background(Color(0xCC0E1A33), RoundedCornerShape(24.dp)) else Modifier)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (act == Act.STANDING) {
                        val left = blow.hp - blow.to
                        T("$dealt damage", if (short) 24 else 32, Color.White, FontWeight.Black)
                        T("${boss.name} has $left left. ${locksLeft(left)}", if (short) 12 else 14, Color.White.copy(alpha = 0.92f), FontWeight.Bold, align = TextAlign.Center)
                    } else if (dealt > 0) {
                        T("$dealt", if (short) 30 else 40, Color.White, FontWeight.Black)
                    }
                    if (!short || act == Act.STANDING) for (n in notes) T(n, if (short) 12 else 13, Color(0xFFFFE27A), FontWeight.ExtraBold, align = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    T(if (act == Act.STANDING) "Tap to go on" else " ", 13, Color.White.copy(alpha = 0.7f), FontWeight.Bold)
                }
                FxLayer(fx)
            }
        }
    }
}

/** How far down the screen the boss floats. */
private const val BOSS_Y = 0.39f

/** Puts the health that is left into something you can picture. */
fun locksLeft(hp: Int): String {
    val hours = hp / 75f
    return when {
        hp <= Raid.damage(15) -> "One short lock would finish it."
        hours <= 1f -> "One good hour would finish it."
        hours <= 2f -> "Two one-hour locks, or one long one."
        else -> {
            val two = kotlin.math.ceil(hp / Raid.damage(120)).toInt()
            if (two <= 1) "A two-hour lock would finish it." else "About $two two-hour locks to go."
        }
    }
}

@Composable
private fun Quote(text: String, modifier: Modifier = Modifier) {
    Box(modifier.appear().background(Color.White, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 10.dp)) {
        T(text, 15, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
    }
}

@Composable
private fun Restored(
    blow: Raid.Blow,
    boss: Raid.Boss,
    hour: Float,
    clock: State<Float>,
    bloom: State<Float>,
    trophy: Raid.Trophy?,
    inset: Modifier,
    card: @Composable (Pull) -> Unit,
) {
    val party = remember { Fx(11) }
    LaunchedEffect(Unit) {
        pause(520)
        party.burst(60, 50f, 26f, PARTY, Bit.PAPER, speed = 110f, size = 1.9f, life = 1.7f, up = 40f)
        party.burst(24, 50f, 26f, listOf(Color.White, C.gold), Bit.STAR, speed = 80f, size = 1.5f, life = 1.1f)
    }
    val again = blow.wins >= Raid.BOSSES.size
    BoxWithConstraints(inset.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // On short, wide screens the picture gives up some width so the prize still fits under it.
        val picture = maxHeight * 0.66f
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            T(if (again) "${boss.name} is down again" else "${boss.pieceName} ${if (boss.pieceName.endsWith("s")) "are" else "is"} back", 30, Color.White, FontWeight.Black, align = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.widthIn(max = picture).clip(RoundedCornerShape(26.dp))) {
                ValleyScene(Raid.restored(blow.wins + 1), hour, clock, bloom = bloom)
            }
            Spacer(Modifier.height(12.dp))
            T("You beat ${boss.name}. ${boss.trick}", 15, Color.White.copy(alpha = 0.95f), FontWeight.Bold, Modifier.appear(3), TextAlign.Center)
            if (trophy != null) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.appear(6), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    card(trophy.card)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        T("+${trophy.gems}", 28, Color.White, FontWeight.Black)
                        Icon("gem", 30.dp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            T("Tap to go on", 13, Color.White.copy(alpha = 0.75f), FontWeight.Bold)
        }
        FxLayer(party)
    }
}
