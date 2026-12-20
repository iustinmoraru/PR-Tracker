package com.iustinmoraru.prtracker.ui.timer

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.deadhang.Deadhang
import com.iustinmoraru.prtracker.data.deadhang.TimerMode
import com.iustinmoraru.prtracker.sensors.ShakeDetector
import com.iustinmoraru.prtracker.sensors.VoiceCommand
import com.iustinmoraru.prtracker.sensors.VoiceCommandListener
import androidx.core.content.ContextCompat
import com.iustinmoraru.prtracker.ui.common.vibrate
import com.iustinmoraru.prtracker.ui.components.ErrorMessage
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.components.ProgressRing
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.OnViolet
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.theme.Violet

/** Callbacks of the deadhang tab, implemented by [TimerViewModel]. */
data class TimerActions(
    val toggle: () -> Unit,
    /** Spoken "Start timer". */
    val voiceStart: () -> Unit,
    /** Spoken "Stop timer". */
    val voiceStop: () -> Unit,
    val reset: () -> Unit,
    val stopAndSave: () -> Unit,
    val selectMode: (TimerMode) -> Unit,
    val selectTarget: (Int) -> Unit,
    val selectStartDelay: (Int) -> Unit,
    val deleteHang: (Deadhang) -> Unit,
    val onSaveErrorShown: () -> Unit,
)

/** "01:05" */
private fun formatSeconds(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)

/**
 * "Deadhang" tab: countdown or count-up ring, optional start delay, controls and history.
 * Uses the accelerometer (shake to start/pause), vibration, and keeps the screen on.
 */
