package com.screenless.app.engine

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import java.io.File
import java.util.zip.ZipFile

/** What the Gatekeeper learned by reading an app's APK on the phone. */
data class AppFacts(
    val pkg: String,
    val label: String,
    /** ApplicationInfo.CATEGORY_*, or -1 when the app doesn't say. */
    val category: Int,
    val isSystem: Boolean,
    val installer: String?,
    val components: List<String>,
    val nativeLibs: List<String>,
    val permissions: List<String>,
    val apkMb: Double,
)

data class Check(val title: String, val detail: String, val delta: Int)

data class Verdict(val pass: Boolean, val score: Int, val checks: List<Check>, val hardFail: Boolean)

/**
 * The Gatekeeper decides whether an app is a tool (study, banking, utility) or a time sink (feeds, shorts, games).
 *
 * It runs entirely on the phone: it reads the APK's manifest and file list, scores what it finds,
 * and nothing is uploaded. The scoring is a hand-tuned rule set, not a neural network.
 */
object Gatekeeper {

    private val TIME_SINKS = listOf(
        "com.instagram", "com.zhiliaoapp.musically", "com.ss.android.ugc", "com.google.android.youtube",
        "com.facebook.katana", "com.facebook.lite", "com.facebook.orca", "com.snapchat", "com.twitter.android",
        "com.reddit", "com.pinterest", "com.netflix", "tv.twitch", "com.discord", "org.telegram",
        "com.tumblr", "com.linkedin.android", "com.bereal", "com.threads", "in.mohalla", "com.next.innovation.takatak",
        "com.roblox", "com.supercell", "com.mojang", "com.activision", "com.king.candycrush", "com.kiloo",
        "com.amazon.avod", "com.disney", "com.hotstar", "in.startv.hotstar", "com.google.android.apps.youtube",
    )

    private val AD_SDKS = listOf(
        "com.google.android.gms.ads" to "Google Ads",
        "com.facebook.ads" to "Meta Audience Network",
        "com.unity3d.ads" to "Unity Ads",
        "com.applovin" to "AppLovin",
        "com.ironsource" to "ironSource",
        "com.chartboost" to "Chartboost",
        "com.vungle" to "Vungle",
        "com.mbridge" to "Mintegral",
        "com.bytedance.sdk.openadsdk" to "Pangle",
        "com.inmobi" to "InMobi",
        "com.fyber" to "Fyber",
        "com.adcolony" to "AdColony",
        "com.mopub" to "MoPub",
        "com.startapp" to "StartApp",
        "com.tapjoy" to "Tapjoy",
    )

    private val FEED_WORDS = listOf("reel", "shorts", "stories", "story", "feed", "discover", "explore", "timeline", "swipe", "tiktok")

    private val GAME_LIBS = listOf("libunity", "libue4", "libgodot", "libcocos", "libgdx", "libil2cpp")

    private val TOOL_WORDS = listOf(
        "bank", "pay", "wallet", "upi", "finance", "money", "study", "learn", "class", "school", "course",
        "note", "docs", "drive", "pdf", "scan", "calc", "calendar", "dictionary", "translate", "auth", "otp",
        "password", "vault", "health", "timer", "alarm", "weather", "transit", "metro", "train", "ride",
        "taxi", "maps", "navigation", "office", "sheets", "slides", "meet", "zoom", "mail", "gmail", "outlook",
    )

    const val CAT_GAME = 0
    const val CAT_AUDIO = 1
    const val CAT_VIDEO = 2
    const val CAT_IMAGE = 3
    const val CAT_SOCIAL = 4
    const val CAT_NEWS = 5
    const val CAT_MAPS = 6
    const val CAT_PRODUCTIVITY = 7
    const val CAT_ACCESSIBILITY = 8

