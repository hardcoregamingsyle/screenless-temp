package com.screenless.app.engine

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import java.io.File
import java.util.zip.ZipFile

/** What the checker learned by reading an app on the phone. */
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

/** One line of evidence. [delta] is positive when it points to "tool", negative when it points to "time sink". */
data class Check(val title: String, val detail: String, val delta: Int)

data class Verdict(
    val kind: Kind,
    val side: Side,
    val score: Int,
    val checks: List<Check>,
    /** True when the app was matched by name in the built-in list rather than guessed. */
    val recognised: Boolean,
) {
    val pass: Boolean get() = side == Side.ALLOW
    val headline: String get() = kind.label
    /** One short sentence for the list row. */
    val why: String get() = checks.firstOrNull()?.detail ?: kind.blurb
}

/**
 * The app checker. It runs entirely on the phone and uploads nothing.
 *
 * 1. Apps we know by name are decided straight away (see [AppKnowledge]).
 * 2. Everything else is read: its declared category, the words in its name, its screens, its game engine.
 *    Each clue votes for a kind of app. The kind with the most votes wins, but only when it wins clearly;
 *    a close call is marked UNSURE so the player decides.
 *
 * Chat screens and "Discover" tabs are not penalised on their own. Almost every modern app has a feed-shaped screen,
 * so only reels/shorts screens count, and only weakly.
 */
object Gatekeeper {
    /** Bump when the rules change so every app is checked again. */
    const val VERSION = 2

    const val CAT_GAME = 0
    const val CAT_AUDIO = 1
    const val CAT_VIDEO = 2
    const val CAT_IMAGE = 3
    const val CAT_SOCIAL = 4
    const val CAT_NEWS = 5
    const val CAT_MAPS = 6
    const val CAT_PRODUCTIVITY = 7
    const val CAT_ACCESSIBILITY = 8

    private enum class M { SUB, TOK, PFX }

    private class Kw(val kind: Kind, val pts: Int, val m: M, val why: String, vararg val words: String)

    private val KEYWORDS = listOf(
        Kw(Kind.BANKING, 7, M.SUB, "Name says banking", "bank"),
        Kw(Kind.BANKING, 6, M.PFX, "Name says UPI payments", "upi", "bhim"),
        Kw(Kind.BANKING, 5, M.SUB, "Name says wallet or payments", "wallet", "payment", "paypal", "fintech"),
        Kw(Kind.BANKING, 4, M.PFX, "Name points to payments or finance", "pay", "financ", "insur", "loan"),
        Kw(Kind.BANKING, 3, M.PFX, "Name points to credit", "credit"),

        Kw(Kind.AI, 7, M.SUB, "Name says AI assistant", "chatgpt", "claude", "gemini", "copilot", "perplexity", "deepseek", "anthropic", "openai"),
        Kw(Kind.AI, 4, M.PFX, "Name says assistant or chatbot", "assistant", "chatbot", "gpt", "llm"),

        Kw(Kind.WORK, 4, M.TOK, "Made for work and notes", "docs", "sheets", "slides", "notes", "note", "notepad", "calendar", "pdf", "office", "todo", "tasks", "planner", "scanner", "scan", "email", "mail", "notion", "trello", "jira", "slack"),
        Kw(Kind.WORK, 3, M.TOK, "Looks like a work tool", "drive", "vault", "passwords", "password", "invoice", "resume"),
        Kw(Kind.TOOLS, 4, M.TOK, "A phone tool", "camera", "calculator", "clock", "alarm", "timer", "stopwatch", "flashlight", "torch", "compass", "weather", "files", "recorder", "gallery", "keyboard", "battery", "contacts", "authenticator", "otp", "vpn"),
        Kw(Kind.TOOLS, 4, M.SUB, "A phone tool", "filemanager", "fileexplorer"),

        Kw(Kind.LEARN, 5, M.SUB, "Made for learning", "learn", "study", "school", "course", "academy", "tutor", "lesson", "quiz", "dictionary", "translat", "university", "college", "homework", "flashcard", "education", "vocab"),
        Kw(Kind.LEARN, 3, M.TOK, "Made for learning", "math", "maths", "physics", "chemistry", "exam", "edu", "class", "classroom"),

        Kw(Kind.HEALTH, 4, M.SUB, "Looks after your health", "health", "fitness", "workout", "yoga", "meditat", "sleep", "pedometer", "medic", "pharma", "doctor", "hospital", "diabetes", "calorie", "nutrition", "mindful"),

        Kw(Kind.MUSIC, 5, M.SUB, "Plays music or podcasts", "music", "podcast", "radio", "audiobook", "spotify", "lyrics"),
        Kw(Kind.MAPS, 4, M.SUB, "Helps you get around", "navigation", "transit", "railway", "airline", "flight", "taxi", "travel", "hotel"),
        Kw(Kind.MAPS, 4, M.TOK, "Helps you get around", "maps", "map", "metro", "cab", "ride", "rides", "bus", "train", "trains", "uber", "ola"),

        Kw(Kind.BROWSER, 5, M.SUB, "It's a web browser", "browser"),
        Kw(Kind.SHOPPING, 4, M.SUB, "Shopping or food delivery", "shopping", "grocer", "coupon", "cashback", "restaurant", "delivery"),
        Kw(Kind.SHOPPING, 3, M.TOK, "Shopping or food delivery", "shop", "store", "mart", "bazaar", "fashion", "deals", "food", "pizza"),
        Kw(Kind.INVEST, 5, M.SUB, "Trading or crypto", "stock", "trading", "crypto", "invest", "mutualfund", "broker", "forex", "bitcoin"),
        Kw(Kind.INVEST, 4, M.TOK, "Trading or crypto", "coin", "trade", "demat"),
        Kw(Kind.COMMUNITY, 4, M.SUB, "Community chat", "community", "forum", "discord"),
        Kw(Kind.NEWS, 5, M.SUB, "News", "news", "headline", "newspaper"),

        Kw(Kind.SOCIAL, 5, M.SUB, "Name says social network", "social"),
        Kw(Kind.SHORTS, 6, M.TOK, "Name says short videos", "shorts", "reels", "reel", "tiktok", "moj"),
        Kw(Kind.VIDEO, 5, M.TOK, "Name says video streaming", "movies", "movie", "cinema", "anime", "tv", "ott", "streaming"),
        Kw(Kind.VIDEO, 2, M.TOK, "Mentions video", "video", "videos"),
        Kw(Kind.GAME, 6, M.SUB, "Name says game", "game", "gaming", "arcade", "casino", "slots", "ludo", "solitaire", "bingo", "poker", "tycoon"),
        Kw(Kind.GAME, 3, M.SUB, "Name sounds like a game", "puzzle", "racing", "simulator", "royale", "saga", "legends", "heroes", "survival", "warrior", "clicker"),
        Kw(Kind.BETTING, 7, M.TOK, "Betting or fantasy sports", "bet", "bets", "betting", "rummy", "fantasy", "lottery", "satta", "teenpatti", "dream11", "lotto", "sportsbook", "bet365", "1xbet"),
        Kw(Kind.DATING, 7, M.SUB, "Dating", "dating", "tinder", "matchmak"),
        Kw(Kind.ADULT, 10, M.SUB, "Adult content", "porn", "xxx", "nsfw", "hentai", "onlyfans", "erotic"),
    )

