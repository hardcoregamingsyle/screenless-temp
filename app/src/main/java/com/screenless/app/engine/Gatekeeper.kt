package com.screenless.app.engine

import android.content.Context
import android.content.Intent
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
    /** The app's own screen titles, as a person would read them ("Transfer money"). */
    val screens: List<String> = emptyList(),
    /** Packages found inside the app's compiled code. Only filled when [codeRead] is true. */
    val sdks: Set<String> = emptySet(),
    /** True when the app offers a media player the lock screen can control (Spotify, podcast apps). */
    val mediaService: Boolean = false,
    /** How many sound files are packed inside the app. Games ship lots. */
    val rawAudio: Int = 0,
    /** True when the second, deeper read of the app's code was done. */
    val codeRead: Boolean = false,
)

/** One line of evidence. [delta] is positive when it points to "tool", negative when it points to "time sink". */
data class Check(val title: String, val detail: String, val delta: Int)

data class Verdict(
    val kind: Kind,
    /** Always ALLOW or BLOCK. */
    val side: Side,
    val score: Int,
    val checks: List<Check>,
    /** True when the app was matched by name in the built-in list rather than guessed. */
    val recognised: Boolean,
    /** False for a close call: the checker still picked a side, but a deeper read is worth doing. */
    val sure: Boolean = true,
) {
    val pass: Boolean get() = side == Side.ALLOW
    val headline: String get() = kind.label
    /** One short sentence for the list row. */
    val why: String get() = checks.firstOrNull()?.detail ?: kind.blurb
}

/**
 * The app checker. It runs entirely on the phone and uploads nothing. Every app ends up ALLOW or BLOCK.
 *
 * 1. Apps we know by name are decided straight away (see [AppKnowledge]).
 * 2. Everything else is read: its declared category, the words in its name and screen titles, its permissions,
 *    its game engine. Each clue votes for a kind of app, and the kind with the most votes wins when it wins clearly.
 * 3. A close call, or an app with almost no clues, gets a deeper read: the checker opens the app's own code
 *    and lists the kits it is built from (game engines, ad networks, banking security, maps, video players).
 * 4. If it is still too close to call, the side with the stronger evidence wins. A tie goes to ALLOW, because
 *    wrongly blocking a tool wipes a player's charge, while wrongly allowing an app only costs them a little.
 *
 * Chat screens and "Discover" tabs are not penalised on their own. Almost every modern app has a feed-shaped screen,
 * so only reels/shorts screens count, and only weakly.
 */
object Gatekeeper {
    /** Bump when the rules change so every app is checked again. */
    const val VERSION = 3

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
        Kw(Kind.FOOD, 4, M.SUB, "Food or grocery delivery", "restaurant", "delivery", "grocer"),
        Kw(Kind.FOOD, 3, M.TOK, "Food or grocery delivery", "food", "pizza", "dine", "kitchen"),
        Kw(Kind.SHOPPING, 4, M.SUB, "A shopping app", "shopping", "coupon", "cashback"),
        Kw(Kind.SHOPPING, 3, M.TOK, "A shopping app", "shop", "store", "mart", "bazaar", "fashion", "deals"),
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

    /** Words that appear in an app's own screen titles and class names. Matched whole-word. */
    private val SCREEN_WORDS = listOf(
        Kw(Kind.BANKING, 3, M.TOK, "Has screens for moving money", "transfer", "beneficiary", "beneficiaries", "ifsc", "passbook", "cheque", "billpay", "neft", "imps", "statement", "statements"),
        Kw(Kind.GAME, 3, M.TOK, "Has game screens", "leaderboard", "leaderboards", "achievements", "lobby", "gacha", "battlepass", "skins"),
        Kw(Kind.WORK, 3, M.TOK, "Has screens for documents", "invoice", "invoices", "spreadsheet", "pdf", "documents", "scanner"),
        Kw(Kind.MAPS, 3, M.TOK, "Has screens for getting around", "navigation", "directions", "route", "routes", "pnr", "timetable"),
        Kw(Kind.LEARN, 3, M.TOK, "Has study screens", "lesson", "lessons", "quiz", "flashcards", "homework"),
        Kw(Kind.HEALTH, 3, M.TOK, "Has health screens", "workout", "workouts", "calories", "steps", "medication", "prescription"),
        Kw(Kind.MUSIC, 3, M.TOK, "Has music screens", "lyrics", "podcast", "podcasts", "album", "albums"),
    )

    /** Kits that give away what an app is. Matched against the packages found inside its code. */
    private class Sig(val kind: Kind, val pts: Int, val why: String, vararg val pkgs: String)

