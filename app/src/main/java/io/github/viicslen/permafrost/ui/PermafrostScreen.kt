package io.github.viicslen.permafrost.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.Access
import io.github.viicslen.permafrost.engine.EngineState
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

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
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
    val current = backStack.lastOrNull()
    Box(Modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            popTransitionSpec = { fadeIn() togetherWith fadeOut() },
            entryProvider = entryProvider {
                entry<AppsKey> { AppsScreen(state, viewModel, onAdd = { backStack.add(PickerKey) }) }
                entry<ActivityKey> { ActivityScreen(state) }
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
        AnimatedVisibility(
            visible = current != PickerKey,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SnackbarHost(snackbar)
                val action = when {
                    current == AppsKey && state.engine is EngineState.Ready && state.listed.isNotEmpty() ->
                        BarAction(R.drawable.ic_add, R.string.add_apps) { backStack.add(PickerKey) }
                    current == ActivityKey && state.events.isNotEmpty() ->
                        BarAction(R.drawable.ic_delete, R.string.clear_activity, viewModel::clearEvents)
                    else -> null
                }
                FloatingBar(action) {
                    Tab.entries.filter { it != Tab.ACTIVITY || !state.isBasic }.forEach { tab ->
                        BarTab(tab.icon, tab.label, selected = current == tab.key) {
                            // Back always returns to Apps first, then leaves the app.
                            backStack.removeAll { it != AppsKey }
                            if (tab != Tab.APPS) backStack.add(tab.key)
                        }
                    }
                }
            }
        }
    }
}
