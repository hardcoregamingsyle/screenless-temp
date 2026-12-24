package com.screenless.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Power
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Loot
import com.screenless.app.engine.Raid
import com.screenless.app.engine.Rules
import kotlinx.coroutines.launch
import kotlin.math.sin

/** The parts of a homecoming, in the order they play. */
object HomePart {
    const val FIGHT = 0
    const val HATCH = 1
    const val GROW = 2
    const val CRATE = 3
    const val BAG = 4
}

/**
 * Unlocking the phone after a lock. First the fight, then the egg if it is ready, then a crate, then what was in it.
 * It takes a few seconds, every part can be skipped, and the big button at the end sends you away again.
 */
@Composable
fun HomecomingScreen(s: GameState, h: Actions.Homecoming, hour: Float, onSendOut: () -> Unit, onStay: () -> Unit, onEnd: () -> Unit = {}, start: Int = HomePart.FIGHT) {
    // Each part to play, and for hatching also which egg: more than one can be ready.
    val parts = remember {
        buildList {
            if (h.battle != null) add(HomePart.FIGHT to 0)
            for (i in h.hatched.indices) add(HomePart.HATCH to i)
            if (h.grew != null) add(HomePart.GROW to 0)
            if (h.loot.isNotEmpty()) add(HomePart.CRATE to 0)
            add(HomePart.BAG to 0)
        }.filter { it.first >= start }
    }
    var at by remember { mutableIntStateOf(0) }
    val (stage, egg) = parts[at]
    val next = { at = (at + 1).coerceAtMost(parts.lastIndex) }
    val bars = Modifier.statusBarsPadding().navigationBarsPadding()
    LaunchedEffect(stage) { if (stage == HomePart.BAG) onEnd() }
    val battle = h.battle
    val grew = h.grew
    when {
        stage == HomePart.FIGHT && battle != null -> BattleScreen(
            battle, hour,
            headline = if (h.minutes > 0) "While your phone was locked for ${fmtMin(h.minutes.toDouble())}" else "While you were away",
            notes = listOfNotNull(
                when {
                    h.call == 0 -> null
                    h.callAtBedtime -> "You kept your ${h.call}-minute call until bedtime: +25%"
                    else -> "You called ${h.call} minutes and made it: +25%"
                },
                if (battle.bonusPct > 0) "Your cards helped: +${battle.bonusPct}%" else null,
            ),
            hat = s.meta.hat,
            inset = bars,
            trophyCard = { pull ->
                Box(Modifier.width(118.dp)) {
                    CardFace(Cards.byId.getValue(pull.cardId), Modifier.fillMaxWidth(), finish = pull.finish, serial = pull.serial, isNew = pull.isNew)
                }
            },
            onDone = next,
        )
        stage == HomePart.HATCH -> key(egg) { HatchScreen(h.hatched[egg], bars, next) }
        stage == HomePart.GROW && grew != null -> GrowScreen(grew, bars, next)
        stage == HomePart.CRATE -> CrateStage(h.loot, next)
        else -> BagStage(s, h, onSendOut, onStay)
    }
}

/** 0 wood .. 3 crystal. Set by time alone: how long the best lock was. */
fun crateTier(loot: List<Loot>): Int = loot.maxOf { l ->
    when (l.find.kind) {
        "trail" -> 2
        "night" -> 1
        else -> Rules.bandOf(l.find.minutes).coerceAtLeast(0)
    }
}

