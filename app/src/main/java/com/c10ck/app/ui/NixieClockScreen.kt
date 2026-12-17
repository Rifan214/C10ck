package com.c10ck.app.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.c10ck.app.model.LapEntry
import com.c10ck.app.model.ClockMode
import com.c10ck.app.model.TubeFormatter
import com.c10ck.app.ui.nixie3d.Nixie3DRack
import com.c10ck.app.ui.nixie3d.TiltState
import com.c10ck.app.ui.theme.NixieColors
import kotlinx.coroutines.delay

@Composable
fun NixieClockScreen(
    uiState: NixieClockUiState,
    tiltState: TiltState,
    onSelectMode: (ClockMode) -> Unit,
    onToggle24Hour: () -> Unit,
    onTogglePulseDots: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onToggleStopwatch: () -> Unit,
    onLapStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    onSelectTimerPreset: (Long) -> Unit,
    onAdjustTimerSeconds: (Long) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onAddOneMinute: () -> Unit,
    onStopAlarm: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = NixieColors.PureBlack
    ) {
        if (isLandscape) {
            LandscapeDeskClockLayout(
                uiState = uiState,
                tiltState = tiltState,
                onSelectMode = onSelectMode,
                onToggleStopwatch = onToggleStopwatch,
                onResetStopwatch = onResetStopwatch,
                onToggleTimer = onToggleTimer,
                onResetTimer = onResetTimer,
                onStopAlarm = onStopAlarm
            )
        } else {
            PortraitControlLayout(
                uiState = uiState,
                tiltState = tiltState,
                onSelectMode = onSelectMode,
                onToggle24Hour = onToggle24Hour,
                onTogglePulseDots = onTogglePulseDots,
                onToggleKeepScreenOn = onToggleKeepScreenOn,
                onToggleStopwatch = onToggleStopwatch,
                onLapStopwatch = onLapStopwatch,
                onResetStopwatch = onResetStopwatch,
                onSelectTimerPreset = onSelectTimerPreset,
                onAdjustTimerSeconds = onAdjustTimerSeconds,
                onToggleTimer = onToggleTimer,
                onResetTimer = onResetTimer,
                onAddOneMinute = onAddOneMinute,
                onStopAlarm = onStopAlarm
            )
        }
    }
}

@Composable
private fun PortraitControlLayout(
    uiState: NixieClockUiState,
    tiltState: TiltState,
    onSelectMode: (ClockMode) -> Unit,
    onToggle24Hour: () -> Unit,
    onTogglePulseDots: () -> Unit,
    onToggleKeepScreenOn: () -> Unit,
    onToggleStopwatch: () -> Unit,
    onLapStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    onSelectTimerPreset: (Long) -> Unit,
    onAdjustTimerSeconds: (Long) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onAddOneMinute: () -> Unit,
    onStopAlarm: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header bar (Keep Screen On toggle)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleKeepScreenOn) {
                Icon(
                    imageVector = if (uiState.keepScreenOn) Icons.Default.WbSunny else Icons.Default.ScreenLockPortrait,
                    contentDescription = "Toggle Keep Screen On",
                    tint = if (uiState.keepScreenOn) NixieColors.NeonAmberLight else NixieColors.TextMuted
                )
            }
        }

        // Hero 3D 8-Tube Nixie Display (Google Filament)
        Nixie3DRack(
            tubes = uiState.tubes,
            tiltState = tiltState,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.15f)
                .clip(RoundedCornerShape(16.dp))
        )

        // 4-Mode Selector
        ModeSelectorBar(
            selectedMode = uiState.mode,
            onSelectMode = onSelectMode
        )

        // Mode-specific control panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(NixieColors.SurfaceDark)
                .border(1.dp, NixieColors.OutlineSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            when (uiState.mode) {
                ClockMode.CLOCK -> ClockControlPanel(
                    uiState = uiState,
                    onToggle24Hour = onToggle24Hour,
                    onTogglePulseDots = onTogglePulseDots
                )

                ClockMode.DATE -> DateInfoPanel(uiState = uiState)

                ClockMode.STOPWATCH -> StopwatchControlPanel(
                    isRunning = uiState.stopwatchRunning,
                    elapsedMillis = uiState.stopwatchElapsedMillis,
                    laps = uiState.stopwatchLaps,
                    onToggle = onToggleStopwatch,
                    onLap = onLapStopwatch,
                    onReset = onResetStopwatch
                )

                ClockMode.TIMER -> TimerControlPanel(
                    uiState = uiState,
                    onSelectPreset = onSelectTimerPreset,
                    onAdjustSeconds = onAdjustTimerSeconds,
                    onToggle = onToggleTimer,
                    onReset = onResetTimer,
                    onAddOneMinute = onAddOneMinute,
                    onStopAlarm = onStopAlarm
                )
            }
        }
    }
}

