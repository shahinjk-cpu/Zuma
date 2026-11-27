package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.cloud.AuthManager
import com.example.i18n.AppLanguage
import com.example.i18n.LocalStrings
import com.example.i18n.stringsFor
import com.example.ui.screens.DuelLobbyScreen
import com.example.ui.screens.GamePlayScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LevelSelectScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.screens.TitleScreen
import com.example.ui.theme.ZumaTempleTheme
import com.example.viewmodel.DuelMatchRequest
import com.example.viewmodel.ZumaAppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private sealed interface TempleRoute {
    data object Title : TempleRoute
    data object LevelSelect : TempleRoute
    data class Playing(
        val levelId: Int,
        val duelRequest: DuelMatchRequest? = null,
        val challengeTargetScore: Int? = null,
        val challengeTargetName: String? = null
    ) : TempleRoute
    data object Shop : TempleRoute
    data object Leaderboard : TempleRoute
    data object DuelLobby : TempleRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZumaTempleTheme {
                ZumaTempleApp()
            }
        }
    }
}

@Composable
fun ZumaTempleApp(
    viewModel: ZumaAppViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var firebaseUid by remember { mutableStateOf(Firebase.auth.currentUser?.uid) }
    var currentRoute by remember { mutableStateOf<TempleRoute>(TempleRoute.Title) }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val levelProgress by viewModel.levelProgress.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val activeDuelRoom by viewModel.activeDuelRoom.collectAsStateWithLifecycle()
    val activeRoomCode by viewModel.activeRoomCode.collectAsStateWithLifecycle()
    val duelErrorKey by viewModel.duelErrorKey.collectAsStateWithLifecycle()

    // Listen to Firebase Auth state changes and gate all Firestore operations cleanly
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val uid = auth.currentUser?.uid
            firebaseUid = uid
            viewModel.onAuthStateChanged(uid)
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    // Attempt silent Google auto sign-in on startup (falls back gracefully to offline play)
    LaunchedEffect(Unit) {
        AuthManager.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                val uid = Firebase.auth.currentUser?.uid
                firebaseUid = uid
                viewModel.onAuthStateChanged(uid)
            },
            onUnauthenticated = {
                viewModel.onAuthStateChanged(null)
            }
        )
    }

    // Pause / resume atmospheric temple music cleanly with app lifecycle
    DisposableEffect(lifecycleOwner, profile.musicEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (profile.musicEnabled) viewModel.audioEngine.startMusic()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.audioEngine.stopMusic()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activeLanguage = remember(profile.languageCode) { AppLanguage.fromCode(profile.languageCode) }
    val strings = remember(activeLanguage) { stringsFor(activeLanguage) }

    CompositionLocalProvider(LocalStrings provides strings) {
        key(firebaseUid ?: "offline") {
            when (val route = currentRoute) {
                is TempleRoute.Title -> {
                    TitleScreen(
                        profile = profile,
                        syncState = syncState,
                        isSignedIn = !firebaseUid.isNullOrBlank(),
                        canClaimDaily = viewModel.canClaimDailyGift(profile),
                        onPlayCampaign = { currentRoute = TempleRoute.LevelSelect },
                        onOpenDuel = { currentRoute = TempleRoute.DuelLobby },
                        onOpenShop = { currentRoute = TempleRoute.Shop },
                        onOpenLeaderboard = { currentRoute = TempleRoute.Leaderboard },
                        onClaimDaily = { viewModel.claimDailyGift {} },
                        onSelectLanguage = viewModel::setLanguage,
                        onToggleMusic = viewModel::setMusicEnabled,
                        onToggleSfx = viewModel::setSfxEnabled,
                        onUpdateName = viewModel::updateDisplayName,
                        onSyncNow = viewModel::syncWithCloud,
                        onAuthSuccess = {
                            val uid = Firebase.auth.currentUser?.uid
                            firebaseUid = uid
                            viewModel.onAuthStateChanged(uid)
                        },
                        onSignOut = {
                            AuthManager.signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                onBeforeSignOut = { viewModel.cancelCloudListeners() },
                                onSignOutComplete = {
                                    firebaseUid = null
                                    viewModel.onAuthStateChanged(null)
                                }
                            )
                        }
                    )
                }

                is TempleRoute.LevelSelect -> {
                    LevelSelectScreen(
                        profile = profile,
                        levelProgress = levelProgress,
                        onSelectLevel = { levelId ->
                            currentRoute = TempleRoute.Playing(levelId = levelId)
                        },
                        onBack = { currentRoute = TempleRoute.Title }
                    )
                }

                is TempleRoute.Playing -> {
                    GamePlayScreen(
                        levelId = route.levelId,
                        profile = profile,
                        audioEngine = viewModel.audioEngine,
                        duelRequest = route.duelRequest,
                        liveDuelRoom = if (route.duelRequest != null) activeDuelRoom else null,
                        currentUserId = firebaseUid,
                        challengeTargetScore = route.challengeTargetScore,
                        challengeTargetName = route.challengeTargetName,
                        onConsumePowerUp = viewModel::consumePowerUp,
                        onCampaignFinished = viewModel::recordCampaignResult,
                        onReportDuelProgress = viewModel::reportDuelProgress,
                        onDuelOutcomeRecorded = viewModel::recordDuelOutcome,
                        onPlayNextLevel = { nextId ->
                            currentRoute = TempleRoute.Playing(levelId = nextId)
                        },
                        onExit = {
                            if (route.duelRequest != null) {
                                viewModel.cancelOrLeaveDuelRoom()
                            }
                            currentRoute = TempleRoute.Title
                        }
                    )
                }

                is TempleRoute.Shop -> {
                    ShopScreen(
                        profile = profile,
                        onPurchaseOrEquip = viewModel::purchaseOrEquipItem,
                        onBack = { currentRoute = TempleRoute.Title }
                    )
                }

                is TempleRoute.Leaderboard -> {
                    LeaderboardScreen(
                        profile = profile,
                        currentUserId = firebaseUid,
                        leaderboardState = leaderboardState,
                        onAddFriend = viewModel::addFriendByCode,
                        onChallengeFriend = { entry ->
                            val targetLvl = entry.highestLevel.toInt().coerceIn(1, 8)
                            currentRoute = TempleRoute.Playing(
                                levelId = targetLvl,
                                challengeTargetScore = entry.bestScore.toInt(),
                                challengeTargetName = entry.displayName
                            )
                        },
                        onAuthSuccess = {
                            val uid = Firebase.auth.currentUser?.uid
                            firebaseUid = uid
                            viewModel.onAuthStateChanged(uid)
                        },
                        onBack = { currentRoute = TempleRoute.Title }
                    )
                }

                is TempleRoute.DuelLobby -> {
                    DuelLobbyScreen(
                        profile = profile,
                        currentUserId = firebaseUid,
                        activeRoomCode = activeRoomCode,
                        activeRoom = activeDuelRoom,
                        duelErrorKey = duelErrorKey,
                        onCreateRoom = viewModel::createDuelRoom,
                        onJoinRoom = viewModel::joinDuelRoom,
                        onCancelRoom = viewModel::cancelOrLeaveDuelRoom,
                        onStartLiveDuel = { req ->
                            currentRoute = TempleRoute.Playing(
                                levelId = req.levelId,
                                duelRequest = req
                            )
                        },
                        onAuthSuccess = {
                            val uid = Firebase.auth.currentUser?.uid
                            firebaseUid = uid
                            viewModel.onAuthStateChanged(uid)
                        },
                        onBack = {
                            viewModel.clearDuelError()
                            currentRoute = TempleRoute.Title
                        }
                    )
                }
            }
        }
    }
}
