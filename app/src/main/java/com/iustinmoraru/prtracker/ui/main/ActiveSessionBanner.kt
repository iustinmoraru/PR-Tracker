package com.iustinmoraru.prtracker.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iustinmoraru.prtracker.R
import com.iustinmoraru.prtracker.data.session.ActiveSession
import com.iustinmoraru.prtracker.ui.common.Format
import com.iustinmoraru.prtracker.ui.components.Eyebrow
import com.iustinmoraru.prtracker.ui.theme.Lime
import com.iustinmoraru.prtracker.ui.theme.OnLime
import kotlinx.coroutines.delay

/** "În desfășurare · Push · 12:34 · Continuă": the unfinished workout, tap to go back to it. */
@Composable
fun ActiveSessionBanner(session: ActiveSession, onResume: () -> Unit, modifier: Modifier = Modifier) {
    // Ticks every second while the banner is visible (the stopwatch keeps running).
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Lime)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_session_resume), onClick = onResume)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            // Left idle for a long time: the stopwatch is stopped at the last activity.
            val idle = session.isIdle(now)
            Eyebrow(
                stringResource(if (idle) R.string.home_session_idle else R.string.session_eyebrow),
                color = OnLime.copy(alpha = 0.6f),
            )
            Text(
                text = session.routineName,
                style = MaterialTheme.typography.titleMedium,
                color = OnLime,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = Format.elapsed(session.elapsedMillis(now)),
                style = MaterialTheme.typography.labelMedium,
                color = OnLime.copy(alpha = 0.75f),
            )
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(OnLime)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Lime, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.home_session_resume), style = MaterialTheme.typography.labelLarge, color = Lime)
        }
    }
}
