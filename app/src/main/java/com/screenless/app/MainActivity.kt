package com.screenless.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.screenless.app.data.Rarity
import com.screenless.app.data.Store
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Loot
import com.screenless.app.engine.PackResult
import com.screenless.app.engine.QuestDef
import com.screenless.app.engine.Rules
import com.screenless.app.track.AutoScan
import com.screenless.app.track.Locator
import com.screenless.app.track.ServiceStarter
import com.screenless.app.track.Sync
import com.screenless.app.track.UsageReader
import com.screenless.app.track.Workers
import com.screenless.app.ui.AppsScreen
import com.screenless.app.ui.AuthScreen
import com.screenless.app.ui.Avatar
import com.screenless.app.ui.C
import com.screenless.app.ui.CollectionScreen
import com.screenless.app.ui.DemoSeed
import com.screenless.app.ui.Haptics
import com.screenless.app.ui.HomeScreen
import com.screenless.app.ui.Icon
import com.screenless.app.ui.JournalScreen
import com.screenless.app.ui.LeagueScreen
import com.screenless.app.ui.Onboarding
import com.screenless.app.ui.PackOpening
import com.screenless.app.ui.ScreenlessTheme
import com.screenless.app.ui.T
import com.screenless.app.ui.ToastBanner
import com.screenless.app.ui.WelcomeBack
import com.screenless.app.ui.YouActions
import com.screenless.app.ui.YouScreen
import com.screenless.app.ui.bouncy

/** Debug builds only: `--es shot home|cards|apps|league|you|pack|back|journal|onboard|auth` shows a demo state for screenshots. */
private fun shotName(a: ComponentActivity): String? =
    if (BuildConfig.DEBUG) a.intent?.getStringExtra("shot") else null

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        Store.init(this)
        val shot = shotName(this)
        if (shot != null) {
            val now = System.currentTimeMillis()
            val charge = when (shot) { "pack" -> 112.0; "debt" -> -40.0; "night" -> 18.0; else -> 82.0 }
            Store.update {
                DemoSeed.state(now, onboarded = shot != "onboard" && shot != "auth", charge = charge, shield = shot == "night", finds = shot == "back")
            }
        }
        setContent { ScreenlessTheme { Root(shot) } }
    }

    override fun onResume() {
        super.onResume()
        val app = applicationContext
        if (shotName(this) != null) return // demo screenshots: keep the seeded numbers
        if (Store.state.value.meta.onboarded) {
            ServiceStarter.start(app)
            Workers.ensure(app)
        }
        Thread {
            try {
                Locator.refresh(app)
                Sync.run(app, "resume")
            } catch (_: Exception) {
            }
        }.start()
    }

    override fun onPause() {
        super.onPause()
        Store.flush()
    }
}

private fun notificationsGranted(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun openUsageSettings(ctx: Context) {
    val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + ctx.packageName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(withPkg)
    } catch (_: Exception) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        }
    }
}

private fun openBatterySettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
    }
}

