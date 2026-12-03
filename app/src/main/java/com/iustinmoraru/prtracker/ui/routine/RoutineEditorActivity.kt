package com.iustinmoraru.prtracker.ui.routine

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

/** Creates or edits a routine (a reusable workout template). */
class RoutineEditorActivity : ThemedActivity() {

    private val viewModel: RoutineEditorViewModel by viewModels { RoutineEditorViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setThemedContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val library by viewModel.library.collectAsStateWithLifecycle()

            LaunchedEffect(state.saved) {
                val result = state.saved ?: return@LaunchedEffect
                val message = if (result == SaveResult.PENDING_SYNC) R.string.toast_saved_offline else R.string.toast_routine_saved
                Toast.makeText(this@RoutineEditorActivity, message, Toast.LENGTH_SHORT).show()
                finish()
            }

            RoutineEditorScreen(
                state = state,
                library = library,
                onDeleteCustomExercise = viewModel::onDeleteCustomExercise,
                onBack = ::finish,
                onNameChange = viewModel::onNameChange,
                onExerciseSaved = viewModel::onExerciseSaved,
                onExerciseRemoved = viewModel::onExerciseRemoved,
                onExerciseMoved = viewModel::onExerciseMoved,
                onSave = viewModel::save,
            )
        }
    }

    companion object {
        const val EXTRA_ROUTINE_ID = "routine_id"
        const val EXTRA_FROM_WORKOUT_ID = "from_workout_id"

        /** New routine, or edit [routineId] when given. */
        fun intent(context: Context, routineId: String? = null) =
            Intent(context, RoutineEditorActivity::class.java).apply {
                if (routineId != null) putExtra(EXTRA_ROUTINE_ID, routineId)
            }

        /** New routine prefilled with the exercises of a past workout. */
        fun fromWorkout(context: Context, workoutId: String) =
            Intent(context, RoutineEditorActivity::class.java).putExtra(EXTRA_FROM_WORKOUT_ID, workoutId)
    }
}
