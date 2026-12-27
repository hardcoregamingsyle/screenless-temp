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
import com.screenless.app.ui.C
import com.screenless.app.ui.Feel
import com.screenless.app.ui.Face
import com.screenless.app.ui.ScreenlessTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.awt.GraphicsEnvironment
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.random.Random

/** One small file in the usual place for app data. */
private object Disk {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val dir: File by lazy {
        val home = System.getProperty("user.home")
        val os = System.getProperty("os.name").lowercase()
        when {
            "win" in os && "darwin" !in os -> File(System.getenv("APPDATA") ?: home, "Screenless")
            "mac" in os || "darwin" in os -> File(home, "Library/Application Support/Screenless")
            else -> File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", "screenless")
        }.apply { mkdirs() }
    }
    private val file get() = File(dir, "laptop.json")
    private val tmp get() = File(dir, "laptop.json.tmp")
    private val knock get() = File(dir, "laptop.show")

    /** Held for as long as the app runs. */
    private var lock: FileLock? = null

    /** True for the first copy of the app. Two copies would overwrite each other's minutes. */
    fun claim(): Boolean = try {
        lock = RandomAccessFile(File(dir, "laptop.lock"), "rw").channel.tryLock()
        if (lock != null) knock.delete()
        lock != null
    } catch (_: Exception) {
        // A folder that cannot be locked should not keep anyone out.
        true
    }

    /** Asks the copy that is already running to show itself. */
    fun knock() {
        try {
            knock.writeText("")
        } catch (_: Exception) {
        }
    }

    fun knocked(): Boolean = knock.exists() && knock.delete()

    private fun read(f: File): DeskState? = try {
        json.decodeFromString<DeskState>(f.readText())
    } catch (_: Exception) {
        null
    }

    fun load(): DeskState = (read(file) ?: read(tmp) ?: DeskState())
        .let { if (it.laptop == 0) it.copy(laptop = Random.nextInt(1, 32)) else it }

    /** The old file stays whole until the new one is safely on the disk. */
    fun save(s: DeskState) {
        try {
            FileOutputStream(tmp).use {
                it.write(json.encodeToString(s).toByteArray())
                it.fd.sync()
            }
            try {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (_: Exception) {
        }
    }
}

/** The sprout from Moss's head, for the tray and the window icon. */
private object Sprout : Painter() {
    override val intrinsicSize = Size(64f, 64f)
    override fun DrawScope.onDraw() {
        scale(size.width / 64f, Offset.Zero) {
            drawCircle(C.main, 31f, Offset(32f, 32f))
            drawOval(Color.White, Offset(9f, 15f), Size(25f, 17f))
            drawOval(Color.White, Offset(30f, 10f), Size(25f, 17f))
            drawRect(Color.White, Offset(29.5f, 24f), Size(5f, 26f))
        }
    }
}

/** As tall as the design wants, or as tall as the screen allows. */
private fun roomFor(height: Int): Int = try {
    minOf(height, GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds.height)
} catch (_: Exception) {
    height
}

fun main() {
    Face.family = Nunito
    if (Disk.claim()) desk() else Disk.knock()
}

private fun desk() = application {
    val watch = remember { Watch.forThisComputer() }
    var s by remember { mutableStateOf(Desk.roll(Disk.load(), LocalDate.now().toEpochDay())) }
    var open by remember { mutableStateOf(true) }
    var ended by remember { mutableStateOf<Step?>(null) }
    var popup by remember { mutableStateOf<String?>(null) }
    // After "take me back" there is a moment to actually get out before Moss asks again.
    var hush by remember { mutableStateOf(System.nanoTime()) }
    var front by remember { mutableStateOf(0) }
    val tray = rememberTrayState()
    val win = rememberWindowState(size = DpSize(430.dp, roomFor(790).dp), position = WindowPosition(Alignment.Center))

    remember { DeskFeel().also { Feel.driver = it } }
    Feel.soundOn = s.sound
    LaunchedEffect(s.calm) { Feel.calm = s.calm }

    fun change(f: (DeskState) -> DeskState) {
        s = f(s)
        Disk.save(s)
    }

    fun show() {
        open = true
        win.isMinimized = false
        front++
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
            val seen = Desk.behind(withContext(Dispatchers.IO) { watch.look() }, popup)
            val now = System.nanoTime()
            if (withContext(Dispatchers.IO) { Disk.knocked() }) show()
            val before = s.block
            val st = Desk.tick(s, (now - last) / 1e9, seen, LocalDate.now().toEpochDay())
            last = now
            if (st.ended != Ended.NONE) {
                over(st)
                continue
            }
            s = st.state
            val bad = seen.distraction?.takeIf { Desk.counts(s, it) }
            if (before != null && bad != null && popup == null && now - hush >= 0) {
                popup = bad
                Feel.play("moss")
            } else if (popup != null && bad == null) {
                // Back at work without answering. That is an answer too.
                popup = null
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
            onAction = { show() },
            menu = {
                Item("Open", onClick = { show() })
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
            LaunchedEffect(front) { if (front > 0) window.toFront() }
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
                    Distractions.name(p), watch.canPutAway,
                    onBack = {
                        watch.putAway()
                        hush = System.nanoTime() + (if (watch.canPutAway) 3 else 9) * 1_000_000_000L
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