    private val AD_SDKS = listOf(
        "com.google.android.gms.ads", "com.facebook.ads", "com.unity3d.ads", "com.applovin", "com.ironsource",
        "com.chartboost", "com.vungle", "com.mbridge", "com.bytedance.sdk.openadsdk", "com.inmobi", "com.fyber",
        "com.adcolony", "com.mopub", "com.startapp", "com.tapjoy",
    )

    private val GAME_LIBS = listOf("libunity", "libue4", "libgodot", "libcocos", "libgdx", "libil2cpp")

    private val TRUSTED_STORES = setOf("com.android.vending", "com.sec.android.app.samsungapps", "com.amazon.venezia", "com.xiaomi.mipicks")

    /** Name-only lookup. Fast, no Android needed. */
    fun known(pkg: String): Kind? = AppKnowledge.lookup(pkg)

    private fun words(s: String): List<String> =
        s.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    private class Votes {
        val pts = HashMap<Kind, Int>()
        val why = HashMap<Kind, MutableList<Check>>()
        fun add(k: Kind, n: Int, title: String, detail: String) {
            pts[k] = (pts[k] ?: 0) + n
            why.getOrPut(k) { ArrayList() }.add(Check(title, detail, if (k.side == Side.BLOCK) -n else if (k.side == Side.ALLOW) n else 0))
        }
    }

