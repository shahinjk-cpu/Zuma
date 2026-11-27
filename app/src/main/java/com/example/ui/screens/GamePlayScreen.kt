package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.TempleAudioEngine
import com.example.data.cloud.DuelRoom
import com.example.data.local.PlayerProfileEntity
import com.example.game.EngineCallbacks
import com.example.game.ExplosionEffect
import com.example.game.GamePhase
import com.example.game.MarbleSkin
import com.example.game.PowerUpType
import com.example.game.TempleLevels
import com.example.game.TurretSkin
import com.example.game.ZumaEngine
import com.example.i18n.LocalStrings
import com.example.ui.canvas.drawZumaArena
import com.example.ui.components.GoldActionButton
import com.example.ui.components.SecondaryTempleButton
import com.example.ui.components.TempleCard
import com.example.ui.theme.BrightTurquoise
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JungleDeep
import com.example.ui.theme.JungleNight
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.RadiantRuby
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleGoldBright
import com.example.ui.theme.TempleMossBorder
import com.example.ui.theme.TempleStone
import com.example.ui.theme.VividEmerald
import com.example.viewmodel.DuelMatchRequest
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
fun GamePlayScreen(
    levelId: Int,
    profile: PlayerProfileEntity,
    audioEngine: TempleAudioEngine,
    duelRequest: DuelMatchRequest? = null,
    liveDuelRoom: DuelRoom? = null,
    currentUserId: String? = null,
    challengeTargetScore: Int? = null,
    challengeTargetName: String? = null,
    onConsumePowerUp: (PowerUpType) -> Boolean,
    onCampaignFinished: (levelId: Int, score: Int, stars: Int, goldEarned: Int, victory: Boolean) -> Unit,
    onReportDuelProgress: (roomCode: String, isHost: Boolean, score: Int, combo: Int, danger: Int, attacksSent: Int, finished: Boolean, finalStatus: String?, winnerUid: String?) -> Unit,
    onDuelOutcomeRecorded: (won: Boolean, draw: Boolean, score: Int) -> Unit,
    onPlayNextLevel: (Int) -> Unit,
    onExit: () -> Unit
) {
    val strings = LocalStrings.current
    val levelConfig = remember(levelId) { TempleLevels.byId(levelId) }
    val turretSkin = remember(profile.equippedTurretSkin) { TurretSkin.fromId(profile.equippedTurretSkin) }
    val marbleSkin = remember(profile.equippedMarbleSkin) { MarbleSkin.fromId(profile.equippedMarbleSkin) }
    val effectStyle = remember(profile.equippedEffect) { ExplosionEffect.fromId(profile.equippedEffect) }

    var restartKey by remember { mutableIntStateOf(0) }
    var attacksSent by remember(restartKey) { mutableIntStateOf(0) }
    var lastOpponentAttacksSeen by remember(restartKey) { mutableIntStateOf(0) }
    var surgeBanner by remember { mutableStateOf<Pair<String, Color>?>(null) }
    var resultRecorded by remember(restartKey) { mutableStateOf(false) }

    // Synchronized HUD readouts updated cleanly from the engine loop
    var hudTick by remember { mutableLongStateOf(0L) }
    var renderTime by remember { mutableFloatStateOf(0f) }
    var currentPhase by remember(restartKey) { mutableStateOf(GamePhase.PLAYING) }
    var earnedStars by remember(restartKey) { mutableIntStateOf(0) }
    var earnedGoldFinal by remember(restartKey) { mutableIntStateOf(0) }

    val engine = remember(levelId, duelRequest?.roomCode, restartKey) {
        val seed = duelRequest?.seed ?: Random.nextInt(1, Int.MAX_VALUE)
        ZumaEngine(
            level = levelConfig,
            seed = seed,
            duelMode = duelRequest != null,
            effectStyle = effectStyle,
            callbacks = EngineCallbacks(
                onShoot = { audioEngine.playShoot() },
                onInsert = { audioEngine.playInsert() },
                onMatch = { combo, _ -> audioEngine.playMatch(combo) },
                onPowerUp = { type -> audioEngine.playPowerUp(type) },
                onGoldGain = { audioEngine.playCoin() },
                onSendDuelAttack = {
                    attacksSent++
                    surgeBanner = strings.surgeSent to TempleGoldBright
                },
                onVictory = { finalScore, stars, gold ->
                    currentPhase = GamePhase.VICTORY
                    earnedStars = stars
                    earnedGoldFinal = gold
                    audioEngine.playVictory()
                    if (!resultRecorded) {
                        resultRecorded = true
                        if (duelRequest == null) {
                            onCampaignFinished(levelId, finalScore, stars, gold, true)
                        }
                    }
                },
                onDefeat = { finalScore ->
                    currentPhase = GamePhase.DEFEAT
                    audioEngine.playDefeat()
                    if (!resultRecorded) {
                        resultRecorded = true
                        if (duelRequest == null) {
                            onCampaignFinished(levelId, finalScore, 0, 15, false)
                        }
                    }
                }
            )
        )
    }

    BackHandler {
        if (currentPhase == GamePhase.PLAYING) {
            engine.phase = GamePhase.PAUSED
            currentPhase = GamePhase.PAUSED
        } else {
            onExit()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioEngine.dangerLevel = 0f
        }
    }

    // React to opponent surge attacks in real time during 1v1 Duel
    LaunchedEffect(liveDuelRoom?.hostAttacks, liveDuelRoom?.guestAttacks, duelRequest) {
        if (duelRequest != null && liveDuelRoom != null) {
            val oppAttacks = if (duelRequest.isHost) liveDuelRoom.guestAttacks.toInt() else liveDuelRoom.hostAttacks.toInt()
            if (oppAttacks > lastOpponentAttacksSeen) {
                lastOpponentAttacksSeen = oppAttacks
                engine.applyOpponentAttack()
                surgeBanner = strings.surgeIncoming to RadiantRuby
            }
        }
    }

    // Clear surge banner cleanly after 2 seconds
    LaunchedEffect(surgeBanner) {
        if (surgeBanner != null) {
            kotlinx.coroutines.delay(2000L)
            surgeBanner = null
        }
    }

    // Report duel progress at ~2Hz and resolve winner when either player finishes
    LaunchedEffect(engine, duelRequest, currentPhase, liveDuelRoom?.status) {
        if (duelRequest == null) return@LaunchedEffect
        val myUid = currentUserId ?: return@LaunchedEffect
        var lastReportTime = 0f
        while (true) {
            kotlinx.coroutines.delay(450L)
            val room = liveDuelRoom
            val isFinishedNow = engine.phase == GamePhase.VICTORY || engine.phase == GamePhase.DEFEAT
            val oppFinished = room != null && (if (duelRequest.isHost) room.guestFinished else room.hostFinished)
            val oppScore = if (room == null) 0 else (if (duelRequest.isHost) room.guestScore.toInt() else room.hostScore.toInt())

            if (room?.status == "FINISHED" && engine.phase == GamePhase.PLAYING) {
                engine.phase = GamePhase.VICTORY
                currentPhase = GamePhase.VICTORY
            }

            if (isFinishedNow) {
                val shouldClose = oppFinished || engine.phase == GamePhase.DEFEAT || engine.duelTimeRemaining <= 0f
                val oppUid = if (duelRequest.isHost) room?.guestUid.orEmpty() else room?.hostUid.orEmpty()
                val winner = when {
                    engine.phase == GamePhase.DEFEAT -> oppUid
                    engine.score > oppScore -> myUid
                    engine.score < oppScore -> oppUid
                    else -> "DRAW"
                }
                onReportDuelProgress(
                    duelRequest.roomCode,
                    duelRequest.isHost,
                    engine.score,
                    engine.maxCombo,
                    engine.dangerPercent,
                    attacksSent,
                    true,
                    if (shouldClose) "FINISHED" else null,
                    if (shouldClose) winner else null
                )
                if (!resultRecorded) {
                    resultRecorded = true
                    onDuelOutcomeRecorded(winner == myUid, winner == "DRAW", engine.score)
                }
                break
            } else if (engine.elapsedSeconds - lastReportTime >= 0.45f) {
                lastReportTime = engine.elapsedSeconds
                onReportDuelProgress(
                    duelRequest.roomCode,
                    duelRequest.isHost,
                    engine.score,
                    engine.maxCombo,
                    engine.dangerPercent,
                    attacksSent,
                    false,
                    null,
                    null
                )
            }
        }
    }

    // 60fps Fixed-Clamped Frame Loop isolated to Canvas + lightweight tick
    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (engine.phase == GamePhase.PLAYING) {
                        engine.step(dt)
                        renderTime += dt
                        audioEngine.dangerLevel = (engine.dangerPercent / 100f).coerceIn(0f, 1f)
                    }
                    hudTick = engine.frameCounter
                }
                lastNanos = frameNanos
            }
        }
    }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current

    fun handleUsePowerUp(type: PowerUpType) {
        if (engine.phase != GamePhase.PLAYING) return
        if (onConsumePowerUp(type)) {
            engine.activatePowerUp(type)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleNight)
            .safeDrawingPadding()
    ) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Playfield Arena on left/center
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    ZumaPlayfieldSurface(
                        engine = engine,
                        turretSkin = turretSkin,
                        marbleSkin = marbleSkin,
                        effectStyle = effectStyle,
                        renderTime = renderTime,
                        hudTick = hudTick,
                        canvasSize = canvasSize,
                        onSizeChanged = { canvasSize = it },
                        densityScale = density.density
                    )
                }
                // Sleek Side HUD Panel on tablets/ChromeOS
                Column(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight()
                        .background(TempleStone.copy(alpha = 0.92f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    TopGameplayHud(
                        engine = engine,
                        hudTick = hudTick,
                        duelRequest = duelRequest,
                        liveDuelRoom = liveDuelRoom,
                        challengeTargetName = challengeTargetName,
                        challengeTargetScore = challengeTargetScore,
                        onPause = {
                            engine.phase = GamePhase.PAUSED
                            currentPhase = GamePhase.PAUSED
                        }
                    )
                    PowerUpDeck(
                        profile = profile,
                        engine = engine,
                        hudTick = hudTick,
                        onSwap = { engine.swapOrbs() },
                        onUsePowerUp = ::handleUsePowerUp,
                        vertical = true
                    )
                }
            }
        } else {
            // Mobile Portrait Full-Viewport Game Shell (>85% unobstructed playfield!)
            Column(modifier = Modifier.fillMaxSize()) {
                TopGameplayHud(
                    engine = engine,
                    hudTick = hudTick,
                    duelRequest = duelRequest,
                    liveDuelRoom = liveDuelRoom,
                    challengeTargetName = challengeTargetName,
                    challengeTargetScore = challengeTargetScore,
                    onPause = {
                        engine.phase = GamePhase.PAUSED
                        currentPhase = GamePhase.PAUSED
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    ZumaPlayfieldSurface(
                        engine = engine,
                        turretSkin = turretSkin,
                        marbleSkin = marbleSkin,
                        effectStyle = effectStyle,
                        renderTime = renderTime,
                        hudTick = hudTick,
                        canvasSize = canvasSize,
                        onSizeChanged = { canvasSize = it },
                        densityScale = density.density
                    )

                    surgeBanner?.let { (text, color) ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(JungleNight.copy(alpha = 0.88f))
                                .border(1.5.dp, color, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(text = text, style = MaterialTheme.typography.labelLarge, color = color)
                        }
                    }
                }

                PowerUpDeck(
                    profile = profile,
                    engine = engine,
                    hudTick = hudTick,
                    onSwap = { engine.swapOrbs() },
                    onUsePowerUp = ::handleUsePowerUp,
                    vertical = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        // Modals: Pause, Victory, Defeat, or 1v1 Duel Result
        if (currentPhase != GamePhase.PLAYING) {
            GameOverlayModal(
                phase = currentPhase,
                levelId = levelId,
                score = engine.score,
                maxCombo = engine.maxCombo,
                stars = earnedStars,
                goldEarned = earnedGoldFinal,
                duelRequest = duelRequest,
                liveDuelRoom = liveDuelRoom,
                currentUserId = currentUserId,
                onResume = {
                    engine.phase = GamePhase.PLAYING
                    currentPhase = GamePhase.PLAYING
                },
                onRestart = {
                    restartKey++
                },
                onNextLevel = {
                    val next = (levelId + 1).coerceAtMost(TempleLevels.all.size)
                    onPlayNextLevel(next)
                },
                onExit = onExit
            )
        }
    }
}

@Composable
private fun ZumaPlayfieldSurface(
    engine: ZumaEngine,
    turretSkin: TurretSkin,
    marbleSkin: MarbleSkin,
    effectStyle: ExplosionEffect,
    renderTime: Float,
    hudTick: Long,
    canvasSize: IntSize,
    onSizeChanged: (IntSize) -> Unit,
    densityScale: Float
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged(onSizeChanged)
            .pointerInput(engine) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val arena = min(w, h)
                    val ox = (w - arena) * 0.5f
                    val oy = (h - arena) * 0.5f

                    val downNx = (down.position.x - ox) / arena
                    val downNy = (down.position.y - oy) / arena
                    val distToTurret = hypot(
                        downNx - engine.level.turretPos.x,
                        downNy - engine.level.turretPos.y
                    )
                    val tappedTurret = distToTurret < 0.11f
                    if (!tappedTurret) {
                        engine.aimAt(downNx, downNy)
                    }

                    var lastPos = down.position
                    var movedFar = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        lastPos = change.position
                        if (!change.pressed) {
                            if (tappedTurret && !movedFar) {
                                engine.swapOrbs()
                            } else {
                                val nx = (lastPos.x - ox) / arena
                                val ny = (lastPos.y - oy) / arena
                                engine.aimAt(nx, ny)
                                engine.fireShot()
                            }
                            break
                        } else {
                            val moveDist = hypot(lastPos.x - down.position.x, lastPos.y - down.position.y)
                            if (moveDist > 22f) movedFar = true
                            if (!tappedTurret || movedFar) {
                                val nx = (lastPos.x - ox) / arena
                                val ny = (lastPos.y - oy) / arena
                                engine.aimAt(nx, ny)
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("zuma_playfield_canvas")
        ) {
            // Read hudTick so Canvas redraws smoothly every simulation tick
            @Suppress("UNUSED_EXPRESSION")
            hudTick
            drawZumaArena(
                engine = engine,
                turretSkin = turretSkin,
                marbleSkin = marbleSkin,
                effectStyle = effectStyle,
                timeSec = renderTime
            )
        }

        // Floating Score & Combo Popups positioned over arena coordinates
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            val arena = min(canvasSize.width, canvasSize.height).toFloat()
            val ox = (canvasSize.width - arena) * 0.5f
            val oy = (canvasSize.height - arena) * 0.5f
            @Suppress("UNUSED_EXPRESSION")
            hudTick
            engine.popups.forEach { pop ->
                val progress = 1f - (pop.life / pop.maxLife).coerceIn(0f, 1f)
                val px = (ox + pop.x * arena).roundToInt()
                val py = (oy + pop.y * arena - progress * 44f * densityScale).roundToInt()
                Text(
                    text = pop.text,
                    style = TabularNumberStyle.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = pop.color.copy(alpha = (1f - progress).coerceIn(0f, 1f))
                    ),
                    modifier = Modifier.offset { IntOffset(px - 32, py - 16) }
                )
            }
        }
    }
}

