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
            requestFinish = viewModel::pause,
            resume = viewModel::resume,
            finish = viewModel::finish,
            discard = viewModel::discard,
        )
        setThemedContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.savedWorkoutId) {
                val workoutId = state.savedWorkoutId ?: return@LaunchedEffect
                val message = if (state.newRecords.isNotEmpty()) {
                    getString(R.string.toast_new_record, state.newRecords.joinToString { it.name })
                } else {
                    getString(R.string.toast_session_saved)
                }
                Toast.makeText(this@ActiveWorkoutActivity, message, Toast.LENGTH_LONG).show()
                startActivity(WorkoutDetailActivity.intent(this@ActiveWorkoutActivity, workoutId))
                finish()
            }

            LaunchedEffect(state.discarded) {
                if (state.discarded) finish()
            }

            ActiveWorkoutScreen(state = state, actions = actions, onLeave = ::finish)
        }
    }

    companion object {
        const val EXTRA_ROUTINE_ID = "routine_id"

        fun intent(context: Context, routineId: String) =
            Intent(context, ActiveWorkoutActivity::class.java).putExtra(EXTRA_ROUTINE_ID, routineId)
    }
}
