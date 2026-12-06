package com.iustinmoraru.prtracker.ui.records

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.workout.ExerciseCategory
import com.iustinmoraru.prtracker.domain.stats.PersonalRecord
import com.iustinmoraru.prtracker.ui.common.dateShort
import com.iustinmoraru.prtracker.ui.components.ErrorMessage
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.components.ScreenHeader
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.style

/** Order of the sections; older "mobility" exercises are shown last. */
private val sectionOrder = listOf(ExerciseCategory.STRENGTH, ExerciseCategory.GRIP, ExerciseCategory.CARDIO, ExerciseCategory.MOBILITY)

/**
 * All personal records, grouped by category (Forță, Priză, Cardio), alphabetically inside
 * each group. Tapping a record opens the workout where it was set.
 */
@Composable
fun PersonalRecordsScreen(state: RecordsUiState, onBack: () -> Unit, onOpenWorkout: (String) -> Unit) {
    val colors = PrTheme.colors
    val groups = sectionOrder.mapNotNull { category ->
        state.records.filter { it.category == category }.takeIf { it.isNotEmpty() }?.let { category to it }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                eyebrow = stringResource(R.string.progress_eyebrow),
                title = stringResource(R.string.records_title),
                onBack = onBack,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        when {
            state.isLoading -> item {
                Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accentText)
                }
            }
            state.loadFailed -> item { ErrorMessage(stringResource(R.string.records_load_failed)) }
            state.records.isEmpty() -> item {
                PrCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.records_empty), style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                }
            }
            else -> {
                item {
                    Text(
                        stringResource(R.string.records_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }
                groups.forEach { (category, records) ->
                    item(key = "header-$category") {
                        Spacer(Modifier.height(8.dp))
                        Eyebrow(stringResource(category.style.label) + " · " + records.size)
                    }
                    items(records, key = { it.exerciseKey }) { record ->
                        RecordRow(record, onClick = { onOpenWorkout(record.workoutId) })
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun RecordRow(record: PersonalRecord, onClick: () -> Unit) {
    val colors = PrTheme.colors
    val style = record.category.style
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(style.icon, background = style.background, tint = style.content, size = 44.dp, iconSize = 22.dp, cornerRadius = 13.dp)
        Column(Modifier.weight(1f)) {
            Text(record.exerciseName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.records_achieved_on, dateShort(record.date)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
            )
        }
        // The record itself, as a lime pill.
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Lime)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = OnLime, modifier = Modifier.size(14.dp))
            Text(recordSummary(record), style = MaterialTheme.typography.labelLarge, color = OnLime, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
    }
}

