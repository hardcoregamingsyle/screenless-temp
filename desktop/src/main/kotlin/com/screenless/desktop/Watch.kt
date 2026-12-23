package com.screenless.desktop

import com.sun.jna.Native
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

    /** Puts the window in front away. Does nothing where the system does not allow it. */
    fun putAway() {}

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
            val w = User32.INSTANCE.GetForegroundWindow() ?: return Seen(null, idleSec.toInt())
            val buf = CharArray(512)
            User32.INSTANCE.GetWindowText(w, buf, buf.size)
            val id = Distractions.find(process(w), Native.toString(buf))
            if (id != null) last = w
            return Seen(id, idleSec.toInt())
        } catch (_: Throwable) {
            return Seen()
        }
    }

    private fun process(w: WinDef.HWND): String {
        val pid = IntByReference()
        User32.INSTANCE.GetWindowThreadProcessId(w, pid)
        val h = Kernel32.INSTANCE.OpenProcess(WinNT.PROCESS_QUERY_LIMITED_INFORMATION, false, pid.value) ?: return ""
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
    override fun look(): Seen {
        val front = ask("lsappinfo", "front")
        if (front.isEmpty()) return Seen()
        val name = Regex("\"LSDisplayName\"=\"([^\"]*)\"").find(ask("lsappinfo", "info", "-only", "name", front))?.groupValues?.get(1) ?: ""
        return Seen(Distractions.find(name, ""))
    }
}

/** Works on X11 desktops that have xdotool. */
private class LinuxWatch : Watch {
    override val seesSites = true
    override fun look(): Seen {
        val title = ask("xdotool", "getactivewindow", "getwindowname")
        val pid = ask("xdotool", "getactivewindow", "getwindowpid").toLongOrNull()
        val cmd = pid?.let { ProcessHandle.of(it).orElse(null)?.info()?.command()?.orElse("") } ?: ""
        return Seen(Distractions.find(cmd ?: "", title))
    }
}
