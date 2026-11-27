package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Temple Explorer",
    val friendCode: String = "JADE01",
    val gold: Int = 180,
    val highestLevel: Int = 1,
    val bestScore: Int = 0,
    val equippedTurretSkin: String = "turret_jade_frog",
    val equippedMarbleSkin: String = "marble_classic",
    val equippedEffect: String = "fx_emerald_spark",
    val languageCode: String = "AZ",
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val ownedItemsCsv: String = "turret_jade_frog,marble_classic,fx_emerald_spark",
    val powerUpBomb: Int = 2,
    val powerUpSlow: Int = 2,
    val powerUpLaser: Int = 2,
    val powerUpReverse: Int = 1,
    val friendUidsCsv: String = "",
    val duelWins: Int = 0,
    val duelPlayed: Int = 0,
    val lastDailyClaimEpochDay: Long = 0L,
    val lastSyncedAt: Long = 0L
) {
    fun ownedItemSet(): Set<String> =
        ownedItemsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun friendUidSet(): Set<String> =
        friendUidsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

@Entity(tableName = "level_progress")
data class LevelProgressEntity(
    @PrimaryKey val levelId: Int,
    val bestScore: Int = 0,
    val stars: Int = 0,
    val completed: Boolean = false
)
