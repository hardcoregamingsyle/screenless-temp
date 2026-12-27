package com.screenless.app.ui

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Comeback
import com.screenless.app.data.GameState
import com.screenless.app.engine.Adventures
import com.screenless.app.engine.League
import com.screenless.app.engine.Place
import com.screenless.app.engine.Rules
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** The moments a player can tie their phone-down habit to. Deciding the moment ahead makes it stick. */
private val PLANS = listOf(
    "Homework" to "When I start my homework, my phone gets locked.",
    "Meals" to "When I sit down to eat, my phone gets locked.",
    "Bedtime" to "When I get into bed, my phone gets locked and stays there.",
)

private fun tripLabel(min: Int): String = if (min >= 60) "${min / 60}h" else "${min}m"

/** Today's flame on one line, with the week's trail stamps under it. A tap opens the goal and the lock plan. */
@Composable
fun FlameRow(s: GameState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val a = s.adv
    val lit = a.flame > 0 && a.flameDay == s.day.id
    val week = League.weekId(s.day.id)
    val stamped = a.flameDays.count { League.weekId(it) == week }
    val filled = (Rules.TRAIL_FREE + stamped).coerceAtMost(Rules.TRAIL_STAMPS)
    Card(modifier, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(if (lit) C.orangeTint else C.bgSoft, RoundedCornerShape(Corner.tile)), contentAlignment = Alignment.Center) {
                Icon(if (lit) "flame" else "flameOff", 30.dp)
            }
            Column(Modifier.weight(1f)) {
                T(if (lit) "Flame lit for today" else "Light today's flame", 16, C.ink, FontWeight.ExtraBold)
                T(
                    when {
                        lit -> "Nothing can take today away."
                        s.track.shield -> "Locks count again after your 4 AM pick-up."
                        else -> "Lock ${a.goalMin} minutes in one go."
                    },
                    14, C.sub,
                )
            }
            Glyph("chevR", 16.dp, C.faint)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (i in 0 until Rules.TRAIL_STAMPS) {
                val on = i < filled
                Box(
                    Modifier.size(32.dp).background(if (on) C.orange else C.bgSoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Glyph("check", 16.dp, Color.White, width = 3f)
                    else if (i == Rules.TRAIL_STAMPS - 1) Icon("chest", 22.dp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        T(
            if (a.trailWeek != 0L && a.trailWeek == week) "Card full. Your Epic was sent."
            else "Fill all ${Rules.TRAIL_STAMPS} this week for an Epic card.",
            14, C.sub,
        )
    }
}

/** Behind the flame: how long a lock lights it, rest days, the trail card and the lock plan. */
@Composable
fun FlameSettings(s: GameState, onSetGoal: (Int) -> Unit, onSetPlan: (String) -> Unit) {
    val a = s.adv
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon("flame", 32.dp)
        T("${a.flame} day flame", 22, C.ink, FontWeight.ExtraBold)
    }
    T("One lock this long lights the day.", 14, C.sub)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (g in Rules.FLAME_GOALS) Choice("${g}m", g == a.goalMin, { onSetGoal(g) }, Modifier.weight(1f))
    }
    if (a.nextGoalMin > 0) T("Changes to ${a.nextGoalMin}m tomorrow.", 14, C.sub)
    T("${a.restLeft} rest ${if (a.restLeft == 1) "day" else "days"} left this week. Miss a day and one is used for you.", 14, C.sub)
    Rule()
    T("This week's trail card", 16, C.ink, FontWeight.ExtraBold)
    T("${Rules.TRAIL_FREE} stamps are free. Fill the rest with flame days for a guaranteed Epic card. A new card starts Monday.", 14, C.sub)
    Rule()
    T("My lock plan", 16, C.ink, FontWeight.ExtraBold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((name, _) in PLANS) Choice(name, a.plan == name, { onSetPlan(name) }, Modifier.weight(1f))
    }
    T(PLANS.firstOrNull { it.first == a.plan }?.second ?: "Pick one moment. Deciding it now makes it far more likely to happen.", 14, C.sub)
}

/** Shown after a slip: one locked half hour wins part of it back. */
@Composable
fun ComebackCard(cb: Comeback, night: Boolean, modifier: Modifier = Modifier) {
    val left = ceil((Rules.COMEBACK_MIN - cb.doneMin).coerceAtLeast(0.0)).toInt()
    val until = Instant.ofEpochMilli(cb.until).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a"))
    val prize = listOfNotNull(
        if (cb.charge >= 1.0) "${cb.charge.roundToInt()} charge" else null,
        if (cb.streakHours >= 1) "your ${cb.streakHours}h streak" else null,
    ).joinToString(" and ")
    // Only read, never pressed: a flat tint with no line round it.
    Card(modifier, color = C.redTint, border = C.redTint) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon("shieldWarn", 24.dp)
            T("Comeback lock", 16, C.ink, FontWeight.ExtraBold)
        }
        T(
            if (night) "When you wake, lock for $left more minutes and get back $prize."
            else "Lock for $left more minutes before $until and get back $prize.",
            14, C.sub,
        )
        Spacer(Modifier.height(8.dp))
        Bar((cb.doneMin / Rules.COMEBACK_MIN).toFloat(), C.green, track = C.surface)
    }
}

