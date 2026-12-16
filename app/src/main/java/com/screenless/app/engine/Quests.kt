package com.screenless.app.engine

import com.screenless.app.data.Day
import kotlin.random.Random

data class QuestDef(
    val id: String,
    val title: String,
    val icon: String,
    val target: Double,
    val reward: Int,
)

object Quests {
    const val CHEST_ID = "chest"
    const val CHEST_REWARD = 10

    val POOL = listOf(
        QuestDef("streak3", "Reach a 3-hour clean streak", "flame", 3.0, 5),
        QuestDef("rip1", "Rip a pack", "pack", 1.0, 4),
        QuestDef("new3", "Pull 3 new cards", "cards", 3.0, 5),
        QuestDef("rare1", "Pull a Rare or better", "gem", 1.0, 5),
        QuestDef("charge180", "Charge 180 minutes", "bolt", 180.0, 8),
        QuestDef("scan1", "Review an app in the Apps tab", "shield", 1.0, 3),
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
