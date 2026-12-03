package com.iustinmoraru.prtracker.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.common.vibrate
import com.iustinmoraru.prtracker.ui.components.Counter
import com.iustinmoraru.prtracker.ui.components.ErrorMessage
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.components.PrimaryButton
import com.iustinmoraru.prtracker.ui.components.ScreenHeader
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.style
import kotlinx.coroutines.delay

private const val WEIGHT_STEP = 2.5

/** Callbacks of the live session screen, implemented by [ActiveWorkoutViewModel]. */
data class SessionActions(
    val toggleSet: (exercise: Int, set: Int) -> Unit,
    val addSet: (Int) -> Unit,
    val removeSet: (Int) -> Unit,
    val changeReps: (Int, Int) -> Unit,
    val changeWeight: (Int, Double) -> Unit,
    val skipRest: () -> Unit,
    val adjustRest: (Int) -> Unit,
    val finish: (updateRoutine: Boolean) -> Unit,
)

@Composable
fun ActiveWorkoutScreen(state: ActiveWorkoutUiState, actions: SessionActions, onQuit: () -> Unit) {
    val colors = PrTheme.colors
    val context = LocalContext.current
    var confirmQuit by rememberSaveable { mutableStateOf(false) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }

    // Ticks every second; the stopwatch and the rest countdown are derived from it.
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }

    // Vibrate and close the rest banner when the rest period is over.
    LaunchedEffect(state.restEndsAtMillis) {
        val end = state.restEndsAtMillis ?: return@LaunchedEffect
        delay((end - System.currentTimeMillis()).coerceAtLeast(0))
        vibrate(context)
        actions.skipRest()
    }

    BackHandler { confirmQuit = true }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 170.dp),
        ) {
            ScreenHeader(
                eyebrow = stringResource(R.string.session_eyebrow),
                title = state.routineName,
                onBack = { confirmQuit = true },
            )

            when {
                state.isLoading -> Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentText)
                }
                state.loadFailed -> {
                    Spacer(Modifier.height(20.dp))
                    ErrorMessage(stringResource(R.string.routine_load_failed))
                }
                else -> {
                    Spacer(Modifier.height(14.dp))
                    StopwatchCard(elapsedMillis = now - state.startedAtMillis, state = state)
                    Spacer(Modifier.height(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.exercises.forEachIndexed { index, item ->
                            SessionExerciseCard(index = index, item = item, actions = actions)
                        }
                    }
                }
            }
        }

        // Bottom area: rest banner + finish button, on an opaque background.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(colors.background)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val restRemaining = state.restEndsAtMillis?.let { ((it - now) / 1000).coerceAtLeast(0) }
            AnimatedVisibility(visible = restRemaining != null) {
                RestBanner(remainingSeconds = restRemaining ?: 0, actions = actions)
            }
            state.error?.let {
                ErrorMessage(
                    stringResource(if (it == SessionError.NO_SETS_DONE) R.string.session_error_no_sets else R.string.editor_save_failed)
                )
            }
            PrimaryButton(
                text = stringResource(R.string.session_finish),
                onClick = { confirmFinish = true },
                enabled = !state.isLoading && !state.loadFailed,
                loading = state.isFinishing,
                trailingIcon = Icons.Rounded.Flag,
            )
        }
    }

    if (confirmFinish) {
        FinishDialog(
            state = state,
            elapsedMillis = now - state.startedAtMillis,
            onConfirm = { updateRoutine ->
                confirmFinish = false
                actions.finish(updateRoutine)
            },
            onDismiss = { confirmFinish = false },
        )
    }
    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            title = { Text(stringResource(R.string.session_quit_title)) },
            text = { Text(stringResource(R.string.session_quit_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmQuit = false
                    onQuit()
                }) { Text(stringResource(R.string.action_discard), color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmQuit = false }) {
                    Text(stringResource(R.string.session_keep_going), color = colors.textPrimary)
                }
            },
            containerColor = colors.sheet,
        )
    }
}

/** "01:02:03" for an hour or more, otherwise "02:03". */
private fun formatElapsed(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
}

