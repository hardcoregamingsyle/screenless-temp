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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.engine.Nest
import com.screenless.app.engine.Raid
import com.screenless.app.engine.Rules
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** More than two and the little ones turn into clutter. The rest are in the pet book. */
private const val HOME_PETS = 2

private fun callLabel(min: Int): String = if (min >= 60) "${min / 60}h" else "${min}m"

/** Damage a lock of [minutes] would do for this player, target bonus included. */
fun previewDamage(s: GameState, minutes: Int): Int =
    (Raid.damage(minutes) * (1 + Raid.CALL_BONUS) * (1 + Raid.bonus(Raid.crew(s.col.cards)))).roundToInt()

/**
 * The top of Home: the valley, whoever is standing in it, and under it the button that sends Moss off.
 * Everything here points at one thing, which is putting the phone down.
 * [onNest] opens the pet book.
 * [over] is room at the top of the picture for what floats over it: the status bar and the counters.
 * [sky] is how much sky there is above the valley, for the boss card and the words to stand in.
 * With [bleed] the picture runs edge to edge, as at the top of a phone; without, it has a margin and round corners.
 * [below] goes on everything under the picture, and [notice] is said there before anything else.
 * [pack] is the other half of the row the egg is in; without it the egg has the row to itself.
 * [footnote] is one line under that row. [compact] draws everything closer, for a short phone.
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
    over: Dp = 0.dp,
    sky: Dp = 40.dp,
    bleed: Boolean = true,
    below: Modifier = Modifier,
    notice: (@Composable () -> Unit)? = null,
    pack: (@Composable (Modifier) -> Unit)? = null,
    footnote: String? = null,
    compact: Boolean = false,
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
    val family = remember(s.nest, s.meta.createdAt) {
        // The ones let out most recently are the ones shown.
        val shown = s.nest.pets.filter { it.out }.sortedByDescending { it.turn }.take(HOME_PETS).map { it.id }.toSet()
        familyOf(s).let { all -> all.copy(pets = all.pets.filter { it.id in shown }) }
    }

    LaunchedEffect(said) {
        if (said != null) {
            pause(4200)
            said = null
        }
    }

    Column(modifier.fillMaxWidth()) {
        val frame = if (bleed) Modifier.clip(RoundedCornerShape(bottomStart = Corner.card, bottomEnd = Corner.card))
        else Modifier.padding(horizontal = 16.dp).clip(RoundedCornerShape(Corner.card))
        Box(frame) {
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
                // Only what has been won back: grey shapes in the sky looked like a fault.
                ghosts = false,
                header = true,
                skyAbove = sky,
                // The egg has its own tile below.
                nest = false,
            )
            BossCard(
                boss.name, hp, s.raid.hurt.toFloat(),
                Modifier.padding(start = 16.dp, end = 16.dp, top = over + 8.dp),
                waiting = (s.raid.queued + if (call > 0 && !night) previewDamage(s, call) else 0).toFloat(),
                compact = compact,
            )
            BoxWithConstraints(Modifier.matchParentSize()) {
                // The valley's own height, under the extra sky.
                val art = maxWidth * 0.75f
                val bossTalks = said?.second == true
                AnimatedContent(
                    said ?: (home to false),
                    // The words stand just over whoever says them, and grow upward into the sky.
                    (if (bossTalks) Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = art * 0.57f)
                    else Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = art * 0.455f)).widthIn(max = maxWidth * 0.6f),
                    contentAlignment = if (bossTalks) Alignment.BottomEnd else Alignment.BottomStart,
                    transitionSpec = { (fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = 500f), 0.85f)) togetherWith fadeOut(tween(90)) },
                    label = "said",
                ) { (text, fromBoss) -> Speech(text, fromBoss) }
            }
        }
        Column(below.fillMaxWidth().padding(horizontal = 16.dp).padding(top = if (compact) 8.dp else 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            notice?.invoke()
            when {
                first -> HeroLine("Lock 60 seconds to beat ${boss.name}.")
                night -> HeroLine(
                    if (Rules.dreamPossible(s)) "${Raid.NIGHT_DAMAGE.toInt()} damage and a dream by morning."
                    else "Fights start again with your first pick-up after 4 AM.",
                )
                calls.isEmpty() -> HeroLine("Almost bedtime. Lock now and the night takes over at 10 PM.")
                else -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (m in calls) {
                            val on = m == call
                            Choice(
                                callLabel(m), on,
                                {
                                    Feel.play("pop", rate = 0.9f + Rules.CALLS.indexOf(m) * 0.14f)
                                    onCall(if (on) 0 else m)
                                },
                                if (compact) Modifier.weight(1f).height(42.dp) else Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                    // What the picked lock is worth.
                    val hits = if (call > 0) previewDamage(s, call) else 0
                    HeroLine(
                        when {
                            call == 0 -> "Pick a time: making it adds 25% damage."
                            s.raid.hurt + s.raid.queued + hits >= hp -> "Make it and ${boss.name} goes down."
                            else -> "$hits damage. Missing it costs nothing."
                        },
                    )
                }
            }
            // The button comes right after the choice, so it is on screen without scrolling even on a small phone.
            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
            HoldButton(
                if (night && !first) "Hold to say goodnight" else "Hold to send Moss",
                "Keep holding...",
                onLaunch,
                Modifier.fillMaxWidth(),
                padV = if (compact) 13.dp else 17.dp,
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
            Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
            // Side by side and the same height, whichever has more to say.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroEgg(s, clock, extra = if (night) 0 else call, onOpen = onNest, modifier = Modifier.weight(1f).fillMaxHeight())
                pack?.invoke(Modifier.weight(1f).fillMaxHeight())
            }
            if (footnote != null) {
                Spacer(Modifier.height(8.dp))
                HeroLine(footnote)
            }
        }
    }
}

/** What Moss says when poked. Some of it is about the egg he is looking after. */
private val MOSS_LINES = listOf(
    "Hey, that tickles.",
    "I do my best work when you're not looking.",
    "You + a locked phone = me with a big stick.",
    "Poke me later. Lock me in now.",
    "I'm fast. For a sloth.",
    "Every minute you're gone, I land a hit.",
    "The egg moved. Did you see that?",
    "The egg only gets warm while your phone is locked.",
    "I'm guarding the egg. You go outside.",
    "Shh. The egg can hear notifications.",
)

