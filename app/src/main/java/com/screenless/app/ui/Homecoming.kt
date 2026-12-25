package com.screenless.app.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.activity.compose.BackHandler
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
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Loot
import com.screenless.app.engine.Pull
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
            Chunky(
                if (left == 1) "Open it" else "Crack it",
                { hit() },
                Modifier.fillMaxWidth().graphicsLayer { alpha = if (bursting) 0f else 1f },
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

/** One picture, what came home in three numbers, and the best cards. The stories are a tap away. */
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
        // Coming home with something is the moment the whole lock was for.
        if (h.loot.isNotEmpty()) fx.burst(24, 50f, fx.height * 0.28f, listOf(C.gold, C.green, C.blue), Bit.PAPER, speed = 90f, size = 1.6f, life = 1.4f, up = 36f)
        if (best >= 0) {
            rarityFeel(best)
            if (best >= Rarity.EPIC.ordinal) {
                fx.burst(20 + best * 6, 50f, fx.height * 0.6f, listOf(C.gold, C.green, C.blue), Bit.STAR, speed = 110f, size = 1.7f, life = 1.3f, up = 30f)
            }
        }
    }
    Box(Modifier.fillMaxSize().background(C.bg).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // On a short phone everything draws in, so the prize cards are not left behind the button.
                val short = LocalConfiguration.current.screenHeightDp < 720
                val gap = if (short) 12.dp else 24.dp
                Moss(Mood.HYPE, if (cards.isEmpty()) (if (short) 136.dp else 180.dp) else if (short) 80.dp else 120.dp, hat = s.meta.hat, wave = true)
                Spacer(Modifier.height(if (short) 4.dp else 16.dp))
                T("Moss is back", 28, C.ink, FontWeight.ExtraBold)
                if (h.minutes > 0) T("Locked ${fmtMin(h.minutes.toDouble())}", 16, C.sub)
                if (h.loot.isNotEmpty()) {
                    Spacer(Modifier.height(gap))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RewardTile("gem", if (counted) gems else 0, "gems", C.blue, Color.White, C.blueDk, Modifier.weight(1f).appear(1, 160L))
                        RewardTile("star", if (counted) shards else 0, "shards", C.gold, C.ink, C.goldDk, Modifier.weight(1f).appear(2, 160L))
                        if (lit) FlameTile(s.adv.flame, Modifier.weight(1f).appear(3, 160L))
                    }
                }
                if (cards.isNotEmpty()) {
                    Spacer(Modifier.height(gap))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((i, pull) in cards.withIndex()) {
                            Box(Modifier.width(if (short) 76.dp else if (cards.size > 2) 96.dp else 112.dp).appear(i + 4, 160L)) {
                                CardFace(Cards.byId.getValue(pull.cardId), Modifier.fillMaxWidth(), finish = pull.finish, serial = pull.serial, isNew = pull.isNew)
                            }
                        }
                    }
                }
                if (h.loot.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Quiet("See his postcards", { stories = true })
                    Spacer(Modifier.height(if (short) 0.dp else 16.dp))
                }
            }
            Chunky("Send Moss back out", onSendOut, Modifier.fillMaxWidth())
            Quiet("Stay a bit", onStay)
            Spacer(Modifier.height(8.dp))
        }
        FxLayer(fx)
        BottomSheet(stories, { stories = false }) { Postcards(h.loot) }
    }
}

/** A prize tile: its name on a band of its colour, the thing and how many underneath. */
@Composable
private fun PrizeTile(label: String, color: Color, onColor: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(Corner.card)
    Column(modifier.background(color, shape).padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(label.uppercase(), 12, onColor, FontWeight.ExtraBold, Modifier.padding(vertical = 4.dp), spacing = 0.6f, maxLines = 1)
        Column(
            Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(Corner.tile)).padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
private fun RewardTile(icon: String, value: Int, label: String, color: Color, onColor: Color, number: Color, modifier: Modifier) {
    PrizeTile(label, color, onColor, modifier) {
        Icon(icon, 32.dp)
        CountText(value, 28, number, weight = FontWeight.Black)
    }
}

/** Today's flame catching light. */
@Composable
private fun FlameTile(days: Int, modifier: Modifier) {
    val clock = rememberClock()
    val fx = remember { Fx(51) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pause(1100)
        Feel.play("flame")
        Feel.buzz(Buzz.EPIC, 0.8f)
        fx.burst(14, 50f, 28f, listOf(C.orange, C.gold), Bit.DOT, speed = 46f, size = 2.4f, life = 0.9f, up = 26f, gravity = -14f)
        grow.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 260f))
    }
    Box(modifier) {
        PrizeTile("day flame", C.orange, Color.White, Modifier.fillMaxWidth()) {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                Icon("flame", 32.dp, grey = true, alpha = 1f - grow.value.coerceIn(0f, 1f))
                Icon("flame", 32.dp, Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0.95f)
                    val f = sin(clock.value * 9f) * 0.05f + sin(clock.value * 5.3f) * 0.04f
                    scaleX = grow.value * (1f - f * 0.6f)
                    scaleY = grow.value * (1f + f)
                })
            }
            T("$days", 28, C.orange, FontWeight.Black)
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
