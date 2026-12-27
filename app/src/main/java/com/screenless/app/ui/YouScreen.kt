package com.screenless.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.BuildConfig
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Nest
import com.screenless.app.engine.Raid
import com.screenless.app.engine.Rules
import kotlin.math.max

class YouActions(
    val buyFreeze: () -> Unit,
    val buyGuard: () -> Unit,
    val hat: (String) -> Unit,
    val setAvatar: (Int) -> Unit,
    val setNotify: (Boolean) -> Unit,
    val setSound: (Boolean) -> Unit,
    val setBuzz: (Boolean) -> Unit,
    val setCalm: (Boolean) -> Unit,
    val setStepIn: (Boolean) -> Unit,
    val redeem: (String) -> Actions.DeskResult,
    val openAuth: () -> Unit,
    val signOut: () -> Unit,
    val openUsage: () -> Unit,
    val askNotifications: () -> Unit,
    val askLocation: () -> Unit,
    val openBattery: () -> Unit,
    val lab: (String) -> Unit,
)

private enum class YouSheet { AVATAR, HOW, TRICKS, SHOP }

@Composable
fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (on) 22.dp else 0.dp, spring(dampingRatio = 0.6f, stiffness = 600f), label = "tx")
    val bg by animateColorAsState(if (on) C.main else C.lockedDk, label = "tbg")
    val edge by animateColorAsState(if (on) C.mainDk else C.idle, label = "tedge")
    Box(
        Modifier.width(52.dp).height(32.dp).bouncy({ onChange(!on) }, pressedScale = 0.94f)
            .padding(bottom = 2.dp).ledge(edge, 2.dp, 15.dp).background(bg, CircleShape).padding(3.dp),
    ) {
        Box(Modifier.offset(x = x).size(24.dp).background(Color.White, CircleShape))
    }
}

