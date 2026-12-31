package io.github.viicslen.permafrost.ui

import android.app.Application
import android.content.Intent
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.viicslen.permafrost.R
import io.github.viicslen.permafrost.data.Access
import io.github.viicslen.permafrost.data.EngineUnavailableException
import io.github.viicslen.permafrost.data.InstalledApp
import io.github.viicslen.permafrost.data.ManagedApp
import io.github.viicslen.permafrost.data.Settings
import io.github.viicslen.permafrost.engine.EngineState
import io.github.viicslen.permafrost.engine.StartEvent
import io.github.viicslen.permafrost.permafrost
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ListedApp(val app: InstalledApp, val managed: ManagedApp, val isFrozen: Boolean)

data class UiState(
    val settings: Settings,
    val engine: EngineState,
    val installed: List<InstalledApp>,
    val events: List<StartEvent>,
) {
    private val byPackage = installed.associateBy { it.packageName }

    /** Basic mode can only stop apps, so most options don't apply to it. */
    val isBasic = settings.access == Access.BASIC

    val listed = settings.apps
        .mapNotNull { managed -> byPackage[managed.packageName]?.let { ListedApp(it, managed, it.isSuspended || isBasic && it.isStopped) } }
        .sortedBy { it.app.label.lowercase() }

    fun label(packageName: String) = byPackage[packageName]?.label ?: packageName
}

data class Message(@StringRes val text: Int, val argument: String? = null)

class PermafrostViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = application.permafrost.repository
    private val messageChannel = Channel<Message>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    /** Null until settings and installed apps have loaded. */
    val state = combine(
        repository.settings.filterNotNull(),
        repository.engineState,
        application.permafrost.installedApps.apps,
        repository.events,
        ::UiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun chooseAccess(access: Access) {
        viewModelScope.launch { repository.chooseAccess(access) }
    }

    fun change(update: (Settings) -> Settings) {
        viewModelScope.launch { repository.update(update) }
    }

    fun reconnect() {
        viewModelScope.launch { repository.reconnect() }
    }

    fun add(packages: List<String>) = withEngine { reportNotFrozen(repository.add(packages)) }

    fun freeze(packages: List<String>) = withEngine { reportNotFrozen(repository.freeze(packages)) }

    fun unfreeze(packages: List<String>) = withEngine {
        val failed = repository.unfreeze(packages)
        if (failed.isNotEmpty()) messageChannel.send(Message(R.string.message_not_unfrozen, labels(failed)))
    }

    fun remove(packageName: String) = withEngine { repository.remove(packageName) }

    fun setLimitBackground(packageName: String, limited: Boolean) =
        withEngine { repository.setLimitBackground(packageName, limited) }

    fun setNotificationAccess(packageName: String, components: List<String>, allowed: Boolean) =
        withEngine { repository.setNotificationAccess(packageName, components, allowed) }

    suspend fun notificationListeners(packageName: String): List<String> = try {
        repository.notificationListeners(packageName)
    } catch (_: EngineUnavailableException) {
        emptyList()
    }

    fun open(packageName: String) = withEngine {
        if (repository.unfreeze(listOf(packageName)).isNotEmpty()) {
            messageChannel.send(Message(R.string.message_not_unfrozen, labels(listOf(packageName))))
            return@withEngine
        }
        val app = getApplication<Application>()
        val intent = app.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            messageChannel.send(Message(R.string.message_cannot_open, labels(listOf(packageName))))
        } else {
            app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun clearEvents() {
        viewModelScope.launch { repository.clearEvents() }
    }

    private suspend fun reportNotFrozen(failed: List<String>) {
        if (failed.isNotEmpty()) messageChannel.send(Message(
            if (state.value?.isBasic == true) R.string.message_not_frozen_basic else R.string.message_not_frozen,
            labels(failed),
        ))
    }

    private fun labels(packages: List<String>) = packages.joinToString { state.value?.label(it) ?: it }

    private fun withEngine(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (_: EngineUnavailableException) {
                messageChannel.send(Message(R.string.message_no_engine))
            }
        }
    }
}
