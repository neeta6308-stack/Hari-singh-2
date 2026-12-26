package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SoundTheme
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
import com.example.ui.theme.VoidIndigo

data class SoundThemeMeta(
    val theme: SoundTheme,
    val titleRes: Int,
    val descRes: Int,
    val accent: Color,
    val icon: ImageVector
)

val AllSoundThemes: List<SoundThemeMeta> = listOf(
    SoundThemeMeta(
        theme = SoundTheme.HEROIC,
        titleRes = R.string.sound_heroic_name,
        descRes = R.string.sound_heroic_desc,
        accent = SolarAmber,
        icon = Icons.Rounded.Shield
    ),
    SoundThemeMeta(
        theme = SoundTheme.CRYSTAL,
        titleRes = R.string.sound_crystal_name,
        descRes = R.string.sound_crystal_desc,
        accent = SeafoamMint,
        icon = Icons.Rounded.AutoAwesome
    ),
    SoundThemeMeta(
        theme = SoundTheme.ARCADE,
        titleRes = R.string.sound_arcade_name,
        descRes = R.string.sound_arcade_desc,
        accent = CoralSunset,
        icon = Icons.Rounded.SportsEsports
    ),
    SoundThemeMeta(
        theme = SoundTheme.KALIMBA,
        titleRes = R.string.sound_kalimba_name,
        descRes = R.string.sound_kalimba_desc,
        accent = ElectricSky,
        icon = Icons.Rounded.Spa
    ),
    SoundThemeMeta(
        theme = SoundTheme.SYNTH,
        titleRes = R.string.sound_synth_name,
        descRes = R.string.sound_synth_desc,
        accent = MagentaPulse,
        icon = Icons.Rounded.GraphicEq
    )
)

fun soundThemeNameRes(theme: SoundTheme): Int =
    AllSoundThemes.firstOrNull { it.theme == theme }?.titleRes ?: R.string.sound_heroic_name

fun soundThemeAccent(theme: SoundTheme): Color =
    AllSoundThemes.firstOrNull { it.theme == theme }?.accent ?: SolarAmber

@Composable
fun SoundMenuOverlay(
    selectedTheme: SoundTheme,
    onSelectTheme: (SoundTheme) -> Unit,
    onPreviewTheme: (SoundTheme) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidIndigo.copy(alpha = 0.84f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = ArenaGlass,
            border = BorderStroke(1.5.dp, GlassBorder),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clickable(enabled = false) {}
                .testTag("sound_menu_overlay")
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SolarAmber.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = SolarAmber,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.label_choose_sound),
                                style = MaterialTheme.typography.headlineSmall,
                                color = IvoryInk
                            )
                            Text(
                                text = stringResource(R.string.subtitle_choose_sound),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedMist
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("sound_menu_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_done),
                            tint = MutedMist,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AllSoundThemes.forEach { item ->
                        val isSelected = item.theme == selectedTheme
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) item.accent.copy(alpha = 0.14f) else GlassElevated.copy(alpha = 0.72f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) item.accent else GlassBorder.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectTheme(item.theme) }
                                .testTag("sound_option_${item.theme.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = item.accent.copy(alpha = 0.18f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = item.accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(item.titleRes),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = IvoryInk
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = stringResource(R.string.label_active_sound),
                                                tint = item.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(item.descRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedMist,
                                        maxLines = 1
                                    )
                                }

                                IconButton(
                                    onClick = { onPreviewTheme(item.theme) },
                                    modifier = Modifier.testTag("preview_sound_${item.theme.key}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_preview_sound),
                                        tint = if (isSelected) item.accent else IvoryInk,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarAmber,
                        contentColor = VoidIndigo
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sound_menu_done_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_done),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
