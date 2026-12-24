package com.screenless.app.data

import kotlinx.serialization.Serializable

/** Everything the app remembers. One JSON file, written by [Store]. */
@Serializable
data class GameState(
    val meta: Meta = Meta(),
    val track: Track = Track(),
    val forge: Forge = Forge(),
    val day: Day = Day(),
    val history: List<DayRec> = emptyList(),
    val col: Col = Col(),
    val league: LeagueState = LeagueState(),
    val toasts: List<String> = emptyList(),
    val adv: Adventure = Adventure(),
    val raid: RaidState = RaidState(),
    val desk: DeskLink = DeskLink(),
    val friends: List<FriendRec> = emptyList(),
    val nest: NestState = NestState(),
)

/** The fight for Moss's valley (see engine.Raid). */
@Serializable
data class RaidState(
    /** Bosses beaten ever. The current boss is wins % 8. */
    val wins: Int = 0,
    /** Damage the current boss has taken. */
    val hurt: Int = 0,
    /** Hits earned while the phone was locked and not shown yet. */
    val queued: Double = 0.0,
    val total: Int = 0,
)

/** The egg in the valley and everyone who hatched from one (see engine.Nest). */
@Serializable
data class NestState(
    /** Which egg is in the nest, counting from 1. This also settles what is inside. */
    val no: Int = 1,
    /** Locked minutes it has been kept warm. */
    val warm: Double = 0.0,
    val pets: List<Pet> = emptyList(),
)

/** A pet that hatched. [id] is the card it looks like. */
@Serializable
data class Pet(
    val id: String,
    val at: Long = 0,
    /** Locked minutes ever, at the moment it hatched. It ages from there. */
    val bornMin: Double = 0.0,
    /** The last growth stage the player has seen it reach. */
    val shown: Int = 0,
    /** Walking around in the valley, and not resting in the book. */
    val out: Boolean = true,
    /** Goes up by one with every pet let out, so the one out longest is known. */
    val turn: Int = 0,
)

/** What the laptop has handed over by code. */
@Serializable
data class DeskLink(
    /** Focus minutes already paid for, by "day/laptop". Only today and yesterday are kept. */
    val paid: Map<String, Int> = emptyMap(),
    /** Epoch days that already gave the clean-laptop bonus. Only recent ones are kept. */
    val bonusDays: Set<Long> = emptySet(),
    val totalMin: Int = 0,
)

/** A friend's result, from a code they gave you. */
@Serializable
data class FriendRec(
    val name: String,
    val avatar: Int,
    val week: Int,
    val xp: Int,
    val flame: Int,
    val wins: Int,
    val at: Long,
)

/** One thing Moss has waiting for you. [kind] is "trip", "first", "night" or "trail". */
@Serializable
data class Find(
    val at: Long,
    val minutes: Int = 0,
    val kind: String = "trip",
    /** The target the player called before locking. 0 = none. */
    val call: Int = 0,
    /** The call was made, or bedtime came while it was still running. */
    val made: Boolean = false,
)

/** A second chance after a slip: lock for a while and get part of what you lost back. */
@Serializable
data class Comeback(
    val until: Long,
    val doneMin: Double = 0.0,
    val charge: Double = 0.0,
    val streakHours: Int = 0,
    val rewardedH: Int = 0,
)

/** Everything that happens while the phone is locked: trips, the daily flame, nights and comebacks. */
@Serializable
data class Adventure(
    /** Unbroken locked minutes so far, outside the Sleep Shield. */
    val tripMin: Double = 0.0,
    val pending: List<Find> = emptyList(),
    /** Place id -> visits. */
    val journal: Map<String, Int> = emptyMap(),
    val totalTrips: Int = 0,
    val longestMin: Int = 0,
    /** Locked minutes ever. Never goes down. */
    val lockedTotalMin: Double = 0.0,
    val flame: Int = 0,
    val bestFlame: Int = 0,
    /** Epoch day the flame was last lit. */
    val flameDay: Long = 0,
    /** Epoch days lit in the current week, for the trail card. */
    val flameDays: Set<Long> = emptySet(),
    val restLeft: Int = 2,
    val restWeek: Long = 0,
    val goalMin: Int = 45,
    /** An easier goal waits here until tomorrow. 0 = no change. */
    val nextGoalMin: Int = 0,
    /** Week id the trail reward was last given. */
    val trailWeek: Long = 0,
    val plan: String = "",
    val comeback: Comeback? = null,
    val comebackDay: Long = 0,
    val nightStart: Long = 0,
    val nightUse: Double = 0.0,
    /** Minutes the player says the next lock will last. 0 = no call. Missing it costs nothing. */
    val callMin: Int = 0,
    val calls: Int = 0,
    val callHits: Int = 0,
)

