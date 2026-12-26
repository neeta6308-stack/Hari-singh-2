package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.AppRoute
import com.example.game.GameViewModel
import com.example.ui.screens.GamePlayScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.PrismBreakTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            PrismBreakTheme {
                val uiState by gameViewModel.uiState.collectAsStateWithLifecycle()

                Crossfade(
                    targetState = uiState.route,
                    animationSpec = tween(durationMillis = 240),
                    label = "app_route"
                ) { route ->
                    when (route) {
                        AppRoute.HOME -> HomeScreen(
                            classicBest = uiState.classicBest,
                            blitzBest = uiState.blitzBest,
                            soundEnabled = uiState.soundEnabled,
                            hapticsEnabled = uiState.hapticsEnabled,
                            soundTheme = uiState.soundTheme,
                            onStartMode = gameViewModel::startGame,
                            onToggleSound = gameViewModel::toggleSound,
                            onToggleHaptics = gameViewModel::toggleHaptics,
                            onSelectSoundTheme = gameViewModel::selectSoundTheme,
                            onPreviewSoundTheme = gameViewModel::previewSoundTheme
                        )

                        AppRoute.PLAYING -> GamePlayScreen(
                            uiState = uiState,
                            onFrame = gameViewModel::onFrame,
                            onAimDrag = gameViewModel::onAimDrag,
                            onAimCancel = gameViewModel::onAimCancel,
                            onAimRelease = gameViewModel::onAimRelease,
                            onTogglePause = gameViewModel::togglePause,
                            onToggleSound = gameViewModel::toggleSound,
                            onToggleHaptics = gameViewModel::toggleHaptics,
                            onToggleFastForward = gameViewModel::toggleFastForward,
                            onRecallOrbs = gameViewModel::recallOrbs,
                            onRestart = gameViewModel::restartGame,
                            onGoHome = gameViewModel::goHome,
                            onSelectSoundTheme = gameViewModel::selectSoundTheme,
                            onPreviewSoundTheme = gameViewModel::previewSoundTheme
                        )
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.pauseIfActive()
    }
}