@Composable
fun TimerTab(state: TimerUiState, actions: TimerActions, bottomPadding: Dp) {
    val colors = PrTheme.colors
    val context = LocalContext.current
    val view = LocalView.current
    val currentToggle by rememberUpdatedState(actions.toggle)
    val active = state.phase == TimerPhase.RUNNING || state.phase == TimerPhase.PREPARING

    // Shake-to-toggle while this tab is on screen.
    val shakeDetector = remember { ShakeDetector(context) { currentToggle() } }
    DisposableEffect(shakeDetector) {
        shakeDetector.start()
        onDispose { shakeDetector.stop() }
    }

    // Voice commands ("Start timer" / "Stop timer") while this tab is on screen and they are on.
    val currentVoiceStart by rememberUpdatedState(actions.voiceStart)
    val currentVoiceStop by rememberUpdatedState(actions.voiceStop)
    val voiceListener = remember {
        VoiceCommandListener(context) { command ->
            if (command == VoiceCommand.START) currentVoiceStart() else currentVoiceStop()
            vibrate(context)
        }
    }
    val voiceAvailable = remember { voiceListener.isAvailable }
    var voiceEnabled by rememberSaveable { mutableStateOf(false) }
    var voiceDenied by rememberSaveable { mutableStateOf(false) }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        voiceEnabled = granted
        voiceDenied = !granted
    }
    val onVoiceToggle = {
        when {
            voiceEnabled -> voiceEnabled = false
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> {
                voiceDenied = false
                voiceEnabled = true
            }
            else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    DisposableEffect(voiceEnabled) {
        if (voiceEnabled) voiceListener.start()
        onDispose { voiceListener.stop() }
    }

    // Keep the display awake while getting ready, during a hang and while listening for commands.
    DisposableEffect(active, voiceEnabled) {
        view.keepScreenOn = active || voiceEnabled
        onDispose { view.keepScreenOn = false }
    }

    // Vibrate once for every saved hang (not when the tab is re-opened).
    var handledSaves by rememberSaveable { mutableIntStateOf(state.savedCount) }
    LaunchedEffect(state.savedCount) {
        if (state.savedCount > handledSaves) {
            handledSaves = state.savedCount
            vibrate(context)
        }
    }
    LaunchedEffect(state.saveFailed) {
        if (state.saveFailed) {
            kotlinx.coroutines.delay(4_000)
            actions.onSaveErrorShown()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(20.dp))
        Eyebrow(stringResource(R.string.timer_eyebrow))
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.timer_title), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)
        Text(
            stringResource(R.string.timer_description),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .padding(top = 8.dp),
        )

        Spacer(Modifier.height(20.dp))
        ChipRow(
            options = listOf(TimerMode.COUNTDOWN, TimerMode.COUNT_UP),
            selected = state.mode,
            label = { stringResource(if (it == TimerMode.COUNTDOWN) R.string.timer_mode_down else R.string.timer_mode_up) },
            enabled = state.canConfigure,
            onSelect = actions.selectMode,
        )

        Spacer(Modifier.height(24.dp))
        ProgressRing(
            progress = if (state.phase == TimerPhase.PREPARING) 0f else state.progress,
            size = 232.dp,
            strokeWidth = 9.dp,
            animate = state.phase == TimerPhase.RUNNING,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.phase == TimerPhase.PREPARING) {
                    Eyebrow(stringResource(R.string.timer_starts_in))
                    Text(
                        text = state.prepRemaining.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 64.sp),
                        color = colors.accentText,
                    )
                } else {
                    Icon(Icons.Rounded.PanTool, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(27.dp))
                    Text(
                        text = formatSeconds(state.displaySeconds),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 48.sp, letterSpacing = (-0.05).em),
                        color = colors.textPrimary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Eyebrow(
                        stringResource(
                            when (state.phase) {
                                TimerPhase.RUNNING -> R.string.timer_status_hold
                                TimerPhase.PAUSED -> R.string.timer_status_paused
                                TimerPhase.FINISHED -> R.string.timer_status_done
                                else -> R.string.timer_status_ready
                            }
                        )
                    )
                }
            }
        }

        if (state.mode == TimerMode.COUNTDOWN) {
            Spacer(Modifier.height(22.dp))
            Eyebrow(stringResource(R.string.timer_target))
            Spacer(Modifier.height(8.dp))
            ChipRow(
                options = TimerViewModel.TARGETS,
                selected = state.targetSeconds,
                label = { stringResource(R.string.timer_seconds, it) },
                enabled = state.canConfigure,
                onSelect = actions.selectTarget,
            )
        }

        Spacer(Modifier.height(16.dp))
        Eyebrow(stringResource(R.string.timer_start_delay))
        Spacer(Modifier.height(8.dp))
        ChipRow(
            options = TimerViewModel.START_DELAYS,
            selected = state.startDelaySeconds,
            label = { if (it == 0) stringResource(R.string.timer_delay_none) else stringResource(R.string.timer_seconds, it) },
            enabled = state.canConfigure,
            onSelect = actions.selectStartDelay,
        )

        Spacer(Modifier.height(24.dp))
        Controls(state = state, actions = actions)

        if (state.saveFailed) {
            Spacer(Modifier.height(12.dp))
            ErrorMessage(stringResource(R.string.timer_save_failed))
        }

        if (shakeDetector.isAvailable) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.card)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Vibration, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(15.dp))
                Text(stringResource(R.string.timer_shake_hint), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
        }

        if (voiceAvailable) {
            Spacer(Modifier.height(10.dp))
            VoiceToggle(enabled = voiceEnabled, onClick = onVoiceToggle)
            if (voiceDenied) {
                Text(
                    stringResource(R.string.timer_voice_denied),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp).padding(top = 6.dp),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.violetText.copy(alpha = 0.08f))
                .border(1.dp, colors.violetText.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Speed, contentDescription = null, tint = colors.violetText, modifier = Modifier.size(20.dp))
            Column {
                Text(stringResource(R.string.timer_tip_title), style = MaterialTheme.typography.titleSmall, color = colors.violetText)
                Text(stringResource(R.string.timer_tip_text), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
        }

        Spacer(Modifier.height(28.dp))
        HistorySection(history = state.history, best = state.bestSeconds, onDelete = actions.deleteHang)
    }
}

/** Turns the "Start timer" / "Stop timer" voice commands on or off. */
@Composable
private fun VoiceToggle(enabled: Boolean, onClick: () -> Unit) {
    val colors = PrTheme.colors
    val tint = if (enabled) colors.accentText else colors.textMuted
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (enabled) colors.accentText.copy(alpha = 0.12f) else colors.card)
            .border(1.dp, if (enabled) colors.accentText.copy(alpha = 0.5f) else colors.border, RoundedCornerShape(50))
            .clickable(role = Role.Switch, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(if (enabled) Icons.Rounded.Mic else Icons.Rounded.MicOff, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            stringResource(if (enabled) R.string.timer_voice_on else R.string.timer_voice_off),
            style = MaterialTheme.typography.bodySmall,
            color = tint,
        )
    }
}

