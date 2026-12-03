package com.iustinmoraru.prtracker.ui.workout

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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material3.Icon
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
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.components.Counter
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme

private const val WEIGHT_STEP = 2.5

/**
 * Card for logging one exercise: weight, then one row per set where the reps are typed in.
 * [hints] are the reps from the previous session, shown as placeholders.
 * [onRemoveExercise] adds a delete button (used when editing a past workout).
 */
@Composable
fun ExerciseLogCard(
    log: ExerciseLog,
    onRepsChange: (setIndex: Int, text: String) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (setIndex: Int) -> Unit,
    onWeightChange: (delta: Double) -> Unit,
    modifier: Modifier = Modifier,
    hints: List<Int> = emptyList(),
    onRemoveExercise: (() -> Unit)? = null,
) {
    val colors = PrTheme.colors
    val style = log.exercise.category.style
    val allDone = log.completedSets == log.reps.size

    PrCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        borderColor = if (allDone) colors.accentText.copy(alpha = 0.6f) else colors.border,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(style.icon, background = style.background, tint = style.content, size = 42.dp, iconSize = 21.dp)
            Column(Modifier.weight(1f)) {
                Text(log.exercise.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.log_sets_done, log.completedSets, log.reps.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (allDone) colors.accentText else colors.textMuted,
                )
            }
            if (onRemoveExercise != null) {
                IconButton(onClick = onRemoveExercise) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_remove_exercise, log.exercise.name),
                        tint = colors.textMuted,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Counter(
            label = stringResource(R.string.sheet_weight),
            value = stringResource(R.string.weight_kg, Format.weight(log.weightKg)),
            icon = Icons.Rounded.Scale,
            onDecrement = { onWeightChange(-WEIGHT_STEP) },
            onIncrement = { onWeightChange(WEIGHT_STEP) },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            log.reps.forEachIndexed { setIndex, text ->
                SetRow(
                    number = setIndex + 1,
                    text = text,
                    hint = hints.getOrNull(setIndex),
                    canRemove = log.reps.size > 1,
                    onTextChange = { onRepsChange(setIndex, it) },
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

/** "1  [ 10 ] rep.  ✕" — the number turns lime with a check once reps are filled in. */
@Composable
private fun SetRow(
    number: Int,
    text: String,
    hint: Int?,
    canRemove: Boolean,
    onTextChange: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = PrTheme.colors
    val done = (text.toIntOrNull() ?: 0) > 0
    val label = stringResource(R.string.log_set_label, number)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (done) Lime else colors.cardStrong),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = OnLime, modifier = Modifier.size(18.dp))
            } else {
                Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
            }
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, modifier = Modifier.weight(1f))

        // Numeric text field for the reps of this set.
        val shape = RoundedCornerShape(12.dp)
        Box(
            modifier = Modifier
                .width(84.dp)
                .height(42.dp)
                .clip(shape)
                .background(colors.card)
                .border(1.dp, if (done) colors.accentText.copy(alpha = 0.6f) else colors.border, shape)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (text.isEmpty()) {
                Text(
                    text = hint?.toString() ?: "0",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textMuted.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(colors.accentText),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label },
            )
        }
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
