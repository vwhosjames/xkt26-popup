package dev.xkt26.popup.ui.screens

import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xkt26.popup.R
import dev.xkt26.popup.domain.AppSettings
import dev.xkt26.popup.domain.LiveTargetState
import dev.xkt26.popup.domain.SoundPreset
import dev.xkt26.popup.system.PermissionStatus
import dev.xkt26.popup.system.ShizukuStatus
import dev.xkt26.popup.ui.components.pressScale
import java.text.DateFormat
import java.util.Date
import dev.xkt26.popup.ui.theme.AlertRed
import dev.xkt26.popup.ui.theme.DesignTokens
import dev.xkt26.popup.ui.theme.MonsterCyanBorder
import dev.xkt26.popup.ui.theme.MonsterCyanSoft
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    settings: AppSettings,
    liveState: LiveTargetState,
    permissions: PermissionStatus,
    mediaVolume: Int,
    maxMediaVolume: Int,
    isPlaying: Boolean,
    eqStatusText: String,
    isFindTonePlaying: Boolean,
    isAmbientPlaying: Boolean,
    shizukuStatus: ShizukuStatus,
    onVolumeChange: (Int) -> Unit,
    onPlayPause: () -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSelectPreset: (SoundPreset) -> Unit,
    onOpenSystemEq: () -> Unit,
    onOpenAmbient: () -> Unit,
    onOpenMultiAudio: () -> Unit,
    onSetBtTimerMinutes: (Int) -> Unit,
    onPickBtTimerTime: () -> Unit,
    onCancelBtTimer: () -> Unit,
    onSetupShizuku: () -> Unit,
    onToggleFindTone: () -> Unit,
    onOpenControlsGuide: () -> Unit,
    onTestPopup: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestBluetooth: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFindWarning by remember { mutableStateOf(false) }
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val grantedCount = listOf(
        permissions.bluetoothConnectGranted,
        permissions.overlayGranted,
        permissions.notificationsGranted,
        permissions.batteryOptimizationIgnored
    ).count { it }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bento Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = buildAnnotatedString {
                            append("Monster ")
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                append("XKT26")
                            }
                        },
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = settings.selectedTargetName ?: "Auto-match XKT26 / Monster",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Bento Row 1: Battery Ring Tile + Hardware Preview Tile
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoTile(
                    accent = liveState.connected,
                    modifier = Modifier
                        .weight(1f)
                        .height(144.dp)
                ) {
                    BatteryRing(
                        percent = liveState.batteryPercent,
                        connected = liveState.connected,
                        isDark = isDark
                    )
                    Column {
                        Text(
                            text = if (liveState.connected) "Connected" else "Disconnected",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (liveState.connected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        val subtitle = if (liveState.connected) {
                            "Earbuds HFP"
                        } else {
                            settings.lastConnectedAtMillis?.let { lastSeen ->
                                DateUtils.getRelativeTimeSpanString(
                                    lastSeen,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS
                                ).toString()
                            } ?: "Waiting..."
                        }
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                BentoTile(
                    accent = false,
                    modifier = Modifier
                        .weight(1f)
                        .height(144.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDark) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(Color(0x3634BEEC), Color.Transparent)
                                        )
                                    )
                            )
                        }
                        Image(
                            painter = painterResource(id = R.drawable.xkt26_earbuds),
                            contentDescription = "Monster Airmars XKT26",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(74.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Case",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "—",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Bento Row 2: Test Popup + Find Sound Action Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionBentoTile(
                    icon = Icons.Rounded.PlayArrow,
                    title = "Test Popup",
                    subtitle = "Preview card",
                    accent = false,
                    enabled = true,
                    onClick = onTestPopup,
                    modifier = Modifier.weight(1f)
                )
                ActionBentoTile(
                    icon = if (isFindTonePlaying) Icons.Rounded.Stop else Icons.Rounded.NotificationsActive,
                    title = if (isFindTonePlaying) "Stop Ping" else "Find Sound",
                    subtitle = if (isFindTonePlaying) "Playing..." else "20s loud ping",
                    accent = isFindTonePlaying,
                    enabled = liveState.connected || isFindTonePlaying,
                    onClick = {
                        if (isFindTonePlaying) {
                            onToggleFindTone()
                        } else {
                            showFindWarning = true
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Full-Width Media Control Deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPreviousTrack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(20.dp))
                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(20.dp))
                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Slider(
                        value = mediaVolume.toFloat(),
                        onValueChange = { onVolumeChange(it.roundToInt()) },
                        valueRange = 0f..maxMediaVolume.coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(mediaVolume * 100f / maxMediaVolume.coerceAtLeast(1)).roundToInt()}%",
                        style = DesignTokens.TabularNumberStyle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Compact Sound Preset row
                if (eqStatusText.contains("active", ignoreCase = true)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SoundPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = settings.soundPreset == preset,
                                onClick = { onSelectPreset(preset) },
                                label = { Text(preset.label, fontSize = 11.sp, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Bento Row 3: Ambient Sound + Multi-Audio (HyperOS)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionBentoTile(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Ambient Sound",
                    subtitle = if (isAmbientPlaying) "Playing" else "MP3 mixer ›",
                    accent = isAmbientPlaying,
                    enabled = true,
                    onClick = onOpenAmbient,
                    modifier = Modifier.weight(1f)
                )
                ActionBentoTile(
                    icon = Icons.Rounded.Layers,
                    title = "Multi-Audio",
                    subtitle = "YT + Spotify ›",
                    accent = false,
                    enabled = true,
                    onClick = onOpenMultiAudio,
                    modifier = Modifier.weight(1f)
                )
            }

            // Scheduled Bluetooth Auto-OFF Timer (via Shizuku)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(DesignTokens.CardRadius))
                    .background(
                        if (settings.btTimerTriggerAtMillis != null) MonsterCyanSoft
                        else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        1.dp,
                        if (settings.btTimerTriggerAtMillis != null) MonsterCyanBorder
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        RoundedCornerShape(DesignTokens.CardRadius)
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = if (settings.btTimerTriggerAtMillis != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "BT Auto-OFF Timer",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = when (shizukuStatus) {
                            ShizukuStatus.READY -> "Shizuku Ready"
                            ShizukuStatus.NEEDS_PERMISSION -> "Allow Shizuku"
                            ShizukuStatus.NOT_RUNNING -> "Start Shizuku"
                            ShizukuStatus.NOT_INSTALLED -> "Get Shizuku"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (shizukuStatus == ShizukuStatus.READY) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.clickable(enabled = shizukuStatus != ShizukuStatus.READY) {
                            onSetupShizuku()
                        }
                    )
                }

                val triggerAt = settings.btTimerTriggerAtMillis
                if (triggerAt != null) {
                    val formatted = remember(triggerAt) {
                        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(triggerAt))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Turns off BT at $formatted",
                            style = DesignTokens.TabularNumberStyle,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                        TextButton(onClick = onCancelBtTimer) {
                            Text("Cancel", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Text(
                        text = "Turns off Bluetooth via Shizuku so alarms play on your phone speaker.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h").forEach { (mins, label) ->
                        OutlinedButton(
                            onClick = {
                                if (shizukuStatus == ShizukuStatus.READY) {
                                    onSetBtTimerMinutes(mins)
                                } else {
                                    onSetupShizuku()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (shizukuStatus == ShizukuStatus.READY) {
                            onPickBtTimerTime()
                        } else {
                            onSetupShizuku()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Pick exact time", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Bento Row 4: System EQ + Touch Guide Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionBentoTile(
                    icon = Icons.Rounded.Equalizer,
                    title = "System EQ",
                    subtitle = "HyperOS ›",
                    accent = false,
                    enabled = true,
                    onClick = onOpenSystemEq,
                    modifier = Modifier.weight(1f)
                )
                ActionBentoTile(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = "Touch Guide",
                    subtitle = "Gestures ›",
                    accent = false,
                    enabled = true,
                    onClick = onOpenControlsGuide,
                    modifier = Modifier.weight(1f)
                )
            }

            // Compact Permissions Bento Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Permissions",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$grantedCount/4 OK",
                        style = DesignTokens.TabularNumberStyle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (grantedCount == 4) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                PermissionRow(
                    title = "Bluetooth Connect",
                    granted = permissions.bluetoothConnectGranted,
                    onClick = onRequestBluetooth
                )
                PermissionRow(
                    title = "Display over other apps",
                    granted = permissions.overlayGranted,
                    onClick = onRequestOverlay
                )
                PermissionRow(
                    title = "Notifications",
                    granted = permissions.notificationsGranted,
                    onClick = onRequestNotifications
                )
                PermissionRow(
                    title = "Battery: No restrictions",
                    granted = permissions.batteryOptimizationIgnored,
                    onClick = onRequestBatteryOptimization
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showFindWarning) {
        AlertDialog(
            onDismissRequest = { showFindWarning = false },
            title = { Text("Play Find Sound?") },
            text = {
                Text("This plays a loud high-pitched tone through your connected earbuds for up to 20 seconds. Make sure they are not in your ears.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFindWarning = false
                        onToggleFindTone()
                    }
                ) {
                    Text("Play Tone")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFindWarning = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BentoTile(
    accent: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bg = if (accent) {
        Brush.linearGradient(
            colors = listOf(MonsterCyanSoft, MaterialTheme.colorScheme.surface)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface)
        )
    }
    val borderColor = if (accent) MonsterCyanBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        content()
    }
}

@Composable
private fun ActionBentoTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (accent) MonsterCyanSoft else MaterialTheme.colorScheme.surface,
        animationSpec = tween(durationMillis = 150),
        label = "action_tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (accent) MonsterCyanBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        animationSpec = tween(durationMillis = 150),
        label = "action_tile_border"
    )
    Column(
        modifier = modifier
            .pressScale(interactionSource, pressedScale = 0.96f)
            .height(92.dp)
            .clip(RoundedCornerShape(DesignTokens.TileRadius))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(DesignTokens.TileRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                accent -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.size(22.dp)
        )
        Column {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BatteryRing(
    percent: Int?,
    connected: Boolean,
    isDark: Boolean
) {
    val primary = MaterialTheme.colorScheme.primary
    val track = if (isDark) Color(0xFF232831) else Color(0xFFDDE5ED)
    val targetSweep = if (connected && percent != null) {
        (percent.coerceIn(0, 100) / 100f) * 360f
    } else {
        0f
    }
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "battery_ring_sweep"
    )
    val targetRingColor = when {
        !connected || percent == null -> track
        percent <= 20 -> AlertRed
        else -> primary
    }
    val ringColor by animateColorAsState(
        targetValue = targetRingColor,
        animationSpec = tween(durationMillis = 250),
        label = "battery_ring_color"
    )

    Box(
        modifier = Modifier.size(62.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )
            if (animatedSweep > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = if (connected && percent != null) "$percent%" else "—",
            style = DesignTokens.TabularNumberStyle,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (!granted) {
            Text(
                text = "Allow",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
