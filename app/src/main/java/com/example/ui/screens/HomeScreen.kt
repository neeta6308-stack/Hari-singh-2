package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GameMode
import com.example.ui.theme.ArenaGlass
import com.example.ui.theme.CoralSunset
import com.example.ui.theme.ElectricSky
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.IvoryInk
import com.example.ui.theme.MagentaPulse
import com.example.ui.theme.MutedMist
import com.example.ui.theme.SeafoamMint
import com.example.ui.theme.SolarAmber
import com.example.data.SoundTheme
import com.example.ui.components.SoundMenuOverlay
import com.example.ui.components.soundThemeAccent
import com.example.ui.components.soundThemeNameRes
import com.example.ui.theme.VoidIndigo
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun HomeScreen(
    classicBest: Int,
    blitzBest: Int,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    soundTheme: SoundTheme,
    onStartMode: (GameMode) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onSelectSoundTheme: (SoundTheme) -> Unit,
    onPreviewSoundTheme: (SoundTheme) -> Unit
) {
    var showSoundMenu by remember { mutableStateOf(false) }
    val infinite = rememberInfiniteTransition(label = "home_ambient")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_prism_hero_1798292967116)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidIndigo)
    ) {
        // Generated hero artwork blended smoothly into Midnight Indigo
        AsyncImage(
            model = R.drawable.img_prism_hero_1798292967116,
            contentDescription = stringResource(R.string.cd_hero_backdrop),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle atmospheric vignette so title and mode cards pop crisply
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to VoidIndigo.copy(alpha = 0.25f),
                        0.45f to VoidIndigo.copy(alpha = 0.52f),
                        0.82f to VoidIndigo.copy(alpha = 0.90f),
                        1.0f to VoidIndigo.copy(alpha = 0.98f)
                    )
                )
        )

        // Gentle floating geometric prisms drifting over the backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val drawFloatingPrism = { cx: Float, cy: Float, r: Float, angle: Float, color: Color ->
                rotate(degrees = angle, pivot = Offset(cx, cy)) {
                    val path = Path().apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r * 0.92f, cy + r * 0.72f)
                        lineTo(cx - r * 0.92f, cy + r * 0.72f)
                        close()
                    }
                    drawPath(path, color = color.copy(alpha = 0.14f))
                    drawPath(path, color = color.copy(alpha = 0.55f), style = Stroke(width = 2.5f))
                }
            }
            drawFloatingPrism(
                w * 0.17f,
                h * 0.24f + sin(drift) * 14f,
                28.dp.toPx(),
                drift * 22f,
                SolarAmber
            )
            drawFloatingPrism(
                w * 0.84f,
                h * 0.30f + sin(drift + 1.8f) * 16f,
                22.dp.toPx(),
                -drift * 28f,
                SeafoamMint
            )
            drawFloatingPrism(
                w * 0.74f,
                h * 0.16f + sin(drift + 3.6f) * 10f,
                16.dp.toPx(),
                drift * 18f,
                MagentaPulse
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Utility Row (Sound Pack Menu, Mute & Haptics)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeAccent = soundThemeAccent(soundTheme)
                Surface(
                    onClick = { showSoundMenu = true },
                    shape = CircleShape,
                    color = ArenaGlass.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_sound_menu_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = stringResource(R.string.cd_open_sound_menu),
                            tint = activeAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(soundThemeNameRes(soundTheme)),
                            style = MaterialTheme.typography.labelMedium,
                            color = IvoryInk,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = ArenaGlass.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.7f))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier.testTag("home_sound_toggle")
                        ) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.cd_toggle_sound),
                                tint = if (soundEnabled) SolarAmber else MutedMist,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleHaptics,
                            modifier = Modifier.testTag("home_haptics_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Vibration,
                                contentDescription = stringResource(R.string.cd_toggle_haptics),
                                tint = if (hapticsEnabled) SeafoamMint else MutedMist,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Hero Title Lockup
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = GlassElevated.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SolarAmber,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.subtitle_tagline),
                        style = MaterialTheme.typography.labelMedium,
                        color = IvoryInk
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.title_prism),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 62.sp,
                    letterSpacing = 2.sp,
                    lineHeight = 58.sp
                ),
                color = IvoryInk,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.title_break),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 54.sp,
                    letterSpacing = 6.sp,
                    lineHeight = 52.sp,
                    brush = Brush.horizontalGradient(
                        listOf(SolarAmber, CoralSunset, MagentaPulse)
                    )
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.weight(0.75f))

            // Mode Cards
            ModeLaunchCard(
                title = stringResource(R.string.action_play_classic),
                subtitle = stringResource(R.string.action_play_classic_desc),
                bestScore = classicBest,
                accent = SolarAmber,
                icon = Icons.Rounded.PlayArrow,
                isPrimary = true,
                testTag = "play_classic_button",
                onClick = { onStartMode(GameMode.CLASSIC) }
            )

            Spacer(modifier = Modifier.height(14.dp))

            ModeLaunchCard(
                title = stringResource(R.string.action_play_blitz),
                subtitle = stringResource(R.string.action_play_blitz_desc),
                bestScore = blitzBest,
                accent = ElectricSky,
                icon = Icons.Rounded.Bolt,
                isPrimary = false,
                testTag = "play_blitz_button",
                onClick = { onStartMode(GameMode.BLITZ) }
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Compact How-to-Play Glass Footer
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ArenaGlass.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = SeafoamMint,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.tip_ricochet),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMist
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        if (showSoundMenu) {
            BackHandler { showSoundMenu = false }
        }
        AnimatedVisibility(
            visible = showSoundMenu,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SoundMenuOverlay(
                selectedTheme = soundTheme,
                onSelectTheme = onSelectSoundTheme,
                onPreviewTheme = onPreviewSoundTheme,
                onDismiss = { showSoundMenu = false }
            )
        }
    }
}

@Composable
private fun ModeLaunchCard(
    title: String,
    subtitle: String,
    bestScore: Int,
    accent: Color,
    icon: ImageVector,
    isPrimary: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgBrush = if (isPrimary) {
        Brush.horizontalGradient(
            listOf(SolarAmber, CoralSunset)
        )
    } else {
        Brush.horizontalGradient(
            listOf(GlassElevated.copy(alpha = 0.94f), ArenaGlass.copy(alpha = 0.94f))
        )
    }

    val contentColor = if (isPrimary) VoidIndigo else IvoryInk
    val subColor = if (isPrimary) VoidIndigo.copy(alpha = 0.78f) else MutedMist
    val border = if (isPrimary) {
        BorderStroke(1.dp, IvoryInk.copy(alpha = 0.35f))
    } else {
        BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = border,
        shadowElevation = if (isPrimary) 12.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .background(bgBrush)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isPrimary) VoidIndigo.copy(alpha = 0.16f) else accent.copy(alpha = 0.18f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isPrimary) VoidIndigo else accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = contentColor
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subColor
                    )
                }
                if (bestScore > 0) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = if (isPrimary) VoidIndigo.copy(alpha = 0.18f) else VoidIndigo.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = if (isPrimary) VoidIndigo else SolarAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = bestScore.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isPrimary) VoidIndigo else IvoryInk
                            )
                        }
                    }
                }
            }
        }
    }
}
