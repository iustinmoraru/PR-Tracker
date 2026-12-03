package com.iustinmoraru.prtracker.ui.routine

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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
 * A routine on the Home screen. Tapping it starts the workout; a long press opens the
 * context menu (handled by the caller).
 */
@OptIn(ExperimentalFoundationApi::class)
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card)
            .border(1.dp, colors.border, shape)
            .combinedClickable(
                onClick = onStart,
                onClickLabel = startLabel,
                onLongClick = onLongClick,
                onLongClickLabel = stringResource(R.string.cd_routine_options),
            )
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
                .background(Lime),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = startLabel, tint = OnLime, modifier = Modifier.size(24.dp))
        }
    }
}
