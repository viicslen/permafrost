package io.github.viicslen.permafrost.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_apps)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Symbol(R.drawable.ic_arrow_back, stringResource(R.string.back)) }
                },
            )
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                Button(
                    onClick = { onAdd(selected) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                ) { Text(pluralStringResource(R.plurals.freeze_selected, selected.size, selected.size)) }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchField(query) { query = it }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                filters.forEach {
                    FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(stringResource(it.label)) })
                }
                if (filter == Filter.PAUSED) {
                    TextButton(
                        onClick = { selected = (selected + apps.filter { it.protection == null }.map { it.packageName }).distinct() },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(R.string.select_all)) }
                }
            }
            if (filter == Filter.SYSTEM) {
                Text(
                    text = stringResource(R.string.system_warning),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (apps.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Text(stringResource(R.string.picker_empty)) }
                return@Column
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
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
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        placeholder = { Text(stringResource(R.string.search_apps)) },
        leadingIcon = { Symbol(R.drawable.ic_search) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) { Symbol(R.drawable.ic_close, stringResource(R.string.clear_search)) }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}
