package com.screenless.app.ui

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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.BuildConfig
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Packs
import com.screenless.app.engine.Rules
import java.time.LocalDate
import kotlin.math.max

class YouActions(
    val buyFreeze: () -> Unit,
    val buyGuard: () -> Unit,
    val hat: (String) -> Unit,
    val setNotify: (Boolean) -> Unit,
    val openUsage: () -> Unit,
    val askNotifications: () -> Unit,
    val askLocation: () -> Unit,
    val openBattery: () -> Unit,
    val lab: (String) -> Unit,
)

@Composable
fun YouScreen(s: GameState, hasUsage: Boolean, hasLocation: Boolean, notificationsOk: Boolean, a: YouActions) {
    val now = System.currentTimeMillis()
    val h = Rules.streakHours(s.meta.cleanSince, now)
    val owned = Cards.all.count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tuft(Voice.mood(s, now), 96.dp, hat = s.meta.hat)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                T("Level ${levelOf(s.meta.xp)}", 24, C.text, FontWeight.ExtraBold)
                val into = (s.meta.xp % 2500.0) / 2500.0
                Bar(into.toFloat(), C.blue)
                T("${(s.meta.xp % 2500.0).toInt()} / 2500 XP", 12, C.dim)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("📦", s.forge.totalPacks.toString(), "packs ripped", Modifier.weight(1f))
            StatTile("🃏", "$owned/${Cards.all.size}", "cards", Modifier.weight(1f))
            StatTile("🔥", fmtHours(max(s.meta.bestStreakH, h)), "best streak", Modifier.weight(1f), C.gold)
            StatTile("💥", s.meta.totalSlips.toString(), "slips ever", Modifier.weight(1f))
        }

        WeekChart(s)
        Drainers(s)

        // ---- Shop ----
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Shop", 18, C.text, FontWeight.ExtraBold, Modifier.weight(1f))
                Pill("💎 ${s.meta.gems}", C.purple, Color.White)
            }
            Spacer(Modifier.height(8.dp))
            ShopRow("❄️", "Streak Freeze", "Saves your streak from one slip (you have ${s.meta.streakFreezes}/${Actions.MAX_FREEZES})", Actions.FREEZE_PRICE,
                s.meta.gems >= Actions.FREEZE_PRICE && s.meta.streakFreezes < Actions.MAX_FREEZES, a.buyFreeze)
            ShopRow("🛡️", "Charge Guard", "Soaks up one slip so your charge survives (you have ${s.meta.guards}/${Actions.MAX_GUARDS})", Actions.GUARD_PRICE,
                s.meta.gems >= Actions.GUARD_PRICE && s.meta.guards < Actions.MAX_GUARDS, a.buyGuard)
            Spacer(Modifier.height(6.dp))
            T("Tuft's wardrobe", 14, C.text, FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (hat in Actions.HATS) {
                    val own = hat.id in s.meta.hats
                    val equipped = s.meta.hat == hat.id
                    Column(
                        Modifier
                            .weight(1f)
                            .background(if (equipped) C.green.copy(alpha = 0.18f) else C.surface2, RoundedCornerShape(14.dp))
                            .border(BorderStroke(2.dp, if (equipped) C.green else C.outline), RoundedCornerShape(14.dp))
                            .clickable(enabled = own || s.meta.gems >= hat.price) { a.hat(hat.id) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        T(hat.emoji, 24)
                        T(hat.name, 11, C.text, FontWeight.Bold, align = TextAlign.Center)
                        T(if (equipped) "Wearing" else if (own) "Owned" else "💎 ${hat.price}", 11, C.dim)
                    }
                }
            }
        }

        // ---- Odds ----
        OddsPanel()

        // ---- Settings ----
        Panel {
            T("Settings and permissions", 18, C.text, FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            PermRow("Usage Access", "Needed to see which app is open", hasUsage, "OPEN", a.openUsage)
            PermRow("Notifications", "Pack ready, slips, streak alerts", notificationsOk, "ALLOW", a.askNotifications)
            PermRow("Location (rough)", "Double-checks your timezone for the Sleep Shield. Never leaves your phone.", hasLocation, "ALLOW", a.askLocation)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T("Tuft's alerts", 14, C.text, FontWeight.Bold)
                    T("Turn pings on or off", 12, C.dim)
                }
                Chunky(if (s.meta.notifyOn) "ON" else "OFF", { a.setNotify(!s.meta.notifyOn) }, color = if (s.meta.notifyOn) C.green else C.locked, dark = if (s.meta.notifyOn) C.greenDk else C.lockedDk, textColor = if (s.meta.notifyOn) C.onGreen else C.text, size = 13)
            }
            Spacer(Modifier.height(6.dp))
            T("Some phones stop background apps to save battery. If your charge looks wrong, set Screenless to \"Unrestricted\" battery use.", 12, C.dim)
            Spacer(Modifier.height(6.dp))
            Chunky("BATTERY SETTINGS", a.openBattery, Modifier.fillMaxWidth(), C.blue, C.blueDk, size = 13)
        }

        if (BuildConfig.DEBUG) TestLab(a)

        T("Screenless 0.1  ·  Make yourself Screenless", 12, C.dim, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ShopRow(emoji: String, title: String, desc: String, price: Int, enabled: Boolean, onBuy: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        T(emoji, 28)
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            T(title, 15, C.text, FontWeight.ExtraBold)
            T(desc, 12, C.dim)
        }
        Spacer(Modifier.size(8.dp))
        Chunky("💎 $price", onBuy, color = C.purple, dark = C.purpleDk, textColor = Color.White, enabled = enabled, size = 13)
    }
}

