package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TempleAudioEngine
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.DuelRoom
import com.example.data.cloud.LeaderboardEntry
import com.example.data.local.LevelProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.ZumaDatabase
import com.example.data.shop.ShopCatalog
import com.example.data.shop.ShopCategory
import com.example.game.PowerUpType
import com.example.game.TempleLevels
import com.example.i18n.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.max

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SyncState {
    OFFLINE,
    SYNCING,
    SYNCED,
    ERROR
}

enum class ShopEvent {
    PURCHASED,
    EQUIPPED,
    INSUFFICIENT_GOLD
}

data class DuelMatchRequest(
    val roomCode: String,
    val levelId: Int,
    val seed: Int,
    val isHost: Boolean,
    val opponentName: String
)

class ZumaAppViewModel(
    application: Application,
    private val db: ZumaDatabase = ZumaDatabase.getInstance(application),
    private val cloudRepoProvider: () -> CloudSyncRepository? = {
        try {
            CloudSyncRepository(application)
        } catch (_: Throwable) {
            null
        }
    }
) : AndroidViewModel(application) {

    private val dao = db.zumaDao()
    private val cloudRepo: CloudSyncRepository? by lazy { cloudRepoProvider() }
    val audioEngine: TempleAudioEngine = TempleAudioEngine()

    val profile: StateFlow<PlayerProfileEntity> = dao.observeProfile()
        .map { it ?: PlayerProfileEntity() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = PlayerProfileEntity()
        )

    val levelProgress: StateFlow<List<LevelProgressEntity>> = dao.observeLevelProgress()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()

    private val _syncState = MutableStateFlow(SyncState.OFFLINE)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _leaderboardState = MutableStateFlow<UiState<List<LeaderboardEntry>>>(UiState.Loading)
    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = _leaderboardState.asStateFlow()

    private val _activeDuelRoom = MutableStateFlow<DuelRoom?>(null)
    val activeDuelRoom: StateFlow<DuelRoom?> = _activeDuelRoom.asStateFlow()

    private val _activeRoomCode = MutableStateFlow<String?>(null)
    val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

    private val _duelErrorKey = MutableStateFlow<String?>(null)
    val duelErrorKey: StateFlow<String?> = _duelErrorKey.asStateFlow()

    private var leaderboardJob: Job? = null
    private var duelObserverJob: Job? = null

    init {
        viewModelScope.launch {
            val existing = dao.getProfileOnce()
            if (existing == null) {
                val seeded = PlayerProfileEntity(
                    friendCode = CloudSyncRepository.generateCode(6)
                )
                dao.upsertProfile(seeded)
            } else {
                audioEngine.musicEnabled = existing.musicEnabled
                audioEngine.sfxEnabled = existing.sfxEnabled
            }
        }
    }

    fun onAuthStateChanged(uid: String?) {
        if (_currentUserId.value == uid) return
        _currentUserId.value = uid
        cancelCloudListeners()
        if (uid.isNullOrBlank()) {
            _syncState.value = SyncState.OFFLINE
            _leaderboardState.value = UiState.Success(emptyList())
            _activeDuelRoom.value = null
            _activeRoomCode.value = null
        } else {
            syncWithCloud()
            startLeaderboardListener()
        }
    }

    fun cancelCloudListeners() {
        leaderboardJob?.cancel()
        leaderboardJob = null
        duelObserverJob?.cancel()
        duelObserverJob = null
    }

    fun syncWithCloud() {
        val uid = _currentUserId.value
        val repo = cloudRepo
        if (uid.isNullOrBlank() || repo == null) {
            _syncState.value = SyncState.OFFLINE
            return
        }
        viewModelScope.launch {
            _syncState.value = SyncState.SYNCING
            val localProfile = dao.getProfileOnce() ?: PlayerProfileEntity(
                friendCode = CloudSyncRepository.generateCode(6)
            )
            val localLevels = dao.getLevelProgressOnce()
            val result = repo.syncProfileBidirectional(localProfile, localLevels)
            result.fold(
                onSuccess = { merged ->
                    dao.upsertProfile(merged.profile)
                    if (merged.levels.isNotEmpty()) {
                        dao.upsertAllLevelProgress(merged.levels)
                    }
                    _syncState.value = SyncState.SYNCED
                },
                onFailure = {
                    _syncState.value = SyncState.ERROR
                }
            )
        }
    }

    private fun startLeaderboardListener() {
        val uid = _currentUserId.value
        val repo = cloudRepo
        if (uid.isNullOrBlank() || repo == null) return
        leaderboardJob?.cancel()
        _leaderboardState.value = UiState.Loading
        leaderboardJob = viewModelScope.launch {
            repo.observeLeaderboard()
                .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    emit(UiState.Error(root.message ?: "Failed to load leaderboard"))
                }
                .collect { state ->
                    _leaderboardState.value = state
                }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            dao.upsertProfile(cur.copy(languageCode = language.code))
            if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
        }
    }

    fun setMusicEnabled(enabled: Boolean) {
        audioEngine.musicEnabled = enabled
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            dao.upsertProfile(cur.copy(musicEnabled = enabled))
        }
    }

    fun setSfxEnabled(enabled: Boolean) {
        audioEngine.sfxEnabled = enabled
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            dao.upsertProfile(cur.copy(sfxEnabled = enabled))
        }
    }

    fun updateDisplayName(rawName: String) {
        val cleaned = rawName.trim().take(40)
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            dao.upsertProfile(cur.copy(displayName = cleaned))
            if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
        }
    }

    fun canClaimDailyGift(p: PlayerProfileEntity): Boolean {
        val today = System.currentTimeMillis() / 86_400_000L
        return today > p.lastDailyClaimEpochDay
    }

    fun claimDailyGift(onClaimed: () -> Unit) {
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            val today = System.currentTimeMillis() / 86_400_000L
            if (today > cur.lastDailyClaimEpochDay) {
                dao.upsertProfile(
                    cur.copy(
                        gold = cur.gold + 100,
                        lastDailyClaimEpochDay = today
                    )
                )
                audioEngine.playCoin()
                onClaimed()
                if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
            }
        }
    }

    fun recordCampaignResult(
        levelId: Int,
        score: Int,
        stars: Int,
        goldEarned: Int,
        victory: Boolean
    ) {
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            val existingLevel = dao.getLevelProgressOnce().firstOrNull { it.levelId == levelId }
            val updatedLevel = LevelProgressEntity(
                levelId = levelId,
                bestScore = max(existingLevel?.bestScore ?: 0, score),
                stars = max(existingLevel?.stars ?: 0, if (victory) stars else 0),
                completed = (existingLevel?.completed == true) || victory
            )
            dao.upsertLevelProgress(updatedLevel)

            val nextUnlocked = if (victory) {
                max(cur.highestLevel, (levelId + 1).coerceAtMost(TempleLevels.all.size))
            } else {
                cur.highestLevel
            }
            dao.upsertProfile(
                cur.copy(
                    gold = (cur.gold + goldEarned).coerceAtMost(10_000_000),
                    highestLevel = nextUnlocked,
                    bestScore = max(cur.bestScore, score)
                )
            )
            if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
        }
    }

    fun consumePowerUp(type: PowerUpType): Boolean {
        val cur = profile.value
        val available = when (type) {
            PowerUpType.BOMB -> cur.powerUpBomb
            PowerUpType.SLOW -> cur.powerUpSlow
            PowerUpType.LASER -> cur.powerUpLaser
            PowerUpType.REVERSE -> cur.powerUpReverse
        }
        if (available <= 0) return false
        viewModelScope.launch {
            val fresh = dao.getProfileOnce() ?: cur
            val updated = when (type) {
                PowerUpType.BOMB -> fresh.copy(powerUpBomb = (fresh.powerUpBomb - 1).coerceAtLeast(0))
                PowerUpType.SLOW -> fresh.copy(powerUpSlow = (fresh.powerUpSlow - 1).coerceAtLeast(0))
                PowerUpType.LASER -> fresh.copy(powerUpLaser = (fresh.powerUpLaser - 1).coerceAtLeast(0))
                PowerUpType.REVERSE -> fresh.copy(powerUpReverse = (fresh.powerUpReverse - 1).coerceAtLeast(0))
            }
            dao.upsertProfile(updated)
            if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
        }
        return true
    }

    fun purchaseOrEquipItem(itemId: String, onResult: (ShopEvent) -> Unit) {
        val item = ShopCatalog.byId(itemId) ?: return
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            val owned = cur.ownedItemSet()

            if (item.category != ShopCategory.POWERUP && (item.id in owned || item.price == 0)) {
                val equipped = when (item.category) {
                    ShopCategory.TURRET_SKIN -> cur.copy(equippedTurretSkin = item.id)
                    ShopCategory.MARBLE_SKIN -> cur.copy(equippedMarbleSkin = item.id)
                    ShopCategory.EFFECT -> cur.copy(equippedEffect = item.id)
                    ShopCategory.POWERUP -> cur
                }
                dao.upsertProfile(equipped)
                onResult(ShopEvent.EQUIPPED)
                if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
                return@launch
            }

            if (cur.gold < item.price) {
                onResult(ShopEvent.INSUFFICIENT_GOLD)
                return@launch
            }

            val updatedGold = cur.gold - item.price
            val updatedProfile = when (item.category) {
                ShopCategory.POWERUP -> when (item.powerUpType) {
                    PowerUpType.BOMB -> cur.copy(gold = updatedGold, powerUpBomb = (cur.powerUpBomb + item.packCount).coerceAtMost(999))
                    PowerUpType.SLOW -> cur.copy(gold = updatedGold, powerUpSlow = (cur.powerUpSlow + item.packCount).coerceAtMost(999))
                    PowerUpType.LASER -> cur.copy(gold = updatedGold, powerUpLaser = (cur.powerUpLaser + item.packCount).coerceAtMost(999))
                    PowerUpType.REVERSE -> cur.copy(gold = updatedGold, powerUpReverse = (cur.powerUpReverse + item.packCount).coerceAtMost(999))
                    null -> cur
                }
                ShopCategory.TURRET_SKIN -> cur.copy(
                    gold = updatedGold,
                    ownedItemsCsv = (owned + item.id).joinToString(","),
                    equippedTurretSkin = item.id
                )
                ShopCategory.MARBLE_SKIN -> cur.copy(
                    gold = updatedGold,
                    ownedItemsCsv = (owned + item.id).joinToString(","),
                    equippedMarbleSkin = item.id
                )
                ShopCategory.EFFECT -> cur.copy(
                    gold = updatedGold,
                    ownedItemsCsv = (owned + item.id).joinToString(","),
                    equippedEffect = item.id
                )
            }
            dao.upsertProfile(updatedProfile)
            audioEngine.playCoin()
            onResult(ShopEvent.PURCHASED)
            if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
        }
    }

    fun addFriendByCode(code: String, onResult: (Boolean) -> Unit) {
        val repo = cloudRepo
        val uid = _currentUserId.value
        if (repo == null || uid.isNullOrBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val found = repo.findPlayerByFriendCode(code).getOrNull()
            if (found != null && found.userId.isNotBlank() && found.userId != uid) {
                val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
                val nextFriends = (cur.friendUidSet() + found.userId).take(50)
                dao.upsertProfile(cur.copy(friendUidsCsv = nextFriends.joinToString(",")))
                syncWithCloud()
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun createDuelRoom(levelId: Int) {
        val repo = cloudRepo ?: return
        if (_currentUserId.value.isNullOrBlank()) return
        _duelErrorKey.value = null
        viewModelScope.launch {
            val name = profile.value.displayName
            val res = repo.createDuelRoom(name, levelId)
            res.fold(
                onSuccess = { code ->
                    _activeRoomCode.value = code
                    observeDuelRoom(code)
                },
                onFailure = {
                    _duelErrorKey.value = "ROOM_NOT_FOUND"
                }
            )
        }
    }

    fun joinDuelRoom(rawCode: String) {
        val repo = cloudRepo ?: return
        if (_currentUserId.value.isNullOrBlank()) return
        _duelErrorKey.value = null
        viewModelScope.launch {
            val name = profile.value.displayName
            val res = repo.joinDuelRoom(rawCode, name)
            res.fold(
                onSuccess = { room ->
                    val code = rawCode.trim().uppercase()
                    _activeRoomCode.value = code
                    _activeDuelRoom.value = room
                    observeDuelRoom(code)
                },
                onFailure = { err ->
                    _duelErrorKey.value = when (err.message) {
                        "OWN_ROOM" -> "OWN_ROOM"
                        else -> "ROOM_NOT_FOUND"
                    }
                }
            )
        }
    }

    private fun observeDuelRoom(roomCode: String) {
        val repo = cloudRepo ?: return
        duelObserverJob?.cancel()
        duelObserverJob = viewModelScope.launch {
            repo.observeDuelRoom(roomCode)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    _duelErrorKey.value = "ROOM_NOT_FOUND"
                }
                .collect { room ->
                    _activeDuelRoom.value = room
                }
        }
    }

    fun reportDuelProgress(
        roomCode: String,
        isHost: Boolean,
        score: Int,
        combo: Int,
        danger: Int,
        attacksSent: Int,
        finished: Boolean = false,
        finalStatus: String? = null,
        winnerUid: String? = null
    ) {
        val repo = cloudRepo ?: return
        if (_currentUserId.value.isNullOrBlank()) return
        viewModelScope.launch {
            repo.updateDuelProgress(
                roomCode = roomCode,
                isHost = isHost,
                score = score,
                combo = combo,
                danger = danger,
                attacksSent = attacksSent,
                finished = finished,
                finalStatus = finalStatus,
                winnerUid = winnerUid
            )
        }
    }

    fun recordDuelOutcome(won: Boolean, draw: Boolean, score: Int) {
        viewModelScope.launch {
            val cur = dao.getProfileOnce() ?: PlayerProfileEntity()
            val reward = when {
                won -> 150
                draw -> 75
                else -> 35
            }
            dao.upsertProfile(
                cur.copy(
                    gold = (cur.gold + reward).coerceAtMost(10_000_000),
                    bestScore = max(cur.bestScore, score),
                    duelWins = cur.duelWins + if (won) 1 else 0,
                    duelPlayed = cur.duelPlayed + 1
                )
            )
            if (!_currentUserId.value.isNullOrBlank()) syncWithCloud()
        }
    }

    fun cancelOrLeaveDuelRoom() {
        val code = _activeRoomCode.value
        val room = _activeDuelRoom.value
        val uid = _currentUserId.value
        duelObserverJob?.cancel()
        duelObserverJob = null
        _activeRoomCode.value = null
        _activeDuelRoom.value = null
        _duelErrorKey.value = null

        if (code != null && room != null && room.status == "WAITING" && room.hostUid == uid) {
            viewModelScope.launch {
                cloudRepo?.cancelWaitingRoom(code)
            }
        }
    }

    fun clearDuelError() {
        _duelErrorKey.value = null
    }

    override fun onCleared() {
        super.onCleared()
        cancelCloudListeners()
        audioEngine.release()
    }
}