@Composable
private fun CrateStage(loot: List<Loot>, onOpen: () -> Unit) {
    val scope = rememberCoroutineScope()
    val clock = rememberClock()
    val fx = remember { Fx(31) }
    val top = remember { crateTier(loot) }
    val byTime = remember { Rules.bandOf(loot.maxOf { it.find.minutes }) }
    var level by remember { mutableIntStateOf(0) }
    var taps by remember { mutableIntStateOf(0) }
    var bursting by remember { mutableStateOf(false) }
    val fall = remember { Animatable(1f) }
    val wob = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val lid = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        fall.animateTo(0f, tween(330, easing = { it * it }))
        Feel.play("drop")
        Feel.buzz(Buzz.HEAVY)
        fx.shake(2.2f)
        fx.burst(22, 50f, fx.height * 0.6f, listOf(Color(0xFFE9D8BF), Color.White), Bit.DOT, speed = 70f, size = 1.7f, life = 0.6f)
        pop.snapTo(0.84f)
        pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 420f))
    }

    fun hit() {
        if (bursting || fall.value > 0.01f) return
        taps++
        val y = fx.height * 0.5f
        val look = CRATES[level]
        if (taps == 1 || level < top) {
            if (taps > 1) {
                level++
                val up = CRATES[level]
                Feel.play("upgrade", rate = 0.9f + level * 0.14f)
                Feel.buzz(if (level == 3) Buzz.EPIC else Buzz.RARE)
                fx.freeze(45)
                fx.shake(1.2f + level * 0.5f)
                fx.ring(50f, y, 40f + level * 9f, up.glow, 0.5f)
                fx.burst(18 + level * 12, 50f, y, listOf(up.body, up.glow, Color.White), Bit.STAR, speed = 90f + level * 12f, size = 1.6f)
            } else {
                Feel.play("crack")
                Feel.buzz(Buzz.HIT)
                fx.shake(0.9f)
                fx.burst(12, 50f, y, listOf(look.body, look.dark), Bit.PAPER, speed = 70f, size = 1.3f)
            }
            scope.launch {
                pop.snapTo(1.16f)
                pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
            }
            scope.launch {
                wob.snapTo(1f)
                wob.animateTo(0f, spring(dampingRatio = 0.18f, stiffness = 700f))
            }
        } else {
            bursting = true
            scope.launch {
                Feel.play("crack")
                pop.animateTo(0.86f, tween(170, easing = FastOutSlowInEasing))
                pause(110)
                Feel.play("burst")
                Feel.buzz(if (top >= 2) Buzz.EPIC else Buzz.RARE)
                fx.freeze(60 + top * 15)
                fx.shake(1.8f + top * 0.7f)
                if (top >= 2) fx.flash(0.4f)
                fx.ring(50f, y, 56f + top * 12f, look.glow, 0.6f)
                fx.burst(30 + top * 22, 50f, y, listOf(look.glow, look.body, C.gold, Color.White), Bit.STAR, speed = 110f + top * 14f, size = 1.8f, life = 1.2f)
                launch { pop.animateTo(1.12f, spring(dampingRatio = 0.4f, stiffness = 500f)) }
                Feel.play("gem", rate = 1.1f, volume = 0.7f)
                lid.animateTo(1f, tween(820, easing = LinearOutSlowInEasing))
                onOpen()
            }
        }
    }

    val look = CRATES[level]
    val left = (top - level + if (taps == 0) 2 else 1).coerceAtLeast(1)
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(STAGE_TOP, look.dark.darken(0.45f))))
            .clickable(remember { MutableInteractionSource() }, null) { hit() },
        contentAlignment = Alignment.Center,
    ) {
        Rays(look.glow, clock) { (0.3f + (if (taps == 0) 0f else 0.2f) + level * 0.14f) * (1f - fall.value) + lid.value * 0.6f }
        Column(
            fx.shaken(Modifier.widthIn(max = 520.dp).fillMaxSize()).statusBarsPadding().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            T(look.name, 32, Color.White, FontWeight.Black, align = TextAlign.Center)
            T(
                when {
                    level == 0 -> "Moss dragged this home"
                    level <= byTime -> "You passed ${Rules.TRIP_BANDS[level]} minutes locked"
                    loot.any { it.find.kind == "trail" } -> "Earned by a full trail card"
                    else -> "Earned by a quiet night"
                },
                15, Color.White.copy(alpha = 0.85f), FontWeight.Bold, align = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(0.82f), contentAlignment = Alignment.Center) { CrateArt(
                level, if (taps == 0) 0f else ((level + 1f) / (top + 1f)).coerceIn(0.3f, 1f), clock,
                Modifier.fillMaxWidth().graphicsLayer {
                    // Something inside wants out: every so often it jumps by itself.
                    val q = (clock.value % 1.7f) / 0.42f
                    val kick = if (!Feel.calm && q < 1f && lid.value == 0f && fall.value == 0f) sin(q * 3.1416f) else 0f
                    translationY = -fall.value * size.height * 2f + sin(clock.value * 2.2f) * 4f * density - kick * (12f + level * 5f) * density
                    rotationZ = wob.value * 9f + kick * sin(q * 19f) * 5f
                    scaleX = pop.value * (2f - pop.value).coerceIn(0.8f, 1.2f)
                    scaleY = pop.value
                },
                open = lid.value,
            )
                Spill(lid.asState())
            }
            Spacer(Modifier.height(20.dp))
            T(if (bursting) " " else if (left == 1) "Tap to open it" else "Tap to crack it", 18, Color.White, FontWeight.Black)
            Spacer(Modifier.height(14.dp))
            // Shows the whole ladder, so nobody has to wonder how the better ones happen.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in CRATES.indices) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(if (i == level) 16.dp else 11.dp).background(if (i <= level) CRATES[i].body else Color.White.copy(alpha = 0.18f), CircleShape))
                        T("${Rules.TRIP_BANDS[i]}m", 11, Color.White.copy(alpha = if (i <= level) 0.9f else 0.45f), FontWeight.ExtraBold)
                    }
                }
            }
        }
        FxLayer(fx)
    }
}

