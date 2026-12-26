package com.example.game

import com.example.data.GameMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin fixed-substep ricochet physics engine operating in normalized grid coordinates:
 * X in [0, COLS], Y in [0, ROWS]. Top wall is Y=0, Danger floor is Y=ROWS-1, Launch rail is Y=LAUNCH_Y.
 */
class GameEngine(private val rng: Random = Random.Default) {

    companion object {
        const val COLS = 7
        const val ROWS = 10
        const val DANGER_ROW = ROWS - 1 // row 9 triggers game over on arrival
        const val LAUNCH_Y = ROWS - 0.28f
        const val ORB_RADIUS = 0.175f
        const val CELL_PAD = 0.06f
        const val ORB_SPEED = 15.2f // cells per second
        const val LAUNCH_INTERVAL = 0.065f
        const val ADVANCE_DURATION = 0.28f
        const val MAX_SUBSTEP_DIST = 0.05f
        const val MIN_AIM_ANGLE_RAD = (12.0 * PI / 180.0)
        const val MAX_ORBS_CAP = 99
    }

    private var nextId = 1
    private var mode = GameMode.CLASSIC
    private var phase = GamePhase.AIMING
    private var score = 0
    private var bestScore = 0
    private var isNewBest = false
    private var wave = 1
    private var volleyOrbCount = 1
    private var pendingExtraOrbs = 0
    private var peakVolleyOrbs = 1
    private var combo = 0
    private var maxCombo = 0
    private var launchX = COLS / 2f
    private var nextLaunchX: Float? = null
    private var orbsToLaunch = 0
    private var launchTimer = 0f
    private var aimDirX = 0f
    private var aimDirY = -1f
    private var aimPreview: List<AimPoint> = emptyList()
    private var isAimingActive = false
    private var fastForward = false
    private var advanceProgress = 0f
    private var advanceStartRows = mutableMapOf<Int, Float>()
    private var advancePickupStartRows = mutableMapOf<Int, Float>()
    private var shakeIntensity = 0f
    private var showAimHint = true
    private var dangerPulseTime = 0f
    private var elapsedTime = 0f
    private var volleyTime = 0f
    private var hasFiredOnce = false

    private val blocks = mutableListOf<BlockCell>()
    private val pickups = mutableListOf<PickupNode>()
    private val orbs = mutableListOf<ActiveOrb>()
    private val particles = mutableListOf<Particle>()
    private val floatingTexts = mutableListOf<FloatingText>()
    private val laserBeams = mutableListOf<LaserBeam>()

    fun startNewGame(selectedMode: GameMode, currentBest: Int): GameSnapshot {
        mode = selectedMode
        bestScore = currentBest
        isNewBest = false
        score = 0
        wave = 1
        volleyOrbCount = if (mode == GameMode.BLITZ) 6 else 1
        pendingExtraOrbs = 0
        peakVolleyOrbs = volleyOrbCount
        combo = 0
        maxCombo = 0
        launchX = COLS / 2f
        nextLaunchX = null
        orbsToLaunch = 0
        launchTimer = 0f
        isAimingActive = false
        aimPreview = emptyList()
        fastForward = false
        shakeIntensity = 0f
        showAimHint = true
        hasFiredOnce = false
        volleyTime = 0f
        dangerPulseTime = 0f
        elapsedTime = 0f
        blocks.clear()
        pickups.clear()
        orbs.clear()
        particles.clear()
        floatingTexts.clear()
        laserBeams.clear()
        phase = GamePhase.AIMING

        // Spawn two welcoming starter rows so the player has juicy targets immediately.
        spawnWaveRow(targetRow = 1, waveNumber = 1)
        if (mode == GameMode.BLITZ) {
            spawnWaveRow(targetRow = 2, waveNumber = 2)
        }
        return snapshot()
    }

    fun updateBestScore(newBest: Int) {
        bestScore = newBest
    }

    fun togglePause(): GameSnapshot {
        phase = when (phase) {
            GamePhase.PAUSED -> if (orbs.isNotEmpty() || orbsToLaunch > 0) GamePhase.FIRING else GamePhase.AIMING
            GamePhase.AIMING, GamePhase.FIRING, GamePhase.ADVANCING -> GamePhase.PAUSED
            GamePhase.GAME_OVER -> GamePhase.GAME_OVER
        }
        return snapshot()
    }