    private val SDK_SIGS = listOf(
        Sig(Kind.GAME, 3, "Built on a game engine", "com.unity3d.player", "org.cocos2dx", "com.badlogic.gdx", "org.godotengine", "com.epicgames", "org.libsdl"),
        Sig(Kind.GAME, 3, "Uses Google Play Games or a game back end", "com.google.android.gms.games", "com.playfab", "com.gameanalytics"),
        Sig(Kind.BANKING, 5, "Has a UPI payments library", "org.npci"),
        Sig(Kind.BANKING, 4, "Has bank software inside", "com.backbase", "com.temenos", "com.finastra", "com.fiserv", "com.jackhenry", "com.plaid", "com.yodlee", "com.konylabs"),
        Sig(Kind.BANKING, 3, "Has bank-grade security inside", "com.scottyab.rootbeer", "com.guardsquare", "com.promon", "com.appdome", "com.arxan", "com.zimperium", "com.whitecryption", "com.cardinalcommerce", "com.threatmetrix"),
        Sig(Kind.MAPS, 3, "Has its own map", "com.mapbox", "org.osmdroid", "com.here.sdk", "com.tomtom", "org.maplibre"),
        Sig(Kind.HEALTH, 3, "Reads health data", "androidx.health", "com.google.android.gms.fitness", "com.samsung.android.sdk.healthdata"),
        Sig(Kind.TOOLS, 3, "Scans codes or documents", "com.journeyapps.barcodescanner", "com.google.zxing", "com.google.mlkit.vision.barcode", "com.google.mlkit.vision.documentscanner"),
        Sig(Kind.WORK, 3, "Opens or edits documents", "org.apache.poi", "com.itextpdf", "com.shockwave.pdfium", "com.github.barteksc.pdfviewer", "io.noties.markwon", "org.commonmark"),
        Sig(Kind.AI, 3, "Talks to an AI model", "com.aallam.openai", "com.google.ai.client.generativeai", "com.openai", "com.anthropic"),
        Sig(Kind.VIDEO, 2, "Streams live or on-demand video", "com.google.android.exoplayer2.source.hls", "androidx.media3.exoplayer.hls", "com.google.android.exoplayer2.source.dash", "androidx.media3.exoplayer.dash"),
    )