/** What flies out as the lid goes. */
@Composable
private fun Spill(lid: State<Float>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth
        for (i in 0 until 9) {
            Icon(if (i % 3 == 2) "star" else "gem", (22 + i % 4 * 6).dp, Modifier.align(Alignment.Center).graphicsLayer {
                val p = lid.value
                val side = (i - 4) / 4f
                translationX = side * p * w.toPx() * 0.62f
                translationY = (-(1.5f - kotlin.math.abs(side) * 0.5f) * p + 1.15f * p * p) * w.toPx() * 0.72f
                rotationZ = p * (200f + i * 40f) * (if (i % 2 == 0) 1f else -1f)
                alpha = if (p <= 0f) 0f else ((1f - p) / 0.25f).coerceIn(0f, 1f)
                val s = 0.4f + p
                scaleX = s
                scaleY = s
            })
        }
    }
}

@Composable
private fun BagStage(s: GameState, h: Actions.Homecoming, onSendOut: () -> Unit, onStay: () -> Unit) {
    val fx = remember { Fx(41) }
    // Only the latest are drawn; everything is already in the bag.
    val shown = remember { h.loot.takeLast(12) }
    fun rank(l: Loot) = l.card?.let { Cards.byId.getValue(it.cardId).rarity.ordinal } ?: -1
    val best = shown.maxOfOrNull { rank(it) } ?: -1
    LaunchedEffect(Unit) {
        if (shown.isNotEmpty()) fx.rain(36 + crateTier(shown) * 16, listOf(C.green, C.gold, C.blue, C.purple, C.orange))
        for ((i, l) in shown.withIndex().take(5)) {
            Feel.play("pop", rate = Feel.step(i + 3), volume = 0.8f)
            Feel.buzz(Buzz.TICK)
            pause(140)
            if (l.gems > 0) Feel.play("gem", rate = 1f + i * 0.06f, volume = 0.6f)
            // The best card gets its moment, but only a new one does. A duplicate is not dressed up as a win.
            if (best >= 0 && rank(l) == best && l.card?.isNew == true) {
                rarityFeel(best)
                fx.burst(20 + best * 22, 50f, fx.height * 0.4f, listOf(C.gold, C.green, C.blue, Color.White), if (best >= 2) Bit.STAR else Bit.PAPER, speed = 110f, size = 1.7f, life = 1.3f, up = 30f)
            }
            pause(110)
        }
    }
    Box(Modifier.fillMaxSize().background(C.bg).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(10.dp))
                Moss(Mood.HYPE, 112.dp, hat = s.meta.hat, wave = true)
                T("Moss is back", 30, C.ink, FontWeight.Black)
                if (h.minutes > 0) T("Your phone stayed locked for ${fmtMin(h.minutes.toDouble())}.", 14, C.sub, FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                // Only on the trip that lit it, not every time after.
                if (s.adv.flameDay == s.day.id && h.loot.any { it.find.minutes >= s.adv.goalMin }) FlameLit(s.adv.flame)
                for ((i, l) in shown.withIndex()) Postcard(l, Modifier.appear(minOf(i, 4), 250L))
                if (h.loot.size > shown.size) {
                    T("And ${h.loot.size - shown.size} earlier finds, already in your bag.", 13, C.sub, FontWeight.Bold)
                }
                NextUp(s)
                Spacer(Modifier.height(10.dp))
            }
            Chunky("SEND MOSS BACK OUT", onSendOut, Modifier.fillMaxWidth())
            T("Stay a bit", 14, C.faint, FontWeight.Bold, Modifier.bouncy(onStay).padding(12.dp))
        }
        FxLayer(fx)
    }
}