    /** Pure scoring. Android-free so it can be unit-tested. */
    fun evaluate(f: AppFacts): Verdict {
        val checks = ArrayList<Check>()
        var score = 0

        val sink = TIME_SINKS.firstOrNull { f.pkg.startsWith(it) }
        if (sink != null) {
            checks.add(Check("Known time sink", "This app is built around endless feeds, videos or games.", -10))
            return Verdict(false, -10, checks, true)
        }

        when (f.category) {
            CAT_GAME -> { score -= 6; checks.add(Check("Category: Game", "Games are designed to keep you playing.", -6)) }
            CAT_VIDEO -> { score -= 5; checks.add(Check("Category: Video", "Video apps autoplay the next thing.", -5)) }
            CAT_SOCIAL -> { score -= 5; checks.add(Check("Category: Social", "Social apps run on infinite feeds.", -5)) }
            CAT_NEWS -> { score -= 3; checks.add(Check("Category: News", "News apps are built for endless scrolling.", -3)) }
            CAT_PRODUCTIVITY -> { score += 4; checks.add(Check("Category: Productivity", "Made to help you get something done.", 4)) }
            CAT_MAPS -> { score += 3; checks.add(Check("Category: Maps & Navigation", "Gets you somewhere, then lets you go.", 3)) }
            CAT_AUDIO -> { score += 1; checks.add(Check("Category: Audio", "Works with the screen off.", 1)) }
            CAT_ACCESSIBILITY -> { score += 2; checks.add(Check("Category: Accessibility", "Helps people use their phone.", 2)) }
            CAT_IMAGE -> checks.add(Check("Category: Photos", "Neutral on its own.", 0))
            else -> checks.add(Check("Category", "The app doesn't say what it is.", 0))
        }

        val adHits = AD_SDKS.filter { (prefix, _) -> f.components.any { it.startsWith(prefix) } }
        if (adHits.isEmpty()) {
            checks.add(Check("Ad networks", "None found in the manifest.", 0))
        } else {
            val d = -(adHits.size * 2).coerceAtMost(6)
            score += d
            checks.add(Check("Ad networks", "Found ${adHits.joinToString { it.second }}. Ads fuel the scroll.", d))
        }

        val feedHit = f.components.firstOrNull { c -> FEED_WORDS.any { c.lowercase().contains(it) } }
        if (feedHit != null) {
            score -= 2
            checks.add(Check("Feed screens", "Has screens named like feeds or reels.", -2))
        } else {
            checks.add(Check("Feed screens", "No reels, shorts or feed screens spotted.", 0))
        }

        val lib = f.nativeLibs.firstOrNull { l -> GAME_LIBS.any { l.lowercase().contains(it) } }
        if (lib != null) {
            score -= 4
            checks.add(Check("Game engine", "Ships a game engine (${lib.removeSuffix(".so")}).", -4))
        } else {
            checks.add(Check("Game engine", "No game engine inside.", 0))
        }

        val hay = (f.label + " " + f.pkg).lowercase()
        val word = TOOL_WORDS.firstOrNull { hay.contains(it) }
        if (word != null) {
            score += 3
            checks.add(Check("Purpose", "Name points to a tool (\"$word\").", 3))
        }

        if (f.permissions.contains("android.permission.SYSTEM_ALERT_WINDOW")) {
            score -= 1
            checks.add(Check("Draws over other apps", "Can float on top of what you're doing.", -1))
        }

        when {
            f.isSystem -> { score += 1; checks.add(Check("Source", "Came with your phone.", 1)) }
            f.installer == "com.android.vending" || f.installer == "com.sec.android.app.samsungapps" ->
                { score += 1; checks.add(Check("Source", "Installed from a trusted store.", 1)) }
            else -> { score -= 1; checks.add(Check("Source", "Not from a known store.", -1)) }
        }

        return Verdict(score >= 1, score, checks, false)
    }

    /** Reads the app off the phone. */
    @Suppress("DEPRECATION")
    fun inspect(ctx: Context, pkg: String): AppFacts? {
        val pm = ctx.packageManager
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or PackageManager.GET_PERMISSIONS
        val pi = try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(pkg, flags)
            }
        } catch (e: Exception) {
            return null
        }
        val ai = pi.applicationInfo ?: return null
        val comps = ArrayList<String>()
        pi.activities?.forEach { comps.add(it.name) }
        pi.services?.forEach { comps.add(it.name) }
        pi.receivers?.forEach { comps.add(it.name) }
        pi.providers?.forEach { comps.add(it.name) }

        val libs = ArrayList<String>()
        val paths = ArrayList<String>()
        ai.sourceDir?.let { paths.add(it) }
        ai.splitSourceDirs?.let { paths.addAll(it) }
        var bytes = 0L
        for (p in paths) {
            bytes += File(p).length()
            try {
                ZipFile(p).use { z ->
                    val en = z.entries()
                    while (en.hasMoreElements()) {
                        val n = en.nextElement().name
                        if (n.startsWith("lib/") && n.endsWith(".so")) libs.add(n.substringAfterLast('/'))
                    }
                }
            } catch (_: Exception) {
            }
        }
        val installer = try {
            if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
            else pm.getInstallerPackageName(pkg)
        } catch (_: Exception) {
            null
        }
        val cat = if (android.os.Build.VERSION.SDK_INT >= 26) ai.category else -1
        return AppFacts(
            pkg = pkg,
            label = pm.getApplicationLabel(ai).toString(),
            category = cat,
            isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            installer = installer,
            components = comps,
            nativeLibs = libs.distinct(),
            permissions = pi.requestedPermissions?.toList() ?: emptyList(),
            apkMb = bytes / 1_048_576.0,
        )
    }
}
