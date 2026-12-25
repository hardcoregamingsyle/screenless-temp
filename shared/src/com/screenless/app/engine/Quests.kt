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
        QuestDef("rip1", "Open a pack", "pack", 1.0, 4),
        QuestDef("trip45", "Stay locked 45 minutes in one go", "lock", 45.0, 6),
        QuestDef("trips2", "Send Moss on 2 trips", "star", 2.0, 5),
        QuestDef("charge180", "Charge 180 minutes", "bolt", 180.0, 8),
        QuestDef("trip90", "Stay locked 90 minutes in one go", "trophy", 90.0, 9),
    )

    fun forDay(dayId: Long): List<QuestDef> = POOL.shuffled(Random(dayId)).take(3)

    fun progress(q: QuestDef, d: Day): Double = when (q.id) {
        "streak3" -> d.bestStreakH.toDouble()
        "rip1" -> d.packs.toDouble()
        "trip45", "trip90" -> d.bestTripMin.toDouble()
        "trips2" -> d.trips.toDouble()
        "charge180" -> d.charged
        else -> 0.0
    }

    fun done(q: QuestDef, d: Day): Boolean = progress(q, d) >= q.target
}
