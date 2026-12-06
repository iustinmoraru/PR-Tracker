package com.iustinmoraru.prtracker.ui.routine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.routine.Routine
import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.ui.common.dateShort
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.style

/**
 * A routine on the Home screen. Only the lime play button starts the workout (a tap on the
 * rest of the card does nothing, so a workout is never started by accident); a long press
 * anywhere opens the context menu (handled by the caller).
 */
@Composable
fun RoutineCard(
    routine: Routine,
    onStart: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrTheme.colors
    val shape = RoundedCornerShape(20.dp)
    val style = (routine.exercises.firstOrNull()?.category ?: ExerciseCategory.STRENGTH).style
    val startLabel = stringResource(R.string.routine_start)
    val optionsLabel = stringResource(R.string.cd_routine_options)
    val haptics = LocalHapticFeedback.current
    val openMenu = onLongClick

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card)
            .border(1.dp, colors.border, shape)
            // Long press only: no ripple and no action on a plain tap.
            .pointerInput(openMenu) {
                detectTapGestures(onLongPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    openMenu()
                })
            }
            .semantics {
                // Explicit receiver: the semantics action, not the onLongClick parameter.
                this.onLongClick(label = optionsLabel) {
                    openMenu()
                    true
                }
            }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(style.icon, background = style.background, tint = style.content, size = 48.dp, iconSize = 23.dp, cornerRadius = 14.dp)
        Column(Modifier.weight(1f)) {
            Text(routine.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val count = pluralStringResource(R.plurals.exercise_count, routine.exercises.size, routine.exercises.size)
            val last = routine.lastPerformed?.let { stringResource(R.string.routine_last_done, dateShort(it)) }
                ?: stringResource(R.string.routine_never_done)
            Text("$count · $last", style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Lime)
                .clickable(role = Role.Button, onClickLabel = startLabel, onClick = onStart),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = startLabel, tint = OnLime, modifier = Modifier.size(24.dp))
        }
    }
}
