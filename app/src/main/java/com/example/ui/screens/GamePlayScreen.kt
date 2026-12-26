package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.data.SoundTheme
import com.example.ui.components.GameOverOverlay
import com.example.ui.components.PauseOverlay
import com.example.ui.components.SoundMenuOverlay
import com.example.ui.theme.ArenaGlass
import com.example.ui.theme.CoralSunset
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.ElectricSky
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.MutedMist
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.VoidIndigo

@Composable
fun GamePlayScreen(
    uiState: GameUiState,
    onFrame: (Float) -> Unit,
    onAimDrag: (Float, Float) -> Unit,
    onAimCancel: () -> Unit,
    onAimRelease: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleFastForward: () -> Unit,
    onRecallOrbs: () -> Unit,
    onRestart: () -> Unit,
    onGoHome: () -> Unit,
    onSelectSoundTheme: (SoundTheme) -> Unit,
    onPreviewSoundTheme: (SoundTheme) -> Unit
) {
    val snapshot = uiState.game
    val haptic = LocalHapticFeedback.current
    var showSoundMenu by remember { mutableStateOf(false) }

    // Trigger tactile haptics cleanly on physics event tokens
    LaunchedEffect(uiState.hapticPulseToken) {
        if (uiState.hapticPulseToken > 0 && uiState.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(uiState.hapticHeavyToken) {
        if (uiState.hapticHeavyToken > 0 && uiState.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // VSync-driven fixed-cap frame loop
    val currentOnFrame by rememberUpdatedState(onFrame)
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f else (frameNanos - lastNanos) / 1_000_000_000f
                lastNanos = frameNanos
                currentOnFrame(dt.coerceIn(0f, 0.05f))
            }
        }
    }

    // Back press closes sound menu first, pauses during play, returns home from game over/paused
    BackHandler {
        when {
            showSoundMenu -> showSoundMenu = false
            snapshot.phase == GamePhase.PAUSED -> onGoHome()
            snapshot.phase == GamePhase.GAME_OVER -> onGoHome()
            else -> onTogglePause()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(VoidIndigo, DeepSpace, VoidIndigo)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top HUD Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = ArenaGlass,
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.testTag("pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause_game),
                            tint = IvoryInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Score & Best centerpiece
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = snapshot.score.toString(),
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (snapshot.isNewBest && snapshot.score > 0) SolarAmber else IvoryInk
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = SolarAmber.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = snapshot.bestScore.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedMist
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlassBorder
                        )
                        Text(
                            text = "${stringResource(R.string.label_wave)} ${snapshot.wave}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricSky
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = ArenaGlass,
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.testTag("hud_sound_toggle")
                    ) {
                        Icon(
                            imageVector = if (uiState.soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = stringResource(R.string.cd_toggle_sound),
                            tint = if (uiState.soundEnabled) SolarAmber else MutedMist,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Main Playfield Arena with dynamic pointer drag-to-aim mapping
            var canvasSize by remember { mutableStateOf(IntSize.Zero) }
            val currentPhase by rememberUpdatedState(snapshot.phase)

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (currentPhase != GamePhase.AIMING) return@awaitEachGesture
                                val mapAndAim = { px: Float, py: Float ->
                                    if (canvasSize.width > 0 && canvasSize.height > 0) {
                                        val cellW = canvasSize.width.toFloat() / GameEngine.COLS
                                        val cellH = canvasSize.height.toFloat() / (GameEngine.ROWS + 0.45f)
                                        val cell = minOf(cellW, cellH)
                                        val boardW = cell * GameEngine.COLS
                                        val boardH = cell * GameEngine.ROWS
                                        val originX = (canvasSize.width - boardW) / 2f
                                        val originY = (canvasSize.height - (boardH + cell * 0.35f)) / 2f
                                        val bx = (px - originX) / cell
                                        val by = (py - originY) / cell
                                        onAimDrag(bx, by)
                                    }
                                }
                                mapAndAim(down.position.x, down.position.y)
                                var releasedCleanly = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        releasedCleanly = true
                                        break
                                    }
                                    change.consume()
                                    mapAndAim(change.position.x, change.position.y)
                                }
                                if (releasedCleanly) {
                                    onAimRelease()
                                } else {
                                    onAimCancel()
                                }
                            }
                        }
                        .testTag("game_arena_canvas")
                ) {
                    GameArenaCanvas(
                        snapshot = snapshot,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Live Combo Pill Floating Near Top-Center
                    androidx.compose.animation.AnimatedVisibility(
                        visible = snapshot.phase == GamePhase.FIRING && snapshot.combo >= 4,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = VoidIndigo.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, CoralSunset.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = "${snapshot.combo}× ${stringResource(R.string.label_combo).uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CoralSunset,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Friendly First-Shot Aim Pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = snapshot.phase == GamePhase.AIMING && snapshot.showAimHint && snapshot.aimPreview.isEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 120.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = GlassElevated.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    tint = SolarAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.hint_drag_to_aim),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = IvoryInk
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Rail Controls (Volley indicator, 2x Speed, Recall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ArenaGlass,
                    border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(SeafoamMint, CircleShape)
                        )
                        Text(
                            text = "${stringResource(R.string.label_orbs)} ${snapshot.volleyOrbCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = IvoryInk
                        )
                        if (snapshot.pendingExtraOrbs > 0) {
                            Text(
                                text = "+${snapshot.pendingExtraOrbs}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SeafoamMint
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = snapshot.phase == GamePhase.FIRING,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = onToggleFastForward,
                            shape = RoundedCornerShape(14.dp),
                            color = if (snapshot.fastForward) SolarAmber else ArenaGlass,
                            border = BorderStroke(
                                1.dp,
                                if (snapshot.fastForward) SolarAmber else GlassBorder
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("fast_forward_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FastForward,
                                    contentDescription = stringResource(R.string.cd_fast_forward),
                                    tint = if (snapshot.fastForward) VoidIndigo else IvoryInk,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_fast_forward),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (snapshot.fastForward) VoidIndigo else IvoryInk
                                )
                            }
                        }

                        Surface(
                            onClick = onRecallOrbs,
                            shape = RoundedCornerShape(14.dp),
                            color = ArenaGlass,
                            border = BorderStroke(1.dp, SeafoamMint.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("recall_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = stringResource(R.string.cd_recall_orbs),
                                    tint = SeafoamMint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_recall),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SeafoamMint
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = snapshot.phase == GamePhase.PAUSED && !showSoundMenu,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            PauseOverlay(
                soundEnabled = uiState.soundEnabled,
                hapticsEnabled = uiState.hapticsEnabled,
                soundTheme = uiState.soundTheme,
                onOpenSoundMenu = { showSoundMenu = true },
                onResume = onTogglePause,
                onRestart = onRestart,
                onHome = onGoHome,
                onToggleSound = onToggleSound,
                onToggleHaptics = onToggleHaptics
            )
        }

        // Sound Pack Picker Overlay
        AnimatedVisibility(
            visible = showSoundMenu,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SoundMenuOverlay(
                selectedTheme = uiState.soundTheme,
                onSelectTheme = onSelectSoundTheme,
                onPreviewTheme = onPreviewSoundTheme,
                onDismiss = { showSoundMenu = false }
            )
        }

        // Game Over Overlay
        AnimatedVisibility(
            visible = snapshot.phase == GamePhase.GAME_OVER,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            GameOverOverlay(
                snapshot = snapshot,
                onPlayAgain = onRestart,
                onHome = onGoHome
            )
        }
    }
}
