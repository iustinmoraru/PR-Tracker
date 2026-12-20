package com.iustinmoraru.prtracker.ui.session

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.library.LibraryExercise
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.data.workout.SetEntry
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.ui.editor.AddExerciseButton
import com.iustinmoraru.prtracker.ui.editor.ExerciseSheet
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.components.ErrorMessage
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.PrimaryButton
import com.iustinmoraru.prtracker.ui.components.ScreenHeader
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.ExerciseLogCard
import kotlinx.coroutines.delay

/** Callbacks of the live session screen, implemented by [ActiveWorkoutViewModel]. */
data class SessionActions(
    val onRepsChange: (exercise: Int, set: Int, text: String) -> Unit,
    val onMinutesChange: (exercise: Int, text: String) -> Unit,
    val onDistanceChange: (exercise: Int, text: String) -> Unit,
    val addSet: (exercise: Int) -> Unit,
    val removeSet: (exercise: Int, set: Int) -> Unit,
    val onWeightChange: (exercise: Int, set: Int, text: String) -> Unit,
    val hintsFor: (exercise: Int) -> List<SetEntry>,
    /** Adds an exercise to the workout in progress (kept in the routine on finish). */
    val addExercise: (Exercise) -> Unit,
    /** Removes an exercise from the workout (and from the routine on finish). */
    val removeExercise: (exercise: Int) -> Unit,
    /** Moves an exercise up (-1) or down (+1). */
    val moveExercise: (exercise: Int, delta: Int) -> Unit,
    val deleteCustomExercise: (LibraryExercise) -> Unit,
    /** Stops the stopwatch and asks for confirmation. */
    val requestFinish: () -> Unit,
    /** "Mai continui": closes the dialog and restarts the stopwatch. */
    val resume: () -> Unit,
    val finish: (updateRoutine: Boolean) -> Unit,
    /** Abandons the workout in progress. */
    val discard: () -> Unit,
)

