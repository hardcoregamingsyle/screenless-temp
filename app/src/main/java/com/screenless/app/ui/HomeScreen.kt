package com.screenless.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.Quests
import com.screenless.app.engine.QuestDef
import com.screenless.app.engine.Rules
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

fun levelOf(xp: Double): Int = (xp / 2500.0).toInt() + 1

@Composable
fun HomeScreen(
    s: GameState,
    hasUsage: Boolean,
    onRip: () -> Unit,
    onOpenUsage: () -> Unit,
    onClaimQuest: (QuestDef) -> Unit,
    onClaimChest: () -> Unit,
) {
    val now = System.currentTimeMillis()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        TopBar(s, now)
        if (!hasUsage) {
            Panel(border = C.gold) {
                T("Turn on Usage Access", 17, C.gold, FontWeight.ExtraBold)
                Spacer(Modifier.height(4.dp))
                T(
                    "Android keeps a log of which app is open. Screenless reads it on your phone to charge your Forge. Nothing is uploaded.",
                    13, C.dim,
                )
                Spacer(Modifier.height(10.dp))
                Chunky("OPEN SETTINGS", onOpenUsage, Modifier.fillMaxWidth(), C.gold, C.goldDk)
            }
        }
        if (s.track.shield) ShieldBanner()
        TuftSays(s, now)
        ForgeCard(s, onRip)
        TierLadder(s)
        StreakCard(s, now)
        TodayCard(s)
        QuestsCard(s, onClaimQuest, onClaimChest)
        RulesCard()
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun TopBar(s: GameState, now: Long) {
    val h = Rules.streakHours(s.meta.cleanSince, now)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Pill("🔥 ${fmtHours(h)}", C.gold)
        Pill("⭐ Level ${levelOf(s.meta.xp)}", C.blue)
        Pill("💎 ${s.meta.gems}", C.purple, Color.White)
    }
}

@Composable
private fun ShieldBanner() {
    Panel(color = Color(0xFF1A1A3D), border = C.purple) {
        T("🌙 Sleep Shield is on", 16, C.purple, FontWeight.ExtraBold)
        Spacer(Modifier.height(2.dp))
        T(
            "Sleeping earns nothing. Until your first pick-up after 4 AM, phone time costs −2 a minute (−4 in non-whitelisted apps).",
            13, C.dim,
        )
    }
}

@Composable
private fun TuftSays(s: GameState, now: Long) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Tuft(Voice.mood(s, now), 86.dp, hat = s.meta.hat)
        Box(
            Modifier
                .weight(1f)
                .background(C.surface, RoundedCornerShape(18.dp))
                .border(BorderStroke(2.dp, C.outline), RoundedCornerShape(18.dp))
                .padding(12.dp),
        ) {
            T(Voice.line(s, now), 14, C.text)
        }
    }
}

@Composable
private fun ForgeRing(charge: Double, modifier: Modifier) {
    val frac by animateFloatAsState(
        targetValue = (abs(charge) / (if (charge < 0) 120.0 else Rules.MAX_CHARGE)).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "ring",
    )
    val tier = Rules.tierOf(charge)
    val fill = when {
        charge < 0 -> C.red
        tier < 0 -> C.dim
        else -> tierColor(tier)
    }
    Canvas(modifier) {
        val stroke = size.minDimension * 0.07f
        val r = size.minDimension / 2f - stroke
        val c = center
        val topLeft = Offset(c.x - r, c.y - r)
        val sz = Size(r * 2f, r * 2f)
        drawArc(C.surface2, 135f, 270f, false, topLeft, sz, style = Stroke(stroke, cap = StrokeCap.Round))
        if (frac > 0.001f) drawArc(fill, 135f, 270f * frac, false, topLeft, sz, style = Stroke(stroke, cap = StrokeCap.Round))
        for (i in Rules.TIER_AT.indices) {
            val f = (Rules.TIER_AT[i] / Rules.MAX_CHARGE).toFloat()
            val a = (135f + 270f * f) * (PI.toFloat() / 180f)
            val reached = charge >= Rules.TIER_AT[i]
            val p = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
            drawCircle(C.bg, stroke * 0.75f, p)
            drawCircle(if (reached) tierColor(i) else C.outline, stroke * 0.5f, p)
        }
    }
}

