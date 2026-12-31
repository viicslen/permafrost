package io.github.viicslen.permafrost.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
fun ActivityScreen(state: UiState, onClear: () -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.tab_activity)) },
                subtitle = { Text(stringResource(R.string.activity_summary)) },
                actions = {
                    if (state.events.isNotEmpty()) {
                        IconButton(onClick = onClear) { Symbol(R.drawable.ic_delete, stringResource(R.string.clear_activity)) }
                    }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        if (state.events.isEmpty()) {
            val watching = state.settings.watcher != WatcherMode.OFF
            EmptyState(
                icon = R.drawable.ic_history,
                title = stringResource(R.string.activity_empty),
                body = stringResource(if (watching) R.string.activity_empty_body else R.string.activity_off_body),
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }
        val days = state.events.asReversed().groupBy { Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalDate() }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            days.forEach { (day, events) ->
                item(key = day.toString()) { SectionHeader(DateUtils.getRelativeTimeSpanString(
                    events.first().time, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS,
                ).toString()) }
                itemsIndexed(events) { index, event -> EventRow(event, state.label(event.packageName), index, events.size) }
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
        leadingContent = { AppIcon(event.packageName, frozen = event.outcome == StartOutcome.STOPPED) },
        supportingContent = { Text(causeText(event.cause)) },
        overlineContent = {
            Text(
                text = stringResource(event.outcome.text()),
                color = if (event.outcome == StartOutcome.GAVE_UP) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
