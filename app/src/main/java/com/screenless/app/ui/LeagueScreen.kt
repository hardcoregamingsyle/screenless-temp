package com.screenless.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.League
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private val TIER_COLORS = listOf(Color(0xFF9BDC7E), Color(0xFF3CC878), Color(0xFF1FA66B), Color(0xFF0F8A72), Color(0xFFFFC21F))

/** A round badge for a league tier. */
@Composable
fun LeagueBadge(tier: Int, size: Dp, modifier: Modifier = Modifier) {
    val c = TIER_COLORS[tier.coerceIn(0, TIER_COLORS.size - 1)]
    Box(
        modifier.size(size).background(Brush.verticalGradient(listOf(c.lighten(0.3f), c.darken(0.1f))), CircleShape)
            .border(size / 14, c.darken(0.25f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (tier >= TIER_COLORS.size - 1) Icon("trophy", size * 0.62f)
        else PowerEmblem(com.screenless.app.data.Power.FLORA, size * 0.56f, tint = Color.White)
    }
}

private fun rivalAvatar(name: String): Int = Math.floorMod(name.hashCode(), 12)

@Composable
fun LeagueScreen(s: GameState, onAddFriend: (String) -> Boolean, onRemoveFriend: (String) -> Unit, onNick: (String) -> Boolean) {
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val today = LocalDate.now(zone)
    val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val startMs = weekStart.atStartOfDay(zone).toInstant().toEpochMilli()
    val progressDays = ((now - startMs) / 86_400_000.0).coerceIn(0.0, 7.0)
    val daysLeft = 7.0 - progressDays
    val tier = League.TIERS[s.league.tier.coerceIn(0, League.TIERS.size - 1)]
    val myName = s.meta.account?.name?.substringBefore(' ')?.ifBlank { null } ?: "You"
    val rows = League.standings(s.league.tier, s.league.weekId, s.league.weekXp, progressDays, myName)
    val rank = rows.indexOfFirst { it.you } + 1

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LeagueBadge(s.league.tier, 64.dp)
            Column {
                T("${tier.name} League", 26, C.ink, FontWeight.Black)
                T(if (daysLeft >= 1) "${daysLeft.toInt()} days left this week" else "${(daysLeft * 24).roundToInt()} hours left", 14, C.sub, FontWeight.Bold)
            }
        }

        val zoneColor = when {
            rank <= League.PROMOTE -> C.green
            rank > League.SIZE - League.DEMOTE -> C.red
            else -> C.blue
        }
        Card(color = zoneColor.copy(alpha = 0.1f), border = zoneColor.copy(alpha = 0.4f), edge = zoneColor.copy(alpha = 0.5f), pad = 14.dp) {
            T("You're #$rank of ${League.SIZE}", 20, C.ink, FontWeight.Black)
            Spacer(Modifier.height(2.dp))
            T(
                when {
                    rank <= League.PROMOTE -> "You're in the promotion zone. Hold on to it and you move up a league."
                    rank > League.SIZE - League.DEMOTE -> "You're in the drop zone. Charge more to climb out."
                    else -> "Safe for now. Climb into the top ${League.PROMOTE} to move up."
                },
                13, C.sub,
            )
        }

        Podium(rows, s.meta.avatar)

        Card(pad = 4.dp) {
            rows.forEachIndexed { i, r ->
                val pos = i + 1
                val bar = when {
                    pos <= League.PROMOTE -> C.green
                    pos > League.SIZE - League.DEMOTE -> C.red
                    else -> Color.Transparent
                }
                Row(
                    Modifier.fillMaxWidth().background(if (r.you) C.greenTint else Color.Transparent, RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.width(5.dp).height(34.dp).background(bar, RoundedCornerShape(50)))
                    T("$pos", 16, if (pos <= 3) C.goldDk else C.sub, FontWeight.Black, Modifier.width(22.dp), TextAlign.Center)
                    Avatar(if (r.you) s.meta.avatar else rivalAvatar(r.name), 40.dp)
                    T(if (r.you) "${r.name} (you)" else r.name, 15, C.ink, FontWeight.Bold, Modifier.weight(1f), maxLines = 1)
                    T("${r.xp.roundToInt()} XP", 14, C.sub, FontWeight.ExtraBold)
                }
            }
        }

        FriendsCard(s, onAddFriend, onRemoveFriend, onNick)

        Card(pad = 14.dp) {
            T("How leagues work", 16, C.ink, FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            T("Every minute you spend off your phone earns XP, and your streak multiplies it. When the week ends, the top ${League.PROMOTE} move up and the bottom ${League.DEMOTE} drop down.", 13, C.sub)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                T("Top 3 win", 13, C.sub, FontWeight.Bold)
                T("${League.rewardForRank(1)} / ${League.rewardForRank(2)} / ${League.rewardForRank(3)}", 13, C.blueDk, FontWeight.Black)
                Icon("gem", 16.dp)
            }
            Spacer(Modifier.height(6.dp))
            T("The names in this league are characters, not real people, so it works offline. Real friends go on the friends board.", 12, C.faint)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Podium(rows: List<League.Row>, myAvatar: Int) {
    if (rows.size < 3) return
    val order = listOf(1, 0, 2)
    val heights = listOf(70.dp, 100.dp, 54.dp)
    val cols = listOf(Color(0xFFCBD5E0), Color(0xFFFFC21F), Color(0xFFE0A070))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        for ((slot, idx) in order.withIndex()) {
            val r = rows[idx]
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(if (r.you) myAvatar else rivalAvatar(r.name), if (idx == 0) 64.dp else 52.dp, ring = cols[slot])
                Spacer(Modifier.height(4.dp))
                T(r.name, 13, C.ink, FontWeight.ExtraBold, maxLines = 1)
                T("${r.xp.roundToInt()} XP", 12, C.sub, FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.fillMaxWidth().height(heights[slot])
                        .background(Brush.verticalGradient(listOf(cols[slot], cols[slot].darken(0.15f))), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)),
                    contentAlignment = Alignment.TopCenter,
                ) { T("${idx + 1}", 28, Color.White, FontWeight.Black, Modifier.padding(top = 6.dp)) }
            }
        }
    }
}
