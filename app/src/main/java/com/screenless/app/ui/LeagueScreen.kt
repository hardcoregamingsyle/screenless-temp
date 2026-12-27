package com.screenless.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.data.GameState
import com.screenless.app.engine.League
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private val TIER_COLORS get() = listOf(C.green.lighten(0.45f), C.green.lighten(0.2f), C.green, C.main, C.gold)

/** The leaf badge of a league, in that league's colour. */
@Composable
fun LeagueBadge(tier: Int, size: Dp, modifier: Modifier = Modifier) {
    val c = TIER_COLORS[tier.coerceIn(0, TIER_COLORS.size - 1)]
    Icon(
        "leagueBadge", size, modifier,
        slots = mapOf("#14A362" to c, "#4CCB8B" to c.lighten(0.3f), "#0D7E4A" to c.darken(0.25f), "#0A5F39" to c.darken(0.4f)),
    )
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
    var friends by remember { mutableStateOf(false) }
    var rules by remember { mutableStateOf(false) }
    BackHandler(enabled = rules) { rules = false }

    val days = daysLeft.toInt()
    val hours = (daysLeft * 24).roundToInt()
    val left = if (daysLeft >= 1) "$days ${if (days == 1) "day" else "days"} left" else "$hours ${if (hours == 1) "hour" else "hours"} left"

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LeagueBadge(s.league.tier, 56.dp)
                Column(Modifier.weight(1f)) {
                    T("${tier.name} League", 22, C.ink, FontWeight.Black)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Glyph("clock", 16.dp, C.sub)
                        T(left, 14, C.sub, FontWeight.Bold)
                    }
                }
                InfoDot({ rules = true })
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Rivals", !friends, { friends = false }, Modifier.weight(1f))
                Choice("Friends", friends, { friends = true }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))

            if (friends) {
                FriendsCard(s, onAddFriend, onRemoveFriend, onNick)
            } else {
                T("XP this week. Rivals are game characters, not real people.", 14, C.sub)
                Spacer(Modifier.height(8.dp))
                rows.forEachIndexed { i, r ->
                    val place = i + 1
                    if (place == League.SIZE - League.DEMOTE + 1) ZoneLine("Drop zone", up = false, line = C.redLine, ink = C.redDk)
                    Standing(place, if (r.you) "${r.name} (you)" else r.name, if (r.you) s.meta.avatar else rivalAvatar(r.name), r.xp.roundToInt(), r.you)
                    if (place == League.PROMOTE) ZoneLine("Promotion zone", up = true, line = C.mainLine, ink = C.mainInk)
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        BottomSheet(rules, { rules = false }) {
            TallSheet {
                SheetTitle("How leagues work")
                Fact("Every minute you spend off your phone earns XP, and your streak multiplies it.")
                Fact("Weeks run Monday to Sunday. Then the top ${League.PROMOTE} move up and the bottom ${League.DEMOTE} drop down.")
                Fact("The top 3 also win ${League.rewardForRank(1)}, ${League.rewardForRank(2)} and ${League.rewardForRank(3)} gems.")
                Fact("The rivals are characters, not real people, so the league works offline.")
                Fact("Real friends go on the friends board. Send your code, type in theirs, and swap again whenever you want to compare.")
            }
        }
    }
}

/** The number of a place on a board. With [medal], the first three wear one. */
@Composable
internal fun PlaceMark(place: Int, medal: Boolean, ink: Color) {
    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
        if (medal && place in 1..3) {
            Icon("rank$place", 30.dp)
            T("$place", 14, MEDAL_INK[place - 1], FontWeight.Black)
        } else {
            T("$place", 16, ink, FontWeight.ExtraBold, align = TextAlign.Center)
        }
    }
}

private val MEDAL_INK = listOf(Color(0xFF5C3F04), Color(0xFF2E404D), Color(0xFF59300F))

/** One line of the league: place, picture, name and XP. Your own is tinted and ringed. */
@Composable
private fun Standing(place: Int, name: String, avatar: Int, xp: Int, you: Boolean) {
    val shape = RoundedCornerShape(Corner.card)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (you) Modifier.background(C.mainTint, shape).border(2.dp, C.main, shape) else Modifier)
            .heightIn(min = 52.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlaceMark(place, true, if (you) C.mainInk else C.sub)
        Avatar(avatar, 40.dp)
        T(name, 16, C.ink, if (you) FontWeight.ExtraBold else FontWeight.Bold, Modifier.weight(1f), maxLines = 1)
        T("$xp XP", 14, if (you) C.mainInk else C.sub, FontWeight.Bold)
    }
}

/** Where moving up ends or dropping begins. The arrow says which side of the line it means. */
@Composable
private fun ZoneLine(text: String, up: Boolean, line: Color, ink: Color) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f).height(2.dp).background(line, RoundedCornerShape(50)))
        Glyph("chevD", 16.dp, ink, Modifier.graphicsLayer { rotationZ = if (up) 180f else 0f }, width = 3f)
        T(text, 12, ink, FontWeight.ExtraBold)
        Box(Modifier.weight(1f).height(2.dp).background(line, RoundedCornerShape(50)))
    }
}
