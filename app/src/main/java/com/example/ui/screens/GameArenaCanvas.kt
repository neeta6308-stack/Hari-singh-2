package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.game.BlockCell
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.GameSnapshot
import com.example.game.PickupNode
import com.example.game.PrismShape
import com.example.ui.theme.ArenaGlass
import com.example.ui.theme.CoralSunset
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.ElectricSky
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GridDotColor
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.MagentaPulse
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.prismColorForHp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GameArenaCanvas(
    snapshot: GameSnapshot,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val numberTypeface = remember(context) {
        ResourcesCompat.getFont(context, R.font.space_grotesk) ?: Typeface.DEFAULT_BOLD
    }
    val hpPaint = remember(numberTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numberTypeface
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = IvoryInk.toArgb()
        }
    }
    val floatingPaint = remember(numberTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = numberTypeface
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
    }

    Canvas(modifier = modifier) {
        val cellW = size.width / GameEngine.COLS
        val cellH = size.height / (GameEngine.ROWS + 0.45f)
        val cell = minOf(cellW, cellH)
        val boardW = cell * GameEngine.COLS
        val boardH = cell * GameEngine.ROWS
        val originX = (size.width - boardW) / 2f
        val originY = (size.height - (boardH + cell * 0.35f)) / 2f

        // Subtle impact screen shake
        val shakeMag = snapshot.shakeIntensity * cell * 0.14f
        val shakeX = if (shakeMag > 0.2f) (Random.nextFloat() * 2f - 1f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.2f) (Random.nextFloat() * 2f - 1f) * shakeMag else 0f

        translate(left = originX + shakeX, top = originY + shakeY) {
            // Obsidian glass arena backing
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(DeepSpace, ArenaGlass.copy(alpha = 0.94f), DeepSpace)
                ),
                topLeft = Offset.Zero,
                size = Size(boardW, boardH),
                cornerRadius = CornerRadius(cell * 0.28f, cell * 0.28f)
            )

            // Crisp architectural dot grid
            for (r in 1 until GameEngine.ROWS) {
                for (c in 1 until GameEngine.COLS) {
                    drawCircle(
                        color = GridDotColor.copy(alpha = 0.55f),
                        radius = cell * 0.032f,
                        center = Offset(c * cell, r * cell)
                    )
                }
            }

            // Danger Zone warning threshold line
            val dangerAlpha = if (snapshot.inDanger) {
                0.45f + 0.45f * sin(snapshot.dangerPulseTime * 7f)
            } else {
                0.22f
            }
            val dangerY = GameEngine.DANGER_ROW * cell
            if (snapshot.inDanger) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, DangerCrimson.copy(alpha = dangerAlpha * 0.24f)),
                        startY = dangerY - cell * 1.4f,
                        endY = boardH
                    ),
                    topLeft = Offset(0f, dangerY - cell * 1.4f),
                    size = Size(boardW, cell * 1.4f + (boardH - dangerY))
                )
            }
            drawLine(
                color = (if (snapshot.inDanger) DangerCrimson else GlassBorder).copy(alpha = dangerAlpha),
                start = Offset(cell * 0.14f, dangerY),
                end = Offset(boardW - cell * 0.14f, dangerY),
                strokeWidth = if (snapshot.inDanger) cell * 0.048f else cell * 0.025f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.22f, cell * 0.14f), 0f),
                cap = StrokeCap.Round
            )

            // Nova Cross Laser Beams
            for (beam in snapshot.laserBeams) {
                val frac = (beam.life / beam.maxLife).coerceIn(0f, 1f)
                val color = Color(beam.colorArgb)
                if (beam.isHorizontal) {
                    val cy = (beam.index + 0.5f) * cell
                    drawRect(
                        color = color.copy(alpha = frac * 0.48f),
                        topLeft = Offset(0f, cy - cell * 0.36f * frac),
                        size = Size(boardW, cell * 0.72f * frac)
                    )
                    drawLine(
                        color = IvoryInk.copy(alpha = frac * 0.92f),
                        start = Offset(0f, cy),
                        end = Offset(boardW, cy),
                        strokeWidth = cell * 0.10f * frac
                    )
                } else {
                    val cx = (beam.index + 0.5f) * cell
                    drawRect(
                        color = color.copy(alpha = frac * 0.48f),
                        topLeft = Offset(cx - cell * 0.36f * frac, 0f),
                        size = Size(cell * 0.72f * frac, boardH)
                    )
                    drawLine(
                        color = IvoryInk.copy(alpha = frac * 0.92f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, boardH),
                        strokeWidth = cell * 0.10f * frac
                    )
                }
            }

            // Pickups (+1 extra orb rings & bonus golden gems)
            val pulse = 0.5f + 0.5f * sin(snapshot.elapsedTime * 5.2f)
            for (pickup in snapshot.pickups) {
                drawPickup(pickup, cell, pulse)
            }

            // Prism Blocks (rounded rects, diagonal wedges, diamond bumpers, nova bombs)
            for (block in snapshot.blocks) {
                drawPrismBlock(block, cell, snapshot.maxHpRef, snapshot.elapsedTime, hpPaint)
            }

            // Live Aim Trajectory Preview
            if (snapshot.phase == GamePhase.AIMING && snapshot.aimPreview.isNotEmpty()) {
                val total = snapshot.aimPreview.size.toFloat()
                snapshot.aimPreview.forEachIndexed { idx, pt ->
                    val fade = (1f - idx / (total + 3f)).coerceIn(0.18f, 1f)
                    if (pt.isBounce) {
                        drawCircle(
                            color = SolarAmber.copy(alpha = 0.35f),
                            radius = cell * 0.22f,
                            center = Offset(pt.x * cell, pt.y * cell)
                        )
                        drawCircle(
                            color = IvoryInk,
                            radius = cell * 0.085f,
                            center = Offset(pt.x * cell, pt.y * cell)
                        )
                    } else {
                        drawCircle(
                            color = SolarAmber.copy(alpha = fade * 0.95f),
                            radius = cell * (0.048f + fade * 0.036f),
                            center = Offset(pt.x * cell, pt.y * cell)
                        )
                    }
                }
            }

            // Next Launch Landing Marker (shows where next volley will begin)
            snapshot.nextLaunchX?.let { nx ->
                val ny = GameEngine.LAUNCH_Y * cell
                drawCircle(
                    color = SeafoamMint.copy(alpha = 0.26f),
                    radius = cell * 0.25f,
                    center = Offset(nx * cell, ny)
                )
                drawCircle(
                    color = SeafoamMint,
                    radius = cell * 0.09f,
                    center = Offset(nx * cell, ny),
                    style = Stroke(width = cell * 0.035f)
                )
            }

            // Active Orbs with luminous trails
            val orbRadiusPx = GameEngine.ORB_RADIUS * cell
            for (orb in snapshot.orbs) {
                val trailSize = orb.trail.size
                orb.trail.forEachIndexed { i, pt ->
                    val t = (i + 1f) / (trailSize + 1f)
                    drawCircle(
                        color = (if (orb.returning) SeafoamMint else SolarAmber).copy(alpha = t * 0.42f),
                        radius = orbRadiusPx * (0.35f + t * 0.55f),
                        center = Offset(pt.x * cell, pt.y * cell)
                    )
                }
                // Soft glow halo
                drawCircle(
                    color = SolarAmber.copy(alpha = 0.28f),
                    radius = orbRadiusPx * 1.55f,
                    center = Offset(orb.x * cell, orb.y * cell)
                )
                // Crisp ivory-white core
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, IvoryInk, SolarAmber),
                        center = Offset(orb.x * cell - orbRadiusPx * 0.25f, orb.y * cell - orbRadiusPx * 0.25f),
                        radius = orbRadiusPx * 1.25f
                    ),
                    radius = orbRadiusPx,
                    center = Offset(orb.x * cell, orb.y * cell)
                )
            }

            // Launch Rail Core & Remaining Volley Count
            val launcherX = snapshot.launchX * cell
            val launcherY = GameEngine.LAUNCH_Y * cell
            val displayCount = if (snapshot.phase == GamePhase.FIRING) snapshot.orbsToLaunch else snapshot.volleyOrbCount
            if (displayCount > 0) {
                drawCircle(
                    color = SolarAmber.copy(alpha = 0.20f + pulse * 0.12f),
                    radius = orbRadiusPx * 1.85f,
                    center = Offset(launcherX, launcherY)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, SolarAmber),
                        center = Offset(launcherX - orbRadiusPx * 0.2f, launcherY - orbRadiusPx * 0.2f),
                        radius = orbRadiusPx * 1.2f
                    ),
                    radius = orbRadiusPx * 1.08f,
                    center = Offset(launcherX, launcherY)
                )
                hpPaint.textSize = cell * 0.28f
                hpPaint.color = SolarAmber.toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    "×$displayCount",
                    launcherX,
                    launcherY + cell * 0.42f,
                    hpPaint
                )
            }

            // Pending extra orbs badge floating near rail
            if (snapshot.pendingExtraOrbs > 0) {
                hpPaint.textSize = cell * 0.24f
                hpPaint.color = SeafoamMint.toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    "+${snapshot.pendingExtraOrbs}",
                    (launcherX + cell * 0.56f).coerceAtMost(boardW - cell * 0.35f),
                    launcherY - cell * 0.12f,
                    hpPaint
                )
            }

            // Shatter & Spark Particles
            for (p in snapshot.particles) {
                val frac = (p.life / p.maxLife).coerceIn(0f, 1f)
                drawCircle(
                    color = Color(p.colorArgb).copy(alpha = frac),
                    radius = p.size * cell * (0.4f + frac * 0.8f),
                    center = Offset(p.x * cell, p.y * cell)
                )
            }

            // Floating Score / Combo / Nova Texts
            for (ft in snapshot.floatingTexts) {
                val frac = (ft.life / ft.maxLife).coerceIn(0f, 1f)
                floatingPaint.textSize = cell * (if (ft.isLarge) 0.40f else 0.28f)
                floatingPaint.color = Color(ft.colorArgb).copy(alpha = frac).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    ft.text,
                    ft.x * cell,
                    ft.y * cell,
                    floatingPaint
                )
            }

            // Crisp Glass Arena Frame Border
            drawRoundRect(
                color = if (snapshot.inDanger) DangerCrimson.copy(alpha = dangerAlpha) else GlassBorder.copy(alpha = 0.85f),
                topLeft = Offset.Zero,
                size = Size(boardW, boardH),
                cornerRadius = CornerRadius(cell * 0.28f, cell * 0.28f),
                style = Stroke(width = cell * 0.045f)
            )
        }
    }
}