@Composable
fun ActiveWorkoutScreen(
    state: ActiveWorkoutUiState,
    library: List<LibraryExercise>,
    actions: SessionActions,
    onLeave: () -> Unit,
) {
    val colors = PrTheme.colors
    var confirmQuit by rememberSaveable { mutableStateOf(false) }
    var addSheetOpen by rememberSaveable { mutableStateOf(false) }
    // Exercise waiting for the "remove?" confirmation.
    var pendingRemovalId by rememberSaveable { mutableStateOf<String?>(null) }
    // The finish dialog is open exactly while the stopwatch is paused (kept in the view model).
    val confirmFinish = state.isPaused && !state.isFinishing
    // While typing reps the keyboard is open: hide the finish button to leave room for the fields.
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    // Ticks every second; the stopwatch is derived from it.
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }

    // Leaving does not end the workout: it stays saved on the device and continues from Home.
    BackHandler(onBack = onLeave)

    // Column (not an overlay): the scrollable list ends above the finish button, so nothing
    // is ever drawn behind it. safeDrawingPadding also includes the keyboard (adjustResize).
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 16.dp),
        ) {
            ScreenHeader(
                eyebrow = stringResource(R.string.session_eyebrow),
                title = state.routineName,
                onBack = onLeave,
            )

            when {
                state.isLoading -> Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentText)
                }
                state.loadFailed -> {
                    Spacer(Modifier.height(20.dp))
                    ErrorMessage(stringResource(R.string.routine_load_failed))
                    Spacer(Modifier.height(12.dp))
                    DiscardButton(onClick = { confirmQuit = true })
                }
                else -> {
                    Spacer(Modifier.height(14.dp))
                    StopwatchCard(elapsedMillis = state.elapsedMillis(now), state = state)
                    Spacer(Modifier.height(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.exercises.forEachIndexed { index, log ->
                            // Keyed by exercise, so a moved card keeps its own state (collapsed or not).
                            key(log.exercise.id) {
                                ExerciseLogCard(
                                    log = log,
                                    hints = actions.hintsFor(index),
                                    onRepsChange = { set, text -> actions.onRepsChange(index, set, text) },
                                    onAddSet = { actions.addSet(index) },
                                    onRemoveSet = { set -> actions.removeSet(index, set) },
                                    onWeightChange = { set, text -> actions.onWeightChange(index, set, text) },
                                    onMinutesChange = { text -> actions.onMinutesChange(index, text) },
                                    onDistanceChange = { text -> actions.onDistanceChange(index, text) },
                                    onRemoveExercise = if (state.exercises.size > 1) {
                                        { pendingRemovalId = log.exercise.id }
                                    } else {
                                        null
                                    },
                                    onMoveUp = if (index > 0) {
                                        { actions.moveExercise(index, -1) }
                                    } else {
                                        null
                                    },
                                    onMoveDown = if (index < state.exercises.lastIndex) {
                                        { actions.moveExercise(index, 1) }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                    }
                    if (state.exercises.size < Workout.MAX_EXERCISES) {
                        Spacer(Modifier.height(12.dp))
                        AddExerciseButton(onClick = { addSheetOpen = true })
                    }
                    if (state.exercisesChanged) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.session_exercises_changed_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.session_leave_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    DiscardButton(onClick = { confirmQuit = true })
                }
            }
        }

        if (!keyboardVisible) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.error?.let {
                    ErrorMessage(
                        stringResource(if (it == SessionError.NO_SETS_DONE) R.string.session_error_no_sets else R.string.editor_save_failed)
                    )
                }
                PrimaryButton(
                    text = stringResource(R.string.session_finish),
                    onClick = actions.requestFinish,
                    enabled = !state.isLoading && !state.loadFailed,
                    loading = state.isFinishing,
                    trailingIcon = Icons.Rounded.Flag,
                )
            }
        }
    }

    if (addSheetOpen) {
        ExerciseSheet(
            initial = null,
            library = library,
            onDeleteCustom = actions.deleteCustomExercise,
            onDismiss = { addSheetOpen = false },
            onSave = {
                actions.addExercise(it)
                addSheetOpen = false
            },
        )
    }

    val removalIndex = state.exercises.indexOfFirst { it.exercise.id == pendingRemovalId }
    if (removalIndex >= 0) {
        AlertDialog(
            onDismissRequest = { pendingRemovalId = null },
            title = { Text(stringResource(R.string.session_remove_exercise_title)) },
            text = { Text(stringResource(R.string.session_remove_exercise_message, state.exercises[removalIndex].exercise.name)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemovalId = null
                    actions.removeExercise(removalIndex)
                }) { Text(stringResource(R.string.action_remove), color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemovalId = null }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textPrimary)
                }
            },
            containerColor = colors.sheet,
        )
    }

    if (confirmFinish) {
        FinishDialog(
            state = state,
            elapsedMillis = state.elapsedMillis(now),
            onConfirm = actions.finish,
            onDismiss = actions.resume,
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
                    actions.discard()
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

/** Abandons the workout (after confirmation); nothing of it is saved. */
@Composable
private fun DiscardButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 0.dp)) {
        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = PrTheme.colors.error, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.session_discard), color = PrTheme.colors.error, style = MaterialTheme.typography.labelLarge)
    }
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
            text = Format.elapsed(elapsedMillis),
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 44.sp),
            color = OnLime,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            text = stringResource(R.string.session_progress, state.completedSets, state.totalSets),
            style = MaterialTheme.typography.labelMedium,
            color = OnLime.copy(alpha = 0.75f),
            modifier = Modifier.padding(top = 4.dp),
        )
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
                Text(stringResource(R.string.session_summary_duration, Format.elapsed(elapsedMillis)))
                Text(stringResource(R.string.session_progress, state.completedSets, state.totalSets))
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
