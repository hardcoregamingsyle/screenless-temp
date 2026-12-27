package com.screenless.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Account

private const val STEP_WELCOME = 0
private const val STEP_HOW = 1
private const val STEP_BASELINE = 2
private const val STEP_PERMS = 3
private const val STEP_ACCOUNT = 4
private const val STEP_DONE = 5

/** Every rule of the game, as icon, name and what it means. */
private val ALL_RULES = listOf(
    Triple("trophy", "Every locked minute is a hit", "Eight bosses, one for each trick apps use to keep you looking. Beat one and a piece of the valley comes back."),
    Triple("lock", "Lock it, get charge", "Phone locked: +1 charge every minute. 45 charge makes a Basic pack, and every +30 upgrades it up to Mythic."),
    Triple("chest", "Moss goes exploring", "The longer it stays locked, the better the crate he drags home. Wood, silver, gold, crystal."),
    Triple("bolt", "On but calm is half speed", "Home screen, lock screen or an allowed app: +0.5 a minute. Staring at Screenless earns nothing."),
    Triple("shieldWarn", "Scrolling burns it", "A distracting app costs -2 a minute. Stay in one for 15 seconds and your charge and tiers wipe out."),
    Triple("moon", "Sleep Shield", "From 10 PM until your first pick-up after 4 AM, sleeping earns nothing and using your phone costs charge."),
    Triple("flame", "Hourly streaks", "Every hour without a slip grows your streak and your XP multiplier."),
)

