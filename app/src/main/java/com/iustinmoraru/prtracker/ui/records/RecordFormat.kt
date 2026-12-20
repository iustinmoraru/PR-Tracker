package com.iustinmoraru.prtracker.ui.records

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.domain.stats.PersonalRecord
import com.iustinmoraru.prtracker.ui.common.Format

/** "80 kg × 5", "12 rep." (bodyweight), or for cardio "5,5 km · 25 min". */
@Composable
fun recordSummary(record: PersonalRecord): String = when {
    record.isCardio -> listOfNotNull(
        record.distanceKm.takeIf { it > 0 }?.let { stringResource(R.string.distance_km, Format.weight(it)) },
        record.durationMinutes.takeIf { it > 0 }?.let { stringResource(R.string.cardio_minutes, Format.decimal(it)) },
    ).joinToString(" · ")
    record.weightKg > 0 -> stringResource(R.string.record_weight_reps, Format.weight(record.weightKg), record.reps)
    else -> stringResource(R.string.record_reps_only, record.reps)
}

/** "12 exerciții". */
@Composable
fun recordCountLabel(count: Int): String = pluralStringResource(R.plurals.records_count, count, count)