@Serializable
data class Meta(
    val onboarded: Boolean = false,
    val baselineHours: Int = 4,
    val gems: Int = 10,
    val xp: Double = 0.0,
    val streakFreezes: Int = 0,
    val guards: Int = 0,
    /** Epoch ms when the current clean streak began. Streak hours = (now - cleanSince) / 1h. */
    val cleanSince: Long = 0,
    val rewardedH: Int = 0,
    val bestStreakH: Int = 0,
    /** Apps the player pinned as allowed, whatever the checker thinks. */
    val allow: Set<String> = emptySet(),
    /** Apps the player pinned as blocked. */
    val block: Set<String> = emptySet(),
    /** The checker's verdict for every app on the phone. Filled in automatically. */
    val scans: Map<String, ScanRec> = emptyMap(),
    val scanAt: Long = 0,
    val account: Account? = null,
    val guest: Boolean = false,
    /** What friends see. Empty = the first name on the account. */
    val nick: String = "",
    /** Which profile character (see ui.Avatar). Different from Moss, the mascot. */
    val avatar: Int = 0,
    val hat: String = "none",
    val hats: Set<String> = setOf("none"),
    val notifyOn: Boolean = true,
    val soundOn: Boolean = true,
    val buzzOn: Boolean = true,
    /** Less motion: no shaking, flashing or big bursts. */
    val calmOn: Boolean = false,
    /** Moss steps in front of a scroll app with a way out. Needs the "display over apps" permission. */
    val stepInOn: Boolean = true,
    /** Last known longitude from coarse location. Only used to sanity-check the phone's timezone. */
    val lon: Double? = null,
    val lonAt: Long = 0,
    val createdAt: Long = 0,
    /** notification key -> last time it fired (ms). Keeps pings from spamming. */
    val notified: Map<String, Long> = emptyMap(),
    val totalSlips: Int = 0,
)

@Serializable
data class Account(
    val name: String,
    val email: String,
    /** "email" or "google" */
    val provider: String,
    val createdAt: Long = 0,
)

@Serializable
data class ScanRec(
    val pass: Boolean,
    val score: Int,
    val at: Long,
    /** engine.Kind name, e.g. BANKING */
    val kind: String = "",
    /** engine.Side name: ALLOW or BLOCK (older saves may still say UNSURE until the next scan) */
    val side: String = "",
    val label: String = "",
    val why: String = "",
    val ver: Int = 0,
)

/** The raw state machine of the phone as of [cursor]. */
@Serializable
data class Track(
    val permitted: Boolean = false,
    val cursor: Long = 0,
    val lastEventTs: Long = 0,
    val lastKeys: Set<String> = emptySet(),
    val screenOn: Boolean = true,
    val keyguard: Boolean = false,
    val resumed: Set<String> = emptySet(),
    /** Sleep Shield: starts 10 PM, ends at the first phone-on at/after 4 AM. */
    val shield: Boolean = false,
    /** Minutes of distracting use in the current "episode". */
    val burstMin: Double = 0.0,
    val quietMin: Double = 0.0,
    /** True once the 15-second slip has fired for this episode. */
    val penalized: Boolean = false,
    val lastSyncAt: Long = 0,
)

@Serializable
data class Forge(
    /** Charge in minutes. Can be negative (debt). */
    val charge: Double = 0.0,
    val notifiedTier: Int = -1,
    val packsSinceEpic: Int = 0,
    val packsSinceMythic: Int = 0,
    val totalPacks: Int = 0,
    val lastSlipAt: Long = 0,
    val lastSlipLost: Double = 0.0,
    val lastSlipGuarded: Boolean = false,
)

@Serializable
data class Day(
    val id: Long = 0,
    val charged: Double = 0.0,
    val screenOn: Double = 0.0,
    val distract: Double = 0.0,
    val drain: Double = 0.0,
    val nightScreen: Double = 0.0,
    val slips: Int = 0,
    val bestStreakH: Int = 0,
    val packs: Int = 0,
    val newCards: Int = 0,
    val rareFinds: Int = 0,
    val scans: Int = 0,
    val claimed: Set<String> = emptySet(),
    val perApp: Map<String, Double> = emptyMap(),
    val trips: Int = 0,
    val bestTripMin: Int = 0,
    /** Times a scroll app was opened and closed again on Moss's word. */
    val turnBacks: Int = 0,
)

@Serializable
data class DayRec(
    val id: Long,
    val charged: Double,
    val screenOn: Double,
    val distract: Double,
    val slips: Int,
    val drain: Double,
    val top: Map<String, Double> = emptyMap(),
)

@Serializable
data class Col(
    val cards: Map<String, CardRec> = emptyMap(),
    val shards: Int = 0,
    val totalPulled: Int = 0,
)

@Serializable
data class CardRec(
    val count: Int = 0,
    /** Lowest serial number you own for this card. 0 = no serial (Common or crafted). */
    val bestSerial: Int = 0,
    /** 0 Standard, 1 Foil, 2 Holo */
    val bestFinish: Int = 0,
    val first: Long = 0,
)

@Serializable
data class LeagueState(
    val tier: Int = 0,
    val weekId: Long = 0,
    val weekXp: Double = 0.0,
    val lastResult: String = "",
)
