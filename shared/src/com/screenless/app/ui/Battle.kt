package com.screenless.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.engine.Pull
import com.screenless.app.engine.Raid
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private enum class Act { FIGHT, AIM, LAST_WORDS, RESTORE, STANDING }

private val LEAVES = listOf(Color(0xFF7DE08A), Color(0xFF4FC36B), Color(0xFFB9F27C))
private val PARTY = listOf(C.green, C.gold, C.blue, C.purple, C.orange, Color(0xFFFF8FC0))

/** How many separate hits a stretch of damage is shown as. More damage, longer flurry, but never a slog. */
fun hitsFor(damage: Int): Int = (4f + sqrt(damage.toFloat()) * 0.9f).roundToInt().coerceIn(4, 22)

/** The colours a flurry heats up through. */
private val HEAT = listOf(Color.White, Color(0xFFFFF0A0), Color(0xFFFFC83D), Color(0xFFFF9A3D), Color(0xFFFF6B8F))

private fun heatColor(p: Float): Color {
    val u = p.coerceIn(0f, 1f) * (HEAT.size - 1)
    val i = u.toInt().coerceAtMost(HEAT.size - 2)
    return lerp(HEAT[i], HEAT[i + 1], u - i)
}

/** The closing ring of the last throw. 1 is a perfect fit. */
private const val AIM_FROM = 3.2f
private const val AIM_TO = 0.55f
private const val AIM_MS = 1250

/** Taps before the ring is this small are left over from the flurry and do not count. */
private const val AIM_OPEN = 1.9f
private const val PERFECT = 0.2f
private const val GREAT = 0.5f

/** Waits up to [ms], or until the screen is tapped. True for a tap. */
internal suspend fun beat(ms: Int, taps: Channel<Unit>): Boolean {
    val start = withFrameNanos { it }
    while (true) {
        if (taps.tryReceive().isSuccess) return true
        if (withFrameNanos { it } - start >= ms * 1_000_000L) return false
    }
}

internal fun drain(taps: Channel<Unit>) {
    while (taps.tryReceive().isSuccess) Unit
}

/** Closes the ring. Returns how far from a perfect fit the tap was, or 1 if there was none. */
private suspend fun closeIn(taps: Channel<Unit>, stop: () -> Boolean, ring: (Float) -> Unit): Float {
    val start = withFrameNanos { it }
    var ticks = 0
    while (true) {
        val p = (withFrameNanos { it } - start) / (AIM_MS * 1_000_000f)
        val r = AIM_FROM + (AIM_TO - AIM_FROM) * p.coerceAtMost(1f)
        ring(r)
        if (p * 7f > ticks && r > 1f) {
            Feel.play("tick", rate = 0.8f + ticks * 0.16f, volume = 0.7f)
            Feel.buzz(Buzz.TICK, 0.3f + ticks * 0.1f)
            ticks++
        }
        if (taps.tryReceive().isSuccess && r < AIM_OPEN) return abs(r - 1f)
        if (p >= 1f || stop()) return 1f
    }
}

