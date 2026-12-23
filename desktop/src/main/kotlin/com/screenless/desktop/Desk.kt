package com.screenless.desktop

import com.screenless.app.engine.Codes
import com.screenless.app.engine.Rules
import kotlinx.serialization.Serializable
import kotlin.math.min

/** A focus block that is running. */
@Serializable
data class Block(val goalMin: Int, val doneSec: Double = 0.0, val offSec: Double = 0.0)

/** A finished day whose code may not have been typed in yet. */
@Serializable
data class PastDay(val day: Long, val focusMin: Double, val distractMin: Double, val slips: Int)

/** Everything the laptop remembers. Only totals: no titles, no history of what was open. */
@Serializable
data class DeskState(
    val day: Long = 0,
    val focusMin: Double = 0.0,
    val distractMin: Double = 0.0,
    val slips: Int = 0,
    val blocks: Int = 0,
    val block: Block? = null,
    /** Yesterday, kept for one more day because people often type the code in the next morning. */
    val yesterday: PastDay? = null,
    val bestDayMin: Int = 0,
    val totalMin: Double = 0.0,
    /** Picked once at random, so two laptops give different codes. */
    val laptop: Int = 0,
    val pick: Int = 25,
    /** Distractions the player has switched away from their usual setting. */
    val flipped: Set<String> = emptySet(),
    val sound: Boolean = true,
    val calm: Boolean = false,
)

/** What was in front during the last tick. [own] = Screenless itself, or nothing that could be read. */
data class Seen(val distraction: String? = null, val idleSec: Int = 0, val own: Boolean = false)

enum class Ended { NONE, FINISHED, BROKEN }

data class Step(val state: DeskState, val ended: Ended = Ended.NONE, val keptMin: Int = 0)

/** The rules of the laptop side. Pure functions, like the phone's engine. */
object Desk {
    val GOALS = listOf(15, 25, 50, 90)

    /** Same patience as the phone: a wrong click is fine, staying is not. */
    const val GRACE_SEC = 15.0

    /** Reading and thinking look like idling, so the block only pauses after a good while. */
    const val IDLE_SEC = 5 * 60

    /** Watching a video needs no keyboard, so a distraction only stops counting when it has clearly been left running. */
    const val GONE_SEC = 60 * 60

    /** A longer jump than this between two ticks means the laptop was asleep. */
    const val MAX_TICK = 10.0

    fun counts(s: DeskState, id: String): Boolean = Distractions.ALL.first { it.id == id }.on != (id in s.flipped)

    fun flip(s: DeskState, id: String): DeskState = s.copy(flipped = if (id in s.flipped) s.flipped - id else s.flipped + id)

    fun start(s: DeskState): DeskState = s.copy(block = Block(s.pick))

    fun roll(s: DeskState, today: Long): DeskState =
        if (s.day == today) s else s.copy(
            day = today, focusMin = 0.0, distractMin = 0.0, slips = 0, blocks = 0,
            yesterday = if (s.day == today - 1 && s.focusMin >= 1.0) PastDay(s.day, s.focusMin, s.distractMin, s.slips) else null,
        )

    /** While Moss's question is up, the thing it asks about is still open behind it, so it still counts. */
    fun behind(seen: Seen, asking: String?): Seen = if (asking != null && seen.own) seen.copy(distraction = asking) else seen

    fun tick(s0: DeskState, dt: Double, seen: Seen, today: Long): Step {
        val s = roll(s0, today)
        if (dt <= 0.0 || dt > MAX_TICK) return Step(s)
        val away = seen.idleSec >= IDLE_SEC
        val bad = seen.idleSec < GONE_SEC && seen.distraction != null && counts(s, seen.distraction)
        val b = s.block
        if (bad) {
            val next = s.copy(distractMin = s.distractMin + dt / 60.0)
            if (b == null) return Step(next)
            val off = b.offSec + dt
            if (off < GRACE_SEC) return Step(next.copy(block = b.copy(offSec = off)))
            return finish(next.copy(slips = s.slips + 1), b, Ended.BROKEN)
        }
        if (b == null || away) return Step(s)
        val done = b.doneSec + dt
        // Stepping back out refills the grace slowly, so hopping in and out does not add up to free scrolling.
        val block = b.copy(doneSec = done, offSec = (b.offSec - dt / 4).coerceAtLeast(0.0))
        return if (done >= b.goalMin * 60.0) finish(s, block, Ended.FINISHED) else Step(s.copy(block = block))
    }

    /** A finished block keeps every minute. A broken or stopped one keeps half. */
    private fun finish(s: DeskState, b: Block, how: Ended): Step {
        val min = min(b.doneSec / 60.0, b.goalMin.toDouble()) * (if (how == Ended.FINISHED) 1.0 else 0.5)
        val focus = s.focusMin + min
        val next = s.copy(
            focusMin = focus,
            totalMin = s.totalMin + min,
            blocks = s.blocks + (if (how == Ended.FINISHED) 1 else 0),
            bestDayMin = maxOf(s.bestDayMin, focus.toInt()),
            block = null,
        )
        return Step(next, how, min.toInt())
    }

    fun stop(s: DeskState): Step = s.block?.let { finish(s, it, Ended.BROKEN) } ?: Step(s)

    private fun code(d: PastDay, laptop: Int): String =
        Codes.desk(Codes.Desk((d.day and 63L).toInt(), d.focusMin.toInt(), d.distractMin.toInt(), d.slips, laptop))

    fun code(s: DeskState): String = code(PastDay(s.day, s.focusMin, s.distractMin, s.slips), s.laptop)

    fun yesterdaysCode(s: DeskState): String? = s.yesterday?.let { code(it, s.laptop) }

    private fun hits(focusMin: Double): Int = (min(focusMin.toInt(), Rules.DESK_CAP_MIN) * Rules.DESK_DAMAGE).toInt()

    fun hits(s: DeskState): Int = hits(s.focusMin)

    fun yesterdaysHits(s: DeskState): Int = hits(s.yesterday?.focusMin ?: 0.0)
}
