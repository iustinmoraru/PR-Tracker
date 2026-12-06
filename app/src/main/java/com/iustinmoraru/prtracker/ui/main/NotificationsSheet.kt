package com.iustinmoraru.prtracker.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.notifications.AppNotification
import com.iustinmoraru.prtracker.notifications.NotificationKind
import com.iustinmoraru.prtracker.ui.common.dateShort
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.components.IconTile
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnViolet
import com.iustinmoraru.prtracker.ui.theme.PrTheme
import com.iustinmoraru.prtracker.ui.theme.Violet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Opened from the bell: the weekly goal status and every notification received, newest first.
 * Opening it marks everything as read; the ones that were new keep a lime dot while it is open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    notifications: List<AppNotification>,
    remainingForGoal: Int,
    onMarkRead: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PrTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Captured when the sheet opens, so the "new" dots survive marking everything as read.
    val unreadIds = remember { notifications.filterNot { it.read }.map { it.id }.toSet() }
    LaunchedEffect(Unit) { onMarkRead() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheet,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(stringResource(R.string.notifications_eyebrow))
                    Text(stringResource(R.string.cd_notifications), style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                }
                if (notifications.isNotEmpty()) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.notifications_clear), color = colors.textMuted)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            GoalRow(remainingForGoal)

            Spacer(Modifier.height(12.dp))
            if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.notifications_empty), style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(notifications, key = { it.id }) { notification ->
                        NotificationRow(notification, isNew = notification.id in unreadIds)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** The weekly goal status (what the bell used to show as a message). */
@Composable
private fun GoalRow(remaining: Int) {
    val colors = PrTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(Icons.Rounded.EmojiEvents, background = Violet, tint = OnViolet, size = 38.dp, iconSize = 19.dp, cornerRadius = 12.dp)
        Text(
            text = if (remaining == 0) {
                stringResource(R.string.main_goal_reached)
            } else {
                pluralStringResource(R.plurals.main_goal_remaining, remaining, remaining)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun NotificationRow(notification: AppNotification, isNew: Boolean) {
    val colors = PrTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val icon = when (notification.kind) {
            NotificationKind.TIMER -> Icons.Rounded.Timer
        }
        IconTile(icon, background = colors.cardStrong, tint = colors.accentText, size = 38.dp, iconSize = 19.dp, cornerRadius = 12.dp)
        Column(Modifier.weight(1f)) {
            Text(notification.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
            Text(notification.text, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            Text(
                text = receivedLabel(notification.receivedAtMillis),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (isNew) {
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Lime),
            )
        }
    }
}

private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** "acum", "acum 12 min", "azi, 18:05", "ieri, 18:05" or "3 dec, 18:05". */
@Composable
private fun receivedLabel(millis: Long): String {
    val now = System.currentTimeMillis()
    val minutes = (now - millis) / 60_000
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val today = LocalDate.now()
    return when {
        minutes < 1 -> stringResource(R.string.notifications_just_now)
        minutes < 60 -> stringResource(R.string.notifications_minutes_ago, minutes.toInt())
        time.toLocalDate() == today -> stringResource(R.string.notifications_today, time.format(clock))
        time.toLocalDate() == today.minusDays(1) -> stringResource(R.string.notifications_yesterday, time.format(clock))
        else -> "${dateShort(time.toLocalDate())}, ${time.format(clock)}"
    }
}