    fun setPaused(paused: Boolean): GameSnapshot {
        if (paused && phase != GamePhase.GAME_OVER) {
            phase = GamePhase.PAUSED
        } else if (!paused && phase == GamePhase.PAUSED) {
            phase = if (orbs.isNotEmpty() || orbsToLaunch > 0) GamePhase.FIRING else GamePhase.AIMING
        }
        return snapshot()
    }

    fun toggleFastForward(): GameSnapshot {
        fastForward = !fastForward
        return snapshot()
    }

    fun recallOrbs(): GameSnapshot {
        if (phase != GamePhase.FIRING) return snapshot()
        orbsToLaunch = 0
        val targetX = nextLaunchX ?: launchX
        for (i in orbs.indices) {
            val o = orbs[i]
            val dx = targetX - o.x
            val dy = LAUNCH_Y - o.y
            val dist = hypot(dx, dy).coerceAtLeast(0.01f)
            val speed = ORB_SPEED * 2.4f
            orbs[i] = o.copy(
                vx = (dx / dist) * speed,
                vy = (dy / dist) * speed,
                returning = true
            )
        }
        return snapshot()
    }

    /** Updates aim trajectory in board coordinates. Returns updated snapshot. */
    fun updateAim(targetX: Float, targetY: Float): GameSnapshot {
        if (phase != GamePhase.AIMING) return snapshot()
        val dx = targetX - launchX
        val dy = targetY - LAUNCH_Y
        if (dy > -0.15f && hypot(dx, dy) < 0.35f) {
            isAimingActive = false
            aimPreview = emptyList()
            return snapshot()
        }
        // Clamp upward angle so player never fires flat into infinite side bounces.
        var angle = atan2(dy.toDouble(), dx.toDouble())
        if (angle > -MIN_AIM_ANGLE_RAD && angle <= PI / 2) {
            angle = -MIN_AIM_ANGLE_RAD
        } else if (angle > PI / 2 || angle < -PI + MIN_AIM_ANGLE_RAD) {
            angle = -PI + MIN_AIM_ANGLE_RAD
        }
        aimDirX = cos(angle).toFloat()
        aimDirY = sin(angle).toFloat()
        isAimingActive = true
        aimPreview = computeAimPreview(launchX, LAUNCH_Y, aimDirX, aimDirY)
        return snapshot()
    }

    fun cancelAim(): GameSnapshot {
        isAimingActive = false
        aimPreview = emptyList()
        return snapshot()
    }

    fun releaseAim(): Pair<GameSnapshot, GameEventBatch> {
        if (phase != GamePhase.AIMING || !isAimingActive) {
            isAimingActive = false
            aimPreview = emptyList()
            return snapshot() to GameEventBatch()
        }
        isAimingActive = false
        aimPreview = emptyList()
        showAimHint = false
        hasFiredOnce = true
        orbsToLaunch = volleyOrbCount
        launchTimer = 0f
        nextLaunchX = null
        combo = 0
        volleyTime = 0f
        phase = GamePhase.FIRING
        spawnOneOrb()
        return snapshot() to GameEventBatch(launched = true)
    }

