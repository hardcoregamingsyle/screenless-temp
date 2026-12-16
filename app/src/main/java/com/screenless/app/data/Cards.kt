package com.screenless.app.data

import kotlin.math.abs

enum class Rarity(
    val label: String,
    val color: Long,
    /** Print run for serial numbers. 0 = no serial. */
    val run: Int,
    /** Shards you get for a duplicate. */
    val shards: Int,
    /** Shards needed to craft one. */
    val craft: Int,
) {
    COMMON("Common", 0xFFA7C4B0, 0, 1, 12),
    RARE("Rare", 0xFF4CC9F0, 999, 3, 36),
    EPIC("Epic", 0xFFB96BFF, 199, 10, 110),
    MYTHIC("Mythic", 0xFFFFC93C, 49, 40, 420),
}

/** The "type" of a card, like elements in other card games, but powered by things you find outside. */
enum class Power(
    val label: String,
    val emoji: String,
    val c1: Long,
    val c2: Long,
    val perkName: String,
    /** What owning 3 / 6 / 9 cards of this power gives you. */
    val perkText: String,
) {
    SOLAR("Solar", "☀️", 0xFFFFB020, 0xFFE0541B, "Radiate", "+10% / +20% / +30% XP"),
    WIND("Wind", "💨", 0xFF8BEAFF, 0xFF2F9BD1, "Tailwind", "+5% / +10% / +15% charge speed"),
    HYDRO("Hydro", "💧", 0xFF4F8DFF, 0xFF1C3FB8, "Cushion", "Slip penalty -5 / -10 / -15 min"),
    TERRA("Terra", "⛰️", 0xFFD39A63, 0xFF7A4B2A, "Anchor", "Debt floor 20 / 40 / 60 min shallower"),
    FLORA("Flora", "🌿", 0xFF5CE86E, 0xFF14803C, "Bloom", "+20% / +40% / +60% gems"),
    VOLT("Volt", "⚡", 0xFFFFE94D, 0xFF9B3DF0, "Overclock", "Slip grace +5 / +10 / +15 sec"),
    LUNAR("Lunar", "🌙", 0xFF9D8CFF, 0xFF2B2A7A, "Moonshield", "Night penalties -10% / -20% / -30%"),
}

data class CardDef(
    val id: String,
    val name: String,
    val emoji: String,
    val power: Power,
    val rarity: Rarity,
    val flavor: String,
) {
    private val h: Int get() = abs(id.hashCode())
    private val base: Int get() = when (rarity) {
        Rarity.COMMON -> 18
        Rarity.RARE -> 40
        Rarity.EPIC -> 60
        Rarity.MYTHIC -> 78
    }
    val might: Int get() = (base + h % 20).coerceAtMost(99)
    val calm: Int get() = (base + (h / 7) % 20).coerceAtMost(99)
}

object Cards {
    private fun c(id: String, name: String, emoji: String, p: Power, r: Rarity, flavor: String) =
        CardDef(id, name, emoji, p, r, flavor)

    private val C = Rarity.COMMON
    private val R = Rarity.RARE
    private val E = Rarity.EPIC
    private val M = Rarity.MYTHIC