/** A line of explanation under the choice or the tiles. */
@Composable
private fun HeroLine(text: String) {
    T(text, 14, C.sub, FontWeight.Bold, Modifier.fillMaxWidth(), TextAlign.Center)
}

/** Half of the row under the button: a picture, a name, one line and a bar, on a card that presses. */
@Composable
internal fun HomeTile(
    title: String,
    line: String,
    lineColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    art: @Composable () -> Unit,
    bar: @Composable () -> Unit,
) {
    Card(modifier, pad = 0.dp, onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.width(38.dp), contentAlignment = Alignment.Center) { art() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                T(title, 16, C.ink, FontWeight.ExtraBold)
                T(line, 14, lineColor, FontWeight.ExtraBold)
                Spacer(Modifier.height(2.dp))
                bar()
            }
        }
    }
}

/**
 * The egg in the nest; a tap opens the pet book. [extra] is what the picked lock would add, and shows as a paler
 * stretch of the bar.
 */
@Composable
private fun HeroEgg(s: GameState, clock: State<Float>, extra: Int, onOpen: (() -> Unit)?, modifier: Modifier) {
    val power = Nest.power(s)
    val left = Nest.left(s.nest)
    val share = Nest.share(s.nest)
    val more = ((s.nest.warm + extra) / Nest.need(s.nest.no)).toFloat().coerceIn(share, 1f).let { if (it > 0.93f) 1f else it }
    val soon = left == 0 || extra >= left
    HomeTile(
        "Egg",
        when {
            left == 0 -> "About to hatch!"
            extra >= left -> "This lock hatches it!"
            else -> "$left locked min"
        },
        if (soon) C.goldDk else C.sub,
        modifier,
        onOpen,
        art = { EggArt(power, clock, Modifier.width(36.dp), warm = share) },
    ) {
        Box {
            Bar(if (more > share) more else 0f, C.gold.copy(alpha = 0.4f), height = 10.dp)
            Bar(share, C.gold, height = 10.dp, track = Color.Transparent)
        }
    }
}

@Composable
private fun Speech(text: String, boss: Boolean) {
    val bg = if (boss) C.night else C.surface
    Box(
        Modifier
            .padding(bottom = 9.dp)
            .drawBehind {
                val d = density
                val p = Path()
                if (boss) {
                    p.moveTo(size.width - 60f * d, size.height - 1f); p.lineTo(size.width - 42f * d, size.height + 9f * d); p.lineTo(size.width - 40f * d, size.height - 1f)
                } else {
                    p.moveTo(30f * d, size.height - 1f); p.lineTo(40f * d, size.height + 9f * d); p.lineTo(50f * d, size.height - 1f)
                }
                p.close()
                drawPath(p, bg)
            }
            .background(bg, RoundedCornerShape(Corner.tile))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) { T(text, 14, if (boss) Color.White else C.ink, FontWeight.Bold, maxLines = 2) }
}
