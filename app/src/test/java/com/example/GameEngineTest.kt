package com.example

import com.example.data.GameMode
import com.example.game.GameEngine
import com.example.game.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun startClassicGame_spawnsWaveOneWithPickupAndBlocks() {
        val engine = GameEngine(Random(123))
        val snap = engine.startNewGame(GameMode.CLASSIC, currentBest = 0)
        assertEquals(GamePhase.AIMING, snap.phase)
        assertEquals(1, snap.wave)
        assertEquals(1, snap.volleyOrbCount)
        assertTrue(snap.pickups.isNotEmpty())
        assertTrue(snap.blocks.isNotEmpty())
    }

    @Test
    fun startBlitzGame_startsWithSixOrbsAndHigherDensity() {
        val engine = GameEngine(Random(42))
        val snap = engine.startNewGame(GameMode.BLITZ, currentBest = 250)
        assertEquals(6, snap.volleyOrbCount)
        assertEquals(250, snap.bestScore)
        assertTrue(snap.blocks.size >= 8)
    }

    @Test
    fun aimAndRelease_createsPreviewAndLaunchesOrbs() {
        val engine = GameEngine(Random(7))
        engine.startNewGame(GameMode.CLASSIC, currentBest = 0)
        val aimed = engine.updateAim(targetX = 5.8f, targetY = 4.0f)
        assertTrue("Expected live trajectory preview dots", aimed.aimPreview.isNotEmpty())

        val (fired, events) = engine.releaseAim()
        assertTrue(events.launched)
        assertEquals(GamePhase.FIRING, fired.phase)
        assertEquals(1, fired.orbs.size)
    }

    @Test
    fun recallOrbs_completesVolleyAndAdvancesWave() {
        val engine = GameEngine(Random(9))
        engine.startNewGame(GameMode.CLASSIC, currentBest = 0)
        engine.updateAim(targetX = 2.0f, targetY = 3.0f)
        engine.releaseAim()
        engine.recallOrbs()

        var snap = engine.snapshot()
        repeat(120) {
            if (snap.phase == GamePhase.AIMING) return@repeat
            snap = engine.step(0.016f).first
        }
        assertEquals(GamePhase.AIMING, snap.phase)
        assertEquals(2, snap.wave)
    }
}
