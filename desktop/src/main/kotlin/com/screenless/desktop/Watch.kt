package com.screenless.desktop

import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import java.util.concurrent.TimeUnit

/** Looks at which window is in front. One small question every second or two, and nothing is written down. */
interface Watch {
    fun look(): Seen

    /** Puts the distracting window away. */
    fun putAway() {}

    /** False where the system does not let one app put another away, so the player has to do it. */
    val canPutAway: Boolean get() = true

    /** False where only programs can be recognised, not websites inside a browser. */
    val seesSites: Boolean

    companion object {
        fun forThisComputer(): Watch {
            val os = System.getProperty("os.name").lowercase()
            return when {
                "win" in os && "darwin" !in os -> WindowsWatch()
                "mac" in os || "darwin" in os -> MacWatch()
                else -> LinuxWatch()
            }
        }
    }
}

private val ME = ProcessHandle.current().pid()

private class WindowsWatch : Watch {
    override val seesSites = true

    /** The last distracting window, so the popup's button closes that and not the popup itself. */
    private var last: WinDef.HWND? = null

    override fun look(): Seen {
        try {
            val idle = WinUser.LASTINPUTINFO()
            User32.INSTANCE.GetLastInputInfo(idle)
            // Both counters are 32-bit and wrap around after 49 days, so subtract as ints.
            val idleSec = ((Kernel32.INSTANCE.GetTickCount() - idle.dwTime).toLong() and 0xFFFFFFFFL) / 1000L
            val w = User32.INSTANCE.GetForegroundWindow() ?: return Seen(null, idleSec.toInt(), own = true)
            val pid = IntByReference()
            User32.INSTANCE.GetWindowThreadProcessId(w, pid)
            if (pid.value.toLong() == ME) return Seen(null, idleSec.toInt(), own = true)
            val buf = CharArray(512)
            User32.INSTANCE.GetWindowText(w, buf, buf.size)
            val id = Distractions.find(process(pid.value), Native.toString(buf))
            if (id != null) last = w
            return Seen(id, idleSec.toInt())
        } catch (_: Throwable) {
            return Seen(own = true)
        }
    }

    private fun process(pid: Int): String {
        val h = Kernel32.INSTANCE.OpenProcess(WinNT.PROCESS_QUERY_LIMITED_INFORMATION, false, pid) ?: return ""
        try {
            val name = CharArray(1024)
            val n = IntByReference(name.size)
            return if (Kernel32.INSTANCE.QueryFullProcessImageName(h, 0, name, n)) String(name, 0, n.value) else ""
        } finally {
            Kernel32.INSTANCE.CloseHandle(h)
        }
    }

    override fun putAway() {
        try {
            last?.let { User32.INSTANCE.ShowWindow(it, WinUser.SW_MINIMIZE) }
        } catch (_: Throwable) {
        }
    }
}

private fun ask(vararg cmd: String): String = try {
    val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
    if (p.waitFor(900, TimeUnit.MILLISECONDS)) p.inputStream.bufferedReader().readText().trim() else { p.destroy(); "" }
} catch (_: Exception) {
    ""
}

/** macOS hands out the name of the app in front freely. Window titles need a permission we do not ask for. */
private class MacWatch : Watch {
    override val seesSites = false
    override val canPutAway = false
    override fun look(): Seen {
        val front = ask("lsappinfo", "front")
        val idle = macIdleSec() ?: 0
        if (front.isEmpty()) return Seen(null, idle, own = true)
        val name = Regex("\"LSDisplayName\"=\"([^\"]*)\"").find(ask("lsappinfo", "info", "-only", "name", front))?.groupValues?.get(1) ?: ""
        return Seen(Distractions.find(name, ""), idle, own = name.isEmpty() || name == "Screenless")
    }
}

/** Seconds since the last key or mouse move on a Mac, or null if it would not say. Asks for no permission. */
internal fun macIdleSec(): Int? = try {
    // Any session (0), any kind of input (all bits set).
    NativeLibrary.getInstance("/System/Library/Frameworks/ApplicationServices.framework/ApplicationServices")
        .getFunction("CGEventSourceSecondsSinceLastEventType")
        .invokeDouble(arrayOf<Any>(0, -1))
        .takeIf { it >= 0.0 }?.coerceAtMost(1_000_000.0)?.toInt()
} catch (_: Throwable) {
    null
}

/** For people who build it on Linux. Works on X11 desktops that have xdotool; it does not notice an empty chair. */
private class LinuxWatch : Watch {
    override val seesSites = true

    /** The last distracting window. */
    private var last = ""

    override fun look(): Seen {
        val id = ask("xdotool", "getactivewindow")
        if (id.isEmpty()) return Seen(own = true)
        val title = ask("xdotool", "getwindowname", id)
        val pid = ask("xdotool", "getwindowpid", id).toLongOrNull()
        if (pid == ME) return Seen(own = true)
        val cmd = pid?.let { ProcessHandle.of(it).orElse(null)?.info()?.command()?.orElse("") } ?: ""
        val found = Distractions.find(cmd ?: "", title)
        if (found != null) last = id
        return Seen(found)
    }

    override fun putAway() {
        if (last.isNotEmpty()) ask("xdotool", "windowminimize", last)
    }
}