@Composable
private fun Root(shot: String?) {
    val ctx = LocalContext.current
    val s by Store.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(DemoSeed.SHOTS[shot] ?: 0) }
    var pack by remember { mutableStateOf<PackResult?>(null) }
    var authOpen by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<Loot>?>(null) }
    var journalOpen by remember { mutableStateOf(shot == "journal") }
    var usageOk by remember { mutableStateOf(UsageReader.hasPermission(ctx)) }
    var notifOk by remember { mutableStateOf(notificationsGranted(ctx)) }
    var locOk by remember { mutableStateOf(Locator.hasPermission(ctx)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        usageOk = UsageReader.hasPermission(ctx)
        notifOk = notificationsGranted(ctx)
        locOk = Locator.hasPermission(ctx)
    }

    // Every installed app gets checked on its own. Nothing for the player to start.
    LaunchedEffect(s.meta.onboarded) {
        if (s.meta.onboarded) AutoScan.run(ctx, false)
    }

    // Whatever Moss brought home is opened as soon as you look.
    LaunchedEffect(s.adv.pending.size, pack == null, found == null) {
        if (s.meta.onboarded && pack == null && found == null && s.adv.pending.isNotEmpty()) {
            var res: List<Loot>? = null
            Store.tryUpdate { cur ->
                val r = Actions.collectFinds(cur)
                if (r != null) res = r.second
                r?.first
            }
            found = res
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        locOk = ok
        if (ok) Thread { Locator.refresh(ctx) }.start()
    }
    val askNotif = {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else openBatterySettings(ctx)
    }
    val askLoc = { locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }

    val onRip = {
        var res: PackResult? = null
        Store.tryUpdate { cur ->
            val r = Actions.claimPack(cur)
            if (r != null) res = r.second
            r?.first
        }
        val r = res
        if (r != null) pack = r
    }

    // A screenshot of the pack ceremony starts with the pack already open.
    LaunchedEffect(shot) {
        if (shot == "pack") onRip()
    }

    if (!s.meta.onboarded) {
        Onboarding(
            usageOk = usageOk,
            notifOk = notifOk,
            locOk = locOk,
            onOpenUsage = { openUsageSettings(ctx) },
            onAskNotif = askNotif,
            onAskLoc = askLoc,
            onAccount = { a -> Store.update { Actions.signIn(it, a) } },
            onGuest = { Store.update { Actions.continueAsGuest(it) } },
            onFinish = { baseline ->
                Store.update { Actions.completeOnboarding(it, baseline) }
                ServiceStarter.start(ctx)
                Workers.ensure(ctx)
                Thread { Sync.run(ctx, "onboarded") }.start()
            },
            startStep = if (shot == "auth") 4 else 0,
        )
        return
    }

    val youActions = YouActions(
        buyFreeze = { if (Store.tryUpdate { Actions.buyFreeze(it) }) Haptics.success(ctx) else Haptics.error(ctx) },
        buyGuard = { if (Store.tryUpdate { Actions.buyGuard(it) }) Haptics.success(ctx) else Haptics.error(ctx) },
        hat = { id -> if (Store.tryUpdate { Actions.buyOrEquipHat(it, id) }) Haptics.click(ctx) else Haptics.error(ctx) },
        setAvatar = { i -> Store.update { Actions.setAvatar(it, i) } },
        setNotify = { on -> Store.update { Actions.setNotify(it, on) } },
        openAuth = { authOpen = true },
        signOut = { Store.update { Actions.signOut(it) } },
        openUsage = { openUsageSettings(ctx) },
        askNotifications = askNotif,
        askLocation = askLoc,
        openBattery = { openBatterySettings(ctx) },
        lab = { key ->
            Store.update {
                when (key) {
                    "c45" -> Actions.labAddCharge(it, 45.0)
                    "c135" -> Actions.labAddCharge(it, 135.0)
                    "cm60" -> Actions.labAddCharge(it, -60.0)
                    "g100" -> Actions.labAddGems(it, 100)
                    "s500" -> Actions.labAddShards(it, 500)
                    "find" -> Actions.labAddFind(it)
                    else -> it
                }
            }
        },
    )

    BackHandler(enabled = authOpen) { authOpen = false }
    BackHandler(enabled = journalOpen) { journalOpen = false }
    BackHandler(enabled = found != null) { found = null }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> HomeScreen(
                        s = s,
                        hasUsage = usageOk,
                        onRip = onRip,
                        onOpenUsage = { openUsageSettings(ctx) },
                        onOpenProfile = { tab = 4 },
                        onClaimQuest = { q: QuestDef ->
                            Store.update { Actions.claimQuest(it, q) }
                            Haptics.success(ctx)
                        },
                        onClaimChest = {
                            Store.update { Actions.claimChest(it) }
                            Haptics.success(ctx)
                        },
                        onOpenJournal = { journalOpen = true },
                        onSetGoal = { m -> Store.update { Actions.setGoal(it, m) } },
                        onSetPlan = { p -> Store.update { Actions.setPlan(it, p) } },
                    )
                    1 -> CollectionScreen(s) { id ->
                        if (Store.tryUpdate { Actions.craft(it, id) }) Haptics.reveal(ctx, Rarity.EPIC) else Haptics.error(ctx)
                    }
                    2 -> AppsScreen(
                        s = s,
                        onAllow = { pkg -> Store.update { Actions.allow(it, pkg) } },
                        onBlock = { pkg -> Store.update { Actions.block(it, pkg) } },
                        onClear = { pkg -> Store.update { Actions.clearPin(it, pkg) } },
                    )
                    3 -> LeagueScreen(s)
                    else -> YouScreen(s, usageOk, locOk, notifOk, youActions)
                }
                Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) {
                    ToastBanner(
                        // Held back while something covers it, so it isn't used up unseen.
                        message = if (found == null && !journalOpen) s.toasts.firstOrNull() else null,
                        onDone = { Store.update(false) { it.copy(toasts = it.toasts.drop(1)) } },
                    )
                }
            }
            BottomNav(tab, s.meta.avatar, ready = Rules.tierOf(s.forge.charge) >= 0) { tab = it }
        }
        if (authOpen) {
            Box(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding()) {
                AuthScreen(
                    onAccount = { a ->
                        Store.update { Actions.signIn(it, a) }
                        authOpen = false
                    },
                    onGuest = null,
                    onBack = { authOpen = false },
                )
            }
        }
        if (journalOpen) JournalScreen(s) { journalOpen = false }
        val f = found
        if (f != null) {
            WelcomeBack(
                s, f,
                onStay = { found = null },
                onPutDown = {
                    found = null
                    (ctx as? Activity)?.moveTaskToBack(true)
                },
            )
        }
        val p = pack
        if (p != null) PackOpening(p) { pack = null }
    }
}

private val NAV = listOf(
    Triple("Home", "navHome", 0),
    Triple("Cards", "navCards", 1),
    Triple("Apps", "shield", 2),
    Triple("League", "trophy", 3),
    Triple("You", "", 4),
)

@Composable
private fun BottomNav(selected: Int, avatar: Int, ready: Boolean, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.bg)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(C.line))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            for ((label, icon, i) in NAV) {
                val on = i == selected
                val bg by animateColorAsState(if (on) C.greenTint else C.bg, label = "navbg")
                val lift by animateFloatAsState(if (on) -3f else 0f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "lift")
                Box(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 3.dp)
                        .background(bg, RoundedCornerShape(16.dp))
                        .bouncy({ onSelect(i) }, pressedScale = 0.92f)
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.graphicsLayer { translationY = lift * density }) {
                            if (icon.isEmpty()) {
                                Avatar(avatar, 30.dp, ring = if (on) C.green else null)
                            } else {
                                Icon(icon, 30.dp, grey = !on, alpha = if (on) 1f else 0.7f)
                            }
                            if (i == 0 && ready) {
                                Box(Modifier.align(Alignment.TopEnd).size(11.dp).background(C.red, CircleShape))
                            }
                        }
                        T(label, 11, if (on) C.greenDk else C.faint, FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Suppress("unused")
private val keepOffset = Offset.Zero
