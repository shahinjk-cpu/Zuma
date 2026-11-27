package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.LevelProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import kotlin.random.Random

data class MergedSyncResult(
    val profile: PlayerProfileEntity,
    val levels: List<LevelProgressEntity>
)

/**
 * Authenticated Firestore repository for cloud profile sync, global/friends leaderboards,
 * and real-time 1v1 duel rooms. Always uses the named R.string.firestore_database_id.
 */
class CloudSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun syncProfileBidirectional(
        localProfile: PlayerProfileEntity,
        localLevels: List<LevelProgressEntity>
    ): Result<MergedSyncResult> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val userPath = "users/$uid"
        val boardPath = "leaderboards/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val remote = if (snap.exists()) {
                snap.toObject(UserCloudProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            val mergedLevelsMap = HashMap<Int, LevelProgressEntity>()
            for (lvl in localLevels) {
                mergedLevelsMap[lvl.levelId] = lvl
            }
            if (remote != null) {
                val allLevelIds = (remote.levelStars.keys + remote.levelScores.keys)
                    .mapNotNull { it.toIntOrNull() }
                for (lvlId in allLevelIds) {
                    val remoteStars = (remote.levelStars[lvlId.toString()] ?: 0L).toInt().coerceIn(0, 3)
                    val remoteScore = (remote.levelScores[lvlId.toString()] ?: 0L).toInt().coerceAtLeast(0)
                    val cur = mergedLevelsMap[lvlId]
                    mergedLevelsMap[lvlId] = LevelProgressEntity(
                        levelId = lvlId,
                        bestScore = max(cur?.bestScore ?: 0, remoteScore),
                        stars = max(cur?.stars ?: 0, remoteStars),
                        completed = (cur?.completed == true) || remoteStars > 0
                    )
                }
            }

            val mergedOwned = (localProfile.ownedItemSet() + (remote?.ownedItems ?: emptyList()))
                .filter { it.isNotBlank() }
                .take(50)
            val mergedFriends = (localProfile.friendUidSet() + (remote?.friendUids ?: emptyList()))
                .filter { it.isNotBlank() && it != uid }
                .take(50)

            val googleName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            val resolvedName = when {
                localProfile.displayName != "Temple Explorer" && localProfile.displayName.isNotBlank() ->
                    localProfile.displayName
                remote != null && remote.displayName.isNotBlank() -> remote.displayName
                googleName != null -> googleName
                else -> "Temple Explorer"
            }.trim().take(40).ifBlank { "Temple Explorer" }

            val resolvedFriendCode = (remote?.friendCode?.takeIf { it.length in 6..12 }
                ?: localProfile.friendCode.takeIf { it.length in 6..12 }
                ?: generateCode(6)).uppercase()

            val mergedLevels = mergedLevelsMap.values.sortedBy { it.levelId }
            val totalStars = mergedLevels.sumOf { it.stars }.coerceIn(0, 150)
            val mergedGold = if (remote != null && localProfile.lastSyncedAt == 0L) {
                max(localProfile.gold, remote.gold.toInt())
            } else {
                localProfile.gold.coerceIn(0, 10_000_000)
            }
            val mergedHighestLevel = max(localProfile.highestLevel, (remote?.highestLevel ?: 1L).toInt()).coerceIn(1, 50)
            val mergedBestScore = max(localProfile.bestScore, (remote?.bestScore ?: 0L).toInt()).coerceIn(0, 100_000_000)
            val mergedDuelWins = max(localProfile.duelWins, (remote?.duelWins ?: 0L).toInt()).coerceIn(0, 100_000)
            val mergedDuelPlayed = max(localProfile.duelPlayed, (remote?.duelPlayed ?: 0L).toInt()).coerceIn(0, 100_000)

            val mergedProfile = localProfile.copy(
                displayName = resolvedName,
                friendCode = resolvedFriendCode,
                gold = mergedGold,
                highestLevel = mergedHighestLevel,
                bestScore = mergedBestScore,
                ownedItemsCsv = mergedOwned.joinToString(","),
                friendUidsCsv = mergedFriends.joinToString(","),
                duelWins = mergedDuelWins,
                duelPlayed = mergedDuelPlayed,
                lastSyncedAt = System.currentTimeMillis()
            )

            val levelStarsMap = mergedLevels.associate { it.levelId.toString() to it.stars }
            val levelScoresMap = mergedLevels.associate { it.levelId.toString() to it.bestScore }

            val profileUpdateFields = mapOf(
                "displayName" to mergedProfile.displayName,
                "friendCode" to mergedProfile.friendCode,
                "gold" to mergedProfile.gold,
                "highestLevel" to mergedProfile.highestLevel,
                "bestScore" to mergedProfile.bestScore,
                "totalStars" to totalStars,
                "equippedTurretSkin" to mergedProfile.equippedTurretSkin,
                "equippedMarbleSkin" to mergedProfile.equippedMarbleSkin,
                "equippedEffect" to mergedProfile.equippedEffect,
                "languageCode" to mergedProfile.languageCode,
                "ownedItems" to mergedOwned,
                "powerUpBomb" to mergedProfile.powerUpBomb.coerceIn(0, 999),
                "powerUpSlow" to mergedProfile.powerUpSlow.coerceIn(0, 999),
                "powerUpLaser" to mergedProfile.powerUpLaser.coerceIn(0, 999),
                "powerUpReverse" to mergedProfile.powerUpReverse.coerceIn(0, 999),
                "levelStars" to levelStarsMap,
                "levelScores" to levelScoresMap,
                "friendUids" to mergedFriends,
                "duelWins" to mergedProfile.duelWins,
                "duelPlayed" to mergedProfile.duelPlayed,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (snap.exists()) {
                userRef.update(profileUpdateFields).await()
            } else {
                val createPayload = profileUpdateFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                userRef.set(createPayload).await()
            }

            // Mirror public competitive stats onto /leaderboards/{uid}
            val boardRef = db.collection("leaderboards").document(uid)
            val boardSnap = boardRef.get().await()
            val boardUpdate = mapOf(
                "displayName" to mergedProfile.displayName,
                "friendCode" to mergedProfile.friendCode,
                "bestScore" to mergedProfile.bestScore,
                "highestLevel" to mergedProfile.highestLevel,
                "totalStars" to totalStars,
                "duelWins" to mergedProfile.duelWins,
                "equippedTurretSkin" to mergedProfile.equippedTurretSkin,
                "publicVisible" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (boardSnap.exists()) {
                boardRef.update(boardUpdate).await()
            } else {
                boardRef.set(
                    boardUpdate + mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(MergedSyncResult(mergedProfile, mergedLevels))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath / $boardPath")
            Result.failure(e)
        }
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboards"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicVisible", true)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.bestScore }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun findPlayerByFriendCode(friendCode: String): Result<LeaderboardEntry?> {
        val code = friendCode.trim().uppercase()
        if (code.length !in 6..12) return Result.success(null)
        return try {
            requireUserId()
            val snap = db.collection("leaderboards")
                .whereEqualTo("publicVisible", true)
                .whereEqualTo("friendCode", code)
                .limit(1)
                .get()
                .await()
            val entry = snap.documents.firstOrNull()?.toObject(
                LeaderboardEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "leaderboards")
            Result.failure(e)
        }
    }

    suspend fun createDuelRoom(hostName: String, levelId: Int): Result<String> {
        val roomCode = generateCode(6)
        val docPath = "duelRooms/$roomCode"
        return try {
            val uid = requireUserId()
            val safeName = hostName.trim().take(40).ifBlank { "Temple Explorer" }
            val safeLevel = levelId.coerceIn(1, 8)
            val seed = Random.nextInt(1000, Int.MAX_VALUE)

            val payload = mapOf(
                "hostUid" to uid,
                "hostName" to safeName,
                "guestUid" to "",
                "guestName" to "",
                "memberUids" to listOf(uid),
                "levelId" to safeLevel,
                "seed" to seed,
                "status" to "WAITING",
                "hostScore" to 0,
                "guestScore" to 0,
                "hostCombo" to 0,
                "guestCombo" to 0,
                "hostDanger" to 0,
                "guestDanger" to 0,
                "hostAttacks" to 0,
                "guestAttacks" to 0,
                "hostFinished" to false,
                "guestFinished" to false,
                "winnerUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("duelRooms").document(roomCode).set(payload).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinDuelRoom(rawCode: String, guestName: String): Result<DuelRoom> {
        val roomCode = rawCode.trim().uppercase()
        if (!roomCode.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("INVALID_CODE"))
        }
        val docPath = "duelRooms/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("duelRooms").document(roomCode)
            val snap = ref.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("ROOM_NOT_FOUND"))
            }
            val room = snap.toObject(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("ROOM_NOT_FOUND"))
            if (room.hostUid == uid) {
                return Result.failure(IllegalStateException("OWN_ROOM"))
            }
            if (room.status != "WAITING" || room.guestUid.isNotEmpty()) {
                return Result.failure(IllegalStateException("ROOM_NOT_FOUND"))
            }
            val safeGuest = guestName.trim().take(40).ifBlank { "Challenger" }
            ref.update(
                mapOf(
                    "guestUid" to uid,
                    "guestName" to safeGuest,
                    "memberUids" to listOf(room.hostUid, uid),
                    "status" to "PLAYING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                room.copy(
                    guestUid = uid,
                    guestName = safeGuest,
                    memberUids = listOf(room.hostUid, uid),
                    status = "PLAYING"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeDuelRoom(roomCode: String): Flow<DuelRoom?> = flow {
        val uid = requireUserId()
        val path = "duelRooms/$roomCode"
        emitAll(
            db.collection("duelRooms").document(roomCode)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateDuelProgress(
        roomCode: String,
        isHost: Boolean,
        score: Int,
        combo: Int,
        danger: Int,
        attacksSent: Int,
        finished: Boolean = false,
        finalStatus: String? = null,
        winnerUid: String? = null
    ): Result<Unit> {
        val docPath = "duelRooms/$roomCode"
        return try {
            requireUserId()
            val prefix = if (isHost) "host" else "guest"
            val updates = HashMap<String, Any>()
            updates["${prefix}Score"] = score.coerceIn(0, 100_000_000)
            updates["${prefix}Combo"] = combo.coerceIn(0, 999)
            updates["${prefix}Danger"] = danger.coerceIn(0, 100)
            updates["${prefix}Attacks"] = attacksSent.coerceIn(0, 999)
            updates["${prefix}Finished"] = finished
            if (finalStatus != null) updates["status"] = finalStatus
            if (winnerUid != null) updates["winnerUid"] = winnerUid
            updates["updatedAt"] = FieldValue.serverTimestamp()

            db.collection("duelRooms").document(roomCode).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingRoom(roomCode: String): Result<Unit> {
        val docPath = "duelRooms/$roomCode"
        return try {
            requireUserId()
            db.collection("duelRooms").document(roomCode).update(
                mapOf(
                    "status" to "FINISHED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun generateCode(length: Int = 6): String =
            (1..length).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")
    }
}
