package com.screenless.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Loot
import com.screenless.app.engine.Pull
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
            headline = if (h.minutes > 0) "Locked ${fmtMin(h.minutes.toDouble())}" else "While you were away",
            notes = listOfNotNull(
                when {
                    h.call == 0 -> null
                    h.callAtBedtime -> "You kept your ${h.call}-minute call until bedtime: +25%"
                    else -> "You kept your ${h.call}-minute call: +25%"
                },
                if (battle.bonusPct > 0) "Your cards helped: +${battle.bonusPct}%" else null,
            ),
            hat = s.meta.hat,
            inset = bars,
            trophyCard = { pull ->
                Box(Modifier.width(104.dp)) {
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
    var ladder by remember { mutableStateOf(false) }
    BackHandler(enabled = ladder) { ladder = false }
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
                fx.burst(16 + top * 8, 50f, y, listOf(look.glow, look.body, C.gold, Color.White), Bit.STAR, speed = 110f + top * 14f, size = 1.8f, life = 1.2f)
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
        Modifier.fillMaxSize().background(C.night900)
            .clickable(remember { MutableInteractionSource() }, null) { hit() },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            fx.shaken(Modifier.widthIn(max = 520.dp).fillMaxSize()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            T(look.name, 28, Color.White, FontWeight.ExtraBold, align = TextAlign.Center)
            T(
                when {
                    level == 0 -> "Moss dragged this home"
                    level <= byTime -> "You passed ${Rules.TRIP_BANDS[level]} minutes locked"
                    loot.any { it.find.kind == "trail" } -> "Earned by a full trail card"
                    else -> "Earned by a quiet night"
                },
                16, C.nightText, align = TextAlign.Center,
            )
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.widthIn(max = 360.dp).fillMaxWidth(0.82f), contentAlignment = Alignment.Center) {
                    CrateArt(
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
            }
            Solid(
                if (left == 1) "Open it" else "Crack it",
                { hit() },
                Modifier.fillMaxWidth().graphicsLayer { alpha = if (bursting) 0f else 1f },
                tone = Tone.LIGHT,
            )
        }
        // How the better crates happen is one tap away, so nobody has to wonder.
        InfoDot({ ladder = true }, Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp), color = C.nightText)
        FxLayer(fx)
        BottomSheet(ladder, { ladder = false }) { CrateLadder() }
    }
}

