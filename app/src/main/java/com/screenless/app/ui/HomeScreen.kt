package com.screenless.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.Nest
import com.screenless.app.engine.Packs
import com.screenless.app.engine.QuestDef
import com.screenless.app.engine.Quests
import com.screenless.app.engine.Rules
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    s: GameState,
    hasUsage: Boolean,
    wide: Boolean,
    onCall: (Int) -> Unit,
    onLaunch: () -> Unit,
    onRip: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenProfile: () -> Unit,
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
    val top: @Composable () -> Unit = {
        if (!hasUsage) UsageCard(onOpenUsage)
        RaidHero(s, now, hour, onCall, onLaunch, Modifier.appear(1), onOpenPets)
        s.adv.comeback?.takeIf { s.track.shield || now < it.until }?.let { ComebackCard(it, s.track.shield, Modifier.appear(2)) }
        ChargeCard(s, onRip, Modifier.appear(2))
    }
    val rest: @Composable () -> Unit = {
        FlameCard(s, onSetGoal, onSetPlan, Modifier.appear(3))
        QuestsCard(s, onClaimQuest, onClaimChest, Modifier.appear(4))
        AdventureCard(s, onOpenJournal, Modifier.appear(4))
        StreakCard(s, now, Modifier.appear(5))
        TodayCard(s, Modifier.appear(5))
        TimeBackCard(s, Modifier.appear(6))
        RulesCard(Modifier.appear(6))
        TricksCard(Modifier.appear(6))
    }
    val gap = Arrangement.spacedBy(14.dp)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(6.dp))
        TopBar(s, now, onOpenProfile)
        Spacer(Modifier.height(8.dp))
        if (wide) {
            // Side by side on a tablet: the valley stays put while the rest scrolls.
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(Modifier.weight(1.1f).verticalScroll(rememberScrollState()), verticalArrangement = gap) {
                    top()
                    Spacer(Modifier.height(24.dp))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = gap) {
                    rest()
                    Spacer(Modifier.height(24.dp))
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = gap) {
                top()
                rest()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun UsageCard(onOpenUsage: () -> Unit) {
    Card(Modifier.appear(0), color = C.goldTint, border = C.gold, edge = C.goldDk) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon("shieldWarn", 44.dp)
            Column(Modifier.weight(1f)) {
                T("Turn on Usage Access", 17, C.ink, FontWeight.Black)
                T("Android keeps a log of which app is open. Screenless reads it on your phone to charge you up. Nothing is uploaded.", 13, C.sub)
            }
        }
        Spacer(Modifier.height(12.dp))
        Chunky("OPEN SETTINGS", onOpenUsage, Modifier.fillMaxWidth(), C.gold, C.goldDk, C.ink)
    }
}

@Composable
private fun TopBar(s: GameState, now: Long, onOpenProfile: () -> Unit) {
    val h = Rules.streakHours(s.meta.cleanSince, now)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TopStat("flame", fmtHours(h), C.orange, grey = h == 0)
        TopStat("bolt", Math.round(s.forge.charge).toString(), if (s.forge.charge < 0) C.red else C.goldDk)
        TopStat("gem", s.meta.gems.toString(), C.blueDk)
        Avatar(s.meta.avatar, 36.dp, Modifier.bouncy(onOpenProfile), ring = C.line)
    }
}

