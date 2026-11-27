package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cloud.DuelRoom
import com.example.data.local.PlayerProfileEntity
import com.example.game.TempleLevels
import com.example.i18n.LocalStrings
import com.example.ui.components.GoldActionButton
import com.example.ui.components.GoogleSignInTempleButton
import com.example.ui.components.SecondaryTempleButton
import com.example.ui.components.TempleCard
import com.example.ui.components.TempleTopBar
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
import com.example.ui.theme.VividEmerald
import com.example.viewmodel.DuelMatchRequest

@Composable
fun DuelLobbyScreen(
    profile: PlayerProfileEntity,
    currentUserId: String?,
    activeRoomCode: String?,
    activeRoom: DuelRoom?,
    duelErrorKey: String?,
    onCreateRoom: (Int) -> Unit,
    onJoinRoom: (String) -> Unit,
    onCancelRoom: () -> Unit,
    onStartLiveDuel: (DuelMatchRequest) -> Unit,
    onAuthSuccess: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        onCancelRoom()
        onBack()
    }
    val strings = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var selectedLevel by remember { mutableIntStateOf(1) }
    var joinCodeInput by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }

    // Automatically launch synchronized 1v1 Duel gameplay the instant both players are in PLAYING state
    LaunchedEffect(activeRoom?.status, activeRoomCode, currentUserId) {
        val room = activeRoom
        val code = activeRoomCode
        if (room != null && code != null && currentUserId != null && room.status == "PLAYING") {
            val isHost = room.hostUid == currentUserId
            val opponentName = if (isHost) room.guestName else room.hostName
            onStartLiveDuel(
                DuelMatchRequest(
                    roomCode = code,
                    levelId = room.levelId.toInt().coerceIn(1, TempleLevels.all.size),
                    seed = room.seed.toInt().coerceAtLeast(1),
                    isHost = isHost,
                    opponentName = opponentName.ifBlank { strings.opponentLabel }
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(JungleDeep, JungleNight)))
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TempleTopBar(
            title = strings.duelTitle,
            gold = profile.gold,
            onBack = {
                onCancelRoom()
                onBack()
            }
        )

        if (currentUserId.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                TempleCard(
                    borderColor = RadiantRuby.copy(alpha = 0.7f),
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = null,
                            tint = RadiantRuby,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = strings.authRequiredOnline,
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText,
                            textAlign = TextAlign.Center
                        )
                        GoogleSignInTempleButton(
                            onAuthSuccess = onAuthSuccess,
                            onAuthError = {}
                        )
                    }
                }
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (activeRoomCode != null && (activeRoom == null || activeRoom.status == "WAITING")) {
                // Waiting Room Card with 6-character shareable room code
                TempleCard(
                    borderColor = TempleGold,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(strings.roomCodeLabel, style = MaterialTheme.typography.labelLarge, color = ParchmentMuted)
                        Text(
                            text = activeRoomCode,
                            style = TabularNumberStyle.copy(
                                fontSize = 36.sp,
                                letterSpacing = 6.sp,
                                color = TempleGoldBright
                            )
                        )
                        SecondaryTempleButton(
                            text = if (copiedNotice) strings.codeCopied else strings.copyCode,
                            icon = Icons.Filled.ContentCopy,
                            accentColor = BrightTurquoise,
                            onClick = {
                                clipboard.setText(AnnotatedString(activeRoomCode))
                                copiedNotice = true
                            },
                            testTagName = "copy_room_code_btn"
                        )
                        Spacer(Modifier.height(6.dp))
                        CircularProgressIndicator(color = VividEmerald, strokeWidth = 3.dp)
                        Text(
                            text = strings.waitingOpponent,
                            style = MaterialTheme.typography.titleMedium,
                            color = VividEmerald
                        )
                        SecondaryTempleButton(
                            text = strings.cancelRoom,
                            accentColor = RadiantRuby,
                            onClick = onCancelRoom,
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "cancel_room_btn"
                        )
                    }
                }
            } else {
                // Create 1v1 Room Card
                TempleCard(
                    borderColor = TempleGold.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.createRoom,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TempleGoldBright
                        )
                        Text(
                            text = strings.selectArena,
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentMuted
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TempleLevels.all) { lvl ->
                                val isSel = lvl.id == selectedLevel
                                val arenaName = strings.arenaNames.getOrElse(lvl.id - 1) { "#${lvl.id}" }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSel) TempleGold else JungleNight)
                                        .border(
                                            1.dp,
                                            if (isSel) TempleGoldBright else TempleMossBorder,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { selectedLevel = lvl.id }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "${lvl.id}. $arenaName",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSel) JungleNight else IvoryText
                                    )
                                }
                            }
                        }
                        GoldActionButton(
                            text = strings.createRoom,
                            icon = Icons.Filled.AddCircle,
                            onClick = { onCreateRoom(selectedLevel) },
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "create_duel_room_btn"
                        )
                    }
                }

                // Join Existing 1v1 Room Card
                TempleCard(
                    borderColor = BrightTurquoise.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.joinRoom,
                            style = MaterialTheme.typography.headlineMedium,
                            color = BrightTurquoise
                        )
                        OutlinedTextField(
                            value = joinCodeInput,
                            onValueChange = { if (it.length <= 6) joinCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() } },
                            placeholder = { Text(strings.enterRoomCode) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrightTurquoise,
                                unfocusedBorderColor = TempleMossBorder,
                                focusedTextColor = IvoryText,
                                unfocusedTextColor = IvoryText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_room_code_input")
                        )

                        if (duelErrorKey != null) {
                            val errMsg = when (duelErrorKey) {
                                "OWN_ROOM" -> strings.cannotJoinOwnRoom
                                else -> strings.roomNotFound
                            }
                            Text(text = errMsg, style = MaterialTheme.typography.bodyMedium, color = RadiantRuby)
                        }

                        SecondaryTempleButton(
                            text = strings.joinRoom,
                            icon = Icons.Filled.Login,
                            accentColor = BrightTurquoise,
                            enabled = joinCodeInput.length == 6,
                            onClick = { onJoinRoom(joinCodeInput) },
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "join_duel_room_btn"
                        )
                    }
                }
            }
        }
    }
}
