package com.iustinmoraru.prtracker.ui.routine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.library.LibraryExercise
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.domain.validation.WorkoutError
import com.iustinmoraru.prtracker.ui.components.ErrorMessage
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.components.PrimaryButton
import com.iustinmoraru.prtracker.ui.components.ScreenHeader
import com.iustinmoraru.prtracker.ui.editor.AddExerciseButton
import com.iustinmoraru.prtracker.ui.editor.BigTextField
import com.iustinmoraru.prtracker.ui.editor.ExerciseRow
import com.iustinmoraru.prtracker.ui.editor.ExerciseSheet
import com.iustinmoraru.prtracker.ui.editor.messageRes
import com.iustinmoraru.prtracker.ui.theme.PrTheme

/** "Rutină nouă" / "Editează rutina": a name and the list of target exercises. */
@Composable
fun RoutineEditorScreen(
    state: RoutineEditorUiState,
    library: List<LibraryExercise>,
    onDeleteCustomExercise: (LibraryExercise) -> Unit,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onExerciseSaved: (Exercise) -> Unit,
    onExerciseRemoved: (String) -> Unit,
    onExerciseMoved: (String, Int) -> Unit,
    onSave: () -> Unit,
) {
    val colors = PrTheme.colors
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var editingExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuForExercise by rememberSaveable { mutableStateOf<String?>(null) }

    val requestClose: () -> Unit = {
        if (state.hasChanges) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }
    BackHandler(onBack = requestClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        ScreenHeader(
            eyebrow = stringResource(R.string.routine_eyebrow),
            title = stringResource(if (state.isEditing) R.string.routine_title_edit else R.string.routine_title_new),
            onBack = requestClose,
            actions = {
                TextButton(onClick = onSave, enabled = !state.isSaving && !state.isLoading) {
                    Text(stringResource(R.string.action_save), color = colors.accentText, style = MaterialTheme.typography.labelMedium)
                }
            },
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
                Spacer(Modifier.height(18.dp))
                PrCard(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp, shape = RoundedCornerShape(22.dp)) {
                    Eyebrow(stringResource(R.string.routine_name_label))
                    BigTextField(
                        value = state.name,
                        onValueChange = onNameChange,
                        placeholder = stringResource(R.string.editor_name_placeholder),
                        isError = state.error == WorkoutError.NAME_REQUIRED || state.error == WorkoutError.NAME_TOO_LONG,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.routine_name_hint), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                }

                Spacer(Modifier.height(24.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Eyebrow(stringResource(R.string.editor_exercises))
                        Text(
                            text = if (state.exercises.isEmpty()) {
                                stringResource(R.string.editor_no_exercises)
                            } else {
                                pluralStringResource(R.plurals.exercise_count, state.exercises.size, state.exercises.size)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                    }
                    AddExerciseButton(onClick = {
                        editingExerciseId = null
                        sheetOpen = true
                    })
                }
                if (state.exercises.size > 1) {
                    Text(
                        stringResource(R.string.routine_reorder_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.exercises.forEachIndexed { index, exercise ->
                        Box {
                            ExerciseRow(
                                index = index,
                                exercise = exercise,
                                onClick = {
                                    editingExerciseId = exercise.id
                                    sheetOpen = true
                                },
                                onRemove = { onExerciseRemoved(exercise.id) },
                                onLongClick = { menuForExercise = exercise.id },
                            )
                            ExerciseMenu(
                                expanded = menuForExercise == exercise.id,
                                canMoveUp = index > 0,
                                canMoveDown = index < state.exercises.lastIndex,
                                onDismiss = { menuForExercise = null },
                                onEdit = {
                                    editingExerciseId = exercise.id
                                    sheetOpen = true
                                },
                                onMove = { delta -> onExerciseMoved(exercise.id, delta) },
                                onRemove = { onExerciseRemoved(exercise.id) },
                            )
                        }
                    }
                }

                state.error?.let {
                    Spacer(Modifier.height(14.dp))
                    ErrorMessage(stringResource(it.messageRes()))
                }
                if (state.saveFailed) {
                    Spacer(Modifier.height(14.dp))
                    ErrorMessage(stringResource(R.string.editor_save_failed))
                }

                Spacer(Modifier.height(20.dp))
                PrimaryButton(
                    text = stringResource(if (state.isSaving) R.string.editor_saving else R.string.routine_save),
                    onClick = onSave,
                    loading = state.isSaving,
                    trailingIcon = Icons.Rounded.Check,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (sheetOpen) {
        ExerciseSheet(
            initial = state.exercises.firstOrNull { it.id == editingExerciseId },
            library = library,
            onDeleteCustom = onDeleteCustomExercise,
            onDismiss = { sheetOpen = false },
            onSave = {
                onExerciseSaved(it)
                sheetOpen = false
            },
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onBack()
                }) { Text(stringResource(R.string.action_discard), color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.action_keep_editing), color = colors.textPrimary)
                }
            },
            containerColor = colors.sheet,
        )
    }
}

/** Long-press menu of an exercise inside the routine: edit, reorder, remove. */
@Composable
private fun ExerciseMenu(
    expanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = PrTheme.colors
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_edit)) },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            onClick = { onDismiss(); onEdit() },
        )
        if (canMoveUp) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.routine_move_up)) },
                leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
                onClick = { onDismiss(); onMove(-1) },
            )
        }
        if (canMoveDown) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.routine_move_down)) },
                leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                onClick = { onDismiss(); onMove(1) },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_remove), color = colors.error) },
            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.error) },
            onClick = { onDismiss(); onRemove() },
        )
    }
}