    /** Pure scoring. Android-free so it can be unit-tested. */
    fun evaluate(f: AppFacts): Verdict {
        val name = f.label.ifBlank { f.pkg }

        known(f.pkg)?.let { k ->
            val d = when (k.side) { Side.ALLOW -> 10; Side.BLOCK -> -10; Side.UNSURE -> 0 }
            val title = when (k.side) {
                Side.ALLOW -> "Recognised and allowed"
                Side.BLOCK -> "Recognised time sink"
                Side.UNSURE -> "Recognised, your call"
            }
            return Verdict(k, k.side, d, listOf(Check(title, "$name is a well-known ${k.label.lowercase()} app. ${k.blurb}", d)), true)
        }

        val v = Votes()
        val hay = (f.pkg + " " + f.label).lowercase()
        val toks = words(f.pkg) + words(f.label)
        val tokSet = toks.toSet()

        for (kw in KEYWORDS) {
            val hit = kw.words.firstOrNull { w ->
                when (kw.m) {
                    M.SUB -> hay.contains(w)
                    M.TOK -> w in tokSet
                    M.PFX -> toks.any { it.startsWith(w) }
                }
            }
            if (hit != null) v.add(kw.kind, kw.pts, kw.why, "${kw.why} (\"$hit\").")
        }

        when (f.category) {
            CAT_GAME -> v.add(Kind.GAME, 7, "Declared category: Game", "The app itself says it is a game.")
            CAT_VIDEO -> v.add(Kind.VIDEO, 4, "Declared category: Video", "The app says it is a video app.")
            CAT_SOCIAL -> v.add(Kind.SOCIAL, 5, "Declared category: Social", "The app says it is a social network.")
            CAT_NEWS -> v.add(Kind.NEWS, 4, "Declared category: News", "The app says it is a news app.")
            CAT_AUDIO -> v.add(Kind.MUSIC, 4, "Declared category: Audio", "The app says it plays audio.")
            CAT_MAPS -> v.add(Kind.MAPS, 5, "Declared category: Maps", "The app says it is for maps and travel.")
            CAT_PRODUCTIVITY -> v.add(Kind.WORK, 5, "Declared category: Productivity", "The app says it is for getting things done.")
            CAT_ACCESSIBILITY -> v.add(Kind.TOOLS, 4, "Declared category: Accessibility", "Helps people use their phone.")
            CAT_IMAGE -> v.add(Kind.TOOLS, 1, "Declared category: Photos", "Photo apps are neutral on their own.")
        }

        // Only reels/shorts screens count. Plain "feed", "discover" or chat screens appear in nearly every app.
        val screenWords = f.components.flatMap { words(it.substringAfterLast('.')) }.toSet()
        if ("reels" in screenWords || "reel" in screenWords || "shorts" in screenWords) {
            v.add(Kind.SHORTS, 3, "Reels or Shorts screens", "Has screens built for swiping through short videos.")
        }
        if ("stories" in screenWords && "feed" in screenWords) {
            v.add(Kind.SOCIAL, 2, "Stories and feed screens", "Has both a stories bar and a feed.")
        }

        val lib = f.nativeLibs.firstOrNull { l -> GAME_LIBS.any { l.lowercase().contains(it) } }
        if (lib != null) v.add(Kind.GAME, 3, "Game engine inside", "Ships a game engine (${lib.removeSuffix(".so")}).")

        val ads = AD_SDKS.count { p -> f.components.any { it.startsWith(p) } }
        if (ads >= 2 && ((v.pts[Kind.GAME] ?: 0) > 0)) {
            v.add(Kind.GAME, 2, "Ad networks", "Several ad networks fuel the play loop.")
        }

        if (f.isSystem && v.pts.isEmpty()) {
            v.add(Kind.TOOLS, 3, "Came with your phone", "Built-in apps are tools unless they say otherwise.")
        }

        val ranked = v.pts.entries.sortedByDescending { it.value }
        val top = ranked.firstOrNull()
        val checks = ArrayList<Check>()

        if (top == null || top.value < 3) {
            checks.add(Check("Not enough clues", "Nothing in this app clearly says tool or time sink. You decide.", 0))
            if (f.installer == null && !f.isSystem) checks.add(Check("Source", "Not installed from a known store.", 0))
            return Verdict(Kind.UNKNOWN, Side.UNSURE, 0, checks, false)
        }

        val winner = top.key
        val rival = ranked.firstOrNull { (k, _) ->
            k != winner && winner.side != Side.UNSURE && k.side != Side.UNSURE && k.side != winner.side
        }
        val allowPts = ranked.filter { it.key.side == Side.ALLOW }.maxOfOrNull { it.value } ?: 0
        val blockPts = ranked.filter { it.key.side == Side.BLOCK }.maxOfOrNull { it.value } ?: 0
        val score = allowPts - blockPts

        v.why[winner]?.let { checks.addAll(it) }
        rival?.let { r -> v.why[r.key]?.let { checks.addAll(it) } }

        if (rival != null && rival.value >= top.value - 1) {
            checks.add(0, Check("Mixed signals", "Some clues say tool, others say time sink. You decide.", 0))
            return Verdict(Kind.UNKNOWN, Side.UNSURE, score, checks, false)
        }
        if (winner.side == Side.ALLOW && ads >= 3 && top.value < 6) {
            checks.add(0, Check("Heavy on ads", "Looks like a tool, but it loads $ads ad networks. You decide.", -1))
            return Verdict(winner, Side.UNSURE, score, checks, false)
        }
        if (f.installer != null && f.installer in TRUSTED_STORES) {
            checks.add(Check("Source", "Installed from a trusted store.", 0))
        }
        return Verdict(winner, winner.side, score, checks, false)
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
