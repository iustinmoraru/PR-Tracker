package com.iustinmoraru.prtracker.ui.session

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.ui.common.ThemedActivity
import com.iustinmoraru.prtracker.ui.detail.WorkoutDetailActivity

/**
 * Live workout started from a routine: stopwatch and the weight and reps typed for every set.
 * Closing the screen keeps the workout in progress (it continues from Home). When finished,
 * the session is stored as a completed workout and its details are shown.
 */
class ActiveWorkoutActivity : ThemedActivity() {

    private val viewModel: ActiveWorkoutViewModel by viewModels { ActiveWorkoutViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getStringExtra(EXTRA_ROUTINE_ID) == null) {
            finish()
            return
        }
        val actions = SessionActions(
            onRepsChange = viewModel::onRepsChange,
            onMinutesChange = viewModel::onMinutesChange,
            onDistanceChange = viewModel::onDistanceChange,
            addSet = viewModel::addSet,
            removeSet = viewModel::removeSet,
            onWeightChange = viewModel::onWeightChange,
            hintsFor = viewModel::hintsFor,
            addExercise = viewModel::addExercise,
            removeExercise = viewModel::removeExercise,
            moveExercise = viewModel::moveExercise,
            deleteCustomExercise = viewModel::onDeleteCustomExercise,
            requestFinish = viewModel::pause,
            resume = viewModel::resume,
            finish = viewModel::finish,
            discard = viewModel::discard,
        )
        setThemedContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.savedWorkoutId) {
                val workoutId = state.savedWorkoutId ?: return@LaunchedEffect
                Toast.makeText(this@ActiveWorkoutActivity, getString(R.string.toast_session_saved), Toast.LENGTH_LONG).show()
                startActivity(WorkoutDetailActivity.intent(this@ActiveWorkoutActivity, workoutId))
                finish()
            }

            // The workout had been left idle: say that its stopwatch stopped at the last activity.
            LaunchedEffect(state.idleGapMillis) {
                val gap = state.idleGapMillis ?: return@LaunchedEffect
                val hours = (gap / 3_600_000L).toInt()
                val message = resources.getQuantityString(R.plurals.session_idle_notice, hours, hours)
                Toast.makeText(this@ActiveWorkoutActivity, message, Toast.LENGTH_LONG).show()
                viewModel.idleNoticeShown()
            }

            LaunchedEffect(state.discarded) {
                if (state.discarded) finish()
            }

            val library by viewModel.library.collectAsStateWithLifecycle()
            ActiveWorkoutScreen(state = state, library = library, actions = actions, onLeave = ::finish)
        }
    }

    companion object {
        const val EXTRA_ROUTINE_ID = "routine_id"

        fun intent(context: Context, routineId: String) =
            Intent(context, ActiveWorkoutActivity::class.java).putExtra(EXTRA_ROUTINE_ID, routineId)
    }
}
