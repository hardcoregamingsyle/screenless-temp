package com.screenless.app.engine

import com.screenless.app.data.Day
import kotlin.random.Random

data class QuestDef(
    val id: String,
    val title: String,
    val emoji: String,
    val target: Double,
    val reward: Int,
)

object Quests {
    const val CHEST_ID = "chest"
    const val CHEST_REWARD = 10

    val POOL = listOf(
        QuestDef("streak3", "Reach a 3-hour clean streak", "🔥", 3.0, 5),
        QuestDef("rip1", "Rip a pack", "📦", 1.0, 4),
        QuestDef("new3", "Pull 3 new cards", "🃏", 3.0, 5),
        QuestDef("rare1", "Pull a Rare or better", "💠", 1.0, 5),
        QuestDef("charge180", "Charge 180 minutes", "⚡", 180.0, 8),
        QuestDef("scan1", "Scan an app with the Gatekeeper", "🛡️", 1.0, 3),
    )

    fun forDay(dayId: Long): List<QuestDef> = POOL.shuffled(Random(dayId)).take(3)

    fun progress(q: QuestDef, d: Day): Double = when (q.id) {
        "streak3" -> d.bestStreakH.toDouble()
        "rip1" -> d.packs.toDouble()
        "new3" -> d.newCards.toDouble()
        "rare1" -> d.rareFinds.toDouble()
        "charge180" -> d.charged
        "scan1" -> d.scans.toDouble()
        else -> 0.0
    }

    fun done(q: QuestDef, d: Day): Boolean = progress(q, d) >= q.target
}