@Composable
private fun CrateLadder() {
    T("Longer locks, better crates", 22, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    for (i in CRATES.indices) {
        if (i > 0) Rule()
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            T(CRATES[i].name, 16, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
            T("${Rules.TRIP_BANDS[i]} min locked", 14, C.sub)
        }
    }
    Spacer(Modifier.height(8.dp))
    T("A quiet night earns at least silver, a full trail card gold.", 14, C.sub, align = TextAlign.Center)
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

private fun rarityOf(p: Pull): Int = Cards.byId.getValue(p.cardId).rarity.ordinal

/** Moss in the valley, what came home in three numbers, and the best cards. The stories are a tap away. */
@Composable
private fun BagStage(s: GameState, h: Actions.Homecoming, onSendOut: () -> Unit, onStay: () -> Unit) {
    val fx = remember { Fx(41) }
    val pulls = remember { h.loot.mapNotNull { it.card } }
    // The best few are shown, new ones first. All of them are already in the collection.
    val cards = remember { pulls.sortedWith(compareByDescending<Pull> { it.isNew }.thenByDescending { rarityOf(it) }).take(3) }
    // Only a new card gets a moment. A duplicate is not dressed up as a win.
    val best = remember { pulls.filter { it.isNew }.maxOfOrNull { rarityOf(it) } ?: -1 }
    val gems = remember { h.loot.sumOf { it.gems } }
    val shards = remember { h.loot.sumOf { it.shards + (it.card?.shards ?: 0) } }
    // Only on the trip that lit it, not every time after.
    val lit = s.adv.flameDay == s.day.id && h.loot.any { it.find.minutes >= s.adv.goalMin }
    var counted by remember { mutableStateOf(false) }
    var stories by remember { mutableStateOf(false) }
    BackHandler(enabled = stories) { stories = false }
    LaunchedEffect(Unit) {
        counted = true
        for ((i, l) in h.loot.takeLast(5).withIndex()) {
            Feel.play("pop", rate = Feel.step(i + 3), volume = 0.8f)
            Feel.buzz(Buzz.TICK)
            pause(140)
            if (l.gems > 0) Feel.play("gem", rate = 1f + i * 0.06f, volume = 0.6f)
            pause(110)
        }
        // Coming home with something is the moment the whole lock was for. Leaves and petals, not sparks.
        if (h.loot.isNotEmpty()) {
            fx.burst(14, 50f, fx.height * 0.24f, HOME_LEAVES, Bit.LEAF, speed = 90f, size = 2f, life = 1.4f, up = 36f)
            fx.burst(12, 50f, fx.height * 0.24f, HOME_PETALS, Bit.LEAF, speed = 90f, size = 1.6f, life = 1.4f, up = 36f)
        }
        if (best >= 0) {
            rarityFeel(best)
            if (best >= Rarity.EPIC.ordinal) {
                fx.burst(20 + best * 6, 50f, fx.height * 0.3f, HOME_LEAVES + HOME_PETALS, Bit.LEAF, speed = 110f, size = 2f, life = 1.3f, up = 30f)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(C.bg).pointerInput(Unit) { detectTapGestures { } }) {
        val full = maxHeight
        // On a short phone the gaps draw in, and the scene above gives way before anything else does.
        val gap = if (full < 700.dp) 10.dp else 16.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Welcome(s, Modifier.weight(1f).fillMaxWidth())
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().heightIn(max = (full - 150.dp).coerceAtLeast(240.dp))
                    .navigationBarsPadding().padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Scrolls only if large text leaves no other way; the buttons below always stay in view.
                Column(
                    Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    T("Moss is back", 28, C.ink, FontWeight.Black, align = TextAlign.Center)
                    if (h.minutes > 0) T("Locked ${fmtMin(h.minutes.toDouble())}", 16, C.sub, FontWeight.Bold)
                    if (h.loot.isNotEmpty()) {
                        Spacer(Modifier.height(gap))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RewardTile("gem", if (counted) gems else 0, "Gems", C.blueTint, C.blueDk, Modifier.weight(1f).appear(1, 160L))
                            RewardTile("star", if (counted) shards else 0, "Shards", C.goldTint, C.goldDk, Modifier.weight(1f).appear(2, 160L))
                            if (lit) FlameTile(s.adv.flame, Modifier.weight(1f).appear(3, 160L))
                        }
                    }
                    if (cards.isNotEmpty()) {
                        Spacer(Modifier.height(gap))
                        FoundCards(cards, { stories = true }, Modifier.appear(4, 160L))
                    }
                }
                Spacer(Modifier.height(gap))
                Solid("Send Moss back out", onSendOut, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (h.loot.isNotEmpty()) {
                        Solid("His postcards", { stories = true }, Modifier.weight(1f), tone = Tone.SOFT, size = 16, padV = 12.dp)
                    }
                    Solid("Stay a bit", onStay, Modifier.weight(1f), tone = Tone.SOFT, size = 16, padV = 12.dp)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        FxLayer(fx)
        BottomSheet(stories, { stories = false }) { Postcards(h.loot) }
    }
}

private val HOME_LEAVES = listOf(Color(0xFF35D28A), Color(0xFF8EE07A))
private val HOME_PETALS = listOf(Color(0xFFFF6FB0), Color(0xFFFF9EC4), Color(0xFFFFD23F))

/** The valley by day with Moss big on its front hill, and the rounded top of the white sheet over its foot. */
@Composable
private fun Welcome(s: GameState, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        // Moss is as big as the room allows, so he is the first to shrink on a short phone.
        val tall = (maxHeight * 0.74f).coerceAtMost(240.dp)
        DayValley(Raid.restored(s.raid.wins), Modifier.matchParentSize())
        Moss(Mood.HYPE, tall * (240f / 292f), Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), hat = s.meta.hat, wave = true)
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(Corner.card)
                .background(C.bg, RoundedCornerShape(topStart = Corner.card, topEnd = Corner.card)),
        )
    }
}

/**
 * The valley by day with nothing written over it, filling whatever room it is given: sky, mountains, hills and
 * what has been won back on them. The land stretches to the width; the things standing on it keep their shape.
 */
@Composable
internal fun DayValley(wins: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.clipToBounds()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF6EC3FF), Color(0xFFE4F6FF)), 0f, h))
        puff(w * 0.16f, h * 0.24f, density)
        puff(w * 0.8f, h * 0.36f, density * 0.7f)
        // Only the tall picture has sky enough for the sun.
        if (h > 220.dp.toPx()) {
            val sun = Offset(w * 0.82f, h * 0.17f)
            drawCircle(Color(0x73FFF3B0), 36.dp.toPx(), sun)
            drawCircle(Color(0xFFFFE27A), 23.dp.toPx(), sun)
        }
        val sx = w / 400f
        // About 200 units of the drawing are wanted in view, without squashing the hills out of shape.
        val sy = (h / 200f).coerceIn(sx * 0.55f, sx)
        translate(0f, h - 262f * sy) {
            scale(sx, sy, Offset.Zero) { land("mountains", sx) }
            if (wins > 4) upright(368f, sx, sy) { land("lighthouse", sy) }
            scale(sx, sy, Offset.Zero) { land("hillsBack", sx) }
            if (wins > 7) upright(297f, sx, sy) { land("elder", sy) }
            if (wins > 1) {
                upright(82f, sx, sy) {
                    land("windmill", sy)
                    translate(82f, 116f) { rotate(12f, Offset.Zero) { land("sails", sy) } }
                }
            }
            scale(sx, sy, Offset.Zero) {
                land("hillsFront", sx)
                if (wins > 0) land("river", sx)
            }
            if (wins > 2) upright(100f, sx, sy) { land("orchard", sy) }
            if (wins > 3) upright(330f, sx, sy) { land("camp", sy) }
        }
    }
}