@Composable
private fun PermRow(title: String, desc: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            T(title, 14, C.text, FontWeight.Bold)
            T(desc, 12, C.dim)
        }
        Spacer(Modifier.size(8.dp))
        if (ok) T("✓ On", 14, C.green, FontWeight.ExtraBold) else Chunky(action, onClick, color = C.gold, dark = C.goldDk, size = 13)
    }
}

@Composable
private fun WeekChart(s: GameState) {
    val days = (s.history.takeLast(6).map { Triple(it.id, it.charged, it.distract) } +
        Triple(s.day.id, s.day.charged, s.day.distract))
    val top = max(60.0, days.maxOf { max(it.second, it.third) })
    Panel {
        T("Your week", 18, C.text, FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            T("■ charged", 12, C.green)
            T("■ scrolling", 12, C.red)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / max(1, days.size)
            for ((i, d) in days.withIndex()) {
                val bw = slot * 0.28f
                val x0 = slot * i + slot * 0.5f - bw - 2f
                val hc = (d.second / top).toFloat() * size.height
                val hd = (d.third / top).toFloat() * size.height
                drawRoundRect(C.green, Offset(x0, size.height - hc), Size(bw, max(hc, 3f)), CornerRadius(6f))
                drawRoundRect(C.red, Offset(x0 + bw + 4f, size.height - hd), Size(bw, max(hd, 3f)), CornerRadius(6f))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            for (d in days) {
                val label = if (d.first <= 0L) "" else LocalDate.ofEpochDay(d.first).dayOfWeek.name.take(1)
                T(label, 11, C.dim, align = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Drainers(s: GameState) {
    val ctx = LocalContext.current
    val totals = HashMap<String, Double>()
    for (r in s.history.takeLast(7)) for ((k, v) in r.top) totals[k] = (totals[k] ?: 0.0) + v
    for ((k, v) in s.day.perApp) totals[k] = (totals[k] ?: 0.0) + v
    val top = totals.entries.sortedByDescending { it.value }.take(5)
    Panel {
        T("Biggest time sinks", 18, C.text, FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        if (top.isEmpty()) {
            T("Nothing yet. Keep it that way. 🌱", 13, C.dim)
        } else {
            val mx = top.first().value
            for (e in top) {
                val label = try {
                    ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(e.key, 0)).toString()
                } catch (_: Exception) {
                    e.key.substringAfterLast('.')
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(label, 14, C.text, FontWeight.Bold, Modifier.weight(1f), maxLines = 1)
                    T(fmtMin(e.value), 13, C.red, FontWeight.ExtraBold)
                }
                Bar((e.value / mx).toFloat(), C.red, height = 8.dp)
            }
        }
    }
}

@Composable
private fun OddsPanel() {
    var open by remember { mutableStateOf(false) }
    Panel(Modifier.clickable { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("Pack odds (nothing hidden)", 16, C.text, FontWeight.ExtraBold, Modifier.weight(1f))
            T(if (open) "▲" else "▼", 14, C.dim)
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            T("Chance per card: Common / Rare / Epic / Mythic. The last card of every pack is always Rare or better.", 12, C.dim)
            Spacer(Modifier.height(6.dp))
            for (t in 0 until 4) {
                val n = Packs.odds(t, false)
                val l = Packs.odds(t, true)
                T(Rules.TIER_NAMES[t] + " pack", 13, tierColor(t), FontWeight.ExtraBold, Modifier.padding(top = 6.dp))
                T("Cards 1-4:  ${pct(n[0])} / ${pct(n[1])} / ${pct(n[2])} / ${pct(n[3])}", 12, C.text)
                T("Last card:  ${pct(l[1])} Rare / ${pct(l[2])} Epic / ${pct(l[3])} Mythic", 12, C.text)
            }
            Spacer(Modifier.height(8.dp))
            T(
                "Pity: an Epic or better is guaranteed at least every ${Packs.EPIC_PITY} packs, a Mythic at least every ${Packs.MYTHIC_PITY}. " +
                    "Rare+ cards get a serial number rolled on your phone (Rare /${Rarity.RARE.run}, Epic /${Rarity.EPIC.run}, Mythic /${Rarity.MYTHIC.run}). " +
                    "Serials are local for now, not global. Packs can only be earned, never bought.",
                12, C.dim,
            )
        }
    }
}

private fun pct(x: Double): String = if (x == x.toInt().toDouble()) "${x.toInt()}%" else "$x%"

@Composable
private fun TestLab(a: YouActions) {
    Panel(border = C.gold) {
        T("🧪 Test Lab (debug build only)", 16, C.gold, FontWeight.ExtraBold)
        T("Skip the waiting while you try things out. This section is removed from release builds.", 12, C.dim)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chunky("+45 charge", { a.lab("c45") }, Modifier.weight(1f), C.blue, C.blueDk, size = 12)
            Chunky("+135", { a.lab("c135") }, Modifier.weight(1f), C.purple, C.purpleDk, Color.White, size = 12)
            Chunky("−60", { a.lab("cm60") }, Modifier.weight(1f), C.red, C.redDk, Color.White, size = 12)
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chunky("+100 💎", { a.lab("g100") }, Modifier.weight(1f), C.gold, C.goldDk, size = 12)
            Chunky("+500 shards", { a.lab("s500") }, Modifier.weight(1f), C.gold, C.goldDk, size = 12)
        }
    }
}
