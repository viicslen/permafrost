package io.github.viicslen.permafrost.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.Access
import io.github.viicslen.permafrost.data.NewApps
import io.github.viicslen.permafrost.data.Settings
import io.github.viicslen.permafrost.engine.EngineState
import io.github.viicslen.permafrost.engine.WatcherMode
import kotlinx.coroutines.launch

private val lockDelays = listOf(
    Option(0, R.string.delay_none),
    Option(1, R.string.delay_1),
    Option(5, R.string.delay_5),
    Option(15, R.string.delay_15),
)

private val accessOptions = listOf(
    Option(Access.ROOT, R.string.access_root, R.drawable.ic_terminal),
    Option(Access.SHIZUKU, R.string.access_shizuku, R.drawable.ic_shield_person),
    Option(Access.BASIC, R.string.access_basic, R.drawable.ic_touch_app),
)

private val newAppsOptions = listOf(
    Option(NewApps.ADD, R.string.new_apps_add),
    Option(NewApps.ASK, R.string.new_apps_ask),
    Option(NewApps.SKIP, R.string.new_apps_skip),
)

private val watcherOptions = listOf(
    Option(WatcherMode.OFF, R.string.watcher_off),
    Option(WatcherMode.LOG, R.string.watcher_log),
    Option(WatcherMode.STOP, R.string.watcher_stop),
)

@Composable
fun SettingsScreen(state: UiState, viewModel: PermafrostViewModel) {
    val settings = state.settings
    val caption = when (val engine = state.engine) {
        is EngineState.Ready -> engine.text()
        is EngineState.Unavailable -> stringResource(R.string.settings_not_connected)
        EngineState.Connecting -> stringResource(R.string.settings_connecting)
    }
    Page(stringResource(R.string.tab_settings), caption, maxWidth = 640.dp) {
        wide("access") {
            Column {
                SectionHeader(stringResource(R.string.settings_access))
                (state.engine as? EngineState.Unavailable)?.let {
                    ProblemCard(it.problem, viewModel::reconnect, Modifier.padding(bottom = 8.dp))
                }
                CardGroup {
                    ChoiceCard(accessOptions, settings.access, stringResource(settings.access.body()), viewModel::chooseAccess)
                }
            }
        }
        if (!state.isBasic) wide("automatic") { AutomaticSection(settings, viewModel) }
        wide("new_apps") {
            NewAppsSection(settings.newApps, state.isBasic) { choice -> viewModel.change { it.copy(newApps = choice) } }
        }
        if (!state.isBasic) {
            wide("watcher") {
                Column {
                    SectionHeader(stringResource(R.string.settings_watcher))
                    CardGroup {
                        ChoiceCard(
                            options = watcherOptions,
                            selected = settings.watcher,
                            caption = stringResource(settings.watcher.body()),
                            onSelect = { mode -> viewModel.change { it.copy(watcher = mode) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutomaticSection(settings: Settings, viewModel: PermafrostViewModel) {
    Column {
        SectionHeader(stringResource(R.string.settings_automatic))
        CardGroup {
            SwitchRow(
                icon = R.drawable.ic_lock_clock,
                title = stringResource(R.string.freeze_on_lock),
                body = stringResource(R.string.freeze_on_lock_body),
                checked = settings.freezeOnLock,
            ) { on -> viewModel.change { it.copy(freezeOnLock = on) } }
            AnimatedVisibility(settings.freezeOnLock) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SwitchRow(
                        icon = R.drawable.ic_play_circle,
                        title = stringResource(R.string.skip_active),
                        body = stringResource(R.string.skip_active_body),
                        checked = settings.skipActive,
                    ) { on -> viewModel.change { it.copy(skipActive = on) } }
                    ChoiceCard(
                        options = lockDelays,
                        selected = settings.lockDelayMinutes,
                        caption = null,
                        onSelect = { minutes -> viewModel.change { it.copy(lockDelayMinutes = minutes) } },
                        title = stringResource(R.string.lock_delay),
                    )
                }
            }
        }
    }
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

    Column {
        SectionHeader(stringResource(R.string.settings_new_apps))
        CardGroup {
            val body = if (selected == NewApps.ASK && !canNotify) R.string.new_apps_ask_blocked else selected.body(isBasic)
            ChoiceCard(newAppsOptions, selected, stringResource(body), onSelect = { choice ->
                if (choice == NewApps.ASK && !canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                onSelect(choice)
            })
        }
    }
}

private fun Access.body() = when (this) {
    Access.UNSET, Access.BASIC -> R.string.access_basic_body
    Access.ROOT -> R.string.access_root_body
    Access.SHIZUKU -> R.string.access_shizuku_body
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

private fun WatcherMode.body() = when (this) {
    WatcherMode.OFF -> R.string.watcher_off_body
    WatcherMode.LOG -> R.string.watcher_log_body
    WatcherMode.STOP -> R.string.watcher_stop_body
}
