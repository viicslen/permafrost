package io.github.viicslen.permafrost.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.engine.StartEvent
import io.github.viicslen.permafrost.engine.StartOutcome
import io.github.viicslen.permafrost.engine.WatcherMode
import java.time.Instant
import java.time.ZoneId

@Composable
fun ActivityScreen(state: UiState) {
    Page(stringResource(R.string.tab_activity), stringResource(R.string.activity_summary), maxWidth = 640.dp) {
        if (state.events.isEmpty()) {
            wide("empty") {
                val watching = state.settings.watcher != WatcherMode.OFF
                EmptyState(
                    icon = R.drawable.ic_history,
                    title = stringResource(R.string.activity_empty),
                    body = stringResource(if (watching) R.string.activity_empty_body else R.string.activity_off_body),
                )
            }
            return@Page
        }
        val days = state.events.asReversed().groupBy { Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalDate() }
        days.forEach { (day, events) ->
            wide(day.toString()) {
                SectionHeader(
                    DateUtils.getRelativeTimeSpanString(
                        events.first().time, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS,
                    ).toString(),
                )
            }
            itemsIndexed(events, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, event ->
                EventRow(event, state.label(event.packageName), index, events.size)
            }
        }
    }
}

@Composable
private fun EventRow(event: StartEvent, label: String, index: Int, count: Int) {
    val time = DateUtils.formatDateTime(LocalContext.current, event.time, DateUtils.FORMAT_SHOW_TIME)
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = quietListColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { AppIcon(event.packageName, frozen = event.outcome == StartOutcome.STOPPED, 44.dp) },
        supportingContent = {
            Column {
                Text(causeText(event.cause))
                Text(
                    text = stringResource(event.outcome.text()),
                    color = if (event.outcome == StartOutcome.STOPPED) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
            }
        },
        trailingContent = { Text(time) },
        content = { Text(label) },
    )
}

private fun StartOutcome.text() = when (this) {
    StartOutcome.LOGGED -> R.string.outcome_logged
    StartOutcome.STOPPED -> R.string.outcome_stopped
    StartOutcome.GAVE_UP -> R.string.outcome_gave_up
}

@Composable
private fun causeText(cause: String) = when (cause) {
    "service", "bound-service", "fg-service" -> stringResource(R.string.cause_service)
    "broadcast" -> stringResource(R.string.cause_broadcast)
    "content provider" -> stringResource(R.string.cause_provider)
    "restart" -> stringResource(R.string.cause_restart)
    "backup" -> stringResource(R.string.cause_backup)
    else -> stringResource(R.string.cause_other, cause)
}