/** Today's flame catching light. */
@Composable
private fun FlameLit(days: Int) {
    val clock = rememberClock()
    val fx = remember { Fx(51) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pause(1100)
        Feel.play("flame")
        Feel.buzz(Buzz.EPIC, 0.8f)
        fx.burst(26, 16f, 12f, listOf(C.orange, C.gold, Color(0xFFFFF0A0)), Bit.DOT, speed = 46f, size = 1.1f, life = 0.9f, up = 26f, gravity = -14f)
        grow.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 260f))
    }
    Box(Modifier.padding(vertical = 5.dp)) {
        Card(color = C.orangeTint, border = C.orange.copy(alpha = 0.5f), edge = C.orange.copy(alpha = 0.6f), pad = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    Icon("flame", 52.dp, grey = true, alpha = 1f - grow.value.coerceIn(0f, 1f))
                    Icon("flame", 52.dp, Modifier.graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0.95f)
                        val f = sin(clock.value * 9f) * 0.05f + sin(clock.value * 5.3f) * 0.04f
                        scaleX = grow.value * (1f - f * 0.6f)
                        scaleY = grow.value * (1f + f)
                    })
                }
                Column(Modifier.weight(1f)) {
                    T("$days day flame", 21, C.orange, FontWeight.Black)
                    T("Lit for today. Nothing can take today away.", 13, C.sub)
                }
            }
        }
        FxLayer(fx, Modifier.matchParentSize())
    }
}

/** The next thing within reach, so there is a reason to lock it again. */
@Composable
private fun NextUp(s: GameState) {
    val boss = Raid.boss(s.raid.wins)
    val hp = Raid.hp(s.raid.wins)
    Card(Modifier.padding(vertical = 5.dp).appear(5, 200L), color = Color(0xFF1C2350), border = Color(0xFF2E3873), edge = Color(0xFF0E1230), pad = 14.dp) {
        BossHud(boss.name, hp, s.raid.hurt.toFloat())
        Spacer(Modifier.height(8.dp))
        T(locksLeft(hp - s.raid.hurt), 13, Color(0xFFCBD3FF), FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        EggRow(s)
    }
}

@Composable
private fun Postcard(l: Loot, modifier: Modifier) {
    val night = l.find.kind == "night"
    val title = l.place?.name ?: if (night) "A good night" else "Trail complete"
    val power = l.place?.power ?: if (night) Power.LUNAR else Power.SOLAR
    Card(modifier.padding(vertical = 5.dp), pad = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(46.dp).background(Brush.verticalGradient(listOf(power.main(), power.deep())), CircleShape),
                contentAlignment = Alignment.Center,
            ) { PowerEmblem(power, 28.dp) }
            Column(Modifier.weight(1f)) {
                T(title, 17, C.ink, FontWeight.Black)
                if (l.find.minutes > 0) T("${fmtMin(l.find.minutes.toDouble())} trip", 12, C.faint, FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        T(l.story, 13, C.sub)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            T("+${l.gems}", 15, C.blueDk, FontWeight.Black)
            Icon("gem", 18.dp)
            if (l.shards > 0) T("  +${l.shards} ${if (l.shards == 1) "shard" else "shards"}", 13, C.sub, FontWeight.Bold)
        }
        l.card?.let { pull ->
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(150.dp).align(Alignment.CenterHorizontally)) {
                CardFace(Cards.byId.getValue(pull.cardId), Modifier.fillMaxWidth(), finish = pull.finish, serial = pull.serial, isNew = pull.isNew)
            }
            if (!pull.isNew) {
                T("Already yours: +${pull.shards} shards", 12, C.sub, FontWeight.Bold, Modifier.fillMaxWidth(), TextAlign.Center)
            }
        }
    }
}

