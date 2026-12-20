package com.iustinmoraru.prtracker.ui.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.workout.Exercise
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.style

/*
 * Form pieces shared by the workout editor and the routine editor.
 */

/** Large borderless input for the workout or routine name, as in the design. */
@Composable
internal fun BigTextField(value: String, onValueChange: (String) -> Unit, placeholder: String, isError: Boolean) {
    val colors = PrTheme.colors
    val style = MaterialTheme.typography.headlineSmall
    Column(Modifier.padding(top = 6.dp)) {
        Box {
            if (value.isEmpty()) Text(placeholder, style = style, color = colors.textMuted)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = style.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accentText),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = if (isError) colors.error else colors.border)
    }
}

@Composable
internal fun AddExerciseButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(Lime)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = OnLime, modifier = Modifier.size(17.dp))
        Text(stringResource(R.string.editor_add_exercise), style = MaterialTheme.typography.labelMedium, color = OnLime)
    }
}

/** Exercise row with category tile, details, remove button and the faint index number. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun ExerciseRow(
    index: Int,
    exercise: Exercise,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = PrTheme.colors
    val style = exercise.category.style
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card)
            .border(1.dp, colors.border, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Text(
            text = "%02d".format(index + 1),
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp),
            color = colors.textPrimary.copy(alpha = 0.04f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 48.dp),
        )
        Row(
            modifier = Modifier.padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(style.icon, background = style.background, tint = style.content, size = 48.dp, iconSize = 23.dp, cornerRadius = 14.dp)
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(targetSummary(exercise), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_remove_exercise, exercise.name), tint = colors.textMuted)
            }
        }
    }
}

/**
 * What was done, one entry per set:
 * - same weight on every set: "10 · 8 · 6 rep. · 60 kg";
 * - different weights: "60×10 · 65×8 · 70×6 kg";
 * - older workouts without per-set data: "4 serii × 8 rep. · 60 kg".
 * The weight is omitted for bodyweight exercises.
 */
@Composable
fun exerciseSummary(exercise: Exercise): String {
    if (exercise.isCardio) return cardioSummary(exercise)
    val entries = exercise.setEntries
    if (entries.isEmpty()) {
        return stringResource(R.string.exercise_sets_reps, exercise.sets, exercise.reps) + weightSuffix(exercise.weightKg)
    }
    val weights = entries.map { it.weightKg }.distinct()
    return if (weights.size == 1) {
        stringResource(R.string.exercise_reps_per_set, entries.joinToString(" · ") { it.reps.toString() }) + weightSuffix(weights.single())
    } else {
        stringResource(
            R.string.exercise_weight_reps_per_set,
            entries.joinToString(" · ") { "${Format.weight(it.weightKg)}×${it.reps}" },
        )
    }
}

/** A routine target: "4 serii · 60 kg" (the reps are typed during the workout). */
@Composable
fun targetSummary(exercise: Exercise): String =
    if (exercise.isCardio) {
        stringResource(R.string.target_cardio)
    } else {
        pluralStringResource(R.plurals.set_count, exercise.sets, exercise.sets) + weightSuffix(exercise.weightKg)
    }

/** "30 min · 5,2 km" (either part may be missing). */
@Composable
fun cardioSummary(exercise: Exercise): String = listOfNotNull(
    exercise.durationMinutes.takeIf { it > 0 }?.let { stringResource(R.string.cardio_minutes, Format.decimal(it)) },
    exercise.distanceKm.takeIf { it > 0 }?.let { stringResource(R.string.distance_km, Format.weight(it)) },
).joinToString(" · ")

@Composable
private fun weightSuffix(weightKg: Double): String =
    if (weightKg > 0) " · " + stringResource(R.string.weight_kg, Format.weight(weightKg)) else ""
