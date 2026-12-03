package com.iustinmoraru.prtracker.ui.editor

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.library.LibraryExercise
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.domain.validation.WorkoutError
import com.iustinmoraru.prtracker.ui.common.dateShort
import com.iustinmoraru.prtracker.ui.components.AppTextField
import com.iustinmoraru.prtracker.ui.components.Counter
import com.iustinmoraru.prtracker.ui.components.ErrorMessage
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.components.PrimaryButton
import com.iustinmoraru.prtracker.ui.components.ScreenHeader
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.ExerciseLogCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Callbacks of the workout editor, implemented by [WorkoutEditorViewModel]. */
data class EditorActions(
    val onNameChange: (String) -> Unit,
    val onDateChange: (LocalDate) -> Unit,
    val onDurationChange: (Int) -> Unit,
    val onNotesChange: (String) -> Unit,
    val onRepsChange: (exercise: Int, set: Int, text: String) -> Unit,
    val onMinutesChange: (exercise: Int, text: String) -> Unit,
    val onDistanceChange: (exercise: Int, text: String) -> Unit,
    val onAddSet: (exercise: Int) -> Unit,
    val onRemoveSet: (exercise: Int, set: Int) -> Unit,
    val onWeightChange: (exercise: Int, set: Int, text: String) -> Unit,
    val onExerciseAdded: (Exercise) -> Unit,
    val onExerciseRemoved: (exercise: Int) -> Unit,
    val onDeleteCustomExercise: (LibraryExercise) -> Unit,
    val onSave: () -> Unit,
)

/** "Editează antrenamentul": fix a workout from the history, set by set. */
@Composable
fun WorkoutEditorScreen(
    state: EditorUiState,
    library: List<LibraryExercise>,
    actions: EditorActions,
    onBack: () -> Unit,
) {
    val colors = PrTheme.colors
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    // Leaving with unsaved changes asks for confirmation first.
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
            eyebrow = stringResource(R.string.editor_eyebrow),
            title = stringResource(R.string.editor_title_edit),
            onBack = requestClose,
            actions = {
                TextButton(onClick = actions.onSave, enabled = !state.isSaving && !state.isLoading) {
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
                ErrorMessage(stringResource(R.string.editor_load_failed))
            }
            else -> EditorForm(
                state = state,
                actions = actions,
                onPickDate = { showDatePicker = true },
                onAddExercise = { sheetOpen = true },
            )
        }
    }

    if (sheetOpen) {
        ExerciseSheet(
            initial = null,
            library = library,
            onDeleteCustom = actions.onDeleteCustomExercise,
            onDismiss = { sheetOpen = false },
            onSave = {
                actions.onExerciseAdded(it)
                sheetOpen = false
            },
        )
    }

    if (showDatePicker) {
        WorkoutDatePicker(
            initial = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                actions.onDateChange(it)
                showDatePicker = false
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

/** The editable form, shown once the workout is loaded. */
@Composable
private fun EditorForm(
    state: EditorUiState,
    actions: EditorActions,
    onPickDate: () -> Unit,
    onAddExercise: () -> Unit,
) {
    val colors = PrTheme.colors
    Spacer(Modifier.height(18.dp))
    PrCard(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp, shape = RoundedCornerShape(22.dp)) {
        Eyebrow(stringResource(R.string.editor_name_label))
        BigTextField(
            value = state.name,
            onValueChange = actions.onNameChange,
            placeholder = stringResource(R.string.editor_name_placeholder),
            isError = state.error == WorkoutError.NAME_REQUIRED || state.error == WorkoutError.NAME_TOO_LONG,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField(date = state.date, onClick = onPickDate, modifier = Modifier.weight(1f))
            Counter(
                label = stringResource(R.string.editor_duration),
                value = stringResource(R.string.duration_minutes, state.durationMinutes),
                icon = Icons.Rounded.Schedule,
                onDecrement = { actions.onDurationChange(-5) },
                onIncrement = { actions.onDurationChange(5) },
                modifier = Modifier.weight(1f),
            )
        }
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
        AddExerciseButton(onClick = onAddExercise)
    }

    Spacer(Modifier.height(14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        state.exercises.forEachIndexed { index, log ->
            ExerciseLogCard(
                log = log,
                onRepsChange = { set, text -> actions.onRepsChange(index, set, text) },
                onAddSet = { actions.onAddSet(index) },
                onRemoveSet = { set -> actions.onRemoveSet(index, set) },
                onWeightChange = { set, text -> actions.onWeightChange(index, set, text) },
                onMinutesChange = { text -> actions.onMinutesChange(index, text) },
                onDistanceChange = { text -> actions.onDistanceChange(index, text) },
                onRemoveExercise = { actions.onExerciseRemoved(index) },
            )
        }
    }

    Spacer(Modifier.height(20.dp))
    AppTextField(
        label = stringResource(R.string.editor_notes),
        value = state.notes,
        onValueChange = actions.onNotesChange,
        placeholder = stringResource(R.string.editor_notes_placeholder),
        singleLine = false,
    )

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
        text = stringResource(if (state.isSaving) R.string.editor_saving else R.string.editor_save),
        onClick = actions.onSave,
        loading = state.isSaving,
        trailingIcon = Icons.Rounded.Check,
    )
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun DateField(date: LocalDate, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PrTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(14.dp))
            Text(stringResource(R.string.editor_date), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.height(30.dp), contentAlignment = Alignment.CenterStart) {
            Text(dateShort(date) + " ${date.year}", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutDatePicker(initial: LocalDate, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    // The Material date picker works with UTC midnight timestamps.
    val initialMillis = remember(initial) { initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = pickerState.selectedDateMillis
                if (millis != null) onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()) else onDismiss()
            }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = pickerState)
    }
}
