package com.iustinmoraru.prtracker.ui.records

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iustinmoraru.prtracker.ui.common.ThemedActivity
import com.iustinmoraru.prtracker.ui.detail.WorkoutDetailActivity

/** Every personal record, opened from "Recorduri personale" on the Progress tab. */
class PersonalRecordsActivity : ThemedActivity() {

    private val viewModel: PersonalRecordsViewModel by viewModels { PersonalRecordsViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setThemedContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            PersonalRecordsScreen(
                state = state,
                onBack = ::finish,
                onOpenWorkout = { id -> startActivity(WorkoutDetailActivity.intent(this, id)) },
            )
        }
    }

    companion object {
        fun intent(context: Context) = Intent(context, PersonalRecordsActivity::class.java)
    }
}
