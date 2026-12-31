package io.github.viicslen.permafrost.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.Access
import kotlinx.serialization.Serializable

@Serializable
data object AppsKey : NavKey

@Serializable
data object ActivityKey : NavKey

@Serializable
data object SettingsKey : NavKey

@Serializable
data object PickerKey : NavKey

private enum class Tab(val key: NavKey, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    APPS(AppsKey, R.string.tab_apps, R.drawable.ic_apps),
    ACTIVITY(ActivityKey, R.string.tab_activity, R.drawable.ic_history),
    SETTINGS(SettingsKey, R.string.tab_settings, R.drawable.ic_settings),
}

@Composable
fun PermafrostScreen(viewModel: PermafrostViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbar.showSnackbar(resources.getString(message.text, *listOfNotNull(message.argument).toTypedArray()))
        }
    }

    Surface(Modifier.fillMaxSize()) {
        val current = state
        when {
            current == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingIndicator() }
            current.settings.access == Access.UNSET -> SetupScreen(viewModel::chooseAccess)
            else -> Tabs(current, viewModel, snackbar)
        }
    }
}

@Composable
private fun Tabs(state: UiState, viewModel: PermafrostViewModel, snackbar: SnackbarHostState) {
    val backStack = rememberNavBackStack(AppsKey)

    val display = @Composable {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryProvider = entryProvider {
                entry<AppsKey> { AppsScreen(state, viewModel, snackbar, onAdd = { backStack.add(PickerKey) }) }
                entry<ActivityKey> { ActivityScreen(state, viewModel::clearEvents) }
                entry<SettingsKey> { SettingsScreen(state, viewModel) }
                entry<PickerKey> {
                    PickerScreen(
                        state = state,
                        onBack = { backStack.removeLastOrNull() },
                        onAdd = { packages ->
                            viewModel.add(packages)
                            backStack.removeLastOrNull()
                        },
                    )
                }
            },
        )
    }

    if (backStack.lastOrNull() == PickerKey) {
        display()
        return
    }
    NavigationSuiteScaffold(
        navigationSuiteItems = {
            Tab.entries.filter { it != Tab.ACTIVITY || !state.isBasic }.forEach { tab ->
                item(
                    selected = backStack.lastOrNull() == tab.key,
                    onClick = {
                        // Back always returns to Apps first, then leaves the app.
                        backStack.removeAll { it != AppsKey }
                        if (tab != Tab.APPS) backStack.add(tab.key)
                    },
                    icon = { Symbol(tab.icon) },
                    label = { Text(stringResource(tab.label)) },
                )
            }
        },
        content = display,
    )
}