    val all: List<CardDef> = listOf(
        // ---- SOLAR ----
        c("sol1", "Dawn Sprinter", "🌅", Power.SOLAR, C, "First one up. Last one scrolling? Never."),
        c("sol2", "Sunbeam Scout", "🌞", Power.SOLAR, C, "Collects light, not likes."),
        c("sol3", "Lemon Spark", "🍋", Power.SOLAR, C, "Sour face, sweet streak."),
        c("sol4", "Sunflower Cadet", "🌻", Power.SOLAR, C, "Always faces the real sun."),
        c("sol5", "Sun Gecko", "🦎", Power.SOLAR, R, "Naps on warm rocks, not warm phones."),
        c("sol6", "Amber Lion", "🦁", Power.SOLAR, R, "Roars at notifications."),
        c("sol7", "Solar Sprinter", "🏃", Power.SOLAR, R, "Powered by daylight alone."),
        c("sol8", "Noon Phoenix", "🦅", Power.SOLAR, E, "Burns the doomscroll to ash."),
        c("sol9", "Helios, Day Titan", "☀️", Power.SOLAR, M, "He has never once checked his phone."),

        // ---- WIND ----
        c("win1", "Kite Runner", "🎏", Power.WIND, C, "Pulled by the wind, not the feed."),
        c("win2", "Dandelion Drifter", "🌼", Power.WIND, C, "Make a wish. Not a post."),
        c("win3", "Paper Plane Pilot", "✈️", Power.WIND, C, "Folded in class. Flies forever."),
        c("win4", "Breeze Sparrow", "🐦", Power.WIND, C, "Tweets only in real life."),
        c("win5", "Gale Falcon", "🦅", Power.WIND, R, "Dives faster than your screen time."),
        c("win6", "Sail Sprite", "⛵", Power.WIND, R, "Catches every gust of fresh air."),
        c("win7", "Cloud Surfer", "☁️", Power.WIND, R, "Rides the sky, ignores the cloud storage."),
        c("win8", "Cyclone Dancer", "🌪️", Power.WIND, E, "Spins away every bad habit."),
        c("win9", "Zephyr, Sky Serpent", "🐉", Power.WIND, M, "Coils around the highest peaks."),

        // ---- HYDRO ----
        c("hyd1", "Dewdrop Dasher", "💧", Power.HYDRO, C, "Small. Fast. Refreshing."),
        c("hyd2", "Pond Skipper", "🐸", Power.HYDRO, C, "Ribbit. Log off."),
        c("hyd3", "Minnow Mage", "🐟", Power.HYDRO, C, "Casts bubble. It is super effective."),
        c("hyd4", "Rain Cadet", "☔", Power.HYDRO, C, "Dances in the puddles you skipped."),
        c("hyd5", "Reef Ranger", "🐠", Power.HYDRO, R, "Guards the coral. Ignores the group chat."),
        c("hyd6", "Tide Turtle", "🐢", Power.HYDRO, R, "Slow and steady wins the streak."),
        c("hyd7", "Swan Sage", "🦢", Power.HYDRO, R, "Calm above, paddling below."),
        c("hyd8", "Storm Squid", "🦑", Power.HYDRO, E, "Eight arms, zero phones."),
        c("hyd9", "Abyssal Leviathan", "🐋", Power.HYDRO, M, "The deepest, quietest place on Earth."),

        // ---- TERRA ----
        c("ter1", "Cairn Keeper", "🗿", Power.TERRA, C, "Stacks stones, not screen minutes."),
        c("ter2", "Trail Blazer", "🥾", Power.TERRA, C, "Muddy boots, clear head."),
        c("ter3", "Mole Miner", "⛏️", Power.TERRA, C, "Digs deep. Scrolls never."),
        c("ter4", "Cactus Kid", "🌵", Power.TERRA, C, "Prickly about notifications."),
        c("ter5", "Mountain Goat", "🐐", Power.TERRA, R, "Only climbs up, never down the feed."),
        c("ter6", "Geode Golem", "💎", Power.TERRA, R, "Boring outside. Shiny inside."),
        c("ter7", "Boulder Bear", "🐻", Power.TERRA, R, "Hibernates through the trends."),
        c("ter8", "Quake Rhino", "🦏", Power.TERRA, E, "Charges through temptation."),
        c("ter9", "Titan of Peaks", "🌋", Power.TERRA, M, "Erupts when you hit a 72-hour streak."),

        // ---- FLORA ----
        c("flo1", "Clover Cadet", "🍀", Power.FLORA, C, "Four leaves. Zero notifications."),
        c("flo2", "Mushroom Mate", "🍄", Power.FLORA, C, "Pops up when you least expect it."),
        c("flo3", "Acorn Knight", "🌰", Power.FLORA, C, "Small now. Oak later."),
        c("flo4", "Fern Fencer", "🌿", Power.FLORA, C, "En garde, against doomscrolling."),
        c("flo5", "Barefoot Monk", "🧘", Power.FLORA, R, "Touches grass. Daily."),
        c("flo6", "Hedgehog Guard", "🦔", Power.FLORA, R, "Spiky about screen time."),
        c("flo7", "Bee Brigadier", "🐝", Power.FLORA, R, "Buzzing about real-life flowers."),
        c("flo8", "Treant Elder", "🌳", Power.FLORA, E, "Has not scrolled in 400 years."),
        c("flo9", "Grass Toucher Supreme", "🌱", Power.FLORA, M, "The legend itself. Touch grass."),

        // ---- VOLT ----
        c("vol1", "Spark Pup", "⚡", Power.VOLT, C, "Zero battery anxiety."),
        c("vol2", "Static Sheep", "🐑", Power.VOLT, C, "Counts shocks instead of sleep."),
        c("vol3", "Battery Bug", "🔋", Power.VOLT, C, "Charged by going outside."),
        c("vol4", "Lightbulb Larry", "💡", Power.VOLT, C, "Great ideas happen off-screen."),
        c("vol5", "Thunder Stag", "🦌", Power.VOLT, R, "Antlers full of lightning."),
        c("vol6", "Circuit Cat", "🐈", Power.VOLT, R, "Nine lives, zero doomscrolls."),
        c("vol7", "Volt Fox", "🦊", Power.VOLT, R, "Quick, sly, and unplugged."),
        c("vol8", "Tesla Tiger", "🐅", Power.VOLT, E, "Stripes made of pure current."),
        c("vol9", "Raijin, Thunder King", "🌩️", Power.VOLT, M, "One clap and every feed goes dark."),

        // ---- LUNAR ----
        c("lun1", "Lantern Moth", "🦋", Power.LUNAR, C, "Drawn to real light only."),
        c("lun2", "Star Gazer", "🔭", Power.LUNAR, C, "Looks up instead of down."),
        c("lun3", "Sleepy Bat", "🦇", Power.LUNAR, C, "Hangs upside down. Phone-free."),
        c("lun4", "Campfire Ember", "🔥", Power.LUNAR, C, "Stories are better told in person."),
        c("lun5", "Moon Rabbit", "🐇", Power.LUNAR, R, "Hops over bedtime scrolling."),
        c("lun6", "Night Owl", "🦉", Power.LUNAR, R, "Awake for the stars, not the screen."),
        c("lun7", "Comet Rider", "☄️", Power.LUNAR, R, "Streaks across the sky like your streak."),
        c("lun8", "Aurora Spirit", "🌌", Power.LUNAR, E, "Dances where no wifi reaches."),
        c("lun9", "Selene, Sleep Queen", "👑", Power.LUNAR, M, "Rules the night. Sleeps through it."),
    )

    val byId: Map<String, CardDef> = all.associateBy { it.id }

    fun ofRarity(r: Rarity): List<CardDef> = all.filter { it.rarity == r }

    fun ofPower(p: Power): List<CardDef> = all.filter { it.power == p }
}
