package com.iustinmoraru.prtracker.ui.workout

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.domain.stats.PersonalRecord
import com.iustinmoraru.prtracker.ui.common.Format

/** "80 kg × 6", "12 rep." for bodyweight exercises, or "5,2 km" / "30 min" for cardio. */
@Composable
fun recordLabel(record: PersonalRecord): String = when {
    record.isCardio && record.distanceKm > 0 -> stringResource(R.string.distance_km, Format.weight(record.distanceKm))
    record.isCardio -> stringResource(R.string.duration_minutes, record.durationMinutes)
    record.weightKg > 0 -> stringResource(R.string.record_weight_reps, Format.weight(record.weightKg), record.reps)
    else -> stringResource(R.string.record_reps_only, record.reps)
}
