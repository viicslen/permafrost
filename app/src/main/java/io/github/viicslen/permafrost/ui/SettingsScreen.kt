package io.github.viicslen.permafrost.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.Access
import io.github.viicslen.permafrost.data.NewApps
import io.github.viicslen.permafrost.data.Settings
import io.github.viicslen.permafrost.engine.EngineState
import io.github.viicslen.permafrost.engine.WatcherMode

private val lockDelays = listOf(0, 1, 5, 15)

@Composable
fun SettingsScreen(state: UiState, viewModel: PermafrostViewModel) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val settings = state.settings
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(title = { Text(stringResource(R.string.tab_settings)) }, scrollBehavior = scroll)
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            SectionHeader(stringResource(R.string.settings_access))
            Choice(
                options = Access.entries - Access.UNSET,
                selected = settings.access,
                label = { stringResource(it.label()) },
                onSelect = viewModel::chooseAccess,
            )
            when (val engine = state.engine) {
                is EngineState.Ready -> Caption(engine.text())
                is EngineState.Unavailable -> ProblemCard(engine.problem, viewModel::reconnect, Modifier.padding(top = 8.dp))
                EngineState.Connecting -> LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            }

            if (!state.isBasic) AutomaticSection(settings, viewModel)
            NewAppsSection(settings.newApps, state.isBasic) { choice -> viewModel.change { it.copy(newApps = choice) } }

            if (!state.isBasic) WatcherSection(settings.watcher, viewModel)
        }
    }
}

@Composable
private fun AutomaticSection(settings: Settings, viewModel: PermafrostViewModel) {
    SectionHeader(stringResource(R.string.settings_automatic))
    val rows = if (settings.freezeOnLock) 3 else 1
    SwitchRow(
        title = stringResource(R.string.freeze_on_lock),
        body = stringResource(R.string.freeze_on_lock_body),
        checked = settings.freezeOnLock,
        index = 0,
        count = rows,
    ) { on -> viewModel.change { it.copy(freezeOnLock = on) } }
    if (settings.freezeOnLock) {
        SwitchRow(
            title = stringResource(R.string.skip_active),
            body = stringResource(R.string.skip_active_body),
            checked = settings.skipActive,
            index = 1,
            count = rows,
        ) { on -> viewModel.change { it.copy(skipActive = on) } }
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(2, rows),
            colors = quietListColors(),
            supportingContent = {
                Choice(
                    options = lockDelays,
                    selected = settings.lockDelayMinutes,
                    label = {
                        if (it == 0) stringResource(R.string.delay_none) else stringResource(R.string.delay_minutes, it)
                    },
                    onSelect = { minutes -> viewModel.change { it.copy(lockDelayMinutes = minutes) } },
                )
            },
            content = { Text(stringResource(R.string.lock_delay)) },
        )
    }
}

@Composable
private fun WatcherSection(selected: WatcherMode, viewModel: PermafrostViewModel) {
    SectionHeader(stringResource(R.string.settings_watcher))
    Choice(
        options = WatcherMode.entries,
        selected = selected,
        label = { stringResource(it.label()) },
        onSelect = { mode -> viewModel.change { it.copy(watcher = mode) } },
    )
    Caption(stringResource(selected.body()))
}

@Composable
private fun NewAppsSection(selected: NewApps, isBasic: Boolean, onSelect: (NewApps) -> Unit) {
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        canNotify = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canNotify = it }

    SectionHeader(stringResource(R.string.settings_new_apps))
    Choice(
        options = NewApps.entries,
        selected = selected,
        label = { stringResource(it.label()) },
        onSelect = { choice ->
            if (choice == NewApps.ASK && !canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            onSelect(choice)
        },
    )
    val body = if (selected == NewApps.ASK && !canNotify) R.string.new_apps_ask_blocked else selected.body(isBasic)
    Caption(stringResource(body))
}

private fun Access.label() = when (this) {
    Access.UNSET, Access.BASIC -> R.string.access_basic
    Access.ROOT -> R.string.access_root
    Access.SHIZUKU -> R.string.access_shizuku
}

private fun NewApps.label() = when (this) {
    NewApps.ADD -> R.string.new_apps_add
    NewApps.ASK -> R.string.new_apps_ask
    NewApps.SKIP -> R.string.new_apps_skip
}

private fun NewApps.body(isBasic: Boolean) = when (this) {
    NewApps.ADD -> if (isBasic) R.string.new_apps_add_body_basic else R.string.new_apps_add_body
    NewApps.ASK -> R.string.new_apps_ask_body
    NewApps.SKIP -> R.string.new_apps_skip_body
}

@Composable
private fun EngineState.Ready.text() = stringResource(
    when {
        access == Access.ROOT -> R.string.settings_access_ready_root
        access == Access.BASIC -> R.string.settings_access_ready_basic
        uid == 0 -> R.string.settings_access_ready_shizuku_root
        else -> R.string.settings_access_ready_shizuku
    },
)

private fun WatcherMode.label() = when (this) {
    WatcherMode.OFF -> R.string.watcher_off
    WatcherMode.LOG -> R.string.watcher_log
    WatcherMode.STOP -> R.string.watcher_stop
}

private fun WatcherMode.body() = when (this) {
    WatcherMode.OFF -> R.string.watcher_off_body
    WatcherMode.LOG -> R.string.watcher_log_body
    WatcherMode.STOP -> R.string.watcher_stop_body
}

@Composable
private fun Caption(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A connected button group with one selected option. */
@Composable
private fun <T> Choice(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { if (option != selected) onSelect(option) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) { Text(label(option), maxLines = 1) }
        }
    }
}