    private val VIDEO_PLAYERS = listOf("com.google.android.exoplayer2", "androidx.media3.exoplayer")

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
            why.getOrPut(k) { ArrayList() }.add(Check(title, detail, if (k.side == Side.BLOCK) -n else n))
        }
    }

    /** Pure scoring. Android-free so it can be unit-tested. */
    fun evaluate(f: AppFacts): Verdict {
        val name = f.label.ifBlank { f.pkg }

        known(f.pkg)?.let { k ->
            val d = if (k.side == Side.ALLOW) 10 else -10
            val title = if (k.side == Side.ALLOW) "Recognised and allowed" else "Recognised time sink"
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

        // Screens: class names plus the titles a person would read. Only reels/shorts count against an app.
        // Plain "feed", "discover" or chat screens appear in nearly every app.
        val screenWords = (f.components.flatMap { words(it.substringAfterLast('.')) } + f.screens.flatMap { words(it) }).toSet()
        if ("reels" in screenWords || "reel" in screenWords || "shorts" in screenWords) {
            v.add(Kind.SHORTS, 3, "Reels or Shorts screens", "Has screens built for swiping through short videos.")
        }
        if ("stories" in screenWords && "feed" in screenWords) {
            v.add(Kind.SOCIAL, 2, "Stories and feed screens", "Has both a stories bar and a feed.")
        }
        for (kw in SCREEN_WORDS) {
            val hit = kw.words.firstOrNull { it in screenWords }
            if (hit != null) v.add(kw.kind, kw.pts, kw.why, "${kw.why} (\"$hit\").")
        }

        // Permissions the app asks for.
        val perms = f.permissions.map { it.substringAfterLast('.') }.toSet()
        val billing = "BILLING" in perms
        if ("READ_SMS" in perms || "RECEIVE_SMS" in perms) {
            v.add(Kind.BANKING, 2, "Reads text messages", "Reads texts, like the one-time codes banks send.")
        }
        if ("ACTIVITY_RECOGNITION" in perms || "BODY_SENSORS" in perms || f.permissions.any { it.startsWith("android.permission.health.") }) {
            v.add(Kind.HEALTH, 3, "Reads steps or health data", "Asks to read your steps or health data.")
        }
        if ("READ_CALENDAR" in perms || "WRITE_CALENDAR" in perms) {
            v.add(Kind.WORK, 2, "Works with your calendar", "Reads or writes your calendar.")
        }
        if ("MANAGE_EXTERNAL_STORAGE" in perms) {
            v.add(Kind.TOOLS, 3, "Manages your files", "Asks for full access to your files, like a file manager.")
        }
        if ("FOREGROUND_SERVICE_MEDIA_PLAYBACK" in perms) {
            v.add(Kind.MUSIC, 2, "Plays audio in the background", "Keeps playing when the screen is off.")
        }
        if (f.mediaService) {
            v.add(Kind.MUSIC, 4, "Has a media player service", "The lock screen can control its player, like a music or podcast app.")
        }

        val lib = f.nativeLibs.firstOrNull { l -> GAME_LIBS.any { l.lowercase().contains(it) } }
        if (lib != null) v.add(Kind.GAME, 3, "Game engine inside", "Ships a game engine (${lib.removeSuffix(".so")}).")
        if (f.rawAudio >= 12) v.add(Kind.GAME, 2, "Packed with sound effects", "Ships ${f.rawAudio} sound files, which is what games do.")
        if (f.apkMb >= 120.0 && billing) v.add(Kind.GAME, 2, "Huge download with purchases", "A very large app that also sells in-app purchases.")

        // Ads. Counted from the screens that show them and, once the code is read, from the kits inside.
        fun inside(p: String) = f.sdks.any { it == p || it.startsWith("$p.") }
        val ads = AD_SDKS.count { p -> f.components.any { it.startsWith(p) } || inside(p) }
        if (ads >= 2 && (v.pts[Kind.GAME] ?: 0) > 0) v.add(Kind.GAME, 2, "Ad networks", "Several ad networks fuel the play loop.")
        if (ads >= 1) v.add(Kind.HOOKY, 1, "Shows ads", "Loads ${if (ads == 1) "an ad network" else "$ads ad networks"}.")
        if (ads >= 3) v.add(Kind.HOOKY, 1, "Heavy on ads", "Loads $ads different ad networks.")
        if (billing) v.add(Kind.HOOKY, 1, "Sells in-app purchases", "Asks for Google Play billing.")

        // The deeper read: kits found in the app's own code.
        if (f.codeRead) {
            for (s in SDK_SIGS) {
                val hit = s.pkgs.firstOrNull { inside(it) }
                if (hit != null) v.add(s.kind, s.pts, s.why, "${s.why} ($hit).")
            }
            if (ads >= 1 && VIDEO_PLAYERS.any { inside(it) }) {
                v.add(Kind.HOOKY, 2, "Plays video and shows ads", "Has a video player and loads ads, the recipe for autoplay feeds.")
            }
        }

        if (f.isSystem && v.pts.isEmpty()) {
            v.add(Kind.TOOLS, 3, "Came with your phone", "Built-in apps are tools unless they say otherwise.")
        }

        val ranked = v.pts.entries.sortedByDescending { it.value }
        val top = ranked.firstOrNull()
        if (top == null || top.value < 3) return settle(f, v, ranked)

        val winner = top.key
        val rival = ranked.firstOrNull { it.key.side != winner.side }
        if (rival != null && rival.value >= top.value - 1) return settle(f, v, ranked)

        val allowPts = ranked.filter { it.key.side == Side.ALLOW }.maxOfOrNull { it.value } ?: 0
        val blockPts = ranked.filter { it.key.side == Side.BLOCK }.maxOfOrNull { it.value } ?: 0
        val checks = ArrayList<Check>()
        v.why[winner]?.let { checks.addAll(it) }
        rival?.let { r -> v.why[r.key]?.let { checks.addAll(it) } }
        if (f.installer != null && f.installer in TRUSTED_STORES) checks.add(Check("Source", "Installed from a trusted store.", 0))
        return Verdict(winner, winner.side, allowPts - blockPts, checks, false)
    }

    /**
     * The tie-break for close calls and for apps with almost no clues. It always picks a side.
     * A time sink must have clearly stronger evidence than a tool to be blocked; a tie is allowed.
     */
    private fun settle(f: AppFacts, v: Votes, ranked: List<Map.Entry<Kind, Int>>): Verdict {
        val bestBlock = ranked.firstOrNull { it.key.side == Side.BLOCK }
        val bestAllow = ranked.firstOrNull { it.key.side == Side.ALLOW }
        val b = bestBlock?.value ?: 0
        val a = bestAllow?.value ?: 0
        val block = b >= 2 && b > a
        val kind = if (block) bestBlock!!.key else bestAllow?.key ?: Kind.PLAIN
        val reading = if (f.codeRead) "its files and code" else "its name, settings and screens"

        val checks = ArrayList<Check>()
        when {
            block -> checks.add(Check("Best guess", "Reading $reading, the signs of a time sink are stronger than the signs of a tool. Counted as distracting. Tap Allow if you need it.", -1))
            a == 0 && b == 0 -> checks.add(Check("No red flags", "Reading $reading found no ads, game engine, feeds or autoplay. Treated as a plain tool.", 1))
            a == 0 -> checks.add(Check("Best guess", "Reading $reading found only weak signs of a time sink, not enough to block it. Allowed. Tap Block if it eats your time.", 1))
            else -> checks.add(Check("Best guess", "Reading $reading, the clues point both ways and the tool side is at least as strong. Allowed. Tap Block if it eats your time.", 1))
        }
        val first = if (block) bestBlock else bestAllow
        val second = if (block) bestAllow else bestBlock
        first?.let { v.why[it.key]?.let { c -> checks.addAll(c) } }
        second?.let { v.why[it.key]?.let { c -> checks.addAll(c) } }
        if (f.installer == null && !f.isSystem) checks.add(Check("Source", "Not installed from a known store.", 0))
        return Verdict(kind, if (block) Side.BLOCK else Side.ALLOW, a - b, checks, false, sure = false)
    }

    /**
     * Checks one app on the phone. A light read first; a close call or a no-clue app then gets the deeper read
     * of its code. Used by the automatic scan and by the Apps screen so they always agree.
     */
    fun check(ctx: Context, pkg: String, label: String): Verdict {
        val light = inspect(ctx, pkg, deep = false)
            ?: AppFacts(pkg, label, -1, false, null, emptyList(), emptyList(), emptyList(), 0.0)
        val first = evaluate(light.copy(label = label))
        if (first.sure) return first
        val deep = inspect(ctx, pkg, deep = true) ?: return first
        return evaluate(deep.copy(label = label))
    }

    private const val MAX_DEX_BYTES = 40L * 1024 * 1024

    /** Reads the app off the phone. With [deep] it also reads the app's compiled code. */
    @Suppress("DEPRECATION")
    fun inspect(ctx: Context, pkg: String, deep: Boolean = false): AppFacts? {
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
        val appLabel = pm.getApplicationLabel(ai).toString()
        val comps = ArrayList<String>()
        val screens = LinkedHashSet<String>()
        pi.activities?.forEach { a ->
            comps.add(a.name)
            try {
                val t = a.loadLabel(pm).toString()
                if (t.isNotBlank() && t != appLabel) screens.add(t)
            } catch (_: Exception) {
            }
        }
        pi.services?.forEach { comps.add(it.name) }
        pi.receivers?.forEach { comps.add(it.name) }
        pi.providers?.forEach { comps.add(it.name) }

        val libs = ArrayList<String>()
        val sdks = HashSet<String>()
        var audio = 0
        var codeRead = false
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
                        val e = en.nextElement()
                        val n = e.name
                        if (n.startsWith("lib/") && n.endsWith(".so")) {
                            libs.add(n.substringAfterLast('/'))
                        } else if ((n.startsWith("res/") || n.startsWith("assets/")) &&
                            (n.endsWith(".ogg") || n.endsWith(".wav") || n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".opus"))
                        ) {
                            audio++
                        } else if (deep && n.startsWith("classes") && n.endsWith(".dex") && !n.contains('/') && e.size in 1..MAX_DEX_BYTES) {
                            val found = DexReader.packages(z.getInputStream(e).use { it.readBytes() })
                            if (found.isNotEmpty()) {
                                sdks.addAll(found)
                                codeRead = true
                            }
                        }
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
        val media = try {
            pm.queryIntentServices(Intent("android.media.browse.MediaBrowserService").setPackage(pkg), 0).isNotEmpty()
        } catch (_: Exception) {
            false
        }
        val cat = if (android.os.Build.VERSION.SDK_INT >= 26) ai.category else -1
        return AppFacts(
            pkg = pkg,
            label = appLabel,
            category = cat,
            isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
            installer = installer,
            components = comps,
            nativeLibs = libs.distinct(),
            permissions = pi.requestedPermissions?.toList() ?: emptyList(),
            apkMb = bytes / 1_048_576.0,
            screens = screens.toList(),
            sdks = sdks,
            mediaService = media,
            rawAudio = audio,
            codeRead = codeRead,
        )
    }
}
