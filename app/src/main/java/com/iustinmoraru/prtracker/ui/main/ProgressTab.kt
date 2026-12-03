package com.iustinmoraru.prtracker.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.domain.stats.WeekSummary
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import com.iustinmoraru.prtracker.ui.common.weekRange
import com.iustinmoraru.prtracker.ui.components.BarChart
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.IconSquareButton
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.WorkoutCard
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * "Progres" tab, one week at a time: the arrows switch between weeks (back to the first week
 * with a workout, forward up to the current one). For the chosen week it shows the completed
 * workouts against the weekly goal and the week before, minutes, sets, active days, minutes
 * per day and the list of completed workouts.
 */
@Composable
fun ProgressTab(state: MainUiState, onOpenWorkout: (Workout) -> Unit) {
    val colors = PrTheme.colors
    val dashboard = state.dashboard
    val currentWeek = dashboard.weekStart

    // Saved as an epoch day so the chosen week survives rotation.
    var weekEpochDay by rememberSaveable { mutableLongStateOf(currentWeek.toEpochDay()) }
    val week = LocalDate.ofEpochDay(weekEpochDay)
    val firstWeek = remember(state.workouts) { WorkoutStats.firstWeek(state.workouts) }
    val summary = remember(state.workouts, week) { WorkoutStats.weekSummary(state.workouts, week) }
    val previous = remember(state.workouts, week) { WorkoutStats.weekSummary(state.workouts, week.minusWeeks(1)) }

    Spacer(Modifier.height(20.dp))
    Eyebrow(stringResource(R.string.progress_eyebrow))
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.progress_title), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)

    Spacer(Modifier.height(18.dp))
    WeekSwitcher(
        week = week,
        currentWeek = currentWeek,
        canGoBack = firstWeek != null && week.isAfter(firstWeek),
        canGoForward = week.isBefore(currentWeek),
        onPrevious = { weekEpochDay = week.minusWeeks(1).toEpochDay() },
        onNext = { weekEpochDay = week.plusWeeks(1).toEpochDay() },
        onToday = { weekEpochDay = currentWeek.toEpochDay() },
    )

    Spacer(Modifier.height(14.dp))
    CompletedHero(summary = summary, previous = previous, weeklyGoal = dashboard.weeklyGoal)

    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat(Icons.Rounded.Schedule, summary.totalMinutes.toString(), stringResource(R.string.progress_minutes), Modifier.weight(1f))
        MiniStat(Icons.Rounded.Layers, summary.totalSets.toString(), stringResource(R.string.progress_sets), Modifier.weight(1f))
        MiniStat(Icons.Rounded.CalendarMonth, "${summary.activeDays}/7", stringResource(R.string.progress_active_days), Modifier.weight(1f))
    }

    Spacer(Modifier.height(12.dp))
    PrCard(Modifier.fillMaxWidth(), contentPadding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow(stringResource(R.string.progress_consistency))
                Text(stringResource(R.string.progress_minutes_per_day), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            }
            Text("${summary.activeDays * 100 / 7}%", style = MaterialTheme.typography.titleLarge, color = colors.accentText)
        }
        Spacer(Modifier.height(18.dp))
        // Monday to Sunday; today's bar is highlighted when looking at the current week.
        val today = dashboard.today
        BarChart(
            values = summary.minutesPerDay,
            labels = stringArrayResource(R.array.days_letter).toList(),
            highlightIndex = if (week == currentWeek) today.dayOfWeek.value - 1 else null,
            contentDescription = stringResource(R.string.cd_chart_week, summary.totalMinutes),
        )
    }

    Spacer(Modifier.height(28.dp))
    Eyebrow(stringResource(R.string.progress_completed_workouts))
    Text(
        text = stringResource(R.string.progress_week_list_title, weekRange(week)),
        style = MaterialTheme.typography.titleLarge,
        color = colors.textPrimary,
    )
    Spacer(Modifier.height(12.dp))
    if (summary.completed.isEmpty()) {
        PrCard(Modifier.fillMaxWidth()) {
            Text(
                stringResource(if (week == currentWeek) R.string.progress_empty_current_week else R.string.progress_empty_week),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            summary.completed.forEach { workout ->
                WorkoutCard(workout = workout, onClick = { onOpenWorkout(workout) }, onLongClick = { onOpenWorkout(workout) })
            }
        }
    }
}

/** "‹  Săptămâna aceasta · 30 NOI–6 DEC  ›"; tapping the label jumps back to this week. */
@Composable
private fun WeekSwitcher(
    week: LocalDate,
    currentWeek: LocalDate,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    val colors = PrTheme.colors
    val weeksAgo = ChronoUnit.WEEKS.between(week, currentWeek).toInt()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconSquareButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.progress_previous_week),
            onClick = onPrevious,
            enabled = canGoBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = weeksAgo != 0, role = Role.Button, onClick = onToday)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = when (weeksAgo) {
                    0 -> stringResource(R.string.progress_this_week)
                    1 -> stringResource(R.string.progress_last_week)
                    else -> pluralStringResource(R.plurals.progress_weeks_ago, weeksAgo, weeksAgo)
                },
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(weekRange(week), style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
        }
        IconSquareButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(R.string.progress_next_week),
            onClick = onNext,
            enabled = canGoForward,
        )
    }
}

/** Lime card: completed workouts of the week, the goal and the change since the week before. */
@Composable
private fun CompletedHero(summary: WeekSummary, previous: WeekSummary, weeklyGoal: Int) {
    val difference = summary.completedCount - previous.completedCount
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Lime)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Eyebrow(stringResource(R.string.progress_completed_workouts), color = OnLime.copy(alpha = 0.55f))
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
                Text(summary.completedCount.toString(), style = MaterialTheme.typography.headlineLarge, color = OnLime)
                Text(
                    text = stringResource(R.string.progress_goal_suffix, weeklyGoal),
                    style = MaterialTheme.typography.titleSmall,
                    color = OnLime.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                )
            }
            Row(
                modifier = Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = when {
                        difference > 0 -> Icons.AutoMirrored.Rounded.TrendingUp
                        difference < 0 -> Icons.AutoMirrored.Rounded.TrendingDown
                        else -> Icons.AutoMirrored.Rounded.TrendingFlat
                    },
                    contentDescription = null,
                    tint = OnLime,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = when {
                        difference > 0 -> stringResource(R.string.progress_vs_previous_more, difference)
                        difference < 0 -> stringResource(R.string.progress_vs_previous_less, -difference)
                        else -> stringResource(R.string.progress_vs_previous_same)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = OnLime,
                )
            }
        }
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = OnLime, modifier = Modifier.size(38.dp))
    }
}

@Composable
private fun MiniStat(icon: ImageVector, value: String, label: String, modifier: Modifier) {
    val colors = PrTheme.colors
    PrCard(modifier = modifier, shape = RoundedCornerShape(16.dp), contentPadding = 12.dp) {
        Icon(icon, contentDescription = null, tint = colors.violetText, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, modifier = Modifier.padding(top = 8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1)
    }
}