private fun DrawScope.drawPickup(pickup: PickupNode, cell: Float, pulse: Float) {
    val cx = (pickup.col + 0.5f) * cell
    val cy = (pickup.visualRow + 0.5f) * cell
    if (pickup.isGem) {
        val r = cell * (0.23f + pulse * 0.04f)
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.86f, cy)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.86f, cy)
            close()
        }
        drawCircle(
            color = SolarAmber.copy(alpha = 0.22f),
            radius = r * 1.45f,
            center = Offset(cx, cy)
        )
        drawPath(path, brush = Brush.linearGradient(listOf(IvoryInk, SolarAmber, CoralSunset)))
    } else {
        val outerR = cell * (0.29f + pulse * 0.045f)
        drawCircle(
            color = SeafoamMint.copy(alpha = 0.20f),
            radius = outerR * 1.32f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = SeafoamMint,
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.055f)
        )
        drawCircle(
            color = IvoryInk,
            radius = cell * 0.11f,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawPrismBlock(
    block: BlockCell,
    cell: Float,
    maxHpRef: Int,
    elapsedTime: Float,
    hpPaint: Paint
) {
    val pad = GameEngine.CELL_PAD * cell
    val baseLeft = block.col * cell + pad
    val baseTop = block.visualRow * cell + pad
    val fullW = cell - pad * 2f
    val cx = baseLeft + fullW / 2f
    val cy = baseTop + fullW / 2f
    val scaledW = fullW * block.pulseScale
    val left = cx - scaledW / 2f
    val top = cy - scaledW / 2f
    val right = left + scaledW
    val bottom = top + scaledW

    val baseColor = when (block.shape) {
        PrismShape.NOVA -> MagentaPulse
        PrismShape.BUMPER -> ElectricSky
        else -> prismColorForHp(block.hp, maxHpRef)
    }
    val displayFill = if (block.hitFlash > 0f) {
        androidx.compose.ui.graphics.lerp(baseColor, IvoryInk, block.hitFlash * 0.72f)
    } else {
        baseColor
    }

    // Expanding harmonic ring visually echoing each musical block touch
    if (block.hitFlash > 0.02f) {
        val progress = 1f - block.hitFlash
        val ringR = fullW * (0.48f + progress * 0.34f)
        drawCircle(
            color = baseColor.copy(alpha = block.hitFlash * 0.55f),
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = cell * 0.036f * block.hitFlash)
        )
    }

    when (block.shape) {
        PrismShape.RECT, PrismShape.NOVA -> {
            val cr = CornerRadius(scaledW * 0.20f, scaledW * 0.20f)
            // Soft drop glow
            drawRoundRect(
                color = baseColor.copy(alpha = 0.22f),
                topLeft = Offset(left - 2f, top - 1f),
                size = Size(scaledW + 4f, scaledW + 4f),
                cornerRadius = cr
            )
            // Main faceted body
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(displayFill, baseColor.copy(alpha = 0.76f)),
                    start = Offset(left, top),
                    end = Offset(right, bottom)
                ),
                topLeft = Offset(left, top),
                size = Size(scaledW, scaledW),
                cornerRadius = cr
            )
            // Crisp top specular edge
            drawRoundRect(
                color = Color.White.copy(alpha = 0.36f),
                topLeft = Offset(left + scaledW * 0.08f, top + scaledW * 0.06f),
                size = Size(scaledW * 0.84f, scaledW * 0.16f),
                cornerRadius = CornerRadius(scaledW * 0.1f, scaledW * 0.1f)
            )
            // Inner bevel outline
            drawRoundRect(
                color = Color.White.copy(alpha = if (block.shape == PrismShape.NOVA) 0.75f else 0.25f),
                topLeft = Offset(left, top),
                size = Size(scaledW, scaledW),
                cornerRadius = cr,
                style = Stroke(width = if (block.shape == PrismShape.NOVA) cell * 0.048f else cell * 0.025f)
            )

            // Nova cross emblem behind number
            if (block.shape == PrismShape.NOVA) {
                val glow = 0.55f + 0.45f * sin(elapsedTime * 8f)
                drawLine(
                    color = SolarAmber.copy(alpha = glow),
                    start = Offset(left + scaledW * 0.16f, cy),
                    end = Offset(right - scaledW * 0.16f, cy),
                    strokeWidth = cell * 0.07f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = SolarAmber.copy(alpha = glow),
                    start = Offset(cx, top + scaledW * 0.16f),
                    end = Offset(cx, bottom - scaledW * 0.16f),
                    strokeWidth = cell * 0.07f,
                    cap = StrokeCap.Round
                )
            }

            drawBlockHp(block.hp, cx, cy, scaledW, hpPaint)
        }

        PrismShape.BUMPER -> {
            val r = scaledW * 0.42f
            val path = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r, cy)
                close()
            }
            drawCircle(
                color = ElectricSky.copy(alpha = 0.22f + block.hitFlash * 0.4f),
                radius = r * 1.16f,
                center = Offset(cx, cy)
            )
            drawPath(
                path = path,
                brush = Brush.linearGradient(listOf(IvoryInk, displayFill, ElectricSky))
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.65f),
                style = Stroke(width = cell * 0.036f)
            )
            drawCircle(
                color = Color.White,
                radius = r * 0.26f,
                center = Offset(cx, cy)
            )
        }

        PrismShape.TRI_TL, PrismShape.TRI_TR, PrismShape.TRI_BL, PrismShape.TRI_BR -> {
            val path = Path().apply {
                when (block.shape) {
                    PrismShape.TRI_TL -> {
                        moveTo(left, top); lineTo(right, top); lineTo(left, bottom)
                    }
                    PrismShape.TRI_TR -> {
                        moveTo(left, top); lineTo(right, top); lineTo(right, bottom)
                    }
                    PrismShape.TRI_BL -> {
                        moveTo(left, top); lineTo(left, bottom); lineTo(right, bottom)
                    }
                    else -> {
                        moveTo(right, top); lineTo(left, bottom); lineTo(right, bottom)
                    }
                }
                close()
            }
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(displayFill, baseColor.copy(alpha = 0.72f)),
                    start = Offset(left, top),
                    end = Offset(right, bottom)
                )
            )
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.38f),
                style = Stroke(width = cell * 0.032f)
            )
            val tx = when (block.shape) {
                PrismShape.TRI_TL, PrismShape.TRI_BL -> left + scaledW * 0.34f
                else -> right - scaledW * 0.34f
            }
            val ty = when (block.shape) {
                PrismShape.TRI_TL, PrismShape.TRI_TR -> top + scaledW * 0.34f
                else -> bottom - scaledW * 0.32f
            }
            drawBlockHp(block.hp, tx, ty, scaledW * 0.78f, hpPaint)
        }
    }
}

private fun DrawScope.drawBlockHp(hp: Int, cx: Float, cy: Float, boxW: Float, paint: Paint) {
    val label = hp.toString()
    paint.textSize = when (label.length) {
        1 -> boxW * 0.42f
        2 -> boxW * 0.37f
        else -> boxW * 0.30f
    }
    paint.color = Color(0xFF0A1026).toArgb()
    val baseline = cy - (paint.descent() + paint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(label, cx, baseline, paint)
}
