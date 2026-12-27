package com.screenless.app

import com.screenless.app.ui.MossHead
import com.screenless.app.ui.Icon
import com.screenless.app.ui.Avatar
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.screenless.app.data.Rarity
import com.screenless.app.data.Store
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Engine
import com.screenless.app.engine.PackResult
import com.screenless.app.engine.QuestDef
import com.screenless.app.engine.Nest
import com.screenless.app.engine.Rules
import com.screenless.app.engine.Zones
import com.screenless.app.track.AutoScan
import com.screenless.app.track.Locator
import com.screenless.app.track.ServiceStarter
import com.screenless.app.track.Sync
import com.screenless.app.track.UsageReader
import com.screenless.app.track.Workers
import com.screenless.app.ui.Glyph
import com.screenless.app.ui.AndroidFeel
import com.screenless.app.ui.AppsScreen
import com.screenless.app.ui.AuthScreen
import com.screenless.app.ui.Buzz
import com.screenless.app.ui.C
import com.screenless.app.ui.Corner
import com.screenless.app.ui.CollectionScreen
import com.screenless.app.ui.DemoSeed
import com.screenless.app.ui.Feel
import com.screenless.app.ui.HomePart
import com.screenless.app.ui.HomecomingScreen
import com.screenless.app.ui.HomeScreen
import com.screenless.app.ui.JournalScreen
import com.screenless.app.ui.LaunchScreen
import com.screenless.app.ui.LeagueScreen
import com.screenless.app.ui.Onboarding
import com.screenless.app.ui.PackOpening
import com.screenless.app.ui.PetsScreen
import com.screenless.app.ui.ScreenlessTheme
import com.screenless.app.ui.StepInActivity
import com.screenless.app.ui.SheetShade
import com.screenless.app.ui.T
import com.screenless.app.ui.ToastBanner
import com.screenless.app.ui.YouActions
import com.screenless.app.ui.YouScreen
import com.screenless.app.ui.bouncy
import com.screenless.app.ui.rarityFeel
import java.time.LocalTime

