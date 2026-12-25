package com.screenless.app.ui

import androidx.compose.runtime.derivedStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/**
 * Home has one job: send Moss off. The valley and the button come first; the pack, the flame, the quests and
 * the journal follow as short lines. Everything about today and how the game works is on the You screen.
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
) {
    val now = System.currentTimeMillis()
    val clock = LocalTime.now()
    val hour = clock.hour + clock.minute / 60f
    var sheet by remember { mutableStateOf<HomeSheet?>(null) }
    val scroll = rememberScrollState()
    val side = rememberScrollState()
    val scrolled by remember { derivedStateOf { scroll.value > 0 || side.value > 0 } }
    val top: @Composable () -> Unit = {
        if (!hasUsage) UsageCard(onOpenUsage)
        RaidHero(s, now, hour, onCall, onLaunch, Modifier.appear(1), onOpenPets)
    }
    val rest: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            s.adv.comeback?.takeIf { s.track.shield || now < it.until }?.let { ComebackCard(it, s.track.shield, Modifier.appear(2)) }
            PackRow(s, onRip, { sheet = HomeSheet.PACK }, Modifier.appear(2))
            Rule()
            FlameRow(s, { sheet = HomeSheet.FLAME }, Modifier.appear(3))
            Rule()
            QuestList(s, onClaimQuest, onClaimChest, Modifier.appear(4))
            Rule()
            ListRow(
                "Travel journal", Modifier.appear(4),
                note = "${Adventures.PLACES.count { it.id in s.adv.journal }} of ${Adventures.PLACES.size} places found",
                icon = "star", onClick = onOpenJournal,
            ) { Glyph("chevR", 16.dp, C.faint) }
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(s, { sheet = HomeSheet.FLAME }, { sheet = HomeSheet.PACK })
            Box(Modifier.fillMaxWidth().height(2.dp).background(if (scrolled) C.line else C.bg))
            if (wide) {
                // Side by side on a tablet: the valley stays put while the rest scrolls.
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1.1f).verticalScroll(scroll)) {
                        top()
                        Spacer(Modifier.height(24.dp))
                    }
                    Column(Modifier.weight(1f).verticalScroll(side)) {
                        rest()
                        Spacer(Modifier.height(24.dp))
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    top()
                    Spacer(Modifier.height(24.dp))
                    rest()
                    Spacer(Modifier.height(24.dp))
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
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).appear(0),
        color = C.redTint, border = C.red, edge = C.redDk, onClick = onOpenUsage,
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
private fun TopBar(s: GameState, onFlame: () -> Unit, onCharge: () -> Unit) {
    val lit = s.adv.flame > 0 && s.adv.flameDay == s.day.id
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopStat("flame", s.adv.flame.toString(), C.orange, grey = !lit, onClick = onFlame)
        TopStat("gem", s.meta.gems.toString(), C.blueDk)
        TopStat("bolt", Math.round(s.forge.charge).toString(), if (s.forge.charge < 0) C.red else C.goldDk, onClick = onCharge)
    }
}

/** The pack on one line: what it is, what comes next, and a way to open it when there is something to open. */
@Composable
private fun PackRow(s: GameState, onRip: () -> Unit, onInfo: () -> Unit, modifier: Modifier) {
    val c = s.forge.charge
    val tier = Rules.tierOf(c)
    val next = Rules.TIER_AT.firstOrNull { it > c }
    val toNext = if (next == null) 0 else (next - c).roundToInt().coerceAtLeast(1)
    val risk = if (s.meta.guards > 0) "A guard covers one slip." else "A scroll slip loses it."
    val inf = rememberInfiniteTransition(label = "pack")
    val bob = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "bob")
    val row = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(56.dp).graphicsLayer { translationY = if (tier >= 0) -4f * bob.value * density else 0f },
                contentAlignment = Alignment.Center,
            ) {
                if (tier >= 0) PackIcon(tier, 56.dp) else Icon("pack", 48.dp, grey = true, alpha = 0.55f)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                T(
                    when {
                        tier >= 0 -> "${Rules.TIER_NAMES[tier]} pack ready"
                        c < 0 -> "In debt"
                        else -> "Next pack"
                    },
                    16, C.ink, FontWeight.ExtraBold,
                )
                T(
                    when {
                        tier >= 0 && next != null && !s.track.shield -> "$toNext min to ${Rules.TIER_NAMES[tier + 1]}. $risk"
                        tier >= 0 -> "Open it to lock it in. $risk"
                        s.track.shield -> "Charges again after your first pick-up past 4 AM."
                        c < 0 -> "Lock ${(-c).roundToInt().coerceAtLeast(1)} minutes to climb back to zero."
                        else -> "Lock $toNext more minutes to get one."
                    },
                    14, C.sub,
                )
                Bar(
                    (if (c < 0) c / Rules.DEBT_FLOOR else c / Rules.MAX_CHARGE).toFloat(),
                    if (c < 0) C.red else if (tier < 0) C.green else tierColor(tier),
                    height = 8.dp,
                )
                if (tier >= 0) T("TAP TO OPEN", 14, tierDark(tier), FontWeight.ExtraBold, spacing = 0.6f)
            }
            InfoDot(onInfo)
        }
    }
    // Only a pack that can be opened stands up off the page.
    if (tier >= 0) {
        Card(modifier, border = tierColor(tier), edge = tierColor(tier), pad = 12.dp, onClick = onRip) { row() }
    } else {
        Box(modifier.fillMaxWidth()) { row() }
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
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        T("Daily quests", 22, C.ink, FontWeight.ExtraBold)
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
                Icon(icon, 32.dp, grey = claimed, alpha = if (claimed) 0.6f else 1f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    T(q.title, 16, if (claimed) C.faint else C.ink, FontWeight.ExtraBold)
                    Bar((prog / q.target).toFloat(), if (done) C.green else C.blue, height = 8.dp)
                }
                when {
                    claimed -> Glyph("check", 24.dp, C.green, width = 3f)
                    done -> Chunky("+${q.reward}", { onClaim(q) }, color = C.blue, dark = C.blueDk, size = 14, icon = "gem", padV = 8.dp)
                    else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        T("+${q.reward}", 14, C.faint, FontWeight.Bold)
                        Icon("gem", 16.dp, grey = true, alpha = 0.7f)
                    }
                }
            }
        }
        if (qs.all { it.id in s.day.claimed }) {
            val opened = Quests.CHEST_ID in s.day.claimed
            ListRow("Quest chest", note = if (opened) "Opened. Come back tomorrow." else "All quests done.", icon = "chest") {
                if (!opened) Chunky("+${Quests.CHEST_REWARD}", onChest, color = C.blue, dark = C.blueDk, size = 14, icon = "gem", padV = 8.dp)
            }
        }
    }
}
