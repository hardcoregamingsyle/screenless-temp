package com.screenless.app.track

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import com.screenless.app.engine.AppClass

/**
 * Decides, for each app, whether it counts as a "scroll" app.
 * Default is: anything not whitelisted is distracting.
 */
object AppClassifier {

    data class CoreApp(val label: String, val pkgs: List<String>)

    /** The essentials that never hurt you. */
    val CORE = listOf(
        CoreApp("Phone", listOf(
            "com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer", "com.android.phone",
            "com.android.incallui", "com.samsung.android.incallui", "com.android.server.telecom",
            "com.oneplus.dialer", "com.miui.voip",
        )),
        CoreApp("Messages", listOf(
            "com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging",
            "com.oneplus.mms", "com.android.messaging",
        )),
        CoreApp("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b")),
        CoreApp("Maps", listOf("com.google.android.apps.maps", "com.waze")),
        CoreApp("Calculator", listOf(
            "com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator",
            "com.miui.calculator", "com.oneplus.calculator",
        )),
        CoreApp("Camera", listOf(
            "com.android.camera", "com.android.camera2", "com.google.android.GoogleCamera",
            "com.sec.android.app.camera", "com.oneplus.camera",
        )),
        CoreApp("Clock", listOf(
            "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        )),
        CoreApp("Contacts", listOf(
            "com.google.android.contacts", "com.android.contacts", "com.samsung.android.app.contacts",
        )),
    )

    private val CORE_SET: Set<String> = CORE.flatMap { it.pkgs }.toSet()

    /** The phone's own plumbing. Never a penalty. */
    private val SYSTEM_SET = setOf(
        "android", "com.android.systemui", "com.android.settings", "com.android.vending",
        "com.google.android.packageinstaller", "com.android.packageinstaller",
        "com.google.android.permissioncontroller", "com.android.permissioncontroller",
        "com.google.android.gms", "com.google.android.gsf", "com.android.documentsui",
        "com.google.android.documentsui", "com.android.bluetooth", "com.android.nfc",
        "com.android.captiveportallogin", "com.android.shell", "com.google.android.setupwizard",
        "com.android.intentresolver", "com.google.android.apps.nexuslauncher", "com.sec.android.app.launcher",
        "com.miui.home", "com.android.launcher3", "com.google.android.inputmethod.latin",
        "com.samsung.android.honeyboard", "com.google.android.apps.wellbeing", "com.android.providers.downloads.ui",
        "com.android.stk", "com.android.emergency", "com.google.android.as", "com.google.android.apps.restore",
    )

    @Volatile private var dynamic: Set<String> = emptySet()
    @Volatile private var dynamicAt = 0L

    /** Home launchers and keyboards, looked up from the phone. Cached for 10 minutes. */
    private fun dynamicSystem(ctx: Context): Set<String> {
        val now = System.currentTimeMillis()
        if (now - dynamicAt < 600_000L && dynamic.isNotEmpty()) return dynamic
        val out = HashSet<String>()
        try {
            val pm = ctx.packageManager
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY).forEach { out.add(it.activityInfo.packageName) }
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(home, 0).forEach { out.add(it.activityInfo.packageName) }
        } catch (_: Exception) {
        }
        try {
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.inputMethodList.forEach { out.add(it.packageName) }
        } catch (_: Exception) {
        }
        dynamic = out
        dynamicAt = now
        return out
    }

    /**
     * Decides how each app counts. Order matters:
     * phone plumbing, then the essentials, then what the player pinned, then the checker's verdict.
     * An app the checker has not looked at yet is judged by name alone, so a banking app is never
     * punished just because the first scan has not finished.
     */
    fun build(ctx: Context, meta: com.screenless.app.data.Meta): (String) -> AppClass {
        val own = ctx.packageName
        val dyn = dynamicSystem(ctx)
        val allow = meta.allow
        val block = meta.block
        val scans = meta.scans
        return { pkg ->
            when {
                pkg == own -> AppClass.SELF
                pkg in SYSTEM_SET || pkg in dyn -> AppClass.SYSTEM
                pkg in CORE_SET -> AppClass.CORE
                pkg in block -> AppClass.DISTRACTING
                pkg in allow -> AppClass.ALLOWED
                else -> {
                    val rec = scans[pkg]
                    if (rec != null && rec.ver >= com.screenless.app.engine.Gatekeeper.VERSION) {
                        if (rec.side == "ALLOW") AppClass.ALLOWED else AppClass.DISTRACTING
                    } else {
                        val k = com.screenless.app.engine.Gatekeeper.known(pkg)
                        if (k != null && k.side == com.screenless.app.engine.Side.ALLOW) AppClass.ALLOWED else AppClass.DISTRACTING
                    }
                }
            }
        }
    }

    fun isCore(pkg: String): Boolean = pkg in CORE_SET

    data class Launchable(val pkg: String, val label: String)

    /** Apps with a launcher icon, for the Gatekeeper list. */
    fun launchable(ctx: Context): List<Launchable> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val list = pm.queryIntentActivities(i, 0)
        return list
            .map { Launchable(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }
}
