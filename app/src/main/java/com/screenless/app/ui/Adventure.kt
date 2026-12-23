package com.screenless.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Cards
import com.screenless.app.data.Comeback
import com.screenless.app.data.GameState
import com.screenless.app.data.Power
import com.screenless.app.data.Rarity
import com.screenless.app.engine.Adventures
import com.screenless.app.engine.League
import com.screenless.app.engine.Loot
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

/** Moss's adventures on the Home screen: how far he can get, and what each distance is worth. */
@Composable
fun AdventureCard(s: GameState, onOpenJournal: () -> Unit, modifier: Modifier = Modifier) {
    val seen = Adventures.PLACES.count { it.id in s.adv.journal }
    Card(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                T("Moss's adventures", 20, C.ink, FontWeight.Black)
                T("Lock your phone and he sets off. The longer it stays locked, the further he gets.", 13, C.sub)
            }
            Icon("chest", 46.dp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in Rules.TRIP_BANDS.indices) {
                Column(
                    Modifier.weight(1f).background(C.bgSoft, RoundedCornerShape(14.dp)).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    T(tripLabel(Rules.TRIP_BANDS[i]), 16, C.ink, FontWeight.Black)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        T("+${Adventures.GEMS[i]}", 12, C.blueDk, FontWeight.Black)
                        Icon("gem", 13.dp)
                    }
                    T("${(Adventures.CARD_CHANCE[i] * 100).roundToInt()}% card", 11, C.sub)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        T("Past 2h the reward keeps growing until 4h.", 12, C.faint, FontWeight.Bold, Modifier.fillMaxWidth(), TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        if (s.adv.totalTrips > 0) {
            T(
                "${s.adv.totalTrips} trips so far · longest ${fmtMin(s.adv.longestMin.toDouble())}",
                12, C.faint, FontWeight.Bold, Modifier.fillMaxWidth(), TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
        }
        Chunky(
            "TRAVEL JOURNAL  $seen/${Adventures.PLACES.size}", onOpenJournal, Modifier.fillMaxWidth(),
            C.blue, C.blueDk, size = 14, padV = 11.dp,
        )
    }
}

/** The day streak, its rest days, the week's trail card and the player's lock plan. */
@Composable
fun FlameCard(s: GameState, onSetGoal: (Int) -> Unit, onSetPlan: (String) -> Unit, modifier: Modifier = Modifier) {
    val a = s.adv
    val today = s.day.id
    val lit = a.flame > 0 && a.flameDay == today
    val week = League.weekId(today)
    val stamped = a.flameDays.count { League.weekId(it) == week }
    val filled = (Rules.TRAIL_FREE + stamped).coerceAtMost(Rules.TRAIL_STAMPS)
    Card(
        modifier,
        color = if (lit) C.orangeTint else C.surface,
        border = if (lit) C.orange.copy(alpha = 0.5f) else C.line,
        edge = if (lit) C.orange.copy(alpha = 0.6f) else C.lineDk,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon("flame", 52.dp, grey = !lit)
            Column(Modifier.weight(1f)) {
                T("${a.flame} day flame", 22, C.orange, FontWeight.Black)
                T(
                    if (lit) "Lit for today. Nothing can take today away."
                    else "Lock for ${a.goalMin} minutes in one go to light today.",
                    13, C.sub,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (g in Rules.FLAME_GOALS) {
                val on = g == a.goalMin
                Box(
                    Modifier.weight(1f)
                        .background(if (on) C.orange else C.bgSoft, RoundedCornerShape(50))
                        .bouncy({ onSetGoal(g) })
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { T("${g}m", 13, if (on) Color.White else C.sub, FontWeight.ExtraBold) }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (a.nextGoalMin > 0) T("Changes to ${a.nextGoalMin}m tomorrow.", 12, C.faint, FontWeight.Bold)
        T(
            "${a.restLeft} rest ${if (a.restLeft == 1) "day" else "days"} left this week. Miss a day and one is used for you.",
            12, C.sub,
        )

        Spacer(Modifier.height(14.dp))
        T("This week's trail card", 14, C.ink, FontWeight.Black)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until Rules.TRAIL_STAMPS) {
                val on = i < filled
                Box(
                    Modifier.weight(1f).aspectRatio(1f)
                        .background(if (on) C.orange else C.bgSoft, CircleShape)
                        .border(2.dp, if (on) C.orange else C.line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Glyph("check", 16.dp, Color.White, width = 3f)
                    else if (i == Rules.TRAIL_STAMPS - 1) Icon("chest", 20.dp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        T(
            if (a.trailWeek != 0L && a.trailWeek == week) "Card full. Your Epic was sent. A new card starts Monday."
            else "${Rules.TRAIL_FREE} stamps are free. Fill the rest with flame days for a guaranteed Epic card.",
            12, C.sub,
        )

        Spacer(Modifier.height(14.dp))
        T("My lock plan", 14, C.ink, FontWeight.Black)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((name, _) in PLANS) {
                val on = a.plan == name
                Box(
                    Modifier.weight(1f)
                        .background(if (on) C.green else C.bgSoft, RoundedCornerShape(50))
                        .bouncy({ onSetPlan(name) })
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { T(name, 13, if (on) Color.White else C.sub, FontWeight.ExtraBold) }
            }
        }
        Spacer(Modifier.height(6.dp))
        T(PLANS.firstOrNull { it.first == a.plan }?.second ?: "Pick one moment. Deciding it now makes it far more likely to happen.", 12, C.sub)
    }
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
    Card(modifier, color = C.purpleTint, border = C.purple.copy(alpha = 0.5f), edge = C.purple.copy(alpha = 0.6f)) {
        T("Comeback lock", 20, C.ink, FontWeight.Black)
        T(
            if (night) "When you wake, lock for $left more minutes and get back $prize."
            else "Lock for $left more minutes before $until and get back $prize.",
            13, C.sub,
        )
        Spacer(Modifier.height(10.dp))
        Bar((cb.doneMin / Rules.COMEBACK_MIN).toFloat(), C.purple)
    }
}

/** Proof that it is working: locked time that only ever grows, and phone-on time day by day. */
@Composable
fun TimeBackCard(s: GameState, modifier: Modifier = Modifier) {
    val days = s.history.takeLast(6).map { it.id to it.screenOn } + (s.day.id to s.day.screenOn)
    val guess = s.meta.baselineHours * 60.0
    val top = max(guess, days.maxOf { it.second }).coerceAtLeast(1.0)
    Card(modifier) {
        T("Time you got back", 20, C.ink, FontWeight.Black)
        T("${fmtMin(s.adv.lockedTotalMin)} with your phone locked. This number never goes down.", 13, C.sub)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().height(96.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for ((id, on) in days) {
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.fillMaxWidth()
                            .height((72.0 * on / top).toFloat().coerceAtLeast(3f).dp)
                            .background(if (on <= guess) C.green else C.red, RoundedCornerShape(6.dp)),
                    )
                    T(LocalDate.ofEpochDay(id).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), 11, C.faint, FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        T("Phone-on time each day. Green means under your ${s.meta.baselineHours}h guess.", 12, C.faint)
    }
}

/** What Moss brought home. It ends by sending you away again. */
@Composable
fun WelcomeBack(s: GameState, loot: List<Loot>, onStay: () -> Unit, onPutDown: () -> Unit) {
    val ctx = LocalContext.current
    val best = loot.maxOf { l -> l.card?.let { Cards.byId.getValue(it.cardId).rarity.ordinal } ?: -1 }
    val away = loot.sumOf { it.find.minutes }
    LaunchedEffect(Unit) {
        if (best >= 0) Haptics.reveal(ctx, Rarity.values()[best]) else Haptics.success(ctx)
    }
    Box(Modifier.fillMaxSize().background(C.bg).pointerInput(Unit) { detectTapGestures { } }) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(10.dp))
                Moss(Mood.HYPE, 120.dp, hat = s.meta.hat, wave = true)
                T("Moss is back", 30, C.ink, FontWeight.Black)
                if (away > 0) T("Your phone stayed locked for ${fmtMin(away.toDouble())}.", 14, C.sub, FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                // Only the latest are drawn; everything is already in the bag.
                val shown = loot.takeLast(12)
                for ((i, l) in shown.withIndex()) Postcard(l, Modifier.appear(minOf(i + 1, 4), 220L))
                if (loot.size > shown.size) {
                    T("And ${loot.size - shown.size} earlier finds, already in your bag.", 13, C.sub, FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
            }
            Chunky("PUT THE PHONE DOWN", onPutDown, Modifier.fillMaxWidth())
            T("Stay a bit", 14, C.faint, FontWeight.Bold, Modifier.bouncy(onStay).padding(12.dp))
        }
        if (best >= Rarity.RARE.ordinal) Confetti(1, Modifier.fillMaxSize())
    }
}

@Composable
private fun Postcard(l: Loot, modifier: Modifier) {
    val night = l.find.kind == "night"
    val title = l.place?.name ?: if (night) "A good night" else "Trail complete"
    val power = l.place?.power ?: if (night) Power.LUNAR else Power.SOLAR
    Card(modifier.padding(vertical = 5.dp), pad = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(46.dp).background(Brush.verticalGradient(listOf(power.main(), power.deep())), CircleShape),
                contentAlignment = Alignment.Center,
            ) { PowerEmblem(power, 28.dp) }
            Column(Modifier.weight(1f)) {
                T(title, 17, C.ink, FontWeight.Black)
                if (l.find.minutes > 0) T("${fmtMin(l.find.minutes.toDouble())} trip", 12, C.faint, FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        T(l.story, 13, C.sub)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            T("+${l.gems}", 15, C.blueDk, FontWeight.Black)
            Icon("gem", 18.dp)
            if (l.shards > 0) T("  +${l.shards} ${if (l.shards == 1) "shard" else "shards"}", 13, C.sub, FontWeight.Bold)
        }
        l.card?.let { pull ->
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(150.dp).align(Alignment.CenterHorizontally)) {
                CardFace(Cards.byId.getValue(pull.cardId), Modifier.fillMaxWidth(), finish = pull.finish, serial = pull.serial, isNew = pull.isNew)
            }
            if (!pull.isNew) {
                T("Already yours: +${pull.shards} shards", 12, C.sub, FontWeight.Bold, Modifier.fillMaxWidth(), TextAlign.Center)
            }
        }
    }
}

/** Every place Moss can reach. The blank ones say how long a trip it takes to find them. */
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
                T("Travel journal", 24, C.ink, FontWeight.Black)
                T("$seen of ${Adventures.PLACES.size} places found", 12, C.sub, FontWeight.Bold)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            for (band in Rules.TRIP_BANDS.indices) {
                Spacer(Modifier.height(6.dp))
                SectionTitle("Lock for ${tripLabel(Rules.TRIP_BANDS[band])}")
                for (row in Adventures.PLACES.filter { it.band == band }.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (p in row) PlaceTile(p, a.journal[p.id] ?: 0, Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PlaceTile(p: Place, visits: Int, modifier: Modifier) {
    val found = visits > 0
    val colors = if (found) listOf(p.power.main(), p.power.deep()) else listOf(C.bgSoft, C.locked)
    Column(
        modifier.padding(vertical = 5.dp)
            .background(Brush.verticalGradient(colors), RoundedCornerShape(18.dp))
            .padding(12.dp)
            .height(124.dp),
    ) {
        if (found) PowerEmblem(p.power, 28.dp) else Glyph("lock", 24.dp, C.faint)
        Spacer(Modifier.height(4.dp))
        T(if (found) p.name else "???", 14, if (found) Color.White else C.faint, FontWeight.Black, maxLines = 1)
        T(
            if (found) p.story else "Not found yet",
            11, if (found) Color.White.copy(alpha = 0.92f) else C.faint, maxLines = 4,
        )
    }
}