private fun DrawScope.land(key: String, px: Float) {
    stamp(key, Art.valley(key), HEX, px)
}

/** Draws at one scale both ways, with the point [x] across the drawing kept where the stretched land has it. */
private fun DrawScope.upright(x: Float, sx: Float, sy: Float, block: DrawScope.() -> Unit) {
    translate(x * (sx - sy), 0f) { scale(sy, Offset.Zero) { block() } }
}

private fun DrawScope.puff(x: Float, y: Float, s: Float) {
    val c = Color.White.copy(alpha = 0.85f)
    drawOval(c, Offset(x - 26f * s, y - 6f * s), Size(52f * s, 14f * s))
    drawCircle(c, 11f * s, Offset(x - 7f * s, y - 6f * s))
    drawCircle(c, 8.5f * s, Offset(x + 9f * s, y - 4f * s))
}

private fun rarityInk(r: Rarity): Color = when (r) {
    Rarity.COMMON -> C.sub
    Rarity.RARE -> C.blueDk
    Rarity.EPIC -> C.purpleDk
    Rarity.MYTHIC -> C.goldDk
}

/** What he found, as one key: a tap reads where each came from. */
@Composable
private fun FoundCards(cards: List<Pull>, onOpen: () -> Unit, modifier: Modifier) {
    Card(modifier, pad = 10.dp, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (cards.size == 1) {
                val pull = cards[0]
                val def = Cards.byId.getValue(pull.cardId)
                CardThumb(pull, 52.dp)
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    T(def.name, 16, C.ink, FontWeight.ExtraBold, maxLines = 1)
                    T(
                        if (pull.isNew) "New ${def.rarity.label.lowercase()} card" else "Again, so +${pull.shards} shards",
                        14, if (pull.isNew) rarityInk(def.rarity) else C.sub, FontWeight.Bold,
                    )
                }
            } else {
                for ((i, pull) in cards.withIndex()) {
                    val def = Cards.byId.getValue(pull.cardId)
                    Column(Modifier.weight(1f).appear(i + 4, 160L), horizontalAlignment = Alignment.CenterHorizontally) {
                        CardThumb(pull, 48.dp)
                        T(def.name, 12, C.ink, FontWeight.ExtraBold, align = TextAlign.Center, maxLines = 2)
                        T(
                            if (pull.isNew) "New ${def.rarity.label.lowercase()}" else "+${pull.shards} shards",
                            12, if (pull.isNew) rarityInk(def.rarity) else C.sub, FontWeight.Bold, align = TextAlign.Center, maxLines = 1,
                        )
                    }
                }
            }
            Glyph("chevR", 16.dp, C.faint)
        }
    }
}