@Composable
private fun TopGameplayHud(
    engine: ZumaEngine,
    hudTick: Long,
    duelRequest: DuelMatchRequest?,
    liveDuelRoom: DuelRoom?,
    challengeTargetName: String?,
    challengeTargetScore: Int?,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_EXPRESSION")
    hudTick
    val strings = LocalStrings.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Score & Combo cluster
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text(strings.scoreLabel, style = MaterialTheme.typography.labelSmall, color = ParchmentMuted)
                    Text(
                        text = engine.score.toString(),
                        style = TabularNumberStyle.copy(fontSize = 20.sp, color = TempleGoldBright)
                    )
                }
                if (engine.currentCombo >= 2) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(RadiantRuby.copy(alpha = 0.25f))
                            .border(1.dp, RadiantRuby, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "x${engine.currentCombo}",
                            style = TabularNumberStyle.copy(fontSize = 14.sp, color = TempleGoldBright)
                        )
                    }
                }
            }

            // Gold earned + Pause button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(TempleStone)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = TempleGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "+${engine.earnedGold}",
                        style = TabularNumberStyle.copy(fontSize = 13.sp, color = TempleGoldBright)
                    )
                }

                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .testTag("game_pause_btn")
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(TempleStone)
                        .border(1.dp, TempleMossBorder, CircleShape)
                ) {
                    Icon(Icons.Filled.Pause, contentDescription = strings.pause, tint = IvoryText)
                }
            }
        }

        if (duelRequest != null) {
            val oppScore = if (liveDuelRoom == null) 0 else if (duelRequest.isHost) liveDuelRoom.guestScore.toInt() else liveDuelRoom.hostScore.toInt()
            val oppDanger = if (liveDuelRoom == null) 0 else if (duelRequest.isHost) liveDuelRoom.guestDanger.toInt() else liveDuelRoom.hostDanger.toInt()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TempleStone.copy(alpha = 0.9f))
                    .border(1.dp, RadiantRuby.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${duelRequest.opponentName}: $oppScore",
                    style = TabularNumberStyle.copy(fontSize = 13.sp, color = RadiantRuby)
                )
                Text(
                    text = "${strings.timeLeft}: ${engine.duelTimeRemaining.roundToInt()}s",
                    style = TabularNumberStyle.copy(fontSize = 13.sp, color = TempleGoldBright)
                )
                Text(
                    text = "${oppDanger}%",
                    style = TabularNumberStyle.copy(fontSize = 12.sp, color = ParchmentMuted)
                )
            }
        } else {
            // Campaign progress bar (and optional friend challenge target!)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LinearProgressIndicator(
                    progress = { engine.progressFraction },
                    color = VividEmerald,
                    trackColor = TempleStone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
                if (challengeTargetScore != null && challengeTargetName != null) {
                    Text(
                        text = "${strings.challenge}: $challengeTargetName ($challengeTargetScore)",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightTurquoise
                    )
                }
            }
        }
    }
}

