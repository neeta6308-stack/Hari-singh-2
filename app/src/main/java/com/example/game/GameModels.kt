package com.example.game

import com.example.data.GameMode

enum class AppRoute {
    HOME,
    PLAYING
}

enum class GamePhase {
    AIMING,
    FIRING,
    ADVANCING,
    PAUSED,
    GAME_OVER
}

enum class PrismShape {
    RECT,
    TRI_TL, // Right-angle corner at top-left, hypotenuse faces bottom-right
    TRI_TR, // Right-angle corner at top-right, hypotenuse faces bottom-left
    TRI_BL, // Right-angle corner at bottom-left, hypotenuse faces top-right
    TRI_BR, // Right-angle corner at bottom-right, hypotenuse faces top-left
    BUMPER, // Diamond deflector node
    NOVA    // Cross-laser explosive prism
}

data class BlockCell(
    val id: Int,
    val col: Int,
    val row: Int,
    val visualRow: Float,
    val hp: Int,
    val maxHp: Int,
    val shape: PrismShape,
    val hitFlash: Float = 0f,
    val pulseScale: Float = 1f
)

data class PickupNode(
    val id: Int,
    val col: Int,
    val row: Int,
    val visualRow: Float,
    val collected: Boolean = false,
    val isGem: Boolean = false
)

data class OrbTrailPoint(val x: Float, val y: Float)

data class ActiveOrb(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val trail: List<OrbTrailPoint> = emptyList(),
    val returning: Boolean = false
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val colorArgb: Long,
    val life: Float,
    val maxLife: Float
)

data class FloatingText(
    val x: Float,
    val y: Float,
    val text: String,
    val colorArgb: Long,
    val life: Float,
    val maxLife: Float,
    val isLarge: Boolean = false
)

data class LaserBeam(
    val isHorizontal: Boolean,
    val index: Int, // row index if horizontal, col index if vertical
    val life: Float,
    val maxLife: Float,
    val colorArgb: Long
)

data class AimPoint(val x: Float, val y: Float, val isBounce: Boolean = false)

data class GameEventBatch(
    val prismHits: Int = 0,
    val shatters: Int = 0,
    val pickups: Int = 0,
    val novas: Int = 0,
    val wallTaps: Int = 0,
    val launched: Boolean = false,
    val gameOver: Boolean = false,
    val lastCombo: Int = 0,
    val lastHitCol: Int = -1
)

data class GameSnapshot(
    val mode: GameMode = GameMode.CLASSIC,
    val phase: GamePhase = GamePhase.AIMING,
    val score: Int = 0,
    val bestScore: Int = 0,
    val isNewBest: Boolean = false,
    val wave: Int = 1,
    val volleyOrbCount: Int = 1,
    val pendingExtraOrbs: Int = 0,
    val peakVolleyOrbs: Int = 1,
    val combo: Int = 0,
    val maxCombo: Int = 0,
    val launchX: Float = GameEngine.COLS / 2f,
    val nextLaunchX: Float? = null,
    val orbsToLaunch: Int = 0,
    val fastForward: Boolean = false,
    val inDanger: Boolean = false,
    val blocks: List<BlockCell> = emptyList(),
    val pickups: List<PickupNode> = emptyList(),
    val orbs: List<ActiveOrb> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val floatingTexts: List<FloatingText> = emptyList(),
    val laserBeams: List<LaserBeam> = emptyList(),
    val aimPreview: List<AimPoint> = emptyList(),
    val shakeIntensity: Float = 0f,
    val showAimHint: Boolean = true,
    val dangerPulseTime: Float = 0f,
    val elapsedTime: Float = 0f,
    val maxHpRef: Int = 12
)
