package com.iustinmoraru.prtracker.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.workout.Workout
import com.iustinmoraru.prtracker.domain.stats.MonthSummary
import com.iustinmoraru.prtracker.domain.stats.PersonalRecord
import com.iustinmoraru.prtracker.domain.stats.WorkoutStats
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.common.monthTitle
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.IconSquareButton
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.components.PrCard
import com.iustinmoraru.prtracker.ui.records.recordCountLabel
import com.iustinmoraru.prtracker.ui.records.recordSummary
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.workout.WorkoutHistoryList
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * "Progres" tab, one month at a time: the arrows switch between months (back to the month of
 * the first workout, forward up to the current one). For the chosen month it shows the
 * completed workouts against the monthly goal and the month before, total time, average
 * duration and sets, a calendar with the days trained on, the entry to the personal records
 * (all time) and the month's workouts.
 */
@Composable
fun ProgressTab(state: MainUiState, onOpenWorkout: (Workout) -> Unit, onOpenRecords: () -> Unit) {
    val colors = PrTheme.colors
    val dashboard = state.dashboard
    val today = dashboard.today
    val currentMonth = YearMonth.from(today)

    // Months since year 0, so the chosen month survives rotation.
    var monthIndex by rememberSaveable { mutableIntStateOf(currentMonth.toIndex()) }
    val month = monthFromIndex(monthIndex)
    val firstMonth = remember(state.workouts) { WorkoutStats.firstMonth(state.workouts) }
    val summary = remember(state.workouts, month) { WorkoutStats.monthSummary(state.workouts, month) }
    val previous = remember(state.workouts, month) { WorkoutStats.monthSummary(state.workouts, month.minusMonths(1)) }
    val goal = WorkoutStats.monthlyGoal(dashboard.weeklyGoal, month)
    // All-time, not only the chosen month.
    val records = remember(state.workouts) { WorkoutStats.personalRecords(state.workouts) }

    Spacer(Modifier.height(20.dp))
    Eyebrow(stringResource(R.string.progress_eyebrow))
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.progress_title), style = MaterialTheme.typography.displaySmall, color = colors.textPrimary)

    Spacer(Modifier.height(18.dp))
    MonthSwitcher(
        month = month,
        currentMonth = currentMonth,
        canGoBack = firstMonth != null && month.isAfter(firstMonth),
        canGoForward = month.isBefore(currentMonth),
        onPrevious = { monthIndex = month.minusMonths(1).toIndex() },
        onNext = { monthIndex = month.plusMonths(1).toIndex() },
        onToday = { monthIndex = currentMonth.toIndex() },
    )

    Spacer(Modifier.height(14.dp))
    CompletedHero(summary = summary, previous = previous, goal = goal)

    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniStat(Icons.Rounded.Schedule, Format.duration(summary.totalMinutes), stringResource(R.string.progress_total_time), Modifier.weight(1f))
        MiniStat(Icons.Rounded.AvTimer, Format.duration(summary.averageMinutes), stringResource(R.string.progress_average_time), Modifier.weight(1f))
        MiniStat(Icons.Rounded.Layers, summary.totalSets.toString(), stringResource(R.string.progress_sets), Modifier.weight(1f))
    }

    Spacer(Modifier.height(12.dp))
    PrCard(Modifier.fillMaxWidth(), contentPadding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow(stringResource(R.string.progress_consistency))
                Text(stringResource(R.string.progress_calendar_title), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            }
            Text(
                pluralStringResource(R.plurals.progress_days, summary.workoutDays.size, summary.workoutDays.size),
                style = MaterialTheme.typography.titleSmall,
                color = colors.accentText,
            )
        }
        Spacer(Modifier.height(16.dp))
        MonthCalendar(month = month, workoutDays = summary.workoutDays, today = today)
    }

    Spacer(Modifier.height(12.dp))
    RecordsCard(records = records, onClick = onOpenRecords)

    Spacer(Modifier.height(28.dp))
    Eyebrow(stringResource(R.string.progress_completed_workouts))
    Text(monthTitle(month), style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
    Spacer(Modifier.height(12.dp))
    if (summary.completed.isEmpty()) {
        PrCard(Modifier.fillMaxWidth()) {
            Text(
                stringResource(if (month == currentMonth) R.string.progress_empty_current_month else R.string.progress_empty_month),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
            )
        }
    } else {
        WorkoutHistoryList(summary.completed, onOpen = onOpenWorkout, key = month.toString())
    }
}

