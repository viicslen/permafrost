package io.github.viicslen.permafrost.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.InstalledApp
import io.github.viicslen.permafrost.data.Protection

private enum class Filter(@param:StringRes val label: Int, val matches: (InstalledApp) -> Boolean) {
    YOURS(R.string.filter_yours, { !it.isSystem }),
    PAUSED(R.string.filter_paused, { it.isSuspended }),
    SYSTEM(R.string.filter_system, { it.isSystem }),
}

private fun Protection.text() = when (this) {
    Protection.PERMAFROST -> R.string.protected_permafrost
    Protection.ACCESS -> R.string.protected_access
    Protection.HOME -> R.string.protected_home
    Protection.KEYBOARD -> R.string.protected_keyboard
    Protection.PHONE -> R.string.protected_phone
    Protection.DEVICE_ADMIN -> R.string.protected_device_admin
}

@Composable
fun PickerScreen(state: UiState, onBack: () -> Unit, onAdd: (List<String>) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.YOURS) }
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }

    val listed = state.settings.apps.map { it.packageName }.toSet()
    val candidates = state.installed.filter { it.packageName !in listed }
    // "Already Paused" only matters to someone moving over from another freezer.
    val filters = Filter.entries.filter { it != Filter.PAUSED || candidates.any(it.matches) }
    val apps = candidates.filter { app ->
        filter.matches(app) && (query.isBlank() || app.label.contains(query.trim(), true) || app.packageName.contains(query.trim(), true))
    }

    Box(Modifier.fillMaxSize().imePadding()) {
        Page(
            title = stringResource(R.string.add_apps),
            caption = if (selected.isEmpty()) stringResource(R.string.picker_tagline)
            else pluralStringResource(R.plurals.apps_selected, selected.size, selected.size),
            maxWidth = 640.dp,
            bottomSpace = if (selected.isEmpty()) 96.dp else 168.dp,
        ) {
            wide("filters") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    filters.forEach {
                        FilterChip(
                            selected = filter == it,
                            onClick = { filter = it },
                            label = { Text(stringResource(it.label)) },
                            shape = if (filter == it) CircleShape else FilterChipDefaults.shape,
                        )
                    }
                    if (filter == Filter.PAUSED) {
                        TextButton(
                            onClick = { selected = (selected + apps.filter { it.protection == null }.map { it.packageName }).distinct() },
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(R.string.select_all)) }
                    }
                }
            }
            if (filter == Filter.SYSTEM) {
                wide("warning") {
                    Text(
                        text = stringResource(R.string.system_warning),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            if (apps.isEmpty()) {
                wide("none") {
                    Text(stringResource(R.string.picker_empty), Modifier.padding(32.dp), textAlign = TextAlign.Center)
                }
            }
            itemsIndexed(apps, key = { _, app -> app.packageName }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { index, app ->
                val checked = app.packageName in selected
                SegmentedListItem(
                    checked = checked,
                    onCheckedChange = { selected = if (it) selected + app.packageName else selected - app.packageName },
                    shapes = ListItemDefaults.segmentedShapes(index, apps.size),
                    enabled = app.protection == null,
                    colors = quietListColors(),
                    verticalAlignment = Alignment.CenterVertically,
                    leadingContent = { AppIcon(app.packageName, frozen = false) },
                    supportingContent = app.protection?.let { { Text(stringResource(it.text())) } },
                    trailingContent = {
                        if (app.protection == null) Checkbox(checked = checked, onCheckedChange = null)
                    },
                    content = { Text(app.label) },
                )
            }
        }
        PickerBar(query, { query = it }, selected.size, onBack, { onAdd(selected) }, Modifier.align(Alignment.BottomCenter))
    }
}

/** Search and actions at the bottom, where a thumb reaches them. */
@Composable
private fun PickerBar(
    query: String,
    onSearch: (String) -> Unit,
    selected: Int,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 12.dp).widthIn(max = 640.dp)) {
        AnimatedVisibility(selected > 0) {
            Button(
                onClick = onAdd,
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).height(60.dp),
                elevation = ButtonDefaults.elevatedButtonElevation(),
            ) {
                // Keeps the last count while the button animates away.
                var count by remember { mutableIntStateOf(selected) }
                if (selected > 0) count = selected
                ButtonContent(R.drawable.ic_ac_unit, pluralStringResource(R.plurals.freeze_selected, count, count))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onBack,
                modifier = Modifier.size(60.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 3.dp,
            ) {
                Box(contentAlignment = Alignment.Center) { Symbol(R.drawable.ic_arrow_back, contentDescription = stringResource(R.string.back)) }
            }
            Surface(
                modifier = Modifier.weight(1f).height(60.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 3.dp,
            ) { SearchField(query, onSearch) }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    TextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search_apps)) },
        leadingIcon = { Symbol(R.drawable.ic_search) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) { Symbol(R.drawable.ic_close, contentDescription = stringResource(R.string.clear_search)) }
            }
        },
        singleLine = true,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = content,
            unfocusedTextColor = content,
            focusedPlaceholderColor = content.copy(alpha = 0.7f),
            unfocusedPlaceholderColor = content.copy(alpha = 0.7f),
            focusedLeadingIconColor = content,
            unfocusedLeadingIconColor = content,
            focusedTrailingIconColor = content,
            unfocusedTrailingIconColor = content,
        ),
    )
}