@Composable
private fun StopwatchCard(elapsedMillis: Long, state: ActiveWorkoutUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Lime)
            .padding(20.dp),
    ) {
        Eyebrow(stringResource(R.string.session_duration), color = OnLime.copy(alpha = 0.6f))
        Text(
            text = formatElapsed(elapsedMillis),
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp),
            color = OnLime,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = stringResource(R.string.session_progress, state.completedSets, state.totalSets) + " · " +
                stringResource(R.string.weight_kg, Format.volume(state.volumeKg)),
            style = MaterialTheme.typography.labelMedium,
            color = OnLime.copy(alpha = 0.75f),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SessionExerciseCard(index: Int, item: SessionExercise, actions: SessionActions) {
    val colors = PrTheme.colors
    val style = item.exercise.category.style
    val allDone = item.completedSets == item.setsDone.size
    PrCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        borderColor = if (allDone) colors.accentText.copy(alpha = 0.6f) else colors.border,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(style.icon, background = style.background, tint = style.content, size = 42.dp, iconSize = 21.dp)
            Column(Modifier.weight(1f)) {
                Text(item.exercise.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.session_sets_done, item.completedSets, item.setsDone.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (allDone) colors.accentText else colors.textMuted,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item.setsDone.forEachIndexed { setIndex, done ->
                SetChip(number = setIndex + 1, done = done, onClick = { actions.toggleSet(index, setIndex) })
            }
            SmallSquareButton(Icons.Rounded.Remove, stringResource(R.string.session_remove_set)) { actions.removeSet(index) }
            SmallSquareButton(Icons.Rounded.Add, stringResource(R.string.session_add_set)) { actions.addSet(index) }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Counter(
                label = stringResource(R.string.sheet_reps),
                value = item.reps.toString(),
                icon = Icons.Rounded.Repeat,
                onDecrement = { actions.changeReps(index, -1) },
                onIncrement = { actions.changeReps(index, 1) },
                modifier = Modifier.weight(1f),
            )
            Counter(
                label = stringResource(R.string.sheet_weight),
                value = stringResource(R.string.weight_kg, Format.weight(item.weightKg)),
                icon = Icons.Rounded.Scale,
                onDecrement = { actions.changeWeight(index, -WEIGHT_STEP) },
                onIncrement = { actions.changeWeight(index, WEIGHT_STEP) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Numbered circle for one set; tap to tick it off (lime with a check mark). */
@Composable
private fun SetChip(number: Int, done: Boolean, onClick: () -> Unit) {
    val colors = PrTheme.colors
    val label = stringResource(R.string.session_set_label, number)
    val stateText = stringResource(if (done) R.string.session_set_done else R.string.session_set_pending)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (done) Lime else colors.cardStrong)
            .border(1.dp, if (done) Lime else colors.border, CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = stateText
            },
        contentAlignment = Alignment.Center,
    ) {
        if (done) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = OnLime, modifier = Modifier.size(20.dp))
        } else {
            Text(number.toString(), style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        }
    }
}

@Composable
private fun SmallSquareButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val colors = PrTheme.colors
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
    }
}

/** Countdown shown after a set is ticked off, with -15s / +15s / skip. */
@Composable
private fun RestBanner(remainingSeconds: Long, actions: SessionActions) {
    val colors = PrTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.violetText.copy(alpha = 0.12f))
            .border(1.dp, colors.violetText.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Hotel, contentDescription = null, tint = colors.violetText, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Eyebrow(stringResource(R.string.session_rest), color = colors.violetText)
            Text(
                "%d:%02d".format(remainingSeconds / 60, remainingSeconds % 60),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
            )
        }
        TextButton(onClick = { actions.adjustRest(-15) }) { Text("−15s", color = colors.textSecondary) }
        TextButton(onClick = { actions.adjustRest(15) }) { Text("+15s", color = colors.textSecondary) }
        TextButton(onClick = actions.skipRest) { Text(stringResource(R.string.session_skip), color = colors.violetText) }
    }
}

@Composable
private fun FinishDialog(
    state: ActiveWorkoutUiState,
    elapsedMillis: Long,
    onConfirm: (updateRoutine: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PrTheme.colors
    var updateRoutine by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.session_finish_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.session_summary_duration, formatElapsed(elapsedMillis)))
                Text(stringResource(R.string.session_progress, state.completedSets, state.totalSets))
                Text(stringResource(R.string.session_summary_volume, Format.volume(state.volumeKg)))
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Checkbox) { updateRoutine = !updateRoutine },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = updateRoutine,
                        onCheckedChange = { updateRoutine = it },
                        colors = CheckboxDefaults.colors(checkedColor = Lime, checkmarkColor = OnLime),
                    )
                    Text(stringResource(R.string.session_update_routine), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(updateRoutine) }) {
                Text(stringResource(R.string.session_finish_confirm), color = colors.accentText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.session_keep_going), color = colors.textPrimary) }
        },
        containerColor = colors.sheet,
    )
}
