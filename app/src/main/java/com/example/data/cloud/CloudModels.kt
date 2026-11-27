package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserCloudProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Temple Explorer",
    val friendCode: String = "JADE01",
    val gold: Long = 180L,
    val highestLevel: Long = 1L,
    val bestScore: Long = 0L,
    val totalStars: Long = 0L,
    val equippedTurretSkin: String = "turret_jade_frog",
    val equippedMarbleSkin: String = "marble_classic",
    val equippedEffect: String = "fx_emerald_spark",
    val languageCode: String = "AZ",
    val ownedItems: List<String> = listOf("turret_jade_frog", "marble_classic", "fx_emerald_spark"),
    val powerUpBomb: Long = 2L,
    val powerUpSlow: Long = 2L,
    val powerUpLaser: Long = 2L,
    val powerUpReverse: Long = 1L,
    val levelStars: Map<String, Long> = emptyMap(),
    val levelScores: Map<String, Long> = emptyMap(),
    val friendUids: List<String> = emptyList(),
    val duelWins: Long = 0L,
    val duelPlayed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Temple Explorer",
    val friendCode: String = "JADE01",
    val bestScore: Long = 0L,
    val highestLevel: Long = 1L,
    val totalStars: Long = 0L,
    val duelWins: Long = 0L,
    val equippedTurretSkin: String = "turret_jade_frog",
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DuelRoom(
    @DocumentId val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val guestUid: String = "",
    val guestName: String = "",
    val memberUids: List<String> = emptyList(),
    val levelId: Long = 1L,
    val seed: Long = 1L,
    val status: String = "WAITING",
    val hostScore: Long = 0L,
    val guestScore: Long = 0L,
    val hostCombo: Long = 0L,
    val guestCombo: Long = 0L,
    val hostDanger: Long = 0L,
    val guestDanger: Long = 0L,
    val hostAttacks: Long = 0L,
    val guestAttacks: Long = 0L,
    val hostFinished: Boolean = false,
    val guestFinished: Boolean = false,
    val winnerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
