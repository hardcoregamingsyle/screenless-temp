package com.screenless.app.ui

import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.derivedStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.Adventures
import com.screenless.app.engine.Packs
import com.screenless.app.engine.QuestDef
import com.screenless.app.engine.Quests
import com.screenless.app.engine.Rules
import java.time.LocalTime
import kotlin.math.roundToInt

private enum class HomeSheet { PACK, FLAME }

/** How far down the counters reach below the clock and battery. */
private val COUNTERS = 44.dp

/** Roughly what goes under the picture before the fold, for deciding how much sky a phone can spare. */
private val UNDER_PICTURE = 232.dp

/**
 * Home has one job: send Moss off. The valley and the button come first, with the egg and the pack under them;
 * the flame, the quests and the journal follow. Everything about today and how the game works is on the You screen.
 *
 * With [underStatus] (a phone) the valley and its sky run up under the clock and battery and the counters float
 * on it. [onSky] then says when the sky up there is so dark that the clock should be white.
 */
@Composable
fun HomeScreen(
    s: GameState,
    hasUsage: Boolean,
    wide: Boolean,
    onCall: (Int) -> Unit,
    onLaunch: () -> Unit,
    onRip: () -> Unit,
    onOpenUsage: () -> Unit,
    // Home no longer shows the avatar, because You is a tab. Kept so the caller does not have to change.
    @Suppress("UNUSED_PARAMETER") onOpenProfile: () -> Unit,
    onClaimQuest: (QuestDef) -> Unit,
    onClaimChest: () -> Unit,
    onOpenJournal: () -> Unit,
    onSetGoal: (Int) -> Unit,
    onSetPlan: (String) -> Unit,
    onOpenPets: () -> Unit,
    underStatus: Boolean = false,
    onSky: (Boolean) -> Unit = {},
) {
    val now = System.currentTimeMillis()
    val time = LocalTime.now()
    val hour = time.hour + time.minute / 60f
    var sheet by remember { mutableStateOf<HomeSheet?>(null) }
    val scroll = rememberScrollState()
    val side = rememberScrollState()
    val scrolled by remember { derivedStateOf { scroll.value > 0 || side.value > 0 } }
    // The picture has moved up far enough that the counters need their own white ground.
    val past = with(LocalDensity.current) { 16.dp.toPx() }
    val covered by remember(past) { derivedStateOf { scroll.value > past } }
    val darkSky = underStatus && !covered && skyAt(hour).top.luminance() < 0.2f
    DisposableEffect(darkSky) {
        onSky(darkSky)
        onDispose { onSky(false) }
    }
    val flame = { sheet = HomeSheet.FLAME }
    val packs = { sheet = HomeSheet.PACK }
    val hero: @Composable (Dp, Dp, Boolean, Boolean) -> Unit = { over, sky, bleed, compact ->
        RaidHero(
            s, now, hour, onCall, onLaunch,
            onNest = onOpenPets,
            over = over,
            sky = sky,
            bleed = bleed,
            below = Modifier.appear(1),
            notice = { if (!hasUsage) UsageCard(onOpenUsage) },
            pack = { m -> PackTile(s, onRip, packs, m) },
            // A pack that is waiting can still be lost, so what is at stake is said here.
            footnote = if (Rules.tierOf(s.forge.charge) >= 0) packSentence(s) else null,
            compact = compact,
        )
    }
    val rest: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            s.adv.comeback?.takeIf { s.track.shield || now < it.until }?.let { ComebackCard(it, s.track.shield, Modifier.appear(2)) }
            FlameRow(s, flame, Modifier.appear(3))
            QuestList(s, onClaimQuest, onClaimChest, Modifier.appear(4))
            Card(Modifier.appear(4), pad = 0.dp, onClick = onOpenJournal) {
                ListRow(
                    "Travel journal", Modifier.padding(horizontal = 14.dp),
                    note = "${Adventures.PLACES.count { it.id in s.adv.journal }} of ${Adventures.PLACES.size} places found",
                    icon = "map",
                ) { Glyph("chevR", 16.dp, C.faint) }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        if (underStatus) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val status = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
                val over = status + COUNTERS
                // As much sky as the screen can spare with the button still on it.
                val short = maxHeight < 640.dp
                val sky = (maxHeight - maxWidth * 0.75f - UNDER_PICTURE).coerceIn(over - if (short) 14.dp else 8.dp, over + 76.dp)
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    hero(over, sky, true, short)
                    Spacer(Modifier.height(24.dp))
                    rest()
                    Spacer(Modifier.height(24.dp))
                }
                Box(Modifier.fillMaxWidth()) {
                    // White comes in behind the counters once the picture has moved up under them.
                    Box(
                        Modifier.matchParentSize()
                            .graphicsLayer { alpha = ((scroll.value - 8.dp.toPx()) / 16.dp.toPx()).coerceIn(0f, 1f) }
                            .background(C.bg)
                            // And nothing hidden under it can be tapped.
                            .then(if (covered) Modifier.pointerInput(Unit) { detectTapGestures { } } else Modifier),
                    ) {
                        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(C.line))
                    }
                    TopBar(s, flame, packs, Modifier.statusBarsPadding())
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                TopBar(s, flame, packs)
                Box(Modifier.fillMaxWidth().height(2.dp).background(if (scrolled) C.line else C.bg))
                if (wide) {
                    // Side by side on a tablet: the valley stays put while the rest scrolls.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                    // The picture is only as wide as lets the button and tiles sit under it without scrolling.
                    val widest = ((maxHeight - UNDER_PICTURE - 40.dp) / 0.75f + 32.dp).coerceAtLeast(360.dp)
                    Row(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1.1f).verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.widthIn(max = widest)) { hero(0.dp, 40.dp, false, false) }
                            Spacer(Modifier.height(24.dp))
                        }
                        Column(Modifier.weight(1f).verticalScroll(side)) {
                            rest()
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                    }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                        hero(0.dp, 40.dp, false, false)
                        Spacer(Modifier.height(24.dp))
                        rest()
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
        BottomSheet(sheet == HomeSheet.PACK, { sheet = null }) { SheetColumn { PackFacts(s) } }
        BottomSheet(sheet == HomeSheet.FLAME, { sheet = null }) { SheetColumn { FlameSettings(s, onSetGoal, onSetPlan) } }
    }
    BackHandler(enabled = sheet != null) { sheet = null }
}

