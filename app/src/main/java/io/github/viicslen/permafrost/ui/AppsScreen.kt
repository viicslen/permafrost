package io.github.viicslen.permafrost.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.engine.EngineState

@Composable
fun AppsScreen(state: UiState, viewModel: PermafrostViewModel, snackbar: SnackbarHostState, onAdd: () -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var openPackage by rememberSaveable { mutableStateOf<String?>(null) }
    val (frozen, unfrozen) = state.listed.partition { it.isFrozen }
    val ready = state.engine is EngineState.Ready

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                subtitle = {
                    if (state.listed.isNotEmpty()) {
                        Text(stringResource(R.string.apps_summary, frozen.size, state.listed.size))
                    }
                },
                scrollBehavior = scroll,
            )
        },
        floatingActionButton = {
            if (ready && state.listed.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onAdd,
                    icon = { Symbol(R.drawable.ic_add) },
                    text = { Text(stringResource(R.string.add_apps)) },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when (val engine = state.engine) {
                is EngineState.Unavailable -> ProblemCard(engine.problem, viewModel::reconnect, Modifier.padding(16.dp))
                EngineState.Connecting -> LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                is EngineState.Ready -> Unit
            }
            if (state.listed.isEmpty()) {
                val emptyBody = if (state.isBasic) R.string.apps_empty_body_basic else R.string.apps_empty_body
                EmptyState(R.drawable.ic_ac_unit, stringResource(R.string.apps_empty), stringResource(emptyBody)) {
                    if (ready) {
                        Button(onClick = onAdd, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.add_apps)) }
                    }
                }
                return@Column
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                item(key = "actions") {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.freeze(unfrozen.map { it.app.packageName }) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f),
                            enabled = ready && unfrozen.isNotEmpty(),
                        ) { Text(stringResource(R.string.freeze_all)) }
                        if (!state.isBasic) {
                            FilledTonalButton(
                                onClick = { viewModel.unfreeze(frozen.map { it.app.packageName }) },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f),
                                enabled = ready && frozen.isNotEmpty(),
                            ) { Text(stringResource(R.string.unfreeze_all)) }
                        }
                    }
                }
                section(R.string.section_unfrozen, unfrozen, state.isBasic, ready, viewModel) { openPackage = it }
                section(R.string.section_frozen, frozen, state.isBasic, ready, viewModel) { openPackage = it }
            }
        }
    }

    state.listed.firstOrNull { it.app.packageName == openPackage }?.let { listed ->
        AppSheet(listed, state.isBasic, ready, viewModel, onDismiss = { openPackage = null })
    }
}

private fun LazyListScope.section(
    title: Int,
    apps: List<ListedApp>,
    isBasic: Boolean,
    ready: Boolean,
    viewModel: PermafrostViewModel,
    onOpen: (String) -> Unit,
) {
    if (apps.isEmpty()) return
    item(key = title) { SectionHeader(stringResource(title), Modifier.animateItem()) }
    itemsIndexed(apps, key = { _, it -> it.app.packageName }) { index, listed ->
        val app = listed.app
        SegmentedListItem(
            onClick = { onOpen(app.packageName) },
            shapes = ListItemDefaults.segmentedShapes(index, apps.size),
            modifier = Modifier.animateItem(),
            colors = quietListColors(),
            verticalAlignment = Alignment.CenterVertically,
            leadingContent = { AppIcon(app.packageName, listed.isFrozen) },
            supportingContent = if (isBasic || listed.managed.autoFreeze) null else {
                { Text(stringResource(R.string.stays_unfrozen)) }
            },
            trailingContent = { FreezeToggle(app.label, listed.isFrozen, ready && !(isBasic && listed.isFrozen)) { freeze ->
                val packages = listOf(app.packageName)
                if (freeze) viewModel.freeze(packages) else viewModel.unfreeze(packages)
            } },
            content = { Text(app.label) },
        )
    }
}

@Composable
private fun FreezeToggle(label: String, frozen: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    FilledIconToggleButton(
        checked = frozen,
        onCheckedChange = onChange,
        shapes = IconButtonDefaults.toggleableShapes(),
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(),
    ) {
        Symbol(R.drawable.ic_ac_unit, stringResource(if (frozen) R.string.unfreeze_app else R.string.freeze_app, label))
    }
}

@Composable
private fun AppSheet(
    listed: ListedApp,
    isBasic: Boolean,
    ready: Boolean,
    viewModel: PermafrostViewModel,
    onDismiss: () -> Unit,
) {
    val app = listed.app
    val managed = listed.managed
    var listeners by remember(app.packageName) { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(app.packageName, ready) {
        if (ready) listeners = viewModel.notificationListeners(app.packageName)
    }
    val allListeners = (listeners + managed.disabledListeners).distinct()
    val rows = when {
        isBasic -> 1
        allListeners.isEmpty() -> 3
        else -> 4
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            Row(Modifier.padding(horizontal = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                AppIcon(app.packageName, listed.isFrozen, 56.dp)
                Column {
                    Text(app.label, style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text(
                        text = stringResource(if (listed.isFrozen) R.string.section_frozen else R.string.section_unfrozen),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        viewModel.open(app.packageName)
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                    enabled = ready,
                ) { Text(stringResource(R.string.open)) }
                FilledTonalButton(
                    onClick = {
                        val packages = listOf(app.packageName)
                        if (listed.isFrozen) viewModel.unfreeze(packages) else viewModel.freeze(packages)
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                    enabled = ready && !(isBasic && listed.isFrozen),
                ) { Text(stringResource(if (listed.isFrozen && !isBasic) R.string.unfreeze else R.string.freeze)) }
            }
            if (!isBasic) {
                SwitchRow(
                    title = stringResource(R.string.auto_freeze),
                    body = stringResource(R.string.auto_freeze_body),
                    checked = managed.autoFreeze,
                    index = 0,
                    count = rows,
                ) { on -> viewModel.change { it.updateApp(app.packageName) { app -> app.copy(autoFreeze = on) } } }
                SwitchRow(
                    title = stringResource(R.string.limit_background),
                    body = stringResource(R.string.limit_background_body),
                    checked = managed.limitBackground,
                    index = 1,
                    count = rows,
                    enabled = ready,
                ) { viewModel.setLimitBackground(app.packageName, it) }
                if (allListeners.isNotEmpty()) {
                    SwitchRow(
                        title = stringResource(R.string.notification_access),
                        body = stringResource(R.string.notification_access_body),
                        checked = managed.disabledListeners.isEmpty(),
                        index = 2,
                        count = rows,
                        enabled = ready,
                    ) { viewModel.setNotificationAccess(app.packageName, allListeners, it) }
                }
            }
            SegmentedListItem(
                onClick = {
                    viewModel.remove(app.packageName)
                    onDismiss()
                },
                shapes = ListItemDefaults.segmentedShapes(rows - 1, rows),
                enabled = ready,
                colors = quietListColors(),
                supportingContent = { Text(stringResource(if (isBasic) R.string.remove_app_body_basic else R.string.remove_app_body)) },
                trailingContent = { Symbol(R.drawable.ic_delete) },
                content = { Text(stringResource(R.string.remove_app)) },
            )
        }
    }
}