private fun YearMonth.toIndex(): Int = year * 12 + (monthValue - 1)

private fun monthFromIndex(index: Int): YearMonth = YearMonth.of(index / 12, index % 12 + 1)

/** "‹  Decembrie 2026 · Luna aceasta  ›"; tapping the label jumps back to this month. */
@Composable
private fun MonthSwitcher(
    month: YearMonth,
    currentMonth: YearMonth,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    val colors = PrTheme.colors
    val monthsAgo = ChronoUnit.MONTHS.between(month, currentMonth).toInt()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconSquareButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.progress_previous_month),
            onClick = onPrevious,
            enabled = canGoBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = monthsAgo != 0, role = Role.Button, onClick = onToday)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = monthTitle(month),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = when (monthsAgo) {
                    0 -> stringResource(R.string.progress_this_month)
                    1 -> stringResource(R.string.progress_last_month)
                    else -> pluralStringResource(R.plurals.progress_months_ago, monthsAgo, monthsAgo)
                },
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted,
            )
        }
        IconSquareButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(R.string.progress_next_month),
            onClick = onNext,
            enabled = canGoForward,
        )
    }
}

/** Lime card: "9 din 13" completed workouts, and the change since the month before. */
@Composable
private fun CompletedHero(summary: MonthSummary, previous: MonthSummary, goal: Int) {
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
                    text = stringResource(R.string.progress_goal_suffix, goal),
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

/**
 * The month as a calendar, one row per week (Monday to Sunday). Days with a completed workout
 * are filled lime circles; today is outlined.
 */
@Composable
private fun MonthCalendar(month: YearMonth, workoutDays: Set<Int>, today: LocalDate) {
    val colors = PrTheme.colors
    val dayLetters = stringArrayResource(R.array.days_letter)
    // Empty cells before the 1st, so that the 1st falls under its weekday.
    val leading = month.atDay(1).dayOfWeek.value - 1
    val cells: List<Int?> = List(leading) { null } + (1..month.lengthOfMonth()).toList()
    val weeks = cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
    val description = stringResource(R.string.cd_month_calendar, workoutDays.size)

    Column(
        modifier = Modifier.semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row {
            dayLetters.forEach { letter ->
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        weeks.forEach { week ->
            Row {
                week.forEach { day ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (day != null) {
                            val trained = day in workoutDays
                            val isToday = month.atDay(day) == today
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .then(if (trained) Modifier.background(Lime) else Modifier)
                                    .then(if (isToday && !trained) Modifier.border(1.5.dp, Lime, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = day.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = when {
                                        trained -> OnLime
                                        isToday -> colors.textPrimary
                                        else -> colors.textSecondary
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Recorduri personale · 12 exerciții · cel mai recent: Bench press 80 kg × 5" → all records. */
@Composable
private fun RecordsCard(records: List<PersonalRecord>, onClick: () -> Unit) {
    val colors = PrTheme.colors
    val latest = records.maxByOrNull { it.date }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.records_open), onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(Icons.Rounded.EmojiEvents, background = Lime, tint = OnLime, size = 44.dp, iconSize = 22.dp, cornerRadius = 13.dp)
        Column(Modifier.weight(1f)) {
            Eyebrow(stringResource(R.string.records_title))
            Text(
                text = if (records.isEmpty()) stringResource(R.string.records_none_yet) else recordCountLabel(records.size),
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            latest?.let {
                Text(
                    text = stringResource(R.string.records_latest, it.exerciseName, recordSummary(it)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted)
    }
}

@Composable
private fun MiniStat(icon: ImageVector, value: String, label: String, modifier: Modifier) {
    val colors = PrTheme.colors
    PrCard(modifier = modifier, shape = RoundedCornerShape(16.dp), contentPadding = 12.dp) {
        Icon(icon, contentDescription = null, tint = colors.violetText, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.textMuted, maxLines = 1)
    }
}