@Composable
private fun ForgeCard(s: GameState, onRip: () -> Unit) {
    val c = s.forge.charge
    val tier = Rules.tierOf(c)
    Panel(border = if (tier >= 0) tierColor(tier) else C.outline) {
        Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
            ForgeRing(c, Modifier.size(250.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                T(
                    if (c < 0) "IN DEBT" else if (tier >= 0) Rules.TIER_NAMES[tier].uppercase() + " PACK" else "PACK FORGE",
                    12, if (c < 0) C.red else C.dim, FontWeight.ExtraBold,
                )
                T(c.roundToInt().toString(), 56, if (c < 0) C.red else C.text, FontWeight.ExtraBold)
                T("charge", 13, C.dim)
            }
        }
        val next = Rules.TIER_AT.firstOrNull { it > c }
        val hint = when {
            c < 0 -> "Lock your phone to climb back to 0. You need ${(-c).roundToInt()} more minutes."
            next == null -> "Fully charged. Rip it, or you're wasting time!"
            tier < 0 -> "${(next - c).roundToInt().coerceAtLeast(1)} min until your first pack"
            else -> "${(next - c).roundToInt().coerceAtLeast(1)} min until it upgrades to ${Rules.TIER_NAMES[tier + 1]}"
        }
        T(hint, 13, C.dim, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Chunky(
            if (tier >= 0) "RIP ${Rules.TIER_NAMES[tier].uppercase()} PACK" else "LOCK YOUR PHONE TO CHARGE",
            onRip,
            Modifier.fillMaxWidth(),
            color = if (tier >= 0) tierColor(tier) else C.green,
            dark = when (tier) {
                1 -> C.blueDk
                2 -> C.purpleDk
                3 -> C.goldDk
                else -> C.greenDk
            },
            enabled = tier >= 0,
        )
        if (tier >= 0) {
            Spacer(Modifier.height(4.dp))
            T(
                "Slip into a scroll app for 15 seconds and this pack is gone. Rip it to lock it in.",
                12, C.dim, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TierLadder(s: GameState) {
    val c = s.forge.charge
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0 until 4) {
            val reached = c >= Rules.TIER_AT[i]
            val col = tierColor(i)
            Column(
                Modifier
                    .weight(1f)
                    .background(if (reached) col.copy(alpha = 0.18f) else C.surface, RoundedCornerShape(14.dp))
                    .border(BorderStroke(2.dp, if (reached) col else C.outline), RoundedCornerShape(14.dp))
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                T(Rules.TIER_NAMES[i], 12, if (reached) col else C.dim, FontWeight.ExtraBold)
                T("${Rules.TIER_AT[i].roundToInt()}m", 15, if (reached) C.text else C.dim, FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun StreakCard(s: GameState, now: Long) {
    val since = s.meta.cleanSince
    val hf = if (since <= 0L) 0.0 else ((now - since) / 3_600_000.0).coerceAtLeast(0.0)
    val h = hf.toInt()
    val next = Rules.MILESTONES.firstOrNull { it > h } ?: (h + 24)
    val prev = Rules.MILESTONES.lastOrNull { it <= h } ?: 0
    val progress = ((hf - prev) / max(1, next - prev)).toFloat()
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("🔥", 36)
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                T("${fmtHours(h)} clean streak", 20, C.gold, FontWeight.ExtraBold)
                T("Best ${fmtHours(max(s.meta.bestStreakH, h))}  ·  XP ×${Rules.streakMult(h)}", 12, C.dim)
            }
        }
        Spacer(Modifier.height(10.dp))
        Bar(progress, C.gold)
        Spacer(Modifier.height(6.dp))
        T("Next reward at ${next}h: +${Rules.milestoneGems(next)} 💎", 12, C.dim)
        Spacer(Modifier.height(6.dp))
        T(
            "A streak grows every hour you avoid scrolling. Opening a non-whitelisted app for 15 seconds breaks it.",
            12, C.dim,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("❄️ ${s.meta.streakFreezes} Freeze", C.blue)
            Pill("🛡️ ${s.meta.guards} Guard", C.green)
        }
    }
}

@Composable
private fun TodayCard(s: GameState) {
    val d = s.day
    Panel {
        SectionTitle("Today")
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("⚡", fmtMin(d.charged), "charged", Modifier.weight(1f), C.green)
            StatTile("📱", fmtMin(d.screenOn), "phone on", Modifier.weight(1f))
            StatTile("🚫", fmtMin(d.distract), "scrolling", Modifier.weight(1f), if (d.distract > 0) C.red else C.text)
            StatTile("💥", d.slips.toString(), "slips", Modifier.weight(1f), if (d.slips > 0) C.red else C.text)
        }
        Spacer(Modifier.height(8.dp))
        T("You said you usually spend about ${s.meta.baselineHours}h a day on your phone.", 12, C.dim)
    }
}

@Composable
private fun QuestsCard(s: GameState, onClaim: (QuestDef) -> Unit, onChest: () -> Unit) {
    val qs = Quests.forDay(s.day.id)
    Panel {
        SectionTitle("Daily quests")
        Spacer(Modifier.height(6.dp))
        for (q in qs) {
            val prog = Quests.progress(q, s.day)
            val done = prog >= q.target
            val claimed = q.id in s.day.claimed
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T(q.emoji, 24)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    T(q.title, 14, if (claimed) C.dim else C.text, FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Bar((prog / q.target).toFloat(), if (done) C.green else C.blue, height = 10.dp)
                }
                Spacer(Modifier.size(10.dp))
                when {
                    claimed -> T("✓", 20, C.green, FontWeight.ExtraBold)
                    done -> Chunky("+${q.reward}💎", { onClaim(q) }, color = C.gold, dark = C.goldDk, size = 13)
                    else -> T("+${q.reward}💎", 13, C.dim, FontWeight.Bold)
                }
            }
        }
        val allClaimed = qs.all { it.id in s.day.claimed }
        if (allClaimed) {
            val chestDone = Quests.CHEST_ID in s.day.claimed
            Spacer(Modifier.height(6.dp))
            if (chestDone) T("🎁 Chest opened. Come back tomorrow!", 13, C.dim)
            else Chunky("🎁 OPEN QUEST CHEST  +${Quests.CHEST_REWARD}💎", onChest, Modifier.fillMaxWidth(), C.purple, C.purpleDk, Color.White, size = 14)
        }
    }
}

@Composable
private fun RulesCard() {
    var open by remember { mutableStateOf(false) }
    Panel(Modifier.clickable { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("How the Forge works", 16, C.text, FontWeight.ExtraBold, Modifier.weight(1f))
            T(if (open) "▲" else "▼", 14, C.dim)
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            val lines = listOf(
                "🔒 Phone locked or off: +1 charge every minute",
                "📱 Phone on but calm (home, lock screen, a whitelisted app): +0.5 a minute",
                "🚫 A non-whitelisted app: −2 a minute. After 15 seconds your charge wipes to 0, and if you had little or none you drop at least −30 into debt",
                "📦 45 charge = Basic pack. Every +30 upgrades it: Rare, Epic, Mythic",
                "🌙 Sleep Shield: 10 PM until your first pick-up after 4 AM. Sleeping earns nothing. Phone on costs −2 a minute (−4 in non-whitelisted apps)",
                "🔥 Your streak grows each hour with no slip",
                "🛡️ Whitelist useful apps in the Gatekeeper tab",
            )
            for (l in lines) {
                T(l, 13, C.dim, modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
}