/** The card's picture in a frame of its rarity. Foil and Holo keep their light. */
@Composable
private fun CardThumb(pull: Pull, size: Dp) {
    val def = Cards.byId.getValue(pull.cardId)
    val pc = def.power.main()
    val inner = RoundedCornerShape(Corner.tile - 3.dp)
    Box(
        Modifier.size(size)
            .background(Brush.linearGradient(C.look.frames[def.rarity.ordinal]), RoundedCornerShape(Corner.tile))
            .padding(3.dp)
            .background(Brush.verticalGradient(listOf(pc.lighten(0.84f), pc.lighten(0.56f))), inner),
        contentAlignment = Alignment.Center,
    ) {
        CreatureArt(def.id, Modifier.size(size - 10.dp))
        if (pull.finish > 0) {
            val light = if (pull.finish == 2) {
                listOf(Color(0x33FF6EC7), Color(0x33FFE66E), Color(0x336EC8FF), Color(0x33B66EFF))
            } else {
                listOf(Color.Transparent, Color.White.copy(alpha = 0.45f), Color.Transparent)
            }
            Box(Modifier.matchParentSize().background(Brush.linearGradient(light), inner))
        }
    }
}

/** A prize tile: the thing, how many, and its name underneath, on a flat tint of its own colour. */
@Composable
private fun PrizeTile(label: String, tint: Color, ink: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.background(tint, RoundedCornerShape(Corner.card)).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
        T(label, 12, ink, FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun RewardTile(icon: String, value: Int, label: String, tint: Color, ink: Color, modifier: Modifier) {
    PrizeTile(label, tint, ink, modifier) {
        Icon(icon, 34.dp)
        CountText(value, 22, ink, weight = FontWeight.Black)
    }
}

/** Today's flame catching light. */
@Composable
private fun FlameTile(days: Int, modifier: Modifier) {
    val clock = rememberClock()
    val fx = remember { Fx(51) }
    val grow = remember { Animatable(0f) }
    val ink = C.orange.darken(0.35f)
    LaunchedEffect(Unit) {
        pause(1100)
        Feel.play("flame")
        Feel.buzz(Buzz.EPIC, 0.8f)
        fx.burst(14, 50f, 28f, listOf(C.orange, C.gold), Bit.DOT, speed = 46f, size = 2.4f, life = 0.9f, up = 26f, gravity = -14f)
        grow.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 260f))
    }
    Box(modifier) {
        PrizeTile("Day flame", C.orangeTint, ink, Modifier.fillMaxWidth()) {
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Icon("flame", 34.dp, grey = true, alpha = 1f - grow.value.coerceIn(0f, 1f))
                Icon("flame", 34.dp, Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.95f)
                    val f = sin(clock.value * 9f) * 0.05f + sin(clock.value * 5.3f) * 0.04f
                    scaleX = grow.value * (1f - f * 0.6f)
                    scaleY = grow.value * (1f + f)
                })
            }
            T("$days", 22, ink, FontWeight.Black)
        }
        FxLayer(fx, Modifier.matchParentSize())
    }
}

/** Where he went on each trip, and what he wrote about it. */
@Composable
private fun Postcards(loot: List<Loot>) {
    T("His postcards", 22, C.ink, FontWeight.ExtraBold)
    Spacer(Modifier.height(8.dp))
    Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
        for ((i, l) in loot.withIndex()) {
            if (i > 0) Rule()
            val night = l.find.kind == "night"
            val title = l.place?.name ?: if (night) "A good night" else "Trail complete"
            val power = l.place?.power ?: if (night) Power.LUNAR else Power.SOLAR
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).background(power.deep(), CircleShape), contentAlignment = Alignment.Center) {
                    PowerEmblem(power, 24.dp)
                }
                Column(Modifier.weight(1f)) {
                    T(title, 16, C.ink, FontWeight.ExtraBold)
                    if (l.find.minutes > 0) T("${fmtMin(l.find.minutes.toDouble())} trip", 12, C.faint, FontWeight.Bold)
                    T(l.story, 14, C.sub)
                    l.card?.let { pull ->
                        val name = Cards.byId.getValue(pull.cardId).name
                        T(if (pull.isNew) "New card: $name" else "$name again, so +${pull.shards} shards", 14, C.sub, FontWeight.Bold)
                    }
                }
            }
        }
    }
}