    fun step(rawDt: Float): Pair<GameSnapshot, GameEventBatch> {
        val dt = rawDt.coerceIn(0f, 0.05f)
        elapsedTime += dt
        dangerPulseTime += dt

        // Always update visual particles, flashes, beams, texts even when paused? No, skip on pause.
        if (phase == GamePhase.PAUSED) {
            return snapshot() to GameEventBatch()
        }

        // Decay screen shake & hit flashes
        shakeIntensity = (shakeIntensity - dt * 2.8f).coerceAtLeast(0f)
        updateEffects(dt)

        if (phase == GamePhase.GAME_OVER || phase == GamePhase.AIMING) {
            return snapshot() to GameEventBatch()
        }

        var eventHits = 0
        var eventShatters = 0
        var eventPickups = 0
        var eventNovas = 0
        var eventWalls = 0
        var lastHitCol = -1
        var triggeredGameOver = false

        if (phase == GamePhase.ADVANCING) {
            advanceProgress += dt / ADVANCE_DURATION
            val eased = easeOutCubic(advanceProgress.coerceIn(0f, 1f))
            for (i in blocks.indices) {
                val b = blocks[i]
                val startR = advanceStartRows[b.id] ?: b.visualRow
                blocks[i] = b.copy(visualRow = startR + (b.row - startR) * eased)
            }
            for (i in pickups.indices) {
                val p = pickups[i]
                val startR = advancePickupStartRows[p.id] ?: p.visualRow
                pickups[i] = p.copy(visualRow = startR + (p.row - startR) * eased)
            }
            if (advanceProgress >= 1f) {
                // Clean up pickups or bumpers that slid off into the floor
                pickups.removeAll { it.collected || it.row >= DANGER_ROW }
                blocks.removeAll { it.shape == PrismShape.BUMPER && it.row >= DANGER_ROW }

                val breached = blocks.any { it.shape != PrismShape.BUMPER && it.row >= DANGER_ROW }
                if (breached) {
                    phase = GamePhase.GAME_OVER
                    triggeredGameOver = true
                    shakeIntensity = 1.0f
                    // Dramatic shatter shower along breached row
                    blocks.filter { it.row >= DANGER_ROW }.forEach {
                        spawnBurst(it.col + 0.5f, it.row + 0.5f, colorForBlock(it), count = 16)
                    }
                } else {
                    phase = GamePhase.AIMING
                    fastForward = false
                }
            }
            return snapshot() to GameEventBatch(gameOver = triggeredGameOver)
        }

        // FIRING phase
        val timeScale = if (fastForward) 2.0f else 1.0f
        val simDt = dt * timeScale
        volleyTime += simDt

        // Staggered orb launch queue
        if (orbsToLaunch > 0) {
            launchTimer -= simDt
            while (orbsToLaunch > 0 && launchTimer <= 0f) {
                spawnOneOrb()
                launchTimer += LAUNCH_INTERVAL
            }
        }

        // Sub-stepped orb movement for zero tunneling
        val speedFactor = if (volleyTime > 12f) 1.35f else 1.0f
        val moveDist = ORB_SPEED * speedFactor * simDt
        val subSteps = max(1, kotlin.math.ceil(moveDist / MAX_SUBSTEP_DIST).toInt().coerceAtMost(24))
        val subDt = simDt / subSteps

        val finishedOrbIds = mutableSetOf<Int>()
        val deadBlockIds = mutableSetOf<Int>()

        for (stepIdx in 0 until subSteps) {
            for (orbIdx in orbs.indices) {
                val orb = orbs[orbIdx]
                if (orb.id in finishedOrbIds) continue

                var x = orb.x + orb.vx * subDt
                var y = orb.y + orb.vy * subDt
                var vx = orb.vx
                var vy = orb.vy

                if (orb.returning) {
                    val targetX = nextLaunchX ?: launchX
                    if (hypot(targetX - x, LAUNCH_Y - y) < 0.25f || y >= LAUNCH_Y) {
                        finishedOrbIds.add(orb.id)
                    } else {
                        orbs[orbIdx] = orb.copy(x = x, y = y)
                    }
                    continue
                }

                // Side wall reflections
                if (x - ORB_RADIUS < 0f) {
                    x = ORB_RADIUS
                    vx = abs(vx)
                    eventWalls++
                } else if (x + ORB_RADIUS > COLS.toFloat()) {
                    x = COLS - ORB_RADIUS
                    vx = -abs(vx)
                    eventWalls++
                }
                // Top wall reflection
                if (y - ORB_RADIUS < 0f) {
                    y = ORB_RADIUS
                    vy = abs(vy)
                    eventWalls++
                }

                // Floor return detection
                if (y >= LAUNCH_Y && vy > 0f) {
                    val landingX = x.coerceIn(0.42f, COLS - 0.42f)
                    if (nextLaunchX == null) {
                        nextLaunchX = landingX
                    }
                    finishedOrbIds.add(orb.id)
                    continue
                }

                // Check pickups (+1 orb / gem)
                for (pIdx in pickups.indices) {
                    val p = pickups[pIdx]
                    if (p.collected) continue
                    val px = p.col + 0.5f
                    val py = p.visualRow + 0.5f
                    val dist = hypot(x - px, y - py)
                    if (dist < ORB_RADIUS + 0.30f) {
                        pickups[pIdx] = p.copy(collected = true)
                        eventPickups++
                        if (p.isGem) {
                            addScore(150)
                            spawnBurst(px, py, 0xFFFFB830L, 12)
                            addFloatingText(px, py, "+150", 0xFFFFB830L, isLarge = true)
                        } else {
                            if (volleyOrbCount + pendingExtraOrbs < MAX_ORBS_CAP) {
                                pendingExtraOrbs++
                            }
                            spawnBurst(px, py, 0xFF3CE3B5L, 12)
                            addFloatingText(px, py, "+1 ORB", 0xFF3CE3B5L)
                        }
                    }
                }

                // Check prism block collisions
                for (bIdx in blocks.indices) {
                    val block = blocks[bIdx]
                    if (block.id in deadBlockIds) continue
                    val hit = resolveCollision(x, y, vx, vy, block) ?: continue
                    x = hit.nxPos
                    y = hit.nyPos
                    vx = hit.nvx
                    vy = hit.nvy

                    // Anti-stuck safeguard against infinite horizontal loops
                    val spd = hypot(vx, vy).coerceAtLeast(0.01f)
                    val minVy = spd * 0.13f
                    if (abs(vy) < minVy) {
                        val signY = if (vy >= 0f) 1f else -1f
                        vy = signY * minVy
                        val newVx = kotlin.math.sqrt((spd * spd - vy * vy).coerceAtLeast(0.01f))
                        vx = if (vx >= 0f) newVx else -newVx
                    }

                    combo++
                    if (combo > maxCombo) maxCombo = combo
                    eventHits++
                    lastHitCol = block.col

                    val mult = 1 + (combo / 12)
                    if (block.shape == PrismShape.BUMPER) {
                        addScore(25 * mult)
                        blocks[bIdx] = block.copy(hitFlash = 1f, pulseScale = 1.24f)
                        spawnBurst(x, y, 0xFF4DB5FFL, 6)
                        if (combo % 5 == 0) {
                            addFloatingText(block.col + 0.5f, block.visualRow + 0.35f, "${combo}×", 0xFF4DB5FFL)
                        }
                    } else {
                        val newHp = block.hp - 1
                        addScore(10 * mult)
                        if (newHp <= 0) {
                            deadBlockIds.add(block.id)
                            eventShatters++
                            shakeIntensity = (shakeIntensity + if (block.shape == PrismShape.NOVA) 0.55f else 0.16f).coerceAtMost(0.95f)
                            val color = colorForBlock(block)
                            spawnBurst(block.col + 0.5f, block.visualRow + 0.5f, color, count = 16)
                            if (block.shape == PrismShape.NOVA) {
                                eventNovas++
                                triggerNovaCross(block, deadBlockIds)
                            } else {
                                addScore(20 * mult)
                            }
                        } else {
                            blocks[bIdx] = block.copy(hp = newHp, hitFlash = 1f, pulseScale = 0.90f)
                            spawnBurst(x, y, colorForBlock(block), count = 3)
                        }
                    }
                    break // One block collision per sub-step keeps reflections crisp
                }

                // Append trail point periodically (last sub-step only)
                val updatedTrail = if (stepIdx == subSteps - 1) {
                    (orb.trail + OrbTrailPoint(x, y)).takeLast(7)
                } else {
                    orb.trail
                }
                orbs[orbIdx] = orb.copy(x = x, y = y, vx = vx, vy = vy, trail = updatedTrail)
            }
        }

        // Remove shattered blocks and returned orbs
        if (deadBlockIds.isNotEmpty()) {
            blocks.removeAll { it.id in deadBlockIds }
        }
        if (finishedOrbIds.isNotEmpty()) {
            orbs.removeAll { it.id in finishedOrbIds }
        }

        // Check if entire volley has completed
        if (orbsToLaunch == 0 && orbs.isEmpty()) {
            finishVolley()
        }

        return snapshot() to GameEventBatch(
            prismHits = eventHits,
            shatters = eventShatters,
            pickups = eventPickups,
            novas = eventNovas,
            wallTaps = eventWalls,
            lastCombo = combo,
            lastHitCol = lastHitCol
        )
    }