/** Proof that it is working: locked time that only ever grows, and phone-on time day by day. */
@Composable
fun TimeBack(s: GameState, modifier: Modifier = Modifier) {
    val days = s.history.takeLast(6).map { it.id to it.screenOn } + (s.day.id to s.day.screenOn)
    val guess = s.meta.baselineHours * 60.0
    val top = max(guess, days.maxOf { it.second }).coerceAtLeast(1.0)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T("Time you got back", 22, C.ink, FontWeight.ExtraBold)
        T("${fmtMin(s.adv.lockedTotalMin)} locked so far. This number never goes down.", 14, C.sub)
        Column(
            Modifier.padding(top = 8.dp).fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            T("Phone time, day by day", 16, C.ink, FontWeight.ExtraBold)
            Row(
                Modifier.fillMaxWidth().height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for ((id, on) in days) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val today = id == s.day.id
                        T(if (on < 59.5) "${on.roundToInt()}m" else String.format(Locale.getDefault(), "%.1fh", on / 60.0), 12, C.sub, FontWeight.Bold, maxLines = 1)
                        Box(
                            Modifier.fillMaxWidth()
                                .height((68.0 * on / top).toFloat().coerceAtLeast(4f).dp)
                                .background(if (on <= guess) C.green else C.lockedDk, RoundedCornerShape(7.dp)),
                        )
                        T(if (today) "Today" else LocalDate.ofEpochDay(id).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), 12, if (today) C.mainInk else C.sub, FontWeight.Bold, maxLines = 1)
                    }
                }
            }
            T("Green is under your ${s.meta.baselineHours}h guess.", 14, C.sub)
        }
    }
}

/**
 * Every place Moss can reach, and what each distance brings back. The blank ones say how long a trip it takes
 * to find them.
 */
@Composable
fun JournalScreen(s: GameState, onClose: () -> Unit) {
    val a = s.adv
    val seen = Adventures.PLACES.count { it.id in a.journal }
    Column(
        Modifier.fillMaxSize().background(C.bg).pointerInput(Unit) { detectTapGestures { } }
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundGlyphButton("back", onClose)
            Column(Modifier.weight(1f)) {
                T("Travel journal", 28, C.ink, FontWeight.ExtraBold)
                T("$seen of ${Adventures.PLACES.size} places found", 14, C.sub, FontWeight.Bold)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.height(8.dp))
            T("The longer your phone stays locked, the further Moss gets.", 14, C.sub)
            if (a.totalTrips > 0) {
                T("${a.totalTrips} trips so far · longest ${fmtMin(a.longestMin.toDouble())}", 14, C.sub)
            }
            for (band in Rules.TRIP_BANDS.indices) {
                Spacer(Modifier.height(8.dp))
                T("Lock for ${tripLabel(Rules.TRIP_BANDS[band])}", 22, C.ink, FontWeight.ExtraBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    T("+${Adventures.GEMS[band]}", 14, C.ink, FontWeight.Bold)
                    Icon("gem", 16.dp)
                    T("and a ${(Adventures.CARD_CHANCE[band] * 100).roundToInt()}% chance of a card", 14, C.sub)
                }
                for (row in Adventures.PLACES.filter { it.band == band }.chunked(2)) {
                    // The two in a row stand as tall as the longer story.
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (p in row) PlaceTile(p, a.journal[p.id] ?: 0, Modifier.weight(1f).fillMaxHeight())
                        repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            T("Past 2h the reward keeps growing until 4h.", 14, C.sub)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PlaceTile(p: Place, visits: Int, modifier: Modifier) {
    val found = visits > 0
    val shape = RoundedCornerShape(Corner.card)
    Column(
        modifier
            .background(if (found) C.surface else C.bgSoft, shape)
            .then(if (found) Modifier.border(2.dp, C.line, shape) else Modifier)
            .padding(12.dp)
            .heightIn(min = 124.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (found) {
            Box(Modifier.size(32.dp).background(p.power.main().copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                PowerEmblem(p.power, 20.dp, tint = readable(p.power.deep()))
            }
        } else {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { Icon("lock", 28.dp) }
        }
        T(if (found) p.name else "???", 14, if (found) C.ink else C.faint, FontWeight.ExtraBold, maxLines = 1)
        T(if (found) p.story else "Not found yet", 12, if (found) C.sub else C.faint)
    }
}

/** A light power colour is deepened until its mark can be seen on paper. */
private fun readable(c: Color): Color = if (c.luminance() > 0.18f) lerp(c, Color.Black, 0.3f) else c