/** Debug builds only: `--es shot <name>` shows a demo state for screenshots. Names are in scripts/shots.sh. */
private fun shotName(a: ComponentActivity): String? =
    if (BuildConfig.DEBUG) a.intent?.getStringExtra("shot") else null

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        holdUpright(resources.configuration)
        Store.init(this)
        AndroidFeel.init(this)
        val shot = shotName(this)
        if (shot != null) {
            val now = System.currentTimeMillis()
            val charge = when (shot) { "pack" -> 112.0; "debt" -> -40.0; "night" -> 18.0; else -> 82.0 }
            Store.update {
                DemoSeed.state(now, onboarded = shot != "onboard" && shot != "auth", charge = charge, shield = shot == "night", finds = shot in listOf("back", "raid", "ko", "crate", "grow"), egg = if (shot == "hatch") 120.0 else 58.0, hurt = if (shot == "ko") 1110 else 420, brandNew = shot == "mission")
            }
        }
        setContent { ScreenlessTheme { Root(shot) } }
    }

    /** A folding phone changes size without starting over, so this is asked again every time. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        holdUpright(newConfig)
    }

    /** Phones stay upright. Tablets and unfolded phones turn freely and get a two-column layout. */
    private fun holdUpright(c: Configuration) {
        val want = if (c.smallestScreenWidthDp < 600) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (requestedOrientation != want) requestedOrientation = want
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
    var found by remember { mutableStateOf<Actions.Homecoming?>(null) }
    // The last homecoming page has been reached, so there is nothing left on it that has not been seen.
    var atEnd by remember { mutableStateOf(false) }
    var toastNo by remember { mutableIntStateOf(0) }
    var launching by remember { mutableStateOf(shot == "launch") }
    var looking by remember { mutableStateOf(false) }
    var overlayOk by remember { mutableStateOf(StepInActivity.allowed(ctx)) }
    var journalOpen by remember { mutableStateOf(shot == "journal") }
    var petsOpen by remember { mutableStateOf(shot == "pets") }
    var usageOk by remember { mutableStateOf(UsageReader.hasPermission(ctx)) }
    var notifOk by remember { mutableStateOf(notificationsGranted(ctx)) }
    var locOk by remember { mutableStateOf(Locator.hasPermission(ctx)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        usageOk = UsageReader.hasPermission(ctx)
        notifOk = notificationsGranted(ctx)
        locOk = Locator.hasPermission(ctx)
        overlayOk = StepInActivity.allowed(ctx)
        looking = true
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { looking = false }
    // The phone was locked, or Moss's owner went elsewhere: either way the send-off screen is done.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        launching = false
        // Locked while reading "Moss is back": that page is done, and the next unlock gets its own.
        if (atEnd && ctx.getSystemService(PowerManager::class.java)?.isInteractive == false) found = null
    }
    LaunchedEffect(launching) { if (!launching) dim(ctx, false) }
    // The clock and battery turn white over the dark scenes.
    val dark = launching || pack != null || (found != null && !atEnd)
    // Home's sky runs up under them on a phone, so they also turn white over a night sky there.
    var darkSky by remember { mutableStateOf(false) }
    val covering = journalOpen || petsOpen || authOpen || found != null
    val whiteClock = dark || (darkSky && tab == 0 && !covering)
    DisposableEffect(whiteClock, dark) {
        (ctx as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, w.decorView).apply {
                isAppearanceLightStatusBars = !whiteClock
                isAppearanceLightNavigationBars = !dark
            }
        }
        onDispose {}
    }
    LaunchedEffect(s.meta.soundOn, s.meta.buzzOn, s.meta.calmOn) { AndroidFeel.apply(s) }

    // Every installed app gets checked on its own. Nothing for the player to start.
    LaunchedEffect(s.meta.onboarded) {
        if (s.meta.onboarded) AutoScan.run(ctx, false)
    }

    // The fight and whatever Moss brought home start as soon as you look, never behind a lock screen.
    LaunchedEffect(s.adv.pending.size, s.raid.queued, Actions.waiting(s), pack == null, found == null, launching, looking, authOpen) {
        if (s.meta.onboarded && looking && pack == null && found == null && !launching && !authOpen) {
            var res: Actions.Homecoming? = null
            Store.tryUpdate { cur ->
                val r = Actions.comeHome(cur)
                if (r != null) res = r.second
                r?.first
            }
            if (res != null) {
                atEnd = false // before the page opens, so it starts from the fight
                found = res
            }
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

    fun send() {
        AndroidFeel.armedUntil = 0L
        launching = true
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
                if (usageOk) send()
            },
            startStep = if (shot == "auth") 4 else 0,
        )
        return
    }

    val youActions = YouActions(
        buyFreeze = { if (Store.tryUpdate { Actions.buyFreeze(it) }) Feel.win() else Feel.nope() },
        buyGuard = { if (Store.tryUpdate { Actions.buyGuard(it) }) Feel.win() else Feel.nope() },
        hat = { id -> if (Store.tryUpdate { Actions.buyOrEquipHat(it, id) }) Feel.play("moss") else Feel.nope() },
        setAvatar = { i -> Store.update { Actions.setAvatar(it, i) } },
        setNotify = { on -> Store.update { Actions.setNotify(it, on) } },
        setSound = { on -> Store.update { Actions.setSound(it, on) } },
        setBuzz = { on -> Store.update { Actions.setBuzz(it, on) } },
        setCalm = { on -> Store.update { Actions.setCalm(it, on) } },
        setStepIn = { on ->
            Store.update { Actions.setStepIn(it, on) }
            if (on && !overlayOk) openOverlaySettings(ctx)
        },
        redeem = { code ->
            var out = Actions.DeskResult(null, "")
            Store.tryUpdate { cur ->
                out = Actions.redeemDesk(cur, code, Engine.dayId(System.currentTimeMillis(), Zones.resolve(cur.meta.lon)))
                out.state
            }
            out
        },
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
    BackHandler(enabled = petsOpen) { petsOpen = false }
    BackHandler(enabled = found != null) { found = null }
    BackHandler(enabled = launching) {
        AndroidFeel.armedUntil = 0L
        launching = false
    }

    // Wide enough for a side rail and two columns: tablets, unfolded phones, big windows.
    val wide = LocalConfiguration.current.screenWidthDp >= 700
    // Home's two columns need the width to spare; an upright tablet reads better as one.
    val across = wide && LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp

    Box(Modifier.fillMaxSize().background(C.bg)) {
        val screen: @Composable (Modifier) -> Unit = { m ->
            Box(m, contentAlignment = Alignment.TopCenter) {
                // Home uses the whole width. Everything else reads better as one centred column.
                Box(if (wide && (tab != 0 || !across)) Modifier.widthIn(max = 680.dp) else Modifier) { when (tab) {
                    0 -> HomeScreen(
                        s = s,
                        hasUsage = usageOk,
                        wide = across,
                        onCall = { m2 -> Store.update { Actions.call(it, m2) } },
                        onLaunch = { send() },
                        onRip = onRip,
                        onOpenUsage = { openUsageSettings(ctx) },
                        onOpenProfile = { tab = 4 },
                        onClaimQuest = { q: QuestDef ->
                            Store.update { Actions.claimQuest(it, q) }
                            Feel.play("gem")
                            Feel.buzz(Buzz.RARE)
                        },
                        onClaimChest = {
                            Store.update { Actions.claimChest(it) }
                            Feel.play("burst")
                            Feel.win()
                        },
                        onOpenJournal = { journalOpen = true },
                        onSetGoal = { m -> Store.update { Actions.setGoal(it, m) } },
                        onSetPlan = { p -> Store.update { Actions.setPlan(it, p) } },
                        onOpenPets = { petsOpen = true },
                        underStatus = !wide,
                        onSky = { darkSky = it },
                    )
                    1 -> CollectionScreen(s) { id ->
                        if (Store.tryUpdate { Actions.craft(it, id) }) rarityFeel(Rarity.EPIC.ordinal) else Feel.nope()
                    }
                    2 -> AppsScreen(
                        s = s,
                        onAllow = { pkg -> Store.update { Actions.allow(it, pkg) } },
                        onBlock = { pkg -> Store.update { Actions.block(it, pkg) } },
                        onClear = { pkg -> Store.update { Actions.clearPin(it, pkg) } },
                    )
                    3 -> LeagueScreen(
                        s,
                        onAddFriend = { text -> Store.tryUpdate { Actions.addFriend(it, text) } },
                        onRemoveFriend = { name -> Store.update { Actions.removeFriend(it, name) } },
                        onNick = { name -> Store.tryUpdate { Actions.setNick(it, name) } },
                    )
                    else -> YouScreen(s, usageOk, locOk, notifOk, overlayOk, youActions)
                } }
                Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp)) {
                    // Numbered, so the same words twice in a row are still two messages.
                    key(toastNo) {
                        ToastBanner(
                            // Held back while something covers it, so it isn't used up unseen.
                            message = if (found == null && !journalOpen && !petsOpen && !launching && pack == null) s.toasts.firstOrNull() else null,
                            onDone = {
                                toastNo++
                                Store.update(false) { it.copy(toasts = it.toasts.drop(1)) }
                            },
                        )
                    }
                }
            }
        }
        val onTab: (Int) -> Unit = {
            if (it != tab) Feel.play("swish", rate = 1.1f + it * 0.08f, volume = 0.25f)
            tab = it
        }
        val ready = Rules.tierOf(s.forge.charge) >= 0
        if (wide) {
            Row(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Box {
                    SideNav(tab, ready, s.meta.avatar, onTab)
                    SheetShade(Modifier.matchParentSize())
                }
                screen(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            // Home's picture goes to the very top of the phone. Every other tab keeps clear of the clock.
            Column(Modifier.fillMaxSize().then(if (tab == 0) Modifier else Modifier.statusBarsPadding()).navigationBarsPadding()) {
                screen(Modifier.weight(1f).fillMaxWidth())
                Box {
                    BottomNav(tab, ready, s.meta.avatar, onTab)
                    SheetShade(Modifier.matchParentSize())
                }
            }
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
        if (petsOpen) PetsScreen(s, { id -> Store.update { Nest.toggle(it, id) } }) { petsOpen = false }
        val f = found
        if (f != null) {
            HomecomingScreen(
                s, f, hourNow(),
                onStay = { found = null },
                onSendOut = {
                    // If more came in while this was open, that plays first instead of being put off again.
                    val more = Actions.waiting(s)
                    found = null
                    if (!more) send()
                },
                onEnd = { atEnd = true },
                start = when (shot) { "crate" -> HomePart.CRATE; "back" -> HomePart.BAG; "grow" -> HomePart.GROW; else -> HomePart.FIGHT },
            )
        }
        if (launching) {
            val night = s.track.shield && s.adv.totalTrips > 0
            LaunchScreen(
                hourNow(),
                if (night) "Good night" else "Now press the power button",
                when {
                    night && Rules.dreamPossible(s) -> "Leave the phone till morning. Moss will bring back a dream."
                    night -> "Sleep well. Moss is back at work after your first pick-up past 4 AM."
                    s.adv.totalTrips == 0 -> "Count to sixty. Moss will do the rest."
                    s.adv.callMin > 0 && Rules.callFits(s.adv.callMin, hourNow()) -> "See you in ${s.adv.callMin} minutes."
                    else -> "Moss fights as long as it stays off."
                },
                s.meta.hat,
                onArmed = {
                    AndroidFeel.armedUntil = System.currentTimeMillis() + 90_000L
                    dim(ctx, true)
                },
                onCancel = {
                    AndroidFeel.armedUntil = 0L
                    launching = false
                },
                stars = s.day.trips,
                inset = Modifier.navigationBarsPadding(),
            )
        }
        val p = pack
        if (p != null) PackOpening(p) { pack = null }
    }
}

private val NAV = listOf(
    Triple("Home", "navHome", 0),
    Triple("Cards", "navCards", 1),
    Triple("Apps", "navApps", 2),
    Triple("League", "navLeague", 3),
    Triple("You", "navYou", 4),
)

private fun hourNow(): Float = LocalTime.now().let { it.hour + it.minute / 60f }

/** Turns the window down while Moss waits, so the screen itself says there is nothing to see. */
private fun dim(ctx: Context, on: Boolean) {
    val w = (ctx as? Activity)?.window ?: return
    w.attributes = w.attributes.also {
        it.screenBrightness = if (on) 0.04f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    }
}

private fun openOverlaySettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
    }
}