@Composable
private fun PowerUpDeck(
    profile: PlayerProfileEntity,
    engine: ZumaEngine,
    hudTick: Long,
    onSwap: () -> Unit,
    onUsePowerUp: (PowerUpType) -> Unit,
    vertical: Boolean,
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_EXPRESSION")
    hudTick
    val strings = LocalStrings.current

    val buttons = listOf(
        PowerButtonSpec(PowerUpType.BOMB, strings.powerBomb, profile.powerUpBomb, engine.bombArmed, Icons.Filled.LocalFireDepartment, RadiantRuby),
        PowerButtonSpec(PowerUpType.SLOW, strings.powerSlow, profile.powerUpSlow, engine.slowTimer > 0f, Icons.Filled.AcUnit, BrightTurquoise),
        PowerButtonSpec(PowerUpType.LASER, strings.powerLaser, profile.powerUpLaser, engine.laserTimer > 0f, Icons.Filled.Flare, TempleGoldBright),
        PowerButtonSpec(PowerUpType.REVERSE, strings.powerReverse, profile.powerUpReverse, engine.reverseTimer > 0f, Icons.Filled.FastRewind, VividEmerald)
    )

    if (vertical) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SecondaryTempleButton(
                text = strings.swapHint,
                icon = Icons.Filled.SwapHoriz,
                accentColor = TempleGold,
                onClick = onSwap,
                modifier = Modifier.fillMaxWidth(),
                testTagName = "swap_orb_btn"
            )
            buttons.forEach { spec ->
                PowerUpChip(
                    spec = spec,
                    onClick = { onUsePowerUp(spec.type) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onSwap,
                modifier = Modifier
                    .testTag("swap_orb_btn")
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(TempleStone)
                    .border(1.dp, TempleGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = strings.swapHint, tint = TempleGoldBright)
            }
            buttons.forEach { spec ->
                PowerUpChip(
                    spec = spec,
                    onClick = { onUsePowerUp(spec.type) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private data class PowerButtonSpec(
    val type: PowerUpType,
    val label: String,
    val count: Int,
    val active: Boolean,
    val icon: ImageVector,
    val color: Color
)

@Composable
private fun PowerUpChip(
    spec: PowerButtonSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabled = spec.count > 0 && !spec.active
    Row(
        modifier = modifier
            .testTag("powerup_${spec.type.name.lowercase()}")
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (spec.active) spec.color.copy(alpha = 0.28f)
                else TempleStone.copy(alpha = if (enabled) 0.95f else 0.45f)
            )
            .border(
                1.2.dp,
                if (spec.active || enabled) spec.color.copy(alpha = 0.8f) else TempleMossBorder,
                RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = spec.label,
            tint = if (enabled || spec.active) spec.color else ParchmentMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "${spec.count}",
            style = TabularNumberStyle.copy(
                fontSize = 13.sp,
                color = if (enabled || spec.active) IvoryText else ParchmentMuted
            )
        )
    }
}

@Composable
private fun GameOverlayModal(
    phase: GamePhase,
    levelId: Int,
    score: Int,
    maxCombo: Int,
    stars: Int,
    goldEarned: Int,
    duelRequest: DuelMatchRequest?,
    liveDuelRoom: DuelRoom?,
    currentUserId: String?,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onNextLevel: () -> Unit,
    onExit: () -> Unit
) {
    val strings = LocalStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JungleNight.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        TempleCard(
            borderColor = when (phase) {
                GamePhase.VICTORY -> TempleGoldBright
                GamePhase.DEFEAT -> RadiantRuby
                else -> VividEmerald
            },
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val heading = when {
                    phase == GamePhase.PAUSED -> strings.pause
                    duelRequest != null -> {
                        val oppScore = if (liveDuelRoom == null) 0 else if (duelRequest.isHost) liveDuelRoom.guestScore.toInt() else liveDuelRoom.hostScore.toInt()
                        val winnerUid = liveDuelRoom?.winnerUid.orEmpty()
                        when {
                            winnerUid == currentUserId || (winnerUid.isEmpty() && score > oppScore && phase == GamePhase.VICTORY) -> strings.duelVictory
                            winnerUid == "DRAW" || (winnerUid.isEmpty() && score == oppScore) -> strings.duelDraw
                            else -> strings.duelDefeat
                        }
                    }
                    phase == GamePhase.VICTORY -> strings.victory
                    else -> strings.defeat
                }

                Text(
                    text = heading,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (phase == GamePhase.DEFEAT) RadiantRuby else TempleGoldBright,
                    textAlign = TextAlign.Center
                )

                if (phase == GamePhase.VICTORY && duelRequest == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (i in 1..3) {
                            Icon(
                                imageVector = if (i <= stars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = null,
                                tint = if (i <= stars) TempleGoldBright else TempleMossBorder,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }
                }

                if (phase != GamePhase.PAUSED) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(JungleDeep)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.scoreLabel, style = MaterialTheme.typography.labelSmall, color = ParchmentMuted)
                            Text(score.toString(), style = TabularNumberStyle.copy(fontSize = 20.sp, color = TempleGoldBright))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.comboLabel, style = MaterialTheme.typography.labelSmall, color = ParchmentMuted)
                            Text("x$maxCombo", style = TabularNumberStyle.copy(fontSize = 20.sp, color = VividEmerald))
                        }
                        if (duelRequest == null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(strings.goldLabel, style = MaterialTheme.typography.labelSmall, color = ParchmentMuted)
                                Text("+$goldEarned", style = TabularNumberStyle.copy(fontSize = 20.sp, color = TempleGold))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                when (phase) {
                    GamePhase.PAUSED -> {
                        GoldActionButton(
                            text = strings.resume,
                            icon = Icons.Filled.PlayArrow,
                            onClick = onResume,
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "modal_resume_btn"
                        )
                        if (duelRequest == null) {
                            SecondaryTempleButton(
                                text = strings.restart,
                                icon = Icons.Filled.Refresh,
                                accentColor = TempleGold,
                                onClick = onRestart,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        SecondaryTempleButton(
                            text = strings.exitToMenu,
                            accentColor = RadiantRuby,
                            onClick = onExit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GamePhase.VICTORY -> {
                        if (duelRequest == null && levelId < TempleLevels.all.size) {
                            GoldActionButton(
                                text = strings.nextLevel,
                                icon = Icons.Filled.PlayArrow,
                                onClick = onNextLevel,
                                modifier = Modifier.fillMaxWidth(),
                                testTagName = "modal_next_level_btn"
                            )
                        }
                        if (duelRequest == null) {
                            SecondaryTempleButton(
                                text = strings.restart,
                                icon = Icons.Filled.Refresh,
                                accentColor = TempleGold,
                                onClick = onRestart,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        SecondaryTempleButton(
                            text = strings.exitToMenu,
                            accentColor = VividEmerald,
                            onClick = onExit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GamePhase.DEFEAT -> {
                        if (duelRequest == null) {
                            GoldActionButton(
                                text = strings.tryAgain,
                                icon = Icons.Filled.Refresh,
                                onClick = onRestart,
                                modifier = Modifier.fillMaxWidth(),
                                testTagName = "modal_retry_btn"
                            )
                        }
                        SecondaryTempleButton(
                            text = strings.exitToMenu,
                            accentColor = ParchmentMuted,
                            onClick = onExit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GamePhase.PLAYING -> Unit
                }
            }
        }
    }
}
