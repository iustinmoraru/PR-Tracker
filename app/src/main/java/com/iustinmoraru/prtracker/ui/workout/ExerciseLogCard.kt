package com.iustinmoraru.prtracker.ui.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.workout.SetEntry
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme

/**
 * Card for logging one exercise.
 *
 * - Strength / grip: one row per set with its own weight (kg) and reps.
 * - Cardio: two fields, duration (min) and distance (km).
 *
 * Tapping the header collapses or expands the sets, to keep long workouts tidy.
 * [hints] are the sets from the previous session; their reps are shown as placeholders.
 * [onMoveUp], [onMoveDown] and [onRemoveExercise] add a ⋮ menu with those actions; a null
 * action is left out of the menu.
 */
@Composable
fun ExerciseLogCard(
    log: ExerciseLog,
    onRepsChange: (setIndex: Int, text: String) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (setIndex: Int) -> Unit,
    onWeightChange: (setIndex: Int, text: String) -> Unit,
    onMinutesChange: (String) -> Unit,
    onDistanceChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hints: List<SetEntry> = emptyList(),
    onRemoveExercise: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    val colors = PrTheme.colors
    val style = log.exercise.category.style
    val allDone = log.completedSets == log.totalSets
    var expanded by rememberSaveable(log.exercise.id) { mutableStateOf(true) }
    val arrowRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
    val toggleLabel = stringResource(if (expanded) R.string.log_collapse else R.string.log_expand)

    PrCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        borderColor = if (allDone) colors.accentText.copy(alpha = 0.6f) else colors.border,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = toggleLabel) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconTile(style.icon, background = style.background, tint = style.content, size = 42.dp, iconSize = 21.dp)
            Column(Modifier.weight(1f)) {
                Text(log.exercise.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (log.isCardio) {
                        stringResource(if (allDone) R.string.log_cardio_done else R.string.log_cardio_pending)
                    } else {
                        stringResource(R.string.log_sets_done, log.completedSets, log.totalSets)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (allDone) colors.accentText else colors.textMuted,
                )
            }
            if (onRemoveExercise != null || onMoveUp != null || onMoveDown != null) {
                Box {
                    var menuOpen by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_exercise_options, log.exercise.name),
                            tint = colors.textMuted,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        onMoveUp?.let { action ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.routine_move_up)) },
                                leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
                                onClick = { menuOpen = false; action() },
                            )
                        }
                        onMoveDown?.let { action ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.routine_move_down)) },
                                leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                                onClick = { menuOpen = false; action() },
                            )
                        }
                        onRemoveExercise?.let { action ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_remove), color = colors.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.error) },
                                onClick = { menuOpen = false; action() },
                            )
                        }
                    }
                }
            }
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = toggleLabel,
                tint = colors.textMuted,
                modifier = Modifier.rotate(arrowRotation),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column {
                if (log.isCardio) {
                    Spacer(Modifier.height(12.dp))
                    CardioFields(log = log, onMinutesChange = onMinutesChange, onDistanceChange = onDistanceChange)
                } else {
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        log.sets.forEachIndexed { setIndex, set ->
                            SetRow(
                                number = setIndex + 1,
                                set = set,
                                weightPlaceholder = Format.weight(log.weightPlaceholder(setIndex)),
                                repsHint = hints.getOrNull(setIndex)?.reps,
                                canRemove = log.sets.size > 1,
                                onWeightChange = { onWeightChange(setIndex, it) },
                                onRepsChange = { onRepsChange(setIndex, it) },
                                onRemove = { onRemoveSet(setIndex) },
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onAddSet)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.log_add_set), style = MaterialTheme.typography.labelMedium, color = colors.accentText)
                    }
                }
            }
        }
    }
}

/** Duration and distance fields for running, cycling and other cardio exercises. */
@Composable
private fun CardioFields(log: ExerciseLog, onMinutesChange: (String) -> Unit, onDistanceChange: (String) -> Unit) {
    val colors = PrTheme.colors
    val previous = log.exercise
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.log_duration), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        NumberField(
            value = log.minutes,
            onValueChange = onMinutesChange,
            placeholder = previous.durationMinutes.takeIf { it > 0 }?.let(Format::decimal) ?: "0",
            contentDescription = stringResource(R.string.log_duration),
            keyboardType = KeyboardType.Decimal,
            done = log.minutesValue > 0,
        )
        Text(stringResource(R.string.log_minutes_suffix), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.log_distance), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        NumberField(
            value = log.distance,
            onValueChange = onDistanceChange,
            placeholder = previous.distanceKm.takeIf { it > 0 }?.let(Format::weight) ?: "0",
            contentDescription = stringResource(R.string.log_distance),
            keyboardType = KeyboardType.Decimal,
            done = log.distanceValue > 0,
        )
        Text(stringResource(R.string.log_km_suffix), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
    }
}

/** Small centred numeric field used for weight, reps, minutes and kilometres. */
@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentDescription: String,
    keyboardType: KeyboardType,
    done: Boolean,
    modifier: Modifier = Modifier.width(84.dp),
) {
    val colors = PrTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(colors.card)
            .border(1.dp, if (done) colors.accentText.copy(alpha = 0.6f) else colors.border, shape)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textMuted.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(colors.accentText),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { this.contentDescription = contentDescription },
        )
    }
}

/** "1  [ 60 ] kg  [ 10 ] rep.  ✕" — the number turns lime with a check once reps are filled in. */
@Composable
private fun SetRow(
    number: Int,
    set: SetInput,
    weightPlaceholder: String,
    repsHint: Int?,
    canRemove: Boolean,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = PrTheme.colors
    val done = set.repsValue > 0
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (done) Lime else colors.cardStrong),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.log_set_label, number),
                    tint = OnLime,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
            }
        }

        NumberField(
            value = set.weight,
            onValueChange = onWeightChange,
            placeholder = weightPlaceholder,
            contentDescription = stringResource(R.string.log_set_weight, number),
            keyboardType = KeyboardType.Decimal,
            done = done,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.log_kg_suffix), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)

        NumberField(
            value = set.reps,
            onValueChange = onRepsChange,
            placeholder = repsHint?.toString() ?: "0",
            contentDescription = stringResource(R.string.log_set_reps, number),
            keyboardType = KeyboardType.Number,
            done = done,
            modifier = Modifier.weight(1f),
        )
        Text(stringResource(R.string.log_reps_suffix), style = MaterialTheme.typography.bodySmall, color = colors.textMuted)

        if (canRemove) {
            IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.log_remove_set, number),
                    tint = colors.textMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            Spacer(Modifier.size(32.dp))
        }
    }
}
