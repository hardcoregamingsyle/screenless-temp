package com.screenless.desktop

/** Something that is counted as scrolling when it is in front. [id] is what the player switches on or off. */
class Distraction(val id: String, val name: String, val apps: List<String>, val on: Boolean = true)

/**
 * Decides from a program name and a window title whether a distraction is in front.
 * Titles are looked at and forgotten: they are never saved and never leave the computer.
 */
object Distractions {
    val ALL = listOf(
        Distraction("youtube", "YouTube", listOf("youtube")),
        Distraction("instagram", "Instagram", listOf("instagram")),
        Distraction("tiktok", "TikTok", listOf("tiktok")),
        Distraction("reddit", "Reddit", listOf("reddit")),
        Distraction("x", "X", listOf("x", "twitter")),
        Distraction("facebook", "Facebook", listOf("facebook")),
        Distraction("snapchat", "Snapchat", listOf("snapchat")),
        Distraction("twitch", "Twitch", listOf("twitch")),
        Distraction("netflix", "Netflix and streaming", listOf("netflix", "primevideo", "disney+", "disneyplus")),
        Distraction("discord", "Discord", listOf("discord"), on = false),
        Distraction("games", "Games", listOf("steam", "steamwebhelper", "robloxplayerbeta", "roblox", "epicgameslauncher", "minecraft", "minecraft.windows", "minecraftlauncher", "fortniteclient-win64-shipping", "valorant", "valorant-win64-shipping", "leagueclient")),
    )

    private val BROWSERS = setOf(
        "chrome", "msedge", "firefox", "brave", "opera", "opera_gx", "vivaldi", "arc", "safari", "zen", "chromium",
        "google chrome", "microsoft edge", "brave browser",
    )

    /** What browsers add to the end of every title. */
    private val TAIL = Regex(
        "\\s+[-\u2013\u2014]\\s+(Google Chrome|Chromium|Brave|Opera( GX)?|Vivaldi|(Mozilla Firefox|Firefox Developer Edition|Firefox Nightly)( Private Browsing)?|Zen Browser|Safari|Microsoft Edge)$",
    )

    /** Edge counts the other tabs in the title. */
    private val MORE = Regex(" and \\d+ more (page|tab)s?(?=\\s[-\u2013\u2014]\\s|$)")
    private val COUNT = Regex("^\\(\\d+\\+?\\)\\s*")
    private val CUTS = Regex("\\s+[-\u2013\u2014|\u2022\u00b7]\\s+")

    /** Pages about a site, not the site: homework, a search, an article. */
    private val ABOUT = setOf(
        "wikipedia", "wiktionary", "google search", "search", "brave search", "yahoo search results", "yahoo india search results", "startpage search results",
        "google docs", "google slides", "google sheets", "google drive",
        "google classroom", "google scholar", "google translate", "word", "powerpoint", "excel", "onenote", "stack overflow",
        "khan academy", "britannica", "notion", "canva",
    )

    fun base(process: String): String =
        process.substringAfterLast('\\').substringAfterLast('/').lowercase().removeSuffix(".exe").removeSuffix(".app")

    /** The id of the distraction in front, or null. */
    fun find(process: String, title: String): String? {
        val p = base(process)
        if (p in BROWSERS) return site(title)
        // Minecraft Java runs inside Java itself, so only the title gives it away.
        if ((p == "javaw" || p == "java") && title.startsWith("Minecraft")) return "games"
        return ALL.firstOrNull { p in it.apps }?.id
    }

    /** Looks for the site's own name standing alone in the title, so an essay about YouTube is not YouTube. */
    fun site(title: String): String? {
        val t = title.replace("\u200b", "").replace(TAIL, "").replace(MORE, "").replace(COUNT, "").trim()
        if (t.isEmpty()) return null
        if (t == "X" || Regex(" / X(?= - |$)").containsMatchIn(t)) return "x"
        if (Regex(" : r/\\w+(?= - |$)").containsMatchIn(t)) return "reddit"
        val parts = t.split(CUTS).map { it.trim() }
        // Edge puts the profile name last ("YouTube - Personal"), so the one before it is looked at as well.
        val ends = if (title.replace("\u200b", "").endsWith("Microsoft Edge")) parts.takeLast(2) else parts.takeLast(1)
        for (raw in ends.reversed() + parts.first()) {
            val part = raw.lowercase()
            when {
                part in ABOUT -> return null
                part == "youtube" || part == "youtube shorts" -> return "youtube"
                part == "instagram" || part.startsWith("instagram photos") || part.startsWith("instagram reel") -> return "instagram"
                part == "tiktok" || part == "make your day" -> return "tiktok"
                part == "reddit" || part.startsWith("reddit \u2013") -> return "reddit"
                part == "facebook" -> return "facebook"
                part == "snapchat" || part == "snapchat for web" -> return "snapchat"
                part == "twitch" -> return "twitch"
                part == "netflix" || part == "prime video" || part == "disney+" -> return "netflix"
                part == "discord" -> return "discord"
            }
        }
        if (t.startsWith("Discord | ")) return "discord"
        return null
    }

    fun name(id: String): String = ALL.first { it.id == id }.name
}
