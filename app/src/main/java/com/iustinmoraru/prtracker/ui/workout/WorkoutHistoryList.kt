package com.iustinmoraru.prtracker.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.ui.theme.PrTheme

/** Workouts shown before "Arată mai multe". */
private const val PREVIEW_COUNT = 5

/**
 * A list of finished workouts: the first 5, then "Arată mai multe (N)" reveals the rest.
 * Tapping a workout opens its (read-only) details. Used by the Home history and by Progress.
 * [key] resets the expanded state when the list changes meaning (e.g. another month).
 */
@Composable
fun WorkoutHistoryList(workouts: List<Workout>, onOpen: (Workout) -> Unit, key: String = "") {
    val colors = PrTheme.colors
    var expanded by rememberSaveable(key) { mutableStateOf(false) }
    val visible = if (expanded) workouts else workouts.take(PREVIEW_COUNT)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        visible.forEach { workout ->
            WorkoutCard(workout = workout, onClick = { onOpen(workout) })
        }
        if (workouts.size > PREVIEW_COUNT) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(
                    text = if (expanded) {
                        stringResource(R.string.home_history_show_less)
                    } else {
                        stringResource(R.string.home_history_show_more, workouts.size - PREVIEW_COUNT)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accentText,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.accentText,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}
