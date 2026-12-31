package io.github.viicslen.permafrost.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.engine.EngineState

@Composable
fun AppsScreen(state: UiState, viewModel: PermafrostViewModel, onAdd: () -> Unit) {
    var openPackage by rememberSaveable { mutableStateOf<String?>(null) }
    val (frozen, unfrozen) = state.listed.partition { it.isFrozen }
    val ready = state.engine is EngineState.Ready
    val caption = if (state.listed.isEmpty()) stringResource(R.string.apps_tagline)
    else stringResource(R.string.apps_summary, frozen.size, state.listed.size)

    Page(stringResource(R.string.app_name), caption) {
        when (val engine = state.engine) {
            is EngineState.Unavailable -> wide("problem") {
                ProblemCard(engine.problem, viewModel::reconnect, Modifier.padding(bottom = 12.dp))
            }
            EngineState.Connecting -> wide("connecting") {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            }
            is EngineState.Ready -> Unit
        }
        if (state.listed.isEmpty()) {
            wide("empty") {
                val body = if (state.isBasic) R.string.apps_empty_body_basic else R.string.apps_empty_body
                EmptyState(R.drawable.ic_ac_unit, stringResource(R.string.apps_empty), stringResource(body)) {
                    if (ready) {
                        Button(onClick = onAdd, shapes = ButtonDefaults.shapes()) {
                            ButtonContent(R.drawable.ic_add, stringResource(R.string.add_apps))
                        }
                    }
                }
            }
            return@Page
        }
        wide("actions") {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Button(
                    onClick = { viewModel.freeze(unfrozen.map { it.app.packageName }) },
                    shapes = ButtonDefaults.shapes(),
                    enabled = ready && unfrozen.isNotEmpty(),
                ) { ButtonContent(R.drawable.ic_ac_unit, stringResource(R.string.freeze_all)) }
                if (!state.isBasic) {
                    FilledTonalButton(
                        onClick = { viewModel.unfreeze(frozen.map { it.app.packageName }) },
                        shapes = ButtonDefaults.shapes(),
                        enabled = ready && frozen.isNotEmpty(),
                    ) { ButtonContent(R.drawable.ic_mode_cool_off, stringResource(R.string.unfreeze_all)) }
                }
            }
        }
        section(R.string.section_unfrozen, unfrozen, state.isBasic, ready, viewModel) { openPackage = it }
        section(R.string.section_frozen, frozen, state.isBasic, ready, viewModel) { openPackage = it }
        if (ready) {
            wide("hint") {
                Text(
                    text = stringResource(if (state.isBasic) R.string.hold_hint_basic else R.string.hold_hint),
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    state.listed.firstOrNull { it.app.packageName == openPackage }?.let { listed ->
        AppSheet(listed, state.isBasic, ready, viewModel, onDismiss = { openPackage = null })
    }
}

private fun LazyGridScope.section(
    title: Int,
    apps: List<ListedApp>,
    isBasic: Boolean,
    ready: Boolean,
    viewModel: PermafrostViewModel,
    onOpen: (String) -> Unit,
) {
    if (apps.isEmpty()) return
    wide(title) { SectionHeader(stringResource(title), Modifier.animateItem()) }
    items(apps, key = { it.app.packageName }) { listed ->
        val packages = listOf(listed.app.packageName)
        AppTile(
            listed = listed,
            showsManual = !isBasic && !listed.managed.autoFreeze,
            modifier = Modifier.animateItem(),
            onClick = { onOpen(listed.app.packageName) },
            onToggle = when {
                !ready || isBasic && listed.isFrozen -> null
                listed.isFrozen -> ({ viewModel.unfreeze(packages) })
                else -> ({ viewModel.freeze(packages) })
            },
        )
    }
}

/** Tapping opens the options of the app, holding freezes or unfreezes it. */
@Composable
private fun AppTile(
    listed: ListedApp,
    showsManual: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onToggle: (() -> Unit)?,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 32.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), "corner")
    val status = stringResource(if (listed.isFrozen) R.string.section_frozen else R.string.section_unfrozen)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(MaterialTheme.colorScheme.surfaceBright)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                onLongClickLabel = stringResource(if (listed.isFrozen) R.string.unfreeze else R.string.freeze),
                onLongClick = onToggle,
                onClick = onClick,
            )
            .semantics { stateDescription = status }
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            AppIcon(listed.app.packageName, listed.isFrozen, 56.dp)
            if (showsManual) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) { Symbol(R.drawable.ic_touch_app, Modifier.padding(4.dp).size(14.dp), stringResource(R.string.stays_unfrozen)) }
            }
        }
        Text(
            text = listed.app.label,
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(app.packageName, listed.isFrozen, 72.dp)
            Text(app.label, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                text = stringResource(if (listed.isFrozen) R.string.section_frozen else R.string.section_unfrozen),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 20.dp), Arrangement.spacedBy(8.dp)) {
                val size = ButtonDefaults.MediumContainerHeight
                Button(
                    onClick = {
                        viewModel.open(app.packageName)
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapesFor(size),
                    modifier = Modifier.weight(1f).heightIn(size),
                    enabled = ready,
                ) { ButtonContent(R.drawable.ic_open_in_new, stringResource(R.string.open)) }
                FilledTonalButton(
                    onClick = {
                        val packages = listOf(app.packageName)
                        if (listed.isFrozen) viewModel.unfreeze(packages) else viewModel.freeze(packages)
                    },
                    shapes = ButtonDefaults.shapesFor(size),
                    modifier = Modifier.weight(1f).heightIn(size),
                    enabled = ready && !(isBasic && listed.isFrozen),
                ) {
                    val unfreezes = listed.isFrozen && !isBasic
                    ButtonContent(
                        if (unfreezes) R.drawable.ic_mode_cool_off else R.drawable.ic_ac_unit,
                        stringResource(if (unfreezes) R.string.unfreeze else R.string.freeze),
                    )
                }
            }
            CardGroup {
                if (!isBasic) {
                    SwitchRow(
                        icon = R.drawable.ic_lock_clock,
                        title = stringResource(R.string.auto_freeze),
                        body = stringResource(R.string.auto_freeze_body),
                        checked = managed.autoFreeze,
                    ) { on -> viewModel.change { it.updateApp(app.packageName) { app -> app.copy(autoFreeze = on) } } }
                    SwitchRow(
                        icon = R.drawable.ic_battery_saver,
                        title = stringResource(R.string.limit_background),
                        body = stringResource(R.string.limit_background_body),
                        checked = managed.limitBackground,
                        enabled = ready,
                    ) { viewModel.setLimitBackground(app.packageName, it) }
                    if (allListeners.isNotEmpty()) {
                        SwitchRow(
                            icon = R.drawable.ic_notifications,
                            title = stringResource(R.string.notification_access),
                            body = stringResource(R.string.notification_access_body),
                            checked = managed.disabledListeners.isEmpty(),
                            enabled = ready,
                        ) { viewModel.setNotificationAccess(app.packageName, allListeners, it) }
                    }
                }
                SegmentedListItem(
                    onClick = {
                        viewModel.remove(app.packageName)
                        onDismiss()
                    },
                    shapes = middleShapes(),
                    enabled = ready,
                    colors = quietListColors(),
                    verticalAlignment = Alignment.CenterVertically,
                    leadingContent = { Symbol(R.drawable.ic_delete) },
                    supportingContent = {
                        Text(stringResource(if (isBasic) R.string.remove_app_body_basic else R.string.remove_app_body))
                    },
                    content = { Text(stringResource(R.string.remove_app)) },
                )
            }
        }
    }
}
