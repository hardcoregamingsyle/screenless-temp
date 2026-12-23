package com.screenless.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import com.screenless.app.BuildConfig
import com.screenless.app.data.Cards
import com.screenless.app.data.GameState
import com.screenless.app.engine.Actions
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

@Composable
fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val x by animateDpAsState(if (on) 22.dp else 0.dp, spring(dampingRatio = 0.6f, stiffness = 600f), label = "tx")
    val bg by animateColorAsState(if (on) C.green else C.lockedDk, label = "tbg")
    Box(
        Modifier.width(52.dp).height(30.dp).background(bg, CircleShape).bouncy({ onChange(!on) }, pressedScale = 0.94f).padding(3.dp),
    ) {
        Box(Modifier.offset(x = x).size(24.dp).background(Color.White, CircleShape))
    }
}

@Composable
fun YouScreen(s: GameState, hasUsage: Boolean, hasLocation: Boolean, notificationsOk: Boolean, stepInOk: Boolean, a: YouActions) {
    val now = System.currentTimeMillis()
    val h = Rules.streakHours(s.meta.cleanSince, now)
    val owned = Cards.all.count { (s.col.cards[it.id]?.count ?: 0) > 0 }
    var pick by remember { mutableStateOf(false) }
    val acct = s.meta.account

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.bouncy({ pick = true })) {
                    Avatar(s.meta.avatar, 84.dp, ring = C.line)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(28.dp).background(C.blue, CircleShape).border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Glyph("sparkle", 14.dp, Color.White, width = 2.4f) }
                }
                Column(Modifier.weight(1f)) {
                    T(acct?.name ?: "Guest", 24, C.ink, FontWeight.Black, maxLines = 1)
                    T(acct?.email ?: "Not signed in", 13, C.sub, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Level ${levelOf(s.meta.xp)}", C.blue)
                        T("${(s.meta.xp % 2500.0).toInt()} / 2500 XP", 12, C.sub, FontWeight.Bold)
                    }
                }
            }
            Bar(((s.meta.xp % 2500.0) / 2500.0).toFloat(), C.blue, height = 12.dp)

            if (acct == null) {
                Card(color = C.blueTint, border = C.blue.copy(alpha = 0.4f), edge = C.blue.copy(alpha = 0.5f)) {
                    T("Save your progress", 18, C.ink, FontWeight.Black)
                    Spacer(Modifier.height(2.dp))
                    T("Sign up so your streak, cards and league spot follow you to a new phone.", 13, C.sub)
                    Spacer(Modifier.height(12.dp))
                    Chunky("SIGN UP OR LOG IN", a.openAuth, Modifier.fillMaxWidth(), C.blue, C.blueDk)
                }
            } else {
                Card(pad = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(40.dp).background(C.greenTint, CircleShape), contentAlignment = Alignment.Center) {
                            Glyph(if (acct.provider == "google") "user" else "mail", 22.dp, C.greenDk)
                        }
                        Column(Modifier.weight(1f)) {
                            T("Signed in with ${if (acct.provider == "google") "Google" else "email"}", 15, C.ink, FontWeight.Black)
                            T(acct.email, 12, C.sub, maxLines = 1)
                        }
                        Box(Modifier.background(C.bgSoft, RoundedCornerShape(50)).bouncy(a.signOut).padding(horizontal = 14.dp, vertical = 8.dp)) {
                            T("Sign out", 13, C.sub, FontWeight.ExtraBold)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("flame", fmtHours(max(s.meta.bestStreakH, h)), "best streak", Modifier.weight(1f), C.orange)
                StatTile("pack", s.forge.totalPacks.toString(), "packs opened", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("navCards", "$owned/${Cards.all.size}", "cards found", Modifier.weight(1f))
                StatTile("flameOff", s.meta.totalSlips.toString(), "total slips", Modifier.weight(1f))
            }

            // dressing room and shop
            SectionTitle("Moss's wardrobe")
            Card {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Moss(Voice.mood(s, now), 110.dp, hat = s.meta.hat, leaf = leafFor(s.forge.charge))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        for (hat in Actions.HATS) {
                            val have = hat.id in s.meta.hats
                            val on = s.meta.hat == hat.id
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(if (on) C.greenTint else C.bgSoft, RoundedCornerShape(14.dp))
                                    .bouncy({ a.hat(hat.id) })
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                T(hat.name, 14, C.ink, FontWeight.ExtraBold, Modifier.weight(1f))
                                when {
                                    on -> Glyph("check", 18.dp, C.greenDk, width = 3f)
                                    have -> T("Wear", 12, C.sub, FontWeight.ExtraBold)
                                    else -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        T("${hat.price}", 13, C.blueDk, FontWeight.Black)
                                        Icon("gem", 16.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SectionTitle("Shop")
            ShopRow("snow", "Streak Freeze", "Saves a streak of 1 hour or more from one slip.", Actions.FREEZE_PRICE, s.meta.streakFreezes, Actions.MAX_FREEZES, s.meta.gems, a.buyFreeze)
            ShopRow("shield", "Charge Guard", "Absorbs the charge penalty of one slip.", Actions.GUARD_PRICE, s.meta.guards, Actions.MAX_GUARDS, s.meta.gems, a.buyGuard)
            T("Packs can't be bought. You earn them by putting your phone down.", 12, C.faint)

            SectionTitle("Laptop")
            DeskCard(s, a.redeem)

            SectionTitle("Feel")
            Card(pad = 6.dp) {
                SwitchRow("Sound", "Follows your ringer. On silent, nothing plays.", s.meta.soundOn, a.setSound)
                Divider()
                SwitchRow("Vibration", "Taps, hits and card reveals you can feel.", s.meta.buzzOn, a.setBuzz)
                Divider()
                SwitchRow("Less motion", "No shaking or flashing, smaller bursts.", s.meta.calmOn, a.setCalm)
                Divider()
                SwitchRow(
                    "Moss steps in",
                    "When a scroll app opens, Moss asks if you meant to. Needs Android's \"display over other apps\" permission.",
                    s.meta.stepInOn && stepInOk, a.setStepIn,
                )
            }

            SectionTitle("Permissions")
            Card(pad = 6.dp) {
                PermRow("Usage Access", "Needed to see which app is open.", hasUsage, "Turn on", a.openUsage)
                Divider()
                PermRow("Notifications", "Slips, comebacks and the live status.", notificationsOk, "Allow", a.askNotifications)
                Divider()
                PermRow("Approximate location", "Only used to check your timezone.", hasLocation, "Allow", a.askLocation)
                Divider()
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        T("Keep Screenless awake", 15, C.ink, FontWeight.Bold)
                        T("Some phones close apps to save battery. Turn off battery limits for Screenless.", 12, C.sub)
                    }
                    Box(Modifier.background(C.bgSoft, RoundedCornerShape(50)).bouncy(a.openBattery).padding(horizontal = 14.dp, vertical = 8.dp)) {
                        T("Open", 13, C.ink, FontWeight.ExtraBold)
                    }
                }
                Divider()
                SwitchRow("Alerts", "Slips, comebacks and a heads-up before the Sleep Shield.", s.meta.notifyOn, a.setNotify)
            }

            if (BuildConfig.DEBUG) TestLab(a)

            T("Screenless 0.4 · Everything runs on your phone. Nothing about your screen time leaves it.", 12, C.faint, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
        }

        BottomSheet(pick, { pick = false }) {
            T("Pick your character", 20, C.ink, FontWeight.Black)
            Spacer(Modifier.height(4.dp))
            T("This is you. Moss is the one in charge of the sprout.", 13, C.sub)
            Spacer(Modifier.height(14.dp))
            for (row in (0 until ArtData.AVATARS.size).chunked(4)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (i in row) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
                            Avatar(i, 64.dp, Modifier.bouncy({ a.setAvatar(i); pick = false }), ring = if (i == s.meta.avatar) C.green else null)
                            T(ArtData.AVATAR_NAMES[i], 12, if (i == s.meta.avatar) C.greenDk else C.sub, FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            T(title, 15, C.ink, FontWeight.Bold)
            T(sub, 12, C.sub)
        }
        Toggle(on, onChange)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(C.line))
}

@Composable
private fun PermRow(title: String, sub: String, ok: Boolean, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            T(title, 15, C.ink, FontWeight.Bold)
            T(sub, 12, C.sub)
        }
        if (ok) {
            Box(Modifier.size(30.dp).background(C.greenTint, CircleShape), contentAlignment = Alignment.Center) { Glyph("check", 18.dp, C.greenDk, width = 3f) }
        } else {
            Box(Modifier.background(C.green, RoundedCornerShape(50)).bouncy(onClick).padding(horizontal = 14.dp, vertical = 8.dp)) {
                T(action, 13, Color.White, FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun ShopRow(icon: String, title: String, text: String, price: Int, have: Int, max: Int, gems: Int, onBuy: () -> Unit) {
    val full = have >= max
    val can = gems >= price && !full
    Card(pad = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, 46.dp)
            Column(Modifier.weight(1f)) {
                T("$title  ($have/$max)", 16, C.ink, FontWeight.Black)
                T(text, 12, C.sub)
            }
            Chunky(if (full) "FULL" else "$price", onBuy, color = C.blue, dark = C.blueDk, enabled = can, size = 14, icon = if (full) null else "gem", padV = 9.dp)
        }
    }
}

@Composable
private fun TestLab(a: YouActions) {
    Card(color = C.goldTint, border = C.gold, edge = C.goldDk) {
        T("Test Lab (debug build only)", 16, C.ink, FontWeight.Black)
        T("Skip the waiting while you try things out. This section is removed from release builds.", 12, C.sub)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chunky("+45", { a.lab("c45") }, Modifier.weight(1f), C.blue, C.blueDk, size = 12, padV = 10.dp)
            Chunky("+135", { a.lab("c135") }, Modifier.weight(1f), C.purple, C.purpleDk, size = 12, padV = 10.dp)
            Chunky("-60", { a.lab("cm60") }, Modifier.weight(1f), C.red, C.redDk, size = 12, padV = 10.dp)
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chunky("+100 gems", { a.lab("g100") }, Modifier.weight(1f), C.green, C.greenDk, size = 12, padV = 10.dp)
            Chunky("+500 shards", { a.lab("s500") }, Modifier.weight(1f), C.gold, C.goldDk, C.ink, size = 12, padV = 10.dp)
        }
        Spacer(Modifier.height(4.dp))
        Chunky("Bring Moss home from a 75-minute trip", { a.lab("find") }, Modifier.fillMaxWidth(), C.blue, C.blueDk, size = 12, padV = 10.dp)
    }
}