/** Who you are, what you have done, what you can dress Moss in, and every setting. */
@Composable
fun YouScreen(s: GameState, hasUsage: Boolean, hasLocation: Boolean, notificationsOk: Boolean, stepInOk: Boolean, a: YouActions) {
    val owned = Cards.all.count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    var sheet by remember { mutableStateOf<YouSheet?>(null) }
    var laptop by remember { mutableStateOf(false) }
    val acct = s.meta.account
    val close = { sheet = null }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // The strip of valley runs edge to edge; everything under it keeps the side margin.
            Header(s) { sheet = YouSheet.AVATAR }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (acct == null) {
                    Panel {
                        T("Create your profile", 22, C.ink, FontWeight.ExtraBold)
                        T("Put your name on it. Accounts stay on this phone.", 14, C.sub)
                        Solid("Sign up or log in", a.openAuth, Modifier.fillMaxWidth())
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigStat("flame", "${s.adv.bestFlame} days", "Longest flame", Modifier.weight(1f))
                        BigStat("navCards", "$owned/${Cards.all.size}", "Cards found", Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigStat("packGem", s.forge.totalPacks.toString(), "Packs opened", Modifier.weight(1f))
                        BigStat("shieldWarn", s.meta.totalSlips.toString(), "Slips so far", Modifier.weight(1f))
                    }
                }

                Today(s)
                TimeBack(s)
                CleanStreak(s)

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    T("Moss's wardrobe", 22, C.ink, FontWeight.ExtraBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (hat in Actions.HATS) HatTile(s, hat, { a.hat(hat.id) }, Modifier.weight(1f))
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon("shop", 32.dp)
                        T("Shop", 22, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
                        Icon("gem", 20.dp)
                        T("${s.meta.gems}", 16, C.blueDk, FontWeight.Black)
                        InfoDot({ sheet = YouSheet.SHOP })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShopTile("snow", "Streak Freeze", "Saves a streak once", Actions.FREEZE_PRICE, s.meta.streakFreezes, Actions.MAX_FREEZES, s.meta.gems, a.buyFreeze, Modifier.weight(1f))
                        ShopTile("shield", "Charge Guard", "Covers one slip", Actions.GUARD_PRICE, s.meta.guards, Actions.MAX_GUARDS, s.meta.gems, a.buyGuard, Modifier.weight(1f))
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinkKey("bolt", "How it works", "Charging, bosses, odds and sleep", "chevR") { sheet = YouSheet.HOW }
                    LinkKey("chest", "The tricks this app uses on you", null, "chevR") { sheet = YouSheet.TRICKS }
                    LinkKey("lock", "Laptop code", null, if (laptop) "chevD" else "chevR") { laptop = !laptop }
                    AnimatedVisibility(laptop, enter = expandVertically(), exit = shrinkVertically()) {
                        Box(Modifier.padding(bottom = 8.dp)) { DeskCard(s, a.redeem) }
                    }
                }

                Column {
                    T("Settings", 22, C.ink, FontWeight.ExtraBold)
                    ListRow("Sound", note = "Follows your ringer. On silent, nothing plays.") { Toggle(s.meta.soundOn, a.setSound) }
                    Rule()
                    ListRow("Vibration", note = "Taps, hits and card reveals you can feel.") { Toggle(s.meta.buzzOn, a.setBuzz) }
                    Rule()
                    ListRow("Less motion", note = "No shaking or flashing, smaller bursts.") { Toggle(s.meta.calmOn, a.setCalm) }
                    Rule()
                    ListRow("Moss steps in", note = "Asks when a scroll app opens. Needs Android's \"display over other apps\" permission.") {
                        Toggle(s.meta.stepInOn && stepInOk, a.setStepIn)
                    }
                    Rule()
                    ListRow("Alerts", note = "Slips, comebacks and a heads-up before the Sleep Shield.") { Toggle(s.meta.notifyOn, a.setNotify) }
                }

                Column {
                    T("Permissions", 22, C.ink, FontWeight.ExtraBold)
                    PermRow("Usage Access", "Needed to see which app is open.", hasUsage, "Turn on", a.openUsage)
                    Rule()
                    PermRow("Notifications", "Slips, comebacks and the live status.", notificationsOk, "Allow", a.askNotifications)
                    Rule()
                    PermRow("Approximate location", "Only used to check your timezone.", hasLocation, "Allow", a.askLocation)
                    Rule()
                    ListRow("Keep Screenless awake", note = "Some phones close apps to save battery. Turn off battery limits for Screenless.") {
                        Solid("Open", a.openBattery, tone = Tone.SOFT, size = 14, padV = 8.dp)
                    }
                }

                if (BuildConfig.DEBUG) TestLab(a)

                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (acct != null) {
                        T("Signed in with ${if (acct.provider == "google") "Google" else "email"}: ${acct.email}", 14, C.sub, align = TextAlign.Center)
                        Quiet("Sign out", a.signOut)
                    }
                    T("Screenless 0.4 · Everything runs on your phone. Nothing about your screen time leaves it.", 12, C.faint, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        BottomSheet(sheet == YouSheet.AVATAR, close) { SheetColumn { AvatarPicker(s.meta.avatar) { a.setAvatar(it); close() } } }
        BottomSheet(sheet == YouSheet.HOW, close) { SheetColumn { HowItWorks() } }
        BottomSheet(sheet == YouSheet.TRICKS, close) { SheetColumn { Tricks() } }
        BottomSheet(sheet == YouSheet.SHOP, close) { SheetColumn { ShopFacts() } }
    }
    BackHandler(enabled = sheet != null) { close() }
}

/** A strip of the valley with your character standing over its edge, your name, and the way to the next level. */
@Composable
private fun Header(s: GameState, onPick: () -> Unit) {
    val xp = s.meta.xp % 2500.0
    val key = RoundedCornerShape(Corner.tile)
    // A wider screen gets a taller strip, or only the foot of the hills would fit in it.
    val strip = if (LocalConfiguration.current.screenWidthDp >= 700) 164.dp else 116.dp
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp).height(strip + 48.dp)) {
            DayValley(
                Raid.restored(s.raid.wins),
                Modifier.fillMaxWidth().height(strip).clip(RoundedCornerShape(Corner.card)),
            )
            Box(Modifier.align(Alignment.BottomCenter).bouncy(onPick)) {
                Box(Modifier.size(104.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Avatar(s.meta.avatar, 96.dp)
                }
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(bottom = 2.dp).ledge(C.line, 2.dp, Corner.tile).size(32.dp)
                        .background(C.surface, key).border(2.dp, C.line, key),
                    contentAlignment = Alignment.Center,
                ) { Glyph("pencil", 16.dp, C.ink, width = 2.2f) }
            }
        }
        Spacer(Modifier.height(8.dp))
        T(s.meta.account?.name ?: "Guest", 28, C.ink, FontWeight.ExtraBold, Modifier.padding(horizontal = 16.dp), maxLines = 1)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T("Level ${levelOf(s.meta.xp)}", 16, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
                T("${xp.toInt()} / 2500 XP", 14, C.sub, FontWeight.Bold)
            }
            Bar((xp / 2500.0).toFloat(), C.gold, height = 16.dp)
        }
    }
}