/** What goes in a bottom sheet. It scrolls when it is taller than the screen. */
@Composable
internal fun SheetColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/** The one tinted box: without this permission nothing else on the screen works. */
@Composable
private fun UsageCard(onOpenUsage: () -> Unit) {
    Card(
        Modifier.padding(bottom = 12.dp).appear(0),
        color = C.redTint, border = C.red, onClick = onOpenUsage,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon("shieldWarn", 40.dp)
            Column(Modifier.weight(1f)) {
                T("Turn on Usage Access", 16, C.ink, FontWeight.ExtraBold)
                T("Screenless reads Android's app log on your phone. Nothing is uploaded.", 14, C.sub)
            }
            Glyph("chevR", 16.dp, C.ink)
        }
    }
}

/** The day flame, gems and charge. A tap on the flame or the charge says what they are. */
@Composable
private fun TopBar(s: GameState, onFlame: () -> Unit, onCharge: () -> Unit, modifier: Modifier = Modifier) {
    val lit = s.adv.flame > 0 && s.adv.flameDay == s.day.id
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopStat("flame", s.adv.flame.toString(), if (lit) C.orange else C.idle, onClick = onFlame)
        TopStat("gem", s.meta.gems.toString(), C.blueDk)
        TopStat("bolt", Math.round(s.forge.charge).toString(), if (s.forge.charge < 0) C.red else C.purpleDk, onClick = onCharge)
    }
}

/** Charge still missing for the tier above [charge], or 0 at the top. */
private fun toNext(charge: Double): Int {
    val next = Rules.TIER_AT.firstOrNull { it > charge } ?: return 0
    return (next - charge).roundToInt().coerceAtLeast(1)
}