/** Reset · Start/Pause/Resume · Finish (save). */
@Composable
private fun Controls(state: TimerUiState, actions: TimerActions) {
    val colors = PrTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val canFinish = (state.phase == TimerPhase.RUNNING || state.phase == TimerPhase.PAUSED) && state.elapsedSeconds > 0
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        SquareButton(Icons.Rounded.RestartAlt, stringResource(R.string.timer_reset), actions.reset)
        Row(
            modifier = Modifier
                .widthIn(min = 150.dp)
                .height(52.dp)
                .clip(shape)
                .background(Lime)
                .clickable(role = Role.Button, onClick = actions.toggle)
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val running = state.phase == TimerPhase.RUNNING || state.phase == TimerPhase.PREPARING
            Icon(if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, tint = OnLime)
            Spacer(Modifier.size(8.dp))
            Text(
                stringResource(
                    when (state.phase) {
                        TimerPhase.RUNNING -> R.string.timer_pause
                        TimerPhase.PREPARING -> R.string.action_cancel
                        TimerPhase.PAUSED -> R.string.timer_resume
                        else -> R.string.timer_start
                    }
                ),
                style = MaterialTheme.typography.labelLarge,
                color = OnLime,
            )
        }
        if (canFinish) {
            SquareButton(Icons.Rounded.Check, stringResource(R.string.timer_finish), actions.stopAndSave, highlighted = true)
        } else {
            Spacer(Modifier.size(52.dp))
        }
    }
    if (canFinish) {
        Text(
            stringResource(R.string.timer_finish_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun SquareButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    val colors = PrTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(shape)
            .background(if (highlighted) Violet else colors.card)
            .border(1.dp, if (highlighted) Violet else colors.border, shape)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (highlighted) OnViolet else colors.textPrimary)
    }
}

/** Row of selectable chips (mode, target, start delay). */
@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    enabled: Boolean,
    onSelect: (T) -> Unit,
) {
    val colors = PrTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val active = option == selected
            Text(
                text = label(option),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    active -> if (colors.isDark) colors.accentText else colors.onAccent
                    enabled -> colors.textSecondary
                    else -> colors.textMuted.copy(alpha = 0.5f)
                },
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(min = 52.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (active) colors.accent.copy(alpha = if (colors.isDark) 0.13f else 0.6f) else colors.card)
                    .clickable(enabled = enabled, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}

/** Best hang, number of hangs and the list of recent hangs (long press to delete). */
@Composable
private fun HistorySection(history: List<Deadhang>, best: Int, onDelete: (Deadhang) -> Unit) {
    val colors = PrTheme.colors
    var pendingDelete by remember { mutableStateOf<Deadhang?>(null) }

    Column(Modifier.fillMaxWidth()) {
        Eyebrow(stringResource(R.string.timer_history_eyebrow))
        Text(stringResource(R.string.timer_history_title), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        Spacer(Modifier.height(12.dp))

        if (history.isEmpty()) {
            PrCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.timer_history_empty), style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrCard(Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconTile(Icons.Rounded.EmojiEvents, background = Lime, tint = OnLime)
                        Column {
                            Text(formatSeconds(best), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(stringResource(R.string.timer_history_best), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        }
                    }
                }
                PrCard(Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        IconTile(Icons.Rounded.PanTool, background = Violet, tint = OnViolet)
                        Column {
                            Text(history.size.toString(), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(stringResource(R.string.timer_history_count), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                history.forEach { hang ->
                    HangRow(hang = hang, isBest = hang.seconds == best, onDelete = { pendingDelete = hang })
                }
            }
        }
    }

    pendingDelete?.let { hang ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.timer_delete_title)) },
            text = { Text(stringResource(R.string.timer_delete_message, formatSeconds(hang.seconds))) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(hang)
                }) { Text(stringResource(R.string.action_delete), color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel), color = colors.textPrimary) }
            },
            containerColor = colors.sheet,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HangRow(hang: Deadhang, isBest: Boolean, onDelete: () -> Unit) {
    val colors = PrTheme.colors
    val months = stringArrayResource(R.array.months_short)
    var menuOpen by remember { mutableStateOf(false) }
    val date = hang.performedAt
    val dateText = "${date.dayOfMonth} ${months[date.monthValue - 1]} ${date.year}, " + "%02d:%02d".format(date.hour, date.minute)
    val modeText = stringResource(if (hang.mode == TimerMode.COUNTDOWN) R.string.timer_mode_down else R.string.timer_mode_up)

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.card)
                .border(1.dp, if (isBest) colors.accentText.copy(alpha = 0.5f) else colors.border, RoundedCornerShape(16.dp))
                .combinedClickable(onClick = {}, onLongClick = { menuOpen = true })
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(dateText, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                Text(modeText, style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
            if (isBest) {
                Icon(
                    Icons.Rounded.EmojiEvents,
                    contentDescription = stringResource(R.string.timer_history_best),
                    tint = colors.accentText,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
            }
            Text(formatSeconds(hang.seconds), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete), color = colors.error) },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.error) },
                onClick = {
                    menuOpen = false
                    onDelete()
                },
            )
        }
    }
}