    private fun finishVolley() {
        // Check for full board clear bonus!
        val remainingPrisms = blocks.count { it.shape != PrismShape.BUMPER }
        if (remainingPrisms == 0) {
            val bonus = 300 + wave * 50
            addScore(bonus)
            addFloatingText(COLS / 2f, 3.6f, "CLEAR +$bonus", 0xFFFFB830L, isLarge = true)
            shakeIntensity = 0.4f
        }

        // Fold collected extra orbs into the player's volley
        if (pendingExtraOrbs > 0) {
            volleyOrbCount = (volleyOrbCount + pendingExtraOrbs).coerceAtMost(MAX_ORBS_CAP)
            pendingExtraOrbs = 0
            if (volleyOrbCount > peakVolleyOrbs) peakVolleyOrbs = volleyOrbCount
        }
        nextLaunchX?.let { launchX = it }
        nextLaunchX = null

        // Advance wave and slide all rows down by 1
        wave++
        advanceStartRows.clear()
        advancePickupStartRows.clear()
        for (i in blocks.indices) {
            val b = blocks[i]
            advanceStartRows[b.id] = b.visualRow
            blocks[i] = b.copy(row = b.row + 1)
        }
        for (i in pickups.indices) {
            val p = pickups[i]
            advancePickupStartRows[p.id] = p.visualRow
            pickups[i] = p.copy(row = p.row + 1)
        }
        pickups.removeAll { it.collected }

        spawnWaveRow(targetRow = 1, waveNumber = wave, animateFromTop = true)
        advanceProgress = 0f
        phase = GamePhase.ADVANCING
    }