/** Where the pack stands, in full: what waiting would bring or a slip would cost, or what it takes to get one. */
private fun packSentence(s: GameState): String {
    val c = s.forge.charge
    val tier = Rules.tierOf(c)
    val risk = if (s.meta.guards > 0) "A guard covers one slip." else "A scroll slip loses it."
    return when {
        tier >= 0 && toNext(c) > 0 && !s.track.shield -> "${toNext(c)} min to ${Rules.TIER_NAMES[tier + 1]}. $risk"
        tier >= 0 -> "Open it to lock it in. $risk"
        s.track.shield -> "Charges again after your first pick-up past 4 AM."
        c < 0 -> "Lock ${(-c).roundToInt().coerceAtLeast(1)} minutes to climb back to zero."
        else -> "Lock ${toNext(c)} more minutes to get one."
    }
}

/** The pack, beside the egg: what it is, how near it is, and a way to open it when there is something to open. */
@Composable
private fun PackTile(s: GameState, onRip: () -> Unit, onInfo: () -> Unit, modifier: Modifier) {
    val c = s.forge.charge
    val tier = Rules.tierOf(c)
    val inf = rememberInfiniteTransition(label = "pack")
    val bob = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "bob")
    Box(modifier) {
        HomeTile(
            when {
                tier >= 0 -> "${Rules.TIER_NAMES[tier]} pack"
                c < 0 -> "In debt"
                else -> "Next pack"
            },
            when {
                tier >= 0 -> "Tap to open"
                s.track.shield -> "After 4 AM"
                c < 0 -> "${(-c).roundToInt().coerceAtLeast(1)} min to zero"
                else -> "${toNext(c)} locked min"
            },
            if (tier >= 0) C.mainInk else C.sub,
            Modifier.fillMaxSize(),
            // With nothing to open, a tap says how packs work.
            if (tier >= 0) onRip else onInfo,
            art = {
                Box(Modifier.graphicsLayer { translationY = if (tier >= 0) -4f * bob.value * density else 0f }) {
                    if (tier >= 0) PackIcon(tier, 38.dp) else Icon("pack", 34.dp, grey = true, alpha = 0.55f)
                }
            },
        ) {
            Bar(
                (if (c < 0) c / Rules.DEBT_FLOOR else c / Rules.MAX_CHARGE).toFloat(),
                if (c < 0) C.red else if (tier < 0) C.green else tierColor(tier),
                height = 10.dp,
            )
        }
        // Something to open.
        if (tier >= 0) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(14.dp).background(C.red, CircleShape).border(2.dp, C.bg, CircleShape))
        }
    }
}