/** A block that is only read: a flat tint with no line round it. */
@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(C.bgSoft, RoundedCornerShape(Corner.card)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** A picture and a number on a flat tile. */
@Composable
private fun BigStat(icon: String, value: String, label: String, modifier: Modifier) {
    Row(
        modifier.background(C.bgSoft, RoundedCornerShape(Corner.card)).heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, 34.dp)
        Column {
            T(value, 22, C.ink, FontWeight.Black, maxLines = 1)
            T(label, 12, C.sub, FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun Today(s: GameState) {
    val d = s.day
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T("Today", 22, C.ink, FontWeight.ExtraBold)
        Panel {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Figure(fmtMin(d.charged), "charged", C.ink, Modifier.weight(1f))
                Figure(fmtMin(d.screenOn), "phone on", C.ink, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Figure(fmtMin(d.distract), "scrolling", if (d.distract > 0) C.red else C.ink, Modifier.weight(1f))
                Figure(d.slips.toString(), "slips", if (d.slips > 0) C.red else C.ink, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Figure(value: String, label: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        T(value, 22, color, FontWeight.ExtraBold)
        T(label, 14, C.sub)
    }
}

/** Hours in a row with no slip, and the next reward on the way. */
@Composable
private fun CleanStreak(s: GameState) {
    val now = System.currentTimeMillis()
    val since = s.meta.cleanSince
    val hf = if (since <= 0L) 0.0 else ((now - since) / 3_600_000.0).coerceAtLeast(0.0)
    val h = hf.toInt()
    val next = Rules.MILESTONES.firstOrNull { it > h } ?: (h + 24)
    val prev = Rules.MILESTONES.lastOrNull { it <= h } ?: 0
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // A shield, not a flame: the flame is the daily one.
            Icon("shield", 40.dp, grey = h == 0)
            Column(Modifier.weight(1f)) {
                T("${fmtHours(h)} clean streak", 22, C.ink, FontWeight.ExtraBold)
                T("Best ${fmtHours(max(s.meta.bestStreakH, h))} · XP ×${Rules.streakMult(h)}", 14, C.sub)
            }
        }
        Bar(((hf - prev) / max(1, next - prev)).toFloat(), C.green, height = 12.dp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            T("Next reward at ${next}h: +${Rules.milestoneGems(next)}", 14, C.sub, FontWeight.Bold)
            Icon("gem", 16.dp)
        }
    }
}

/** Moss in one hat. Tapping wears it, or buys it first. */
@Composable
private fun HatTile(s: GameState, hat: Actions.Hat, onClick: () -> Unit, modifier: Modifier) {
    val on = s.meta.hat == hat.id
    Card(
        modifier,
        color = if (on) C.mainTint else C.surface,
        border = if (on) C.main else C.line,
        pad = 6.dp,
        onClick = onClick,
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Moss(Mood.HAPPY, 56.dp, hat = hat.id, leaf = leafFor(s.forge.charge), animated = false)
            T(hat.name, 14, C.ink, FontWeight.ExtraBold, maxLines = 1)
            Row(Modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                when {
                    on -> Glyph("check", 16.dp, C.greenDk, width = 3f)
                    hat.id in s.meta.hats -> T("Wear", 12, C.sub, FontWeight.ExtraBold)
                    else -> {
                        T("${hat.price}", 14, C.ink, FontWeight.ExtraBold)
                        Icon("gem", 16.dp)
                    }
                }
            }
        }
    }
}

/** One thing for sale. It only stands up off the page when it can be bought. */
@Composable
private fun ShopTile(icon: String, title: String, text: String, price: Int, have: Int, max: Int, gems: Int, onBuy: () -> Unit, modifier: Modifier) {
    val full = have >= max
    val can = gems >= price && !full
    Card(modifier, pad = 12.dp, onClick = if (can) onBuy else null) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, 48.dp)
            T(title, 16, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
            T(text, 12, C.sub, align = TextAlign.Center)
            T("You have $have of $max", 12, C.sub, align = TextAlign.Center)
            Row(Modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (full) {
                    T("Full", 14, C.faint, FontWeight.ExtraBold)
                } else {
                    T("$price", 16, if (can) C.ink else C.faint, FontWeight.ExtraBold)
                    Icon("gem", 16.dp, grey = !can)
                }
            }
        }
    }
}

@Composable
private fun PermRow(title: String, note: String, ok: Boolean, action: String, onClick: () -> Unit) {
    ListRow(title, note = note) {
        if (ok) Glyph("check", 24.dp, C.green, width = 3f) else Solid(action, onClick, tone = Tone.SOFT, size = 14, padV = 8.dp)
    }
}

/** One way further in: a white key with its picture, what it opens, and which way it goes. */
@Composable
private fun LinkKey(icon: String, title: String, note: String?, chevron: String, onClick: () -> Unit) {
    Card(pad = 0.dp, onClick = onClick) {
        ListRow(title, Modifier.padding(horizontal = 12.dp), note = note, icon = icon) { Glyph(chevron, 16.dp, C.faint) }
    }
}

@Composable
private fun AvatarPicker(current: Int, onPick: (Int) -> Unit) {
    T("Pick your character", 22, C.ink, FontWeight.ExtraBold)
    T("This is you. Moss is the one in charge of the sprout.", 14, C.sub)
    for (row in (0 until ArtData.AVATARS.size).chunked(4)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (i in row) {
                val shape = RoundedCornerShape(Corner.card)
                val picked = if (i == current) Modifier.background(C.mainTint, shape).border(2.dp, C.main, shape) else Modifier
                Column(Modifier.bouncy({ onPick(i) }).then(picked).padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(i, 60.dp)
                    T(ArtData.AVATAR_NAMES[i], 12, if (i == current) C.mainInk else C.sub, FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ShopFacts() {
    T("Shop", 22, C.ink, FontWeight.ExtraBold)
    RuleLine("snow", "Streak Freeze saves a streak of 1 hour or more from one slip.")
    RuleLine("shield", "Charge Guard absorbs the charge penalty of one slip.")
    T("Packs can't be bought. You earn them by putting your phone down.", 14, C.sub)
}

@Composable
private fun HowItWorks() {
    T("How it works", 22, C.ink, FontWeight.ExtraBold)
    RuleLine("lock", "Phone locked or off: +1 charge every minute")
    RuleLine("star", "Phone on but calm (home, lock screen, an allowed app): +0.5 a minute. Time inside Screenless earns nothing")
    RuleLine("chest", "Lock for 15 minutes or more and Moss brings home a crate: wood, then silver at 30 minutes, gold at 60, crystal at 120. Your first few trips only need 5 minutes")
    RuleLine("trophy", "Bosses lose 1 health a minute, 1.5 after half an hour, 2 after an hour. One long lock beats many short ones")
    RuleLine("trophy", "Call how long before you lock: make it and hits land 25% harder. Miss it and you still keep every minute.")
    RuleLine("star", "Locked minutes keep the egg warm, and a quiet night adds ${Nest.NIGHT_WARM.toInt()}. It hatches into a pet that grows up after ${Nest.GROWN_MIN / 60} more locked hours and turns golden after ${Nest.GOLD_MIN / 60}. Pets are company: they change nothing about your luck or your damage")
    RuleLine("bolt", "In a fight every tap throws a hit, and you can time the last one. That is for show. The damage was settled by how long the phone was locked")
    RuleLine("flame", "One long enough lock a day lights your flame. You get 2 rest days a week")
    RuleLine("trophy", "Slipped? Lock for 30 minutes within 6 hours to win some of it back, once a day")
    RuleLine("shieldWarn", "A distracting app: -2 a minute. After 15 seconds your charge wipes to 0, and if you had little or none you drop at least -30 into debt")
    RuleLine("pack", "45 charge is a Basic pack. Every +30 upgrades it: Rare, Epic, Mythic")
    RuleLine("moon", "Sleep Shield, 10 PM until your first pick-up after 4 AM: sleeping earns nothing, phone on costs -2 a minute (-4 in distracting apps)")
    RuleLine("shield", "Your streak grows each hour with no slip")
    RuleLine("shield", "Allowed apps are checked automatically. Review them in the Apps tab")
    Rule()
    T("Egg odds: ${eggOdds()}. What is inside is settled when the egg is laid. The first egg is always Rare or better.", 14, C.sub)
    PackOdds()
}

/** The same tricks scroll apps use, pointed the other way, and said out loud. */
@Composable
private fun Tricks() {
    T("The tricks this app uses on you", 22, C.ink, FontWeight.ExtraBold)
    T("Feeds use these to keep you looking. Here they only pay out while your phone is locked.", 14, C.sub)
    RuleLine("chest", "Surprise. You never know what is in the crate, and not knowing is what makes you want to look. Every chance is printed, and the crate's size depends only on your time")
    RuleLine("trophy", "Nearly there. A health bar that is almost empty pulls you on. Bosses never heal, so you can walk away any time")
    RuleLine("star", "Something to look after. A pet that is yours is hard to leave. So yours never go hungry, sad or cold, and they grow while you are gone")
    RuleLine("flame", "Streaks. Losing one hurts more than gaining one feels good, so you get rest days and a comeback")
    RuleLine("star", "Sound, shaking and sparks. They make a win feel bigger. Here, big ones are only for things you earned")
    RuleLine("shield", "Asking at the door. Moss steps in when a scroll app opens, because the first second is when it is easiest to leave")
    T("You can turn the sound, the vibration, the motion and the step-in off on this screen.", 14, C.sub)
}

@Composable
private fun RuleLine(icon: String, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Badge(icon, 32.dp)
        T(text, 14, C.sub, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TestLab(a: YouActions) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        T("Test Lab (debug build only)", 16, C.ink, FontWeight.ExtraBold)
        T("Skip the waiting while you try things out. This section is removed from release builds.", 14, C.sub)
        Row(Modifier.fillMaxWidth()) {
            Quiet("+45", { a.lab("c45") }, Modifier.weight(1f))
            Quiet("+135", { a.lab("c135") }, Modifier.weight(1f))
            Quiet("-60", { a.lab("cm60") }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Quiet("+100 gems", { a.lab("g100") }, Modifier.weight(1f))
            Quiet("+500 shards", { a.lab("s500") }, Modifier.weight(1f))
        }
        Quiet("Bring Moss home from a 75-minute trip", { a.lab("find") }, Modifier.fillMaxWidth())
    }
}
