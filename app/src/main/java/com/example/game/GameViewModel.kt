package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.audio.SoundEngine
import com.example.data.GameMode
import com.example.data.GamePreferences
import com.example.data.SoundTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GameUiState(
    val route: AppRoute = AppRoute.HOME,
    val classicBest: Int = 0,
    val blitzBest: Int = 0,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundTheme: SoundTheme = SoundTheme.HEROIC,
    val game: GameSnapshot = GameSnapshot(),
    val hapticPulseToken: Int = 0,
    val hapticHeavyToken: Int = 0
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = GamePreferences(application)
    private val engine = GameEngine()
    val sound = SoundEngine()

    private val _uiState = MutableStateFlow(
        GameUiState(
            classicBest = prefs.getBestScore(GameMode.CLASSIC),
            blitzBest = prefs.getBestScore(GameMode.BLITZ),
            soundEnabled = prefs.isSoundEnabled(),
            hapticsEnabled = prefs.isHapticsEnabled(),
            soundTheme = prefs.getSoundTheme()
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        sound.enabled = _uiState.value.soundEnabled
        sound.theme = _uiState.value.soundTheme
    }

    fun startGame(mode: GameMode) {
        val best = prefs.getBestScore(mode)
        val snap = engine.startNewGame(mode, best)
        _uiState.update {
            it.copy(
                route = AppRoute.PLAYING,
                game = snap
            )
        }
        sound.playLaunch()
    }

    fun restartGame() {
        startGame(_uiState.value.game.mode)
    }

    fun goHome() {
        persistBestIfNeeded(_uiState.value.game)
        _uiState.update {
            it.copy(
                route = AppRoute.HOME,
                classicBest = prefs.getBestScore(GameMode.CLASSIC),
                blitzBest = prefs.getBestScore(GameMode.BLITZ)
            )
        }
    }

    fun togglePause() {
        val snap = engine.togglePause()
        _uiState.update { it.copy(game = snap) }
    }

    fun pauseIfActive() {
        val current = _uiState.value
        if (current.route == AppRoute.PLAYING && current.game.phase != GamePhase.GAME_OVER) {
            val snap = engine.setPaused(true)
            _uiState.update { it.copy(game = snap) }
        }
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        sound.enabled = next
        prefs.setSoundEnabled(next)
        _uiState.update { it.copy(soundEnabled = next) }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.hapticsEnabled
        prefs.setHapticsEnabled(next)
        _uiState.update { it.copy(hapticsEnabled = next) }
    }

    fun selectSoundTheme(theme: SoundTheme) {
        sound.theme = theme
        prefs.setSoundTheme(theme)
        // Automatically unmute when the user explicitly picks a sound pack to hear it.
        if (!_uiState.value.soundEnabled) {
            sound.enabled = true
            prefs.setSoundEnabled(true)
        }
        _uiState.update { it.copy(soundTheme = theme, soundEnabled = true) }
        sound.playPreview(theme)
    }

    fun previewSoundTheme(theme: SoundTheme) {
        if (!_uiState.value.soundEnabled) {
            sound.enabled = true
            prefs.setSoundEnabled(true)
            _uiState.update { it.copy(soundEnabled = true) }
        }
        sound.playPreview(theme)
    }

    fun toggleFastForward() {
        val snap = engine.toggleFastForward()
        _uiState.update { it.copy(game = snap) }
    }

    fun recallOrbs() {
        val snap = engine.recallOrbs()
        _uiState.update { it.copy(game = snap) }
    }

    fun onAimDrag(boardX: Float, boardY: Float) {
        val snap = engine.updateAim(boardX, boardY)
        _uiState.update { it.copy(game = snap) }
    }

    fun onAimCancel() {
        val snap = engine.cancelAim()
        _uiState.update { it.copy(game = snap) }
    }

    fun onAimRelease() {
        val (snap, events) = engine.releaseAim()
        var pulse = _uiState.value.hapticPulseToken
        if (events.launched) {
            sound.playLaunch()
            if (_uiState.value.hapticsEnabled) pulse++
        }
        _uiState.update {
            it.copy(
                game = snap,
                hapticPulseToken = pulse
            )
        }
    }

    fun onFrame(dt: Float) {
        if (_uiState.value.route != AppRoute.PLAYING) return
        val (snap, events) = engine.step(dt)

        if (events.launched) sound.playLaunch()
        if (events.novas > 0) sound.playNova()
        if (events.pickups > 0) sound.playPickup()
        if (events.shatters > 0) {
            sound.playShatter(events.lastHitCol)
        } else if (events.prismHits > 0) {
            sound.playPrismHit(events.lastCombo, events.lastHitCol)
        } else if (events.wallTaps > 0) {
            sound.playWallTap()
        }

        var lightToken = _uiState.value.hapticPulseToken
        var heavyToken = _uiState.value.hapticHeavyToken
        if (_uiState.value.hapticsEnabled) {
            if (events.novas > 0 || events.gameOver) {
                heavyToken++
            } else if (events.shatters > 0 || events.pickups > 0) {
                lightToken++
            }
        }

        if (events.gameOver) {
            sound.playGameOver()
        }
        val bestSaved = persistBestIfNeeded(snap)
        if (bestSaved) {
            engine.updateBestScore(snap.score)
        }

        _uiState.update {
            it.copy(
                game = snap,
                classicBest = if (snap.mode == GameMode.CLASSIC && snap.score > it.classicBest) snap.score else it.classicBest,
                blitzBest = if (snap.mode == GameMode.BLITZ && snap.score > it.blitzBest) snap.score else it.blitzBest,
                hapticPulseToken = lightToken,
                hapticHeavyToken = heavyToken
            )
        }
    }

    private fun persistBestIfNeeded(snap: GameSnapshot): Boolean {
        return prefs.recordScore(snap.mode, snap.score)
    }

    override fun onCleared() {
        super.onCleared()
        sound.release()
    }
}
