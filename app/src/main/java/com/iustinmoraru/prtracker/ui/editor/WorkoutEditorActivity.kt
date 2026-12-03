package com.iustinmoraru.prtracker.ui.editor

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.workout.SaveResult
import com.iustinmoraru.prtracker.ui.common.ThemedActivity

/** Edits a workout from the history (name, date, duration, notes and the reps of every set). */
class WorkoutEditorActivity : ThemedActivity() {

    private val viewModel: WorkoutEditorViewModel by viewModels { WorkoutEditorViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getStringExtra(EXTRA_WORKOUT_ID) == null) {
            finish()
            return
        }
        val actions = EditorActions(
            onNameChange = viewModel::onNameChange,
            onDateChange = viewModel::onDateChange,
            onDurationChange = viewModel::onDurationChange,
            onNotesChange = viewModel::onNotesChange,
            onRepsChange = viewModel::onRepsChange,
            onMinutesChange = viewModel::onMinutesChange,
            onDistanceChange = viewModel::onDistanceChange,
            onAddSet = viewModel::onAddSet,
            onRemoveSet = viewModel::onRemoveSet,
            onWeightChange = viewModel::onWeightChange,
            onExerciseAdded = viewModel::onExerciseAdded,
            onExerciseRemoved = viewModel::onExerciseRemoved,
            onDeleteCustomExercise = viewModel::onDeleteCustomExercise,
            onSave = viewModel::save,
        )
        setThemedContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val library by viewModel.library.collectAsStateWithLifecycle()

            LaunchedEffect(state.saved) {
                state.saved?.let { onSaved(it) }
            }

            WorkoutEditorScreen(state = state, library = library, actions = actions, onBack = ::finish)
        }
    }

    private fun onSaved(event: SavedEvent) {
        val message = when {
            event.newRecords.isNotEmpty() ->
                getString(R.string.toast_new_record, event.newRecords.joinToString { it.name })
            event.result == SaveResult.PENDING_SYNC -> getString(R.string.toast_saved_offline)
            else -> getString(R.string.toast_workout_saved)
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }

    companion object {
        const val EXTRA_WORKOUT_ID = "workout_id"

        /** Edits the workout [workoutId] from the history. */
        fun intent(context: Context, workoutId: String) =
            Intent(context, WorkoutEditorActivity::class.java).putExtra(EXTRA_WORKOUT_ID, workoutId)
    }
}