@Composable
private fun TierTrack(charge: Double, modifier: Modifier = Modifier) {
    val debt = charge < 0
    val frac = if (debt) abs(charge) / 120.0 else charge / Rules.MAX_CHARGE
    val tier = Rules.tierOf(charge)
    val fillColor = if (debt) C.red else if (tier < 0) C.green else tierColor(tier)
    Column(modifier.padding(horizontal = 20.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(40.dp)) {
            val w = maxWidth
            Bar(frac.toFloat(), fillColor, Modifier.align(Alignment.CenterStart), height = 18.dp)
            if (!debt) {
                for (i in Rules.TIER_AT.indices) {
                    val f = (Rules.TIER_AT[i] / Rules.MAX_CHARGE).toFloat()
                    val reached = charge >= Rules.TIER_AT[i]
                    val x = w * f - 17.dp
                    Box(
                        Modifier
                            .offset(x = x)
                            .align(Alignment.CenterStart)
                            .size(34.dp)
                            .background(if (reached) tierColor(i) else Color.White, CircleShape)
                            .border(3.dp, if (reached) tierDark(i) else C.line, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (reached) Glyph("check", 18.dp, Color.White, width = 3.2f)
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
                    Box(Modifier.offset(x = w * f - 30.dp).width(60.dp)) {
                        T(Rules.TIER_NAMES[i], 11, if (charge >= Rules.TIER_AT[i]) tierDark(i) else C.faint, FontWeight.ExtraBold, Modifier.fillMaxWidth(), TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChargeCard(s: GameState, onRip: () -> Unit, modifier: Modifier) {
    val c = s.forge.charge
    val tier = Rules.tierOf(c)
    val inf = rememberInfiniteTransition(label = "pack")
    val bob by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "bob")
    Card(modifier, color = if (tier >= 0) tierTint(tier) else C.surface, border = if (tier >= 0) tierColor(tier).copy(alpha = 0.5f) else C.line, edge = if (tier >= 0) tierColor(tier).copy(alpha = 0.6f) else C.lineDk) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(84.dp).offset(y = if (tier >= 0) (-4f * bob).dp else 0.dp), contentAlignment = Alignment.Center) {
                if (tier >= 0) PackIcon(tier, 84.dp) else Icon("pack", 74.dp, grey = true, alpha = 0.55f)
            }
            Column(Modifier.weight(1f)) {
                T(
                    when {
                        c < 0 -> "IN DEBT"
                        tier >= 0 -> "${Rules.TIER_NAMES[tier].uppercase()} PACK READY"
                        else -> "CHARGING"
                    },
                    12, if (c < 0) C.red else if (tier >= 0) tierDark(tier) else C.sub, FontWeight.Black, spacing = 0.8f,
                )
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CountText(c.roundToInt(), 48, if (c < 0) C.red else C.ink)
                    T("charge", 15, C.sub, FontWeight.Bold, Modifier.padding(bottom = 8.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TierTrack(c)
        Spacer(Modifier.height(6.dp))
        val next = Rules.TIER_AT.firstOrNull { it > c }
        val hint = when {
            s.track.shield && next != null -> "Sleep Shield is on. Charging starts again with your first pick-up after 4 AM."
            c < 0 -> "Lock your phone to climb back to zero. You need ${(-c).roundToInt()} more minutes."
            next == null -> "Fully charged. Open it to lock it in."
            tier < 0 -> "${(next - c).roundToInt().coerceAtLeast(1)} min until your first pack"
            else -> "${(next - c).roundToInt().coerceAtLeast(1)} min until it upgrades to ${Rules.TIER_NAMES[tier + 1]}"
        }
        T(hint, 13, C.sub, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val epicIn = (Packs.EPIC_PITY - s.forge.packsSinceEpic).coerceAtLeast(1)
        val mythicIn = (Packs.MYTHIC_PITY - s.forge.packsSinceMythic).coerceAtLeast(1)
        T(
            "Guaranteed Epic within $epicIn ${if (epicIn == 1) "pack" else "packs"}, Mythic within $mythicIn",
            12, C.faint, FontWeight.Bold, Modifier.fillMaxWidth(), TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Chunky(
            if (tier >= 0) "OPEN ${Rules.TIER_NAMES[tier].uppercase()} PACK" else if (s.track.shield) "BACK IN THE MORNING" else "LOCK YOUR PHONE TO CHARGE",
            onRip,
            Modifier.fillMaxWidth(),
            color = if (tier >= 0) tierColor(tier) else C.green,
            dark = if (tier >= 0) tierDark(tier) else C.greenDk,
            enabled = tier >= 0,
        )
        if (tier >= 0) {
            Spacer(Modifier.height(2.dp))
            T(
                if (s.meta.guards > 0) "A Charge Guard will take one slip for this pack, but staying in a scroll app still drains it. Open it to lock it in."
                else "Slip into a scroll app for 15 seconds and this pack is gone. Open it to lock it in.",
                12, C.sub, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun StreakCard(s: GameState, now: Long, modifier: Modifier) {
    val since = s.meta.cleanSince
    val hf = if (since <= 0L) 0.0 else ((now - since) / 3_600_000.0).coerceAtLeast(0.0)
    val h = hf.toInt()
    val next = Rules.MILESTONES.firstOrNull { it > h } ?: (h + 24)
    val prev = Rules.MILESTONES.lastOrNull { it <= h } ?: 0
    val progress = ((hf - prev) / max(1, next - prev)).toFloat()
    Card(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon("flame", 56.dp, grey = h == 0)
            Column(Modifier.weight(1f)) {
                T("${fmtHours(h)} clean streak", 22, C.orange, FontWeight.Black)
                T("Best ${fmtHours(max(s.meta.bestStreakH, h))}  ·  XP ×${Rules.streakMult(h)}", 13, C.sub)
            }
        }
        Spacer(Modifier.height(12.dp))
        Bar(progress, C.orange)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            T("Next reward at ${next}h:", 13, C.sub, FontWeight.Bold)
            T("+${Rules.milestoneGems(next)}", 13, C.blueDk, FontWeight.Black)
            Icon("gem", 16.dp)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("snow", "${s.meta.streakFreezes} Streak Freeze", C.blueTint, C.blueDk)
            Chip("shield", "${s.meta.guards} Charge Guard", C.greenTint, C.greenDk)
        }
    }
}

@Composable
fun Chip(icon: String, text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.background(bg, RoundedCornerShape(50)).padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, 20.dp)
        T(text, 12, fg, FontWeight.ExtraBold)
    }
}

@Composable
private fun TodayCard(s: GameState, modifier: Modifier) {
    val d = s.day
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Today")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("bolt", fmtMin(d.charged), "charged", Modifier.weight(1f))
            StatTile("lock", fmtMin(d.screenOn), "phone on", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("shieldWarn", fmtMin(d.distract), "scrolling", Modifier.weight(1f), if (d.distract > 0) C.red else C.ink)
            StatTile("flameOff", d.slips.toString(), "slips", Modifier.weight(1f), if (d.slips > 0) C.red else C.ink)
        }
        T("You said you usually spend about ${s.meta.baselineHours}h a day on your phone.", 12, C.faint)
    }
}

@Composable
private fun QuestsCard(s: GameState, onClaim: (QuestDef) -> Unit, onChest: () -> Unit, modifier: Modifier) {
    val qs = Quests.forDay(s.day.id)
    Card(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("Daily quests", 20, C.ink, FontWeight.Black, Modifier.weight(1f))
            val done = qs.count { it.id in s.day.claimed }
            T("$done/${qs.size}", 14, C.sub, FontWeight.Black)
        }
        Spacer(Modifier.height(8.dp))
        for (q in qs) {
            val prog = Quests.progress(q, s.day)
            val done = prog >= q.target
            val claimed = q.id in s.day.claimed
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(if (claimed) C.greenTint else C.bgSoft, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(q.icon, 28.dp, grey = claimed, alpha = if (claimed) 0.6f else 1f)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    T(q.title, 14, if (claimed) C.faint else C.ink, FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    Bar((prog / q.target).toFloat(), if (done) C.green else C.blue, height = 10.dp)
                }
                Spacer(Modifier.width(12.dp))
                when {
                    claimed -> Glyph("check", 24.dp, C.green, width = 3f)
                    done -> Chunky("+${q.reward}", { onClaim(q) }, color = C.blue, dark = C.blueDk, size = 13, icon = "gem", padV = 8.dp)
                    else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        T("+${q.reward}", 13, C.faint, FontWeight.Black)
                        Icon("gem", 16.dp, grey = true, alpha = 0.7f)
                    }
                }
            }
        }
        val allClaimed = qs.all { it.id in s.day.claimed }
        if (allClaimed) {
            val chestDone = Quests.CHEST_ID in s.day.claimed
            Spacer(Modifier.height(6.dp))
            if (chestDone) {
                T("Chest opened. Come back tomorrow.", 13, C.sub)
            } else {
                Chunky("OPEN QUEST CHEST  +${Quests.CHEST_REWARD}", onChest, Modifier.fillMaxWidth(), C.purple, C.purpleDk, size = 14, icon = "chest")
            }
        }
    }
}

@Composable
private fun RulesCard(modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Card(modifier, onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("How charging works", 17, C.ink, FontWeight.Black, Modifier.weight(1f))
            Glyph(if (open) "chevD" else "chevR", 22.dp, C.sub)
        }
        AnimatedVisibility(open, enter = expandVertically(), exit = shrinkVertically()) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Rule("lock", "Phone locked or off: +1 charge every minute")
                Rule("star", "Phone on but calm (home, lock screen, an allowed app): +0.5 a minute. Time inside Screenless earns nothing")
                Rule("chest", "Lock for 15 minutes or more and Moss brings home a crate: wood, then silver at 30 minutes, gold at 60, crystal at 120. Your first few trips only need 5 minutes")
                Rule("trophy", "Bosses lose 1 health a minute, 1.5 after half an hour, 2 after an hour. One long lock beats many short ones")
                Rule("star", "Locked minutes keep the egg warm, and a quiet night adds ${Nest.NIGHT_WARM.toInt()}. It hatches into a pet that grows up after ${Nest.GROWN_MIN / 60} more locked hours and turns golden after ${Nest.GOLD_MIN / 60}. Pets are company: they change nothing about your luck or your damage")
                Rule("bolt", "In a fight every tap throws a hit, and you can time the last one. That is for show. The damage was settled by how long the phone was locked")
                Rule("flame", "One long enough lock a day lights your flame. You get 2 rest days a week")
                Rule("trophy", "Slipped? Lock for 30 minutes within 6 hours to win some of it back, once a day")
                Rule("shieldWarn", "A distracting app: -2 a minute. After 15 seconds your charge wipes to 0, and if you had little or none you drop at least -30 into debt")
                Rule("pack", "45 charge is a Basic pack. Every +30 upgrades it: Rare, Epic, Mythic")
                Rule("moon", "Sleep Shield, 10 PM until your first pick-up after 4 AM: sleeping earns nothing, phone on costs -2 a minute (-4 in distracting apps)")
                Rule("flame", "Your streak grows each hour with no slip")
                Rule("shield", "Allowed apps are checked automatically. Review them in the Apps tab")
                T("Egg odds: ${eggOdds()}. What is inside is settled when the egg is laid. The first egg is always Rare or better.", 12, C.sub)
                T("Card odds per pack: Common / Rare / Epic / Mythic, in %. The last card is always Rare or better.", 12, C.sub)
                for (tier in 0..3) {
                    T("${Rules.TIER_NAMES[tier]} pack: " + Packs.odds(tier, false).joinToString(" / ") { pct(it) }, 12, C.faint, FontWeight.Bold)
                }
            }
        }
    }
}

/** The same tricks scroll apps use, pointed the other way, and said out loud. */
@Composable
private fun TricksCard(modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Card(modifier, onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("The tricks this app uses on you", 17, C.ink, FontWeight.Black, Modifier.weight(1f))
            Glyph(if (open) "chevD" else "chevR", 22.dp, C.sub)
        }
        AnimatedVisibility(open, enter = expandVertically(), exit = shrinkVertically()) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                T("Feeds use these to keep you looking. Here they only pay out while your phone is locked.", 13, C.sub)
                Rule("chest", "Surprise. You never know what is in the crate, and not knowing is what makes you want to look. Every chance is printed, and the crate's size depends only on your time")
                Rule("trophy", "Nearly there. A health bar that is almost empty pulls you on. Bosses never heal, so you can walk away any time")
                Rule("star", "Something to look after. A pet that is yours is hard to leave. So yours never go hungry, sad or cold, and they grow while you are gone")
                Rule("flame", "Streaks. Losing one hurts more than gaining one feels good, so you get rest days and a comeback")
                Rule("star", "Sound, shaking and sparks. They make a win feel bigger. Here, big ones are only for things you earned")
                Rule("shield", "Asking at the door. Moss steps in when a scroll app opens, because the first second is when it is easiest to leave")
                T("You can turn the sound, the vibration, the motion and the step-in off in the You tab.", 12, C.faint)
            }
        }
    }
}

private fun pct(v: Double): String = if (v % 1.0 == 0.0) "${v.toInt()}" else "$v"

@Composable
private fun Rule(icon: String, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, 24.dp)
        T(text, 13, C.sub, modifier = Modifier.weight(1f))
    }
}