/**
 * The fight for the minutes the phone was locked. Every tap throws a hit and the last one is about timing, but
 * the total was settled by the lock: tapping changes how it looks, never how much it hurts. Left alone it plays
 * by itself. Beating a boss brings a piece of the valley back and hands over a card.
 *
 * It ends on its own and never asks you to stay.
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
    val taps = remember { Channel<Unit>(3, BufferOverflow.DROP_OLDEST) }
    var skip by remember { mutableStateOf(false) }
    var act by remember { mutableStateOf(Act.FIGHT) }
    var at by remember { mutableIntStateOf(0) }
    var hurt by remember { mutableFloatStateOf(battle.blows.first().from.toFloat()) }
    var dealt by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(0) }
    var threw by remember { mutableStateOf(false) }
    var dasher by remember { mutableIntStateOf(0) }
    val ring = remember { mutableFloatStateOf(AIM_FROM) }
    // The last throw has left Moss's hands, and it has landed.
    var loosed by remember { mutableStateOf(false) }
    var landed by remember { mutableStateOf(false) }
    // Where a beaten boss vanishes, as a share of the height. Always under the health bar.
    val gone = remember { mutableFloatStateOf(GONE_Y) }
    val enter = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val bloom = remember { Animatable(0f) }
    val lunge = remember { Animatable(0f) }
    val dash = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    val focus = remember { Animatable(0f) }
    val hits = remember { battle.blows.sumOf { hitsFor(it.dealt) } }
    val heat = animateFloatAsState(combo.toFloat() / hits, tween(200), label = "heat")

    val hyped by remember { derivedStateOf { heat.value >= 0.4f } }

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
            loosed = false
            landed = false
            fx.clear()
            leave.snapTo(0f)
            enter.snapTo(0f)
            Feel.play("roar", rate = if (who.id == "feed") 0.7f else 1f, volume = 0.8f)
            Feel.buzz(Buzz.SOFT, 0.6f)
            enter.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
            drain(taps)

            val n = hitsFor(b.dealt)
            val bossY = fx.height * BOSS_Y
            val mossY = fx.height * 0.68f
            // The last throw carries almost a third, so it is worth waiting for.
            fun upTo(h: Int) = (b.dealt * 0.7f * h / (n - 1)).toInt()
            // The first gap is long enough to notice that tapping does something.
            var mine = false
            var gap = if (threw) 420f else 750f
            for (h in 1 until n) {
                if (skip) break
                val tapped = beat(gap.toInt(), taps)
                if (skip) break
                if (tapped) {
                    mine = true
                    threw = true
                }
                val quick = gap < 150f && !mine
                // Whoever throws sets the pace. If they stop, it carries on without them, only slower.
                gap = if (tapped) 420f else if (mine) (gap * 0.8f).coerceAtLeast(180f) else if (h == 1) 290f else (gap * 0.88f).coerceAtLeast(110f)
                val share = upTo(h) - upTo(h - 1)
                val total = b.from + upTo(h)
                val friend = if (battle.crew.isNotEmpty() && h % 4 == 0) (h / 4 - 1) % battle.crew.size else -1
                if (friend >= 0) {
                    dasher = friend
                    Feel.play("chirp", rate = 0.85f + friend * 0.16f, volume = 0.8f)
                    launch(RealTime) {
                        dash.snapTo(0f)
                        dash.animateTo(1f, tween(190, easing = FastOutLinearInEasing))
                        dash.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
                    }
                } else {
                    Feel.play("swish", rate = 0.9f + (h % 4) * 0.12f, volume = 0.35f)
                    launch(RealTime) {
                        lunge.snapTo(1f)
                        lunge.animateTo(0f, tween(170))
                    }
                }
                val warm = h.toFloat() / n
                fx.shoot(
                    if (friend >= 0) 54f + friend * 17f else 27f, mossY, 56f + (h * 7 % 19) - 9f, bossY + (h * 11 % 21) - 10f,
                    0.19f, 3.4f + warm * 1.4f, if (friend >= 0) Color.White else LEAVES[h % 3], if (friend >= 0 || h % 3 == 0) Bit.STAR else Bit.LEAF,
                ) {
                    combo++
                    hurt = total.toFloat()
                    dealt += share
                    fx.punch.floatValue = if (friend >= 0) 0.95f else 0.72f
                    launch(RealTime) {
                        pop.snapTo(1f)
                        pop.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 500f))
                    }
                    Feel.play("hit", rate = Feel.step(h * 9 / n), volume = 0.75f)
                    // Buzzes closer together than this blur into one long drone.
                    if (!quick || h % 2 == 0) Feel.buzz(if (friend >= 0) Buzz.HEAVY else Buzz.HIT, 0.35f + 0.5f * warm)
                    fx.shake(0.9f + warm)
                    fx.burst(9 + (warm * 9).toInt(), 56f, bossY, listOf(tint, Color.White, heatColor(warm)), Bit.DOT, speed = 62f + warm * 30f, size = 1.1f, life = 0.45f)
                    if (share > 0) fx.word("$share", 40f + (h * 13 % 33), bossY - 6f - (h * 5 % 14), 6.6f + warm * 3.4f, heatColor(warm))
                    if (combo % 5 == 0) {
                        Feel.play("upgrade", rate = 0.85f + combo * 0.02f, volume = 0.5f)
                        fx.ring(56f, bossY, 34f + combo, heatColor(warm), 0.5f)
                    }
                }
                // Two throws closer than this would land as one.
                pause(55)
            }
            while (fx.busy && !skip) pause(16)

            if (!skip) {
                act = Act.AIM
                ring.floatValue = AIM_FROM
                drain(taps)
                Feel.play("whoosh", rate = 1.2f)
                fx.gather(34, 21f, mossY, 38f, LEAVES + C.gold, Bit.LEAF, 0.7f, 1.7f)
                launch(RealTime) { focus.animateTo(1f, tween(280)) }
                val off = closeIn(taps, { skip }) { ring.floatValue = it }
                if (!skip) {
                    val share = b.dealt - upTo(n - 1)
                    val perfect = off < PERFECT
                    loosed = true
                    ring.floatValue = AIM_FROM
                    Feel.play("swish", rate = 0.7f)
                    launch(RealTime) {
                        lunge.snapTo(1f)
                        lunge.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
                    }
                    fx.shoot(27f, mossY, 56f, bossY, 0.22f, if (perfect) 9f else 6.5f, C.gold, Bit.STAR) {
                        combo++
                        landed = true
                        hurt = b.to.toFloat()
                        dealt = battle.blows.take(i + 1).sumOf { it.dealt }
                        fx.punch.floatValue = 1f
                        Feel.play(if (perfect) "perfect" else "crit")
                        Feel.buzz(if (perfect) Buzz.MYTHIC else Buzz.HEAVY)
                        fx.freeze(if (perfect) 150 else 90)
                        fx.shake(if (perfect) 5f else 3.4f)
                        fx.ring(56f, bossY, 44f, Color.White)
                        fx.burst(46, 56f, bossY, listOf(tint, Color.White, C.gold), Bit.SPARK, speed = 120f, size = 1.7f)
                        fx.word("$share!", 58f, bossY - 12f, 14f, C.gold)
                        if (perfect) {
                            fx.flash(0.45f)
                            fx.ring(56f, bossY, 80f, C.gold, 0.8f)
                            fx.burst(60, 56f, bossY, PARTY, Bit.STAR, speed = 150f, size = 2f, life = 1.2f)
                        }
                        if (off < GREAT) fx.word(if (perfect) "PERFECT!" else "GREAT!", 50f, bossY - 32f, 12f, Color.White)
                    }
                    while (fx.busy && !skip) pause(16)
                }
            }
            if (skip) {
                landed = true
                fx.clearShots()
                hurt = b.to.toFloat()
                dealt = battle.blows.take(i + 1).sumOf { it.dealt }
                Feel.play("crit", volume = 0.8f)
                Feel.buzz(Buzz.HEAVY)
                fx.punch.floatValue = 1f
            }
            act = Act.FIGHT
            launch(RealTime) { focus.animateTo(0f, tween(380)) }
            pause(if (skip) 260 else 700)
            drain(taps)

            if (!b.beaten) {
                act = Act.STANDING
                taps.receive()
                break
            }

            act = Act.LAST_WORDS
            Feel.play("nope", rate = 0.7f, volume = 0.6f)
            beat(1300, taps)
            Feel.play("ko")
            Feel.buzz(Buzz.MYTHIC)
            fx.flash(0.5f)
            fx.shake(4.5f)
            fx.ring(56f, bossY, 70f, tint, 0.7f)
            fx.burst(80, 56f, bossY, PARTY, Bit.PAPER, speed = 150f, size = 2.2f, life = 1.5f, up = 30f)
            leave.animateTo(1f, tween(820, easing = FastOutLinearInEasing))
            // Gone, with one last twinkle.
            Feel.play("tick", rate = 1.8f)
            fx.ring(GONE_X * 100f, fx.height * gone.floatValue, 14f, Color.White)
            fx.burst(14, GONE_X * 100f, fx.height * gone.floatValue, listOf(Color.White, C.gold), Bit.STAR, speed = 40f, size = 1.5f, life = 0.7f, gravity = 0f)
            pause(420)

            act = Act.RESTORE
            // "Tap to go on" is up from here, so a tap from here on counts.
            drain(taps)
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
            .pointerInput(Unit) { detectTapGestures(onPress = { taps.trySend(Unit) }) },
        contentAlignment = Alignment.TopCenter,
    ) {
        Crossfade(act == Act.RESTORE, Modifier.fillMaxSize(), tween(280), label = "reward") { back ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                if (back) {
                    // Held on to, because the next boss may already be up while this fades out.
                    val done = remember { blow }
                    Restored(done, Raid.boss(done.wins), hour, clock, bloom.asState(), battle.trophies.firstOrNull { it.wins == done.wins }, inset, trophyCard)
                } else {
                    // The picture leans in as the flurry heats up, and more for the last throw.
                    Arena(Raid.restored(blow.wins), hour, clock, Modifier.graphicsLayer {
                        val z = if (Feel.calm) 1f else 1f + heat.value * 0.05f + focus.value * 0.12f
                        transformOrigin = TransformOrigin(0.56f, BOSS_Y)
                        scaleX = z
                        scaleY = z
                    })
                    Box(Modifier.fillMaxSize().drawBehind { drawRect(STAGE_TOP, alpha = focus.value * 0.6f) })
                    SpeedLines(Offset(0.56f, BOSS_Y), clock) { focus.value }
                    BoxWithConstraints(fx.shaken(inset.widthIn(max = 560.dp).fillMaxSize())) {
                        val w = maxWidth
                        val h = maxHeight
                        // On a short screen the words step back so they do not cover the fight.
                        val short = maxHeight < 640.dp || maxHeight < maxWidth * 1.5f
                        // Where the health bar ends, so nothing gets put on top of it.
                        var bar by remember { mutableIntStateOf(0) }
                        val under = with(LocalDensity.current) { bar.toDp() }
                        SideEffect { gone.floatValue = ((under + 46.dp) / h).coerceIn(GONE_Y, BOSS_Y) }
                        Column(Modifier.fillMaxWidth().onSizeChanged { bar = it.height }.padding(horizontal = 22.dp).padding(top = h * 0.045f), horizontalAlignment = Alignment.CenterHorizontally) {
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
                                val hit = fx.punch.floatValue
                                translationX = (1f - e) * size.width * 1.2f
                                if (Feel.calm) {
                                    // Less motion: it simply fades away.
                                    alpha = 1f - l
                                } else {
                                    translationX += hit * size.width * 0.07f + l * (w * (GONE_X - 0.56f)).toPx()
                                    translationY = -l * (h * (BOSS_Y - gone.floatValue)).toPx() - sin(l * PI.toFloat()) * size.height * 0.2f
                                    rotationZ = l * 1080f + hit * 7f
                                    scaleX = 1f - l * 0.96f
                                    scaleY = 1f - l * 0.96f
                                    alpha = if (l >= 1f) 0f else 1f
                                }
                            },
                            fx, hurt = act == Act.LAST_WORDS,
                        )
                        // Moss glows hotter with every hit.
                        Canvas(Modifier.offset(x = w * -0.04f, y = h * 0.66f - w * 0.22f).size(w * 0.56f)) {
                            val k = maxOf(heat.value * 0.7f, focus.value)
                            if (k > 0.02f) {
                                val r = size.minDimension / 2f * (0.94f + 0.06f * sin(clock.value * 12f))
                                val c = heatColor(k)
                                drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.7f * k), c.copy(alpha = 0f)), center, r), r)
                            }
                        }
                        Moss(
                            if (act == Act.FIGHT && !hyped) Mood.HAPPY else Mood.HYPE, w * 0.42f,
                            Modifier.offset(x = w * 0.03f, y = h * 0.66f - w * 0.2f).graphicsLayer {
                                val l = lunge.value
                                val f = focus.value * (1f - l)
                                transformOrigin = TransformOrigin(0.5f, 0.9f)
                                translationX = l * size.width * 0.22f - f * size.width * 0.07f
                                translationY = -sin(l * PI.toFloat()) * size.height * 0.08f
                                rotationZ = l * 12f - f * 8f
                                scaleY = 1f - f * 0.1f
                                scaleX = 1f + f * 0.06f
                            },
                            hat = hat, wave = act == Act.STANDING,
                        )
                        Row(
                            Modifier.offset(x = w * 0.46f, y = h * 0.70f),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            for ((k, id) in battle.crew.withIndex()) {
                                CreatureArt(id, Modifier.size(w * 0.17f).graphicsLayer {
                                    val d = if (k == dasher) dash.value else 0f
                                    translationX = d * (w * (0.56f - 0.545f - 0.17f * k)).toPx()
                                    translationY = -abs(sin(clock.value * 7f + k * 1.1f)) * size.height * 0.16f * (1f - d) - d * (h * (0.70f - BOSS_Y) + w * 0.04f).toPx()
                                    rotationZ = if (Feel.calm) 0f else d * 360f
                                    scaleX = 1f + d * 0.35f
                                    scaleY = 1f + d * 0.35f
                                })
                            }
                        }
                        if (act == Act.AIM && !loosed) Target(ring)
                        // The count makes room for the big word of the last hit.
                        val badge = animateFloatAsState(if (combo >= 2 && !landed && (act == Act.FIGHT || act == Act.AIM)) 1f else 0f, tween(160), label = "badge")
                        val badgeUp by remember { derivedStateOf { badge.value > 0.01f } }
                        if (badgeUp) {
                            Column(
                                Modifier.offset(x = w * 0.04f, y = maxOf(h * (if (short) 0.2f else 0.25f), under + 18.dp)).graphicsLayer {
                                    alpha = badge.value
                                    val s = 1f + pop.value * 0.35f + heat.value * 0.25f
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = -7f
                                }.background(Color(0xB3101436), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                T("x$combo", 30, heatColor(combo.toFloat() / hits), FontWeight.Black)
                                T("COMBO", 11, Color.White, FontWeight.Black, spacing = 1f)
                            }
                        }
                        if (act == Act.LAST_WORDS) {
                            // Above his head, or below his face on a screen too short for that.
                            val above = h * BOSS_Y - w * 0.43f
                            val y = if (above >= under + 8.dp) above else h * BOSS_Y + w * 0.2f
                            Quote(boss.lastWords, Modifier.align(Alignment.TopCenter).offset(y = y).graphicsLayer {
                                // It goes when he goes.
                                alpha = (1f - leave.value * 5f).coerceIn(0f, 1f)
                            })
                        }
                        Column(
                            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 14.dp).fillMaxWidth()
                                .then(if (act == Act.STANDING) Modifier.background(Color(0xCC0E1A33), RoundedCornerShape(24.dp)) else Modifier)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val near by remember { derivedStateOf { abs(ring.floatValue - 1f) < PERFECT } }
                            if (act == Act.STANDING) {
                                val left = blow.hp - blow.to
                                T("$dealt damage", if (short) 24 else 32, Color.White, FontWeight.Black)
                                T("${boss.name} has $left left. ${locksLeft(left)}", if (short) 12 else 14, Color.White.copy(alpha = 0.92f), FontWeight.Bold, align = TextAlign.Center)
                            } else if (act == Act.AIM && !loosed) {
                                T(if (near) "NOW!" else "Wait for the ring...", if (short) 24 else 30, if (near) C.gold else Color.White, FontWeight.Black)
                            } else if (dealt > 0) {
                                T("$dealt", if (short) 30 else 44, Color.White, FontWeight.Black)
                            }
                            if (act == Act.FIGHT && !threw && hurt < blow.to) {
                                T("Tap to throw!", 20, C.gold, FontWeight.Black, Modifier.graphicsLayer {
                                    val s = 1f + 0.07f * sin(clock.value * 8f)
                                    scaleX = s
                                    scaleY = s
                                }.background(Color(0x99101436), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 3.dp))
                            }
                            if (!short || act == Act.STANDING) for (n in notes) T(n, if (short) 12 else 13, Color(0xFFFFE27A), FontWeight.ExtraBold, align = TextAlign.Center)
                            Spacer(Modifier.height(4.dp))
                            T(if (act == Act.STANDING) "Tap to go on" else " ", 13, Color.White.copy(alpha = 0.7f), FontWeight.Bold)
                        }
                        if ((act == Act.FIGHT || act == Act.AIM) && !skip) {
                            T(
                                "Skip", 13, Color.White.copy(alpha = 0.85f), FontWeight.ExtraBold,
                                Modifier.align(Alignment.BottomEnd).padding(10.dp).bouncy({
                                    skip = true
                                    taps.trySend(Unit)
                                }).background(Color(0x66101436), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                        FxLayer(fx)
                    }
                }
            }
        }
    }
}

/** A ring closing on the boss. It turns gold when it fits. */
@Composable
private fun Target(ring: State<Float>) {
    Canvas(Modifier.fillMaxSize()) {
        val o = Offset(size.width * 0.56f, size.height * BOSS_Y)
        val r = size.width * 0.17f
        val k = ring.value
        val near = abs(k - 1f) < PERFECT
        val c = if (near) C.gold else Color.White
        drawCircle(Color.Black.copy(alpha = 0.25f), r, o, style = Stroke(9.dp.toPx()))
        drawCircle(c, r, o, style = Stroke((if (near) 6.dp else 4.dp).toPx()))
        val seen = ((AIM_FROM - k) / 0.5f).coerceIn(0f, 1f)
        drawCircle(c.copy(alpha = seen), r * k, o, style = Stroke((if (near) 8.dp else 5.dp).toPx()))
    }
}

/** Where a beaten boss vanishes, as shares of the screen. It is lower where the health bar reaches further down. */
private const val GONE_X = 0.84f
private const val GONE_Y = 0.2f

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
        party.rain(70, PARTY)
    }
    val again = blow.wins >= Raid.BOSSES.size
    Rays(C.gold, clock, y = 0.36f) { bloom.value }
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