/** Charge against the four pack tiers. */
@Composable
private fun TierTrack(charge: Double) {
    val debt = charge < 0
    val frac = if (debt) charge / Rules.DEBT_FLOOR else charge / Rules.MAX_CHARGE
    val tier = Rules.tierOf(charge)
    val fillColor = if (debt) C.red else if (tier < 0) C.green else tierColor(tier)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(40.dp)) {
            val w = maxWidth
            Bar(frac.toFloat(), fillColor, Modifier.align(Alignment.CenterStart), height = 16.dp)
            if (!debt) {
                for (i in Rules.TIER_AT.indices) {
                    val f = (Rules.TIER_AT[i] / Rules.MAX_CHARGE).toFloat()
                    val reached = charge >= Rules.TIER_AT[i]
                    val x = w * f - 16.dp
                    Box(
                        Modifier
                            .offset(x = x)
                            .align(Alignment.CenterStart)
                            .size(32.dp)
                            .background(if (reached) tierColor(i) else C.surface, CircleShape)
                            .border(2.dp, if (reached) tierDark(i) else C.line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (reached) Glyph("check", 16.dp, Color.White, width = 3.2f)
                        else Icon("lock", 16.dp, alpha = 0.7f)
                    }
                }
            }
        }
        if (!debt) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(20.dp)) {
                val w = maxWidth
                for (i in Rules.TIER_AT.indices) {
                    val f = (Rules.TIER_AT[i] / Rules.MAX_CHARGE).toFloat()
                    Box(Modifier.offset(x = w * f - 32.dp).width(64.dp)) {
                        T(Rules.TIER_NAMES[i], 12, if (charge >= Rules.TIER_AT[i]) C.ink else C.faint, FontWeight.ExtraBold, Modifier.fillMaxWidth(), TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Everything about packs: the tiers, the guarantees, what a slip does and the odds. */
@Composable
private fun PackFacts(s: GameState) {
    val epicIn = (Packs.EPIC_PITY - s.forge.packsSinceEpic).coerceAtLeast(1)
    val mythicIn = (Packs.MYTHIC_PITY - s.forge.packsSinceMythic).coerceAtLeast(1)
    T("Packs", 22, C.ink, FontWeight.ExtraBold)
    T(packSentence(s), 14, C.ink, FontWeight.Bold)
    T("45 charge is a Basic pack. Every +30 upgrades it.", 14, C.sub)
    TierTrack(s.forge.charge)
    T(
        "Guaranteed Epic within $epicIn ${if (epicIn == 1) "pack" else "packs"}, Mythic within $mythicIn.",
        14, C.ink, FontWeight.Bold,
    )
    T(
        if (s.meta.guards > 0) "A Charge Guard will take one slip for this pack, but staying in a scroll app still drains it. Open it to lock it in."
        else "Slip into a scroll app for 15 seconds and your pack is gone. Open it to lock it in.",
        14, C.sub,
    )
    Rule()
    PackOdds()
}

/** The odds of every card in every pack. */
@Composable
internal fun PackOdds() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        T("Card odds per pack: Common / Rare / Epic / Mythic, in %. The last card is always Rare or better.", 14, C.sub)
        for (tier in 0..3) {
            T("${Rules.TIER_NAMES[tier]} pack: " + Packs.odds(tier, false).joinToString(" / ") { pct(it) }, 14, C.ink, FontWeight.Bold)
        }
    }
}

private fun pct(v: Double): String = if (v % 1.0 == 0.0) "${v.toInt()}" else "$v"

@Composable
private fun QuestList(s: GameState, onClaim: (QuestDef) -> Unit, onChest: () -> Unit, modifier: Modifier) {
    val qs = Quests.forDay(s.day.id)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T("Daily quests", 22, C.ink, FontWeight.ExtraBold, Modifier.padding(top = 8.dp))
        Card(pad = 14.dp) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (q in qs) {
                    val prog = Quests.progress(q, s.day)
                    val done = prog >= q.target
                    val claimed = q.id in s.day.claimed
                    // The hourly streak must not wear the day flame's picture.
                    val icon = if (q.id == "streak3") "shield" else q.icon
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Badge(icon, faded = claimed)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            T(q.title, 16, if (claimed) C.faint else C.ink, FontWeight.ExtraBold)
                            Bar((prog / q.target).toFloat(), if (done) C.green else C.gold, height = 10.dp)
                        }
                        when {
                            claimed -> Glyph("check", 24.dp, C.green, width = 3f)
                            done -> Solid("+${q.reward}", { onClaim(q) }, tone = Tone.SOFT, size = 14, padV = 8.dp, icon = "gem")
                            else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                T("+${q.reward}", 14, C.faint, FontWeight.Bold)
                                Icon("gem", 16.dp, grey = true, alpha = 0.7f)
                            }
                        }
                    }
                }
                if (qs.all { it.id in s.day.claimed }) {
                    val opened = Quests.CHEST_ID in s.day.claimed
                    Rule()
                    ListRow("Quest chest", note = if (opened) "Opened. Come back tomorrow." else "All quests done.", icon = "chest") {
                        if (!opened) Solid("+${Quests.CHEST_REWARD}", onChest, tone = Tone.SOFT, size = 14, padV = 8.dp, icon = "gem")
                    }
                }
            }
        }
    }
}