@Composable
fun Onboarding(
    usageOk: Boolean,
    notifOk: Boolean,
    locOk: Boolean,
    onOpenUsage: () -> Unit,
    onAskNotif: () -> Unit,
    onAskLoc: () -> Unit,
    onAccount: (Account) -> Unit,
    onGuest: () -> Unit,
    onFinish: (baselineHours: Int) -> Unit,
    startStep: Int = STEP_WELCOME,
) {
    var step by remember { mutableIntStateOf(startStep) }
    var baseline by remember { mutableIntStateOf(4) }
    var allRules by remember { mutableStateOf(false) }
    BackHandler(enabled = allRules) { allRules = false }

    Box(Modifier.fillMaxSize().background(C.bg), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        ) {
            if (step == STEP_ACCOUNT) {
                AuthScreen(
                    onAccount = { onAccount(it); step = STEP_DONE },
                    onGuest = { onGuest(); step = STEP_DONE },
                    onBack = { step = STEP_PERMS },
                )
                return@Column
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0 && step < STEP_DONE) RoundGlyphButton("back", { step -= 1 })
                Bar((step + 1f) / (STEP_DONE + 1f), C.main, Modifier.weight(1f))
            }
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    (slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(160)))
                },
                label = "step",
            ) { st ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    when (st) {
                        STEP_WELCOME -> {
                            Moss(Mood.HYPE, 230.dp, wave = true)
                            Spacer(Modifier.height(16.dp))
                            T("Screenless", 34, C.main, FontWeight.Black)
                            Spacer(Modifier.height(8.dp))
                            T("I'm Moss. Lock your phone and I'll win the valley back.", 16, C.sub, align = TextAlign.Center)
                        }
                        STEP_HOW -> {
                            T("How it works", 28, C.ink, FontWeight.ExtraBold)
                            Spacer(Modifier.height(16.dp))
                            BigRow("lock", "Lock your phone", "Every locked minute hits a boss.")
                            BigRow("chest", "Moss brings loot home", "The longer the lock, the better the crate.")
                            BigRow("shieldWarn", "Scrolling burns it", "A distracting app costs you charge.")
                            Spacer(Modifier.height(16.dp))
                            Quiet("All the rules", { allRules = true }, color = C.mainInk)
                        }
                        STEP_BASELINE -> {
                            Moss(Mood.HAPPY, 130.dp)
                            Spacer(Modifier.height(16.dp))
                            T("How long are you on your phone?", 28, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            T("No judgement. It shows the time you win back.", 14, C.sub, align = TextAlign.Center)
                            Spacer(Modifier.height(24.dp))
                            for ((h, label) in listOf(2 to "1 to 2 hours a day", 4 to "3 to 4 hours a day", 6 to "5 to 6 hours a day", 8 to "7+ hours (ouch)")) {
                                Choice(label, baseline == h, { baseline = h }, Modifier.fillMaxWidth().padding(vertical = 4.dp).heightIn(min = 54.dp))
                            }
                        }
                        STEP_PERMS -> {
                            T("Let me see your screen time", 28, C.ink, FontWeight.ExtraBold, align = TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            T("Everything stays on your phone. Nothing is uploaded.", 14, C.sub, align = TextAlign.Center)
                            Spacer(Modifier.height(24.dp))
                            AskRow("navApps", "Usage Access", "Required. Shows which app is open and when the screen is on.", usageOk, null, onOpenUsage)
                            Rule()
                            AskRow("shieldWarn", "Notifications", "Recommended. Warns before a slip. Never buzzes to call you back.", notifOk, "Allow", onAskNotif)
                            Rule()
                            AskRow("moon", "Rough location", "Optional. Checks your timezone so the Sleep Shield can't be dodged.", locOk, "Allow", onAskLoc)
                        }
                        else -> {
                            Moss(Mood.HYPE, 210.dp, hat = "flower", wave = true)
                            Spacer(Modifier.height(16.dp))
                            T("First mission", 34, C.main, FontWeight.Black)
                            Spacer(Modifier.height(8.dp))
                            T("Lock your phone for 60 seconds and win your first card.", 16, C.ink, align = TextAlign.Center)
                            if (!usageOk) {
                                Spacer(Modifier.height(16.dp))
                                T("Usage Access is off, so nothing charges yet. Fix it on Home.", 14, C.redDk, FontWeight.Bold, align = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            // Without Usage Access the button asks for it, and going on without stays a quiet choice above.
            val asking = step == STEP_PERMS && !usageOk
            if (asking) Quiet("Continue anyway", { step += 1 }, Modifier.align(Alignment.CenterHorizontally))
            val label = when {
                step == STEP_WELCOME -> "Get started"
                step == STEP_DONE -> "Send Moss"
                asking -> "Allow usage access"
                else -> "Continue"
            }
            Solid(
                label,
                {
                    when {
                        step == STEP_DONE -> onFinish(baseline)
                        asking -> onOpenUsage()
                        else -> step += 1
                    }
                },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
        BottomSheet(allRules, { allRules = false }) {
            T("All the rules", 22, C.ink, FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                for ((i, r) in ALL_RULES.withIndex()) {
                    if (i > 0) Rule()
                    ListRow(r.second, note = r.third, icon = r.first)
                }
            }
        }
    }
}

/** One of the three things to know. */
@Composable
private fun BigRow(icon: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Badge(icon, 56.dp)
        Column(Modifier.weight(1f)) {
            T(title, 18, C.ink, FontWeight.ExtraBold)
            T(body, 14, C.sub)
        }
    }
}

/** A permission: what it is for, and a tick once it is given. [action] is null when the main button asks instead. */
@Composable
private fun AskRow(icon: String, title: String, body: String, ok: Boolean, action: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(44.dp).background(if (ok) C.main else C.bgSoft, CircleShape), contentAlignment = Alignment.Center) {
            if (ok) Glyph("check", 24.dp, Color.White, width = 3f) else Icon(icon, 28.dp)
        }
        Column(Modifier.weight(1f)) {
            T(title, 16, C.ink, FontWeight.ExtraBold)
            T(body, 14, C.sub)
        }
        if (!ok && action != null) Solid(action, onClick, tone = Tone.SOFT, size = 14, padV = 10.dp)
    }
}