    private fun triggerNovaCross(source: BlockCell, deadBlockIds: MutableSet<Int>) {
        val queue = ArrayDeque<BlockCell>()
        queue.add(source)
        val processedNovas = mutableSetOf(source.id)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            laserBeams.add(LaserBeam(isHorizontal = true, index = current.row, life = 0.36f, maxLife = 0.36f, colorArgb = 0xFFFF4D8DL))
            laserBeams.add(LaserBeam(isHorizontal = false, index = current.col, life = 0.36f, maxLife = 0.36f, colorArgb = 0xFFFFB830L))
            addFloatingText(current.col + 0.5f, current.visualRow + 0.3f, "NOVA!", 0xFFFF4D8DL, isLarge = true)

            val blastDamage = max(3, (current.maxHp * 0.65f).toInt())
            for (i in blocks.indices) {
                val b = blocks[i]
                if (b.id in deadBlockIds || b.shape == PrismShape.BUMPER) continue
                if (b.row == current.row || b.col == current.col) {
                    val newHp = b.hp - blastDamage
                    addScore(25)
                    if (newHp <= 0) {
                        deadBlockIds.add(b.id)
                        spawnBurst(b.col + 0.5f, b.visualRow + 0.5f, colorForBlock(b), count = 12)
                        if (b.shape == PrismShape.NOVA && processedNovas.add(b.id)) {
                            queue.add(b)
                        }
                    } else {
                        blocks[i] = b.copy(hp = newHp, hitFlash = 1f, pulseScale = 0.86f)
                    }
                }
            }
        }
    }

    private fun spawnWaveRow(targetRow: Int, waveNumber: Int, animateFromTop: Boolean = false) {
        val startVisual = if (animateFromTop) (targetRow - 1).toFloat() else targetRow.toFloat()
        val availableCols = (0 until COLS).toMutableList().apply { shuffle(rng) }

        // Always guarantee one +1 extra orb ring per wave (keeps momentum joyful)
        val orbCol = availableCols.removeAt(0)
        val orbId = nextId++
        pickups.add(PickupNode(id = orbId, col = orbCol, row = targetRow, visualRow = startVisual))
        if (animateFromTop) advancePickupStartRows[orbId] = startVisual

        // Occasional golden gem bonus
        if (waveNumber >= 3 && rng.nextFloat() < 0.28f && availableCols.isNotEmpty()) {
            val gemCol = availableCols.removeAt(0)
            val gemId = nextId++
            pickups.add(PickupNode(id = gemId, col = gemCol, row = targetRow, visualRow = startVisual, isGem = true))
            if (animateFromTop) advancePickupStartRows[gemId] = startVisual
        }

        val minCount = if (mode == GameMode.BLITZ) 4 else min(3 + waveNumber / 5, 5)
        val maxCount = if (mode == GameMode.BLITZ) 5 else min(4 + waveNumber / 4, 6)
        val count = rng.nextInt(minCount, maxCount + 1).coerceAtMost(availableCols.size)

        val baseHp = if (mode == GameMode.BLITZ) {
            (volleyOrbCount * 1.15f + waveNumber * 1.8f).toInt().coerceAtLeast(4)
        } else {
            waveNumber + (if (waveNumber > 5 && rng.nextFloat() < 0.35f) waveNumber / 2 else 0)
        }

        for (i in 0 until count) {
            val col = availableCols[i]
            val shape = pickShape(waveNumber, i)
            val hpMultiplier = when (shape) {
                PrismShape.BUMPER -> 1
                PrismShape.NOVA -> 1
                PrismShape.RECT -> if (rng.nextFloat() < 0.22f && waveNumber >= 4) 2 else 1
                else -> 1
            }
            val hp = when (shape) {
                PrismShape.BUMPER -> 999
                PrismShape.NOVA -> max(1, (baseHp * 0.8f).toInt())
                else -> max(1, baseHp * hpMultiplier + rng.nextInt(0, max(1, waveNumber / 6 + 1)))
            }
            val id = nextId++
            blocks.add(
                BlockCell(
                    id = id,
                    col = col,
                    row = targetRow,
                    visualRow = startVisual,
                    hp = hp,
                    maxHp = hp,
                    shape = shape
                )
            )
            if (animateFromTop) advanceStartRows[id] = startVisual
        }
    }

    private fun pickShape(waveNumber: Int, index: Int): PrismShape {
        val roll = rng.nextFloat()
        return when {
            waveNumber >= 4 && index == 0 && roll < 0.24f -> PrismShape.NOVA
            waveNumber >= 3 && roll < 0.14f -> PrismShape.BUMPER
            waveNumber >= 2 && roll < 0.36f -> {
                val tris = arrayOf(PrismShape.TRI_TL, PrismShape.TRI_TR, PrismShape.TRI_BL, PrismShape.TRI_BR)
                tris[rng.nextInt(tris.size)]
            }
            else -> PrismShape.RECT
        }
    }

    private fun spawnOneOrb() {
        if (orbsToLaunch <= 0) return
        orbsToLaunch--
        orbs.add(
            ActiveOrb(
                id = nextId++,
                x = launchX,
                y = LAUNCH_Y - 0.04f,
                vx = aimDirX * ORB_SPEED,
                vy = aimDirY * ORB_SPEED
            )
        )
    }

    private fun computeAimPreview(ox: Float, oy: Float, dx: Float, dy: Float): List<AimPoint> {
        val points = mutableListOf<AimPoint>()
        var x = ox
        var y = oy
        var vx = dx
        var vy = dy
        val step = 0.08f
        var bounces = 0
        var accumulated = 0f
        val dotSpacing = 0.34f
        var distanceTravelled = 0f
        val maxDist = 13.5f

        while (distanceTravelled < maxDist && bounces <= 1 && points.size < 36) {
            x += vx * step
            y += vy * step
            distanceTravelled += step
            accumulated += step

            var bounced = false
            if (x - ORB_RADIUS < 0f) {
                x = ORB_RADIUS
                vx = abs(vx)
                bounced = true
            } else if (x + ORB_RADIUS > COLS.toFloat()) {
                x = COLS - ORB_RADIUS
                vx = -abs(vx)
                bounced = true
            } else if (y - ORB_RADIUS < 0f) {
                y = ORB_RADIUS
                vy = abs(vy)
                bounced = true
            } else {
                for (block in blocks) {
                    val hit = resolveCollision(x, y, vx, vy, block)
                    if (hit != null) {
                        x = hit.nxPos
                        y = hit.nyPos
                        vx = hit.nvx
                        vy = hit.nvy
                        bounced = true
                        break
                    }
                }
            }

            if (bounced) {
                points.add(AimPoint(x, y, isBounce = true))
                bounces++
                accumulated = 0f
            } else if (accumulated >= dotSpacing) {
                points.add(AimPoint(x, y, isBounce = false))
                accumulated = 0f
            }

            if (y > LAUNCH_Y + 0.1f && distanceTravelled > 0.6f) break
        }
        return points
    }

    private data class CollisionResult(
        val nxPos: Float,
        val nyPos: Float,
        val nvx: Float,
        val nvy: Float
    )

    private fun resolveCollision(
        cx: Float,
        cy: Float,
        vx: Float,
        vy: Float,
        block: BlockCell
    ): CollisionResult? {
        val left = block.col + CELL_PAD
        val right = block.col + 1f - CELL_PAD
        val top = block.visualRow + CELL_PAD
        val bottom = block.visualRow + 1f - CELL_PAD

        return when (block.shape) {
            PrismShape.RECT, PrismShape.NOVA -> collideAabb(cx, cy, vx, vy, left, top, right, bottom)
            PrismShape.BUMPER -> collideCircle(cx, cy, vx, vy, (left + right) / 2f, (top + bottom) / 2f, 0.34f)
            PrismShape.TRI_TL -> collideTriangle(
                cx, cy, vx, vy,
                left, top, right, top, left, bottom
            )
            PrismShape.TRI_TR -> collideTriangle(
                cx, cy, vx, vy,
                left, top, right, top, right, bottom
            )
            PrismShape.TRI_BL -> collideTriangle(
                cx, cy, vx, vy,
                left, top, left, bottom, right, bottom
            )
            PrismShape.TRI_BR -> collideTriangle(
                cx, cy, vx, vy,
                right, top, left, bottom, right, bottom
            )
        }
    }

    private fun collideCircle(
        cx: Float, cy: Float, vx: Float, vy: Float,
        tx: Float, ty: Float, r: Float
    ): CollisionResult? {
        val dx = cx - tx
        val dy = cy - ty
        val dist = hypot(dx, dy)
        val minDist = ORB_RADIUS + r
        if (dist >= minDist || dist < 0.0001f) return null
        val nx = dx / dist
        val ny = dy / dist
        val dot = vx * nx + vy * ny
        if (dot >= 0f) return null
        return CollisionResult(
            nxPos = tx + nx * (minDist + 0.004f),
            nyPos = ty + ny * (minDist + 0.004f),
            nvx = vx - 2f * dot * nx,
            nvy = vy - 2f * dot * ny
        )
    }

    private fun collideAabb(
        cx: Float, cy: Float, vx: Float, vy: Float,
        left: Float, top: Float, right: Float, bottom: Float
    ): CollisionResult? {
        val closestX = cx.coerceIn(left, right)
        val closestY = cy.coerceIn(top, bottom)
        val dx = cx - closestX
        val dy = cy - closestY
        val distSq = dx * dx + dy * dy
        if (distSq >= ORB_RADIUS * ORB_RADIUS) return null

        val nx: Float
        val ny: Float
        val pushX: Float
        val pushY: Float
        if (distSq > 0.000001f) {
            val dist = kotlin.math.sqrt(distSq)
            nx = dx / dist
            ny = dy / dist
            pushX = closestX + nx * (ORB_RADIUS + 0.003f)
            pushY = closestY + ny * (ORB_RADIUS + 0.003f)
        } else {
            val penLeft = abs(cx - left)
            val penRight = abs(right - cx)
            val penTop = abs(cy - top)
            val penBottom = abs(bottom - cy)
            val minPen = min(min(penLeft, penRight), min(penTop, penBottom))
            when (minPen) {
                penLeft -> { nx = -1f; ny = 0f; pushX = left - ORB_RADIUS; pushY = cy }
                penRight -> { nx = 1f; ny = 0f; pushX = right + ORB_RADIUS; pushY = cy }
                penTop -> { nx = 0f; ny = -1f; pushX = cx; pushY = top - ORB_RADIUS }
                else -> { nx = 0f; ny = 1f; pushX = cx; pushY = bottom + ORB_RADIUS }
            }
        }
        val dot = vx * nx + vy * ny
        if (dot >= 0f) return null
        return CollisionResult(
            nxPos = pushX,
            nyPos = pushY,
            nvx = vx - 2f * dot * nx,
            nvy = vy - 2f * dot * ny
        )
    }

    private fun collideTriangle(
        cx: Float, cy: Float, vx: Float, vy: Float,
        x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float
    ): CollisionResult? {
        val d1 = closestPointOnSegment(cx, cy, x1, y1, x2, y2)
        val d2 = closestPointOnSegment(cx, cy, x2, y2, x3, y3)
        val d3 = closestPointOnSegment(cx, cy, x3, y3, x1, y1)
        val best = minOf(d1, d2, d3, compareBy { it.distSq })
        if (best.distSq >= ORB_RADIUS * ORB_RADIUS) return null
        val dist = kotlin.math.sqrt(best.distSq).coerceAtLeast(0.0001f)
        val nx = (cx - best.px) / dist
        val ny = (cy - best.py) / dist
        val dot = vx * nx + vy * ny
        if (dot >= 0f) return null
        return CollisionResult(
            nxPos = best.px + nx * (ORB_RADIUS + 0.004f),
            nyPos = best.py + ny * (ORB_RADIUS + 0.004f),
            nvx = vx - 2f * dot * nx,
            nvy = vy - 2f * dot * ny
        )
    }

    private data class SegHit(val px: Float, val py: Float, val distSq: Float)

    private fun closestPointOnSegment(
        cx: Float, cy: Float, ax: Float, ay: Float, bx: Float, by: Float
    ): SegHit {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = (abx * abx + aby * aby).coerceAtLeast(0.00001f)
        val t = (((cx - ax) * abx + (cy - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val px = ax + abx * t
        val py = ay + aby * t
        val dx = cx - px
        val dy = cy - py
        return SegHit(px, py, dx * dx + dy * dy)
    }

    private fun addScore(points: Int) {
        score += points
        if (score > bestScore) {
            bestScore = score
            isNewBest = true
        }
    }

    private fun spawnBurst(x: Float, y: Float, colorArgb: Long, count: Int) {
        if (particles.size > 180) return
        repeat(count) {
            val ang = rng.nextDouble(0.0, 2.0 * PI)
            val spd = rng.nextFloat() * 4.6f + 1.4f
            val life = rng.nextFloat() * 0.28f + 0.22f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = (cos(ang) * spd).toFloat(),
                    vy = (sin(ang) * spd).toFloat(),
                    size = rng.nextFloat() * 0.08f + 0.045f,
                    colorArgb = colorArgb,
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    private fun addFloatingText(x: Float, y: Float, text: String, colorArgb: Long, isLarge: Boolean = false) {
        if (floatingTexts.size > 16) floatingTexts.removeAt(0)
        val life = if (isLarge) 0.95f else 0.7f
        floatingTexts.add(FloatingText(x, y, text, colorArgb, life, life, isLarge))
    }

    private fun updateEffects(dt: Float) {
        for (i in blocks.indices) {
            val b = blocks[i]
            if (b.hitFlash > 0f || b.pulseScale != 1f) {
                val nextFlash = (b.hitFlash - dt * 6.5f).coerceAtLeast(0f)
                val nextScale = b.pulseScale + (1f - b.pulseScale) * (dt * 14f).coerceAtMost(1f)
                blocks[i] = b.copy(
                    hitFlash = nextFlash,
                    pulseScale = if (abs(nextScale - 1f) < 0.005f) 1f else nextScale
                )
            }
        }
        for (i in particles.lastIndex downTo 0) {
            val p = particles[i]
            val newLife = p.life - dt
            if (newLife <= 0f) {
                particles.removeAt(i)
            } else {
                particles[i] = p.copy(
                    x = p.x + p.vx * dt,
                    y = p.y + p.vy * dt,
                    vx = p.vx * (1f - dt * 2.5f),
                    vy = p.vy * (1f - dt * 2.5f) + dt * 3.8f,
                    life = newLife
                )
            }
        }
        for (i in floatingTexts.lastIndex downTo 0) {
            val t = floatingTexts[i]
            val newLife = t.life - dt
            if (newLife <= 0f) {
                floatingTexts.removeAt(i)
            } else {
                floatingTexts[i] = t.copy(y = t.y - dt * 0.9f, life = newLife)
            }
        }
        for (i in laserBeams.lastIndex downTo 0) {
            val b = laserBeams[i]
            val newLife = b.life - dt
            if (newLife <= 0f) {
                laserBeams.removeAt(i)
            } else {
                laserBeams[i] = b.copy(life = newLife)
            }
        }
    }

    private fun colorForBlock(block: BlockCell): Long = when (block.shape) {
        PrismShape.NOVA -> 0xFFFF4D8DL
        PrismShape.BUMPER -> 0xFF4DB5FFL
        else -> when {
            block.hp <= 2 -> 0xFF3CE3B5L
            block.hp <= 5 -> 0xFF4DB5FFL
            block.hp <= 10 -> 0xFFFFB830L
            block.hp <= 18 -> 0xFFFF6B4AL
            block.hp <= 30 -> 0xFFFF4D8DL
            else -> 0xFFA26BFFL
        }
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    fun snapshot(): GameSnapshot {
        val maxHpRef = blocks.filter { it.shape != PrismShape.BUMPER }.maxOfOrNull { it.maxHp } ?: 12
        val inDanger = blocks.any { it.shape != PrismShape.BUMPER && it.row >= DANGER_ROW - 2 }
        return GameSnapshot(
            mode = mode,
            phase = phase,
            score = score,
            bestScore = bestScore,
            isNewBest = isNewBest,
            wave = wave,
            volleyOrbCount = volleyOrbCount,
            pendingExtraOrbs = pendingExtraOrbs,
            peakVolleyOrbs = peakVolleyOrbs,
            combo = combo,
            maxCombo = maxCombo,
            launchX = launchX,
            nextLaunchX = nextLaunchX,
            orbsToLaunch = orbsToLaunch,
            fastForward = fastForward,
            inDanger = inDanger,
            blocks = blocks.toList(),
            pickups = pickups.filter { !it.collected }.toList(),
            orbs = orbs.toList(),
            particles = particles.toList(),
            floatingTexts = floatingTexts.toList(),
            laserBeams = laserBeams.toList(),
            aimPreview = aimPreview,
            shakeIntensity = shakeIntensity,
            showAimHint = showAimHint && !hasFiredOnce,
            dangerPulseTime = dangerPulseTime,
            elapsedTime = elapsedTime,
            maxHpRef = maxHpRef
        )
    }
}
