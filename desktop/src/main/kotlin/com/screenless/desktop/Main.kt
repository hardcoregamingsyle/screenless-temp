package com.screenless.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import com.screenless.app.ui.Feel
import com.screenless.app.ui.ScreenlessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.random.Random

/** One small file in the usual place for app data. */
private object Disk {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file: File by lazy {
        val home = System.getProperty("user.home")
        val os = System.getProperty("os.name").lowercase()
        val dir = when {
            "win" in os && "darwin" !in os -> File(System.getenv("APPDATA") ?: home, "Screenless")
            "mac" in os || "darwin" in os -> File(home, "Library/Application Support/Screenless")
            else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "screenless")
        }
        dir.mkdirs()
        File(dir, "laptop.json")
    }

    fun load(): DeskState = try {
        json.decodeFromString<DeskState>(file.readText())
    } catch (_: Exception) {
        DeskState()
    }.let { if (it.laptop == 0) it.copy(laptop = Random.nextInt(1, 32)) else it }

    fun save(s: DeskState) {
        try {
            val tmp = File(file.parentFile, "laptop.json.tmp")
            tmp.writeText(json.encodeToString(s))
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        } catch (_: Exception) {
        }
    }
}

/** The sprout from Moss's head, for the tray and the window icon. */
private object Sprout : Painter() {
    override val intrinsicSize = Size(64f, 64f)
    override fun DrawScope.onDraw() {
        scale(size.width / 64f, Offset.Zero) {
            drawCircle(Color(0xFF58CC02), 31f, Offset(32f, 32f))
            drawOval(Color.White, Offset(9f, 15f), Size(25f, 17f))
            drawOval(Color.White, Offset(30f, 10f), Size(25f, 17f))
            drawRect(Color.White, Offset(29.5f, 24f), Size(5f, 26f))
        }
    }
}

fun main() = application {
    val watch = remember { Watch.forThisComputer() }
    var s by remember { mutableStateOf(Desk.roll(Disk.load(), LocalDate.now().toEpochDay())) }
    var open by remember { mutableStateOf(true) }
    var ended by remember { mutableStateOf<Step?>(null) }
    var popup by remember { mutableStateOf<String?>(null) }
    val tray = rememberTrayState()
    val win = rememberWindowState(size = DpSize(430.dp, 790.dp), position = WindowPosition(Alignment.Center))

    remember { DeskFeel().also { Feel.driver = it } }
    Feel.soundOn = s.sound
    LaunchedEffect(s.calm) { Feel.calm = s.calm }

    fun change(f: (DeskState) -> DeskState) {
        s = f(s)
        Disk.save(s)
    }

    fun over(st: Step) {
        s = st.state
        Disk.save(s)
        popup = null
        ended = st
        open = true
        win.isMinimized = false
        tray.sendNotification(
            if (st.ended == Ended.FINISHED) Notification("Block finished", "${st.keptMin} minutes. Moss has hits to land.")
            else Notification("Block over", "${st.keptMin} minutes kept."),
        )
    }

    LaunchedEffect(Unit) {
        var last = System.nanoTime()
        var saved = last
        while (true) {
            delay(if (s.block != null) 1_000 else 2_000)
            val seen = withContext(Dispatchers.IO) { watch.look() }
            val now = System.nanoTime()
            val before = s.block
            val st = Desk.tick(s, (now - last) / 1e9, seen, LocalDate.now().toEpochDay())
            last = now
            if (st.ended != Ended.NONE) {
                over(st)
                continue
            }
            s = st.state
            val bad = seen.distraction?.takeIf { Desk.counts(s, it) }
            // The popup covers the distraction, so what is in front now may be the popup itself.
            if (before != null && bad != null && popup == null) {
                popup = bad
                Feel.play("moss")
            }
            if (now - saved > 30_000_000_000L) {
                saved = now
                Disk.save(s)
            }
        }
    }

    if (isTraySupported) {
        Tray(
            icon = Sprout, state = tray,
            tooltip = s.block?.let { "Screenless: ${ceil(it.goalMin - it.doneSec / 60).toInt()} min left" } ?: "Screenless",
            onAction = { open = true; win.isMinimized = false },
            menu = {
                Item("Open", onClick = { open = true; win.isMinimized = false })
                Item("Quit", onClick = { Disk.save(s); exitApplication() })
            },
        )
    }

    if (open) {
        Window(
            // With a tray to live in, closing the window only hides it. Without one, it quits.
            onCloseRequest = {
                Disk.save(s)
                if (isTraySupported) open = false else exitApplication()
            },
            state = win, title = "Screenless", icon = Sprout,
        ) {
            ScreenlessTheme {
                DeskScreen(
                    s, ended, watch.seesSites,
                    onPick = { m -> change { it.copy(pick = m) } },
                    onStart = {
                        change { Desk.start(it) }
                        ended = null
                    },
                    onHide = { if (isTraySupported) open = false else win.isMinimized = true },
                    onStop = { over(Desk.stop(s)) },
                    onDone = { ended = null },
                    onFlip = { id -> change { Desk.flip(it, id) } },
                    onSound = { change { it.copy(sound = !it.sound) } },
                    onCalm = { change { it.copy(calm = !it.calm) } },
                )
            }
        }
    }

    val p = popup
    if (p != null) {
        Window(
            onCloseRequest = { popup = null },
            state = rememberWindowState(placement = WindowPlacement.Floating, size = DpSize(470.dp, 430.dp), position = WindowPosition(Alignment.Center)),
            title = "Screenless", icon = Sprout, undecorated = true, resizable = false, alwaysOnTop = true,
        ) {
            ScreenlessTheme {
                StepOut(
                    Distractions.name(p),
                    onBack = {
                        watch.putAway()
                        popup = null
                    },
                    onStay = {
                        // Chosen on purpose, so the block ends now instead of ticking down behind their back.
                        over(Desk.stop(s))
                    },
                )
            }
        }
    }
}