@Composable
private fun LandscapeDeskClockLayout(
    uiState: NixieClockUiState,
    tiltState: TiltState,
    onSelectMode: (ClockMode) -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onStopAlarm: () -> Unit
) {
    var controlsVisible by remember { mutableStateOf(false) }

    // Auto-hide controls after 4 seconds
    LaunchedEffect(controlsVisible, uiState.mode, uiState.timerAlarmRinging) {
        if (controlsVisible && !uiState.timerAlarmRinging) {
            delay(4000L)
            controlsVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NixieColors.PureBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
            }
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Nixie3DRack(
                tubes = uiState.tubes,
                tiltState = tiltState,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (uiState.timerAlarmRinging) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
            ) {
                AlarmRingingBanner(onStopAlarm = onStopAlarm)
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE614100E))
                    .border(1.dp, NixieColors.OutlineSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClockMode.entries.forEach { mode ->
                    val selected = mode == uiState.mode
                    Text(
                        text = mode.label,
                        color = if (selected) NixieColors.PureBlack else NixieColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) NixieColors.NeonAmber else Color.Transparent)
                            .clickable {
                                onSelectMode(mode)
                                controlsVisible = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (uiState.mode == ClockMode.STOPWATCH || uiState.mode == ClockMode.TIMER) {
                    val running = if (uiState.mode == ClockMode.STOPWATCH) uiState.stopwatchRunning else uiState.timerRunning
                    IconButton(
                        onClick = {
                            if (uiState.mode == ClockMode.STOPWATCH) onToggleStopwatch() else onToggleTimer()
                            controlsVisible = true
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (running) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Start or Pause",
                            tint = NixieColors.NeonAmberLight
                        )
                    }
                    IconButton(
                        onClick = {
                            if (uiState.mode == ClockMode.STOPWATCH) onResetStopwatch() else onResetTimer()
                            controlsVisible = true
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset",
                            tint = NixieColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorBar(
    selectedMode: ClockMode,
    onSelectMode: (ClockMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NixieColors.SurfaceDark)
            .border(1.dp, NixieColors.OutlineSubtle, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ClockMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) NixieColors.NeonAmber else Color.Transparent)
                    .clickable { onSelectMode(mode) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.label,
                    color = if (selected) NixieColors.PureBlack else NixieColors.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ClockControlPanel(
    uiState: NixieClockUiState,
    onToggle24Hour: () -> Unit,
    onTogglePulseDots: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToggleChip(
                label = if (uiState.use24Hour) "FORMAT: 24H" else "FORMAT: 12H",
                active = uiState.use24Hour,
                onClick = onToggle24Hour,
                modifier = Modifier.weight(1f)
            )
            ToggleChip(
                label = if (uiState.pulseClockDots) "DOTS: PULSE" else "DOTS: STEADY",
                active = uiState.pulseClockDots,
                onClick = onTogglePulseDots,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DateInfoPanel(uiState: NixieClockUiState) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(NixieColors.SurfaceElevated)
                .border(1.dp, NixieColors.OutlineSubtle, RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            Text(
                text = uiState.fullDateReadable,
                color = NixieColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryStatCard(
                title = "DAY OF YEAR",
                value = uiState.dayOfYear.toString().padStart(3, '0'),
                modifier = Modifier.weight(1f)
            )
            TelemetryStatCard(
                title = "ISO WEEK",
                value = "W${uiState.weekOfYear.toString().padStart(2, '0')}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StopwatchControlPanel(
    isRunning: Boolean,
    elapsedMillis: Long,
    laps: List<LapEntry>,
    onToggle: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onToggle,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) NixieColors.SurfaceElevated else NixieColors.NeonAmber,
                    contentColor = if (isRunning) NixieColors.NeonAmberLight else NixieColors.PureBlack
                ),
                border = if (isRunning) BorderStroke(1.dp, NixieColors.NeonAmber) else null,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1.15f)
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isRunning) "PAUSE" else if (elapsedMillis > 0L) "RESUME" else "START",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }

            OutlinedButton(
                onClick = onLap,
                enabled = isRunning || elapsedMillis > 0L,
                border = BorderStroke(1.dp, NixieColors.OutlineSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NixieColors.TextPrimary),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(0.92f)
            ) {
                Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "LAP",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }

            OutlinedButton(
                onClick = onReset,
                enabled = elapsedMillis > 0L || laps.isNotEmpty(),
                border = BorderStroke(1.dp, NixieColors.OutlineSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NixieColors.TextMuted),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(0.93f)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "RESET",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        HorizontalDivider(color = NixieColors.OutlineSubtle)

        if (laps.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "NO LAPS RECORDED",
                    color = NixieColors.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(laps, key = { it.index }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(NixieColors.SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${entry.index.toString().padStart(2, '0')}",
                            color = NixieColors.NeonAmber,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "+${TubeFormatter.formatMillisReadable(entry.lapMillis)}",
                            color = NixieColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                        Text(
                            text = TubeFormatter.formatMillisReadable(entry.totalMillis),
                            color = NixieColors.TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerControlPanel(
    uiState: NixieClockUiState,
    onSelectPreset: (Long) -> Unit,
    onAdjustSeconds: (Long) -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onAddOneMinute: () -> Unit,
    onStopAlarm: () -> Unit
) {
    val presets = remember {
        listOf(
            "30S" to 30L,
            "1M" to 60L,
            "5M" to 300L,
            "10M" to 600L,
            "15M" to 900L,
            "25M" to 1500L,
            "45M" to 2700L
        )
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(presets) { (label, secs) ->
                    val selected = !uiState.timerRunning &&
                        uiState.timerConfiguredMillis == secs * 1000L &&
                        uiState.timerRemainingMillis == secs * 1000L
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) NixieColors.NeonAmber else NixieColors.SurfaceElevated)
                            .border(
                                1.dp,
                                if (selected) NixieColors.NeonAmberLight else NixieColors.OutlineSubtle,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = !uiState.timerRunning) { onSelectPreset(secs) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) NixieColors.PureBlack else NixieColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (!uiState.timerRunning && !uiState.timerAlarmRinging) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StepperUnit(
                        label = "MIN",
                        onMinus = { onAdjustSeconds(-60L) },
                        onPlus = { onAdjustSeconds(60L) },
                        modifier = Modifier.weight(1f)
                    )
                    StepperUnit(
                        label = "10S",
                        onMinus = { onAdjustSeconds(-10L) },
                        onPlus = { onAdjustSeconds(10L) },
                        modifier = Modifier.weight(1f)
                    )
                    StepperUnit(
                        label = "1S",
                        onMinus = { onAdjustSeconds(-1L) },
                        onPlus = { onAdjustSeconds(1L) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(NixieColors.SurfaceElevated)
                        .border(1.dp, NixieColors.OutlineSubtle, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (uiState.timerAlarmRinging) {
                            "TIMER COMPLETE"
                        } else {
                            "COUNTDOWN ACTIVE IN BACKGROUND - ${TubeFormatter.formatTimerReadable(uiState.timerRemainingMillis)}"
                        },
                        color = if (uiState.timerAlarmRinging) NixieColors.AlarmRed else NixieColors.NeonAmberLight,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.timerAlarmRinging) {
                Button(
                    onClick = onStopAlarm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NixieColors.AlarmRed,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1.6f)
                ) {
                    Icon(Icons.Default.NotificationsOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "STOP ALARM",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Button(
                    onClick = onToggle,
                    enabled = uiState.timerRunning || uiState.timerRemainingMillis > 0L || uiState.timerConfiguredMillis > 0L,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.timerRunning) NixieColors.SurfaceElevated else NixieColors.NeonAmber,
                        contentColor = if (uiState.timerRunning) NixieColors.NeonAmberLight else NixieColors.PureBlack
                    ),
                    border = if (uiState.timerRunning) BorderStroke(1.dp, NixieColors.NeonAmber) else null,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1.15f)
                ) {
                    Icon(
                        imageVector = if (uiState.timerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (uiState.timerRunning) "PAUSE" else "START",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onAddOneMinute,
                    border = BorderStroke(1.dp, NixieColors.OutlineSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NixieColors.NeonAmberLight),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier.weight(0.85f)
                ) {
                    Text(
                        text = "+1M",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            OutlinedButton(
                onClick = onReset,
                border = BorderStroke(1.dp, NixieColors.OutlineSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NixieColors.TextMuted),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                modifier = Modifier.weight(1.0f)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "RESET",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun StepperUnit(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NixieColors.SurfaceElevated)
            .border(1.dp, NixieColors.OutlineSubtle, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = NixieColors.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF281F1A))
                    .clickable(onClick = onMinus),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label", tint = NixieColors.TextPrimary, modifier = Modifier.size(16.dp))
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF281F1A))
                    .clickable(onClick = onPlus),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label", tint = NixieColors.NeonAmberLight, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ToggleChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color(0xFF281A10) else NixieColors.SurfaceElevated)
            .border(
                1.dp,
                if (active) NixieColors.NeonAmber.copy(alpha = 0.7f) else NixieColors.OutlineSubtle,
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) NixieColors.NeonAmberLight else NixieColors.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TelemetryStatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(NixieColors.SurfaceElevated)
            .border(1.dp, NixieColors.OutlineSubtle, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            color = NixieColors.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
        Text(
            text = value,
            color = NixieColors.NeonAmberLight,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
    }
}

@Composable
private fun AlarmRingingBanner(onStopAlarm: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NixieColors.AlarmRed.copy(alpha = 0.22f))
            .border(1.dp, NixieColors.AlarmRed, RoundedCornerShape(12.dp))
            .clickable(onClick = onStopAlarm)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "TIMER COMPLETE",
            color = Color(0xFFFFD6CE),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
        Text(
            text = "STOP ALARM",
            color = Color.White,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(NixieColors.AlarmRed)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