@Composable
private fun NavItem(label: String, icon: String, i: Int, on: Boolean, ready: Boolean, avatar: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    val ink by animateColorAsState(if (on) C.mainInk else C.sub, label = "navink")
    val pop by animateFloatAsState(if (on) 1.08f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "pop")
    val shape = RoundedCornerShape(Corner.tile)
    Box(modifier.bouncy({ onSelect(i) }, pressedScale = 0.92f).padding(vertical = 2.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                Modifier.size(52.dp, 36.dp)
                    .then(if (on) Modifier.background(C.mainTint, shape).border(BorderStroke(2.dp, C.mainLine), shape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(30.dp).graphicsLayer { scaleX = pop; scaleY = pop }, contentAlignment = Alignment.Center) {
                    when (i) {
                        0 -> MossHead(30.dp)
                        4 -> Avatar(avatar, 28.dp)
                        else -> Icon(icon, 28.dp)
                    }
                    if (i == 0 && ready) Box(Modifier.align(Alignment.TopEnd).size(9.dp).background(C.red, CircleShape))
                }
            }
            T(label, 12, ink, if (on) FontWeight.Black else FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

/** The same five tabs down the side, for wide screens. */
@Composable
private fun SideNav(selected: Int, ready: Boolean, avatar: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxHeight().background(C.bg)) {
        Column(
            Modifier.fillMaxHeight().width(92.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for ((label, icon, i) in NAV) NavItem(label, icon, i, i == selected, ready, avatar, Modifier.fillMaxWidth(), onSelect)
        }
        Box(Modifier.fillMaxHeight().width(2.dp).background(C.line))
    }
}

@Composable
private fun BottomNav(selected: Int, ready: Boolean, avatar: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.bg)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(C.line))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            for ((label, icon, i) in NAV) NavItem(label, icon, i, i == selected, ready, avatar, Modifier.weight(1f), onSelect)
        }
    }
}
