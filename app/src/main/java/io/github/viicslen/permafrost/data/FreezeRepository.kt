package io.github.viicslen.permafrost.data

import android.content.Context
import android.os.RemoteException
import io.github.viicslen.permafrost.engine.AccessProblem
import io.github.viicslen.permafrost.engine.BasicEngine
import io.github.viicslen.permafrost.engine.EngineClient
import io.github.viicslen.permafrost.engine.EngineJson
import io.github.viicslen.permafrost.engine.EngineState
import io.github.viicslen.permafrost.engine.IEngine
import io.github.viicslen.permafrost.engine.IEngineListener
import io.github.viicslen.permafrost.engine.Inspection
import io.github.viicslen.permafrost.engine.StartEvent
import io.github.viicslen.permafrost.system.ForceStopService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class EngineUnavailableException : Exception()

class FreezeRepository(context: Context, private val scope: CoroutineScope) {
    private val settingsStore = context.settingsStore()
    private val eventStore = context.eventStore()
    private val client = EngineClient(context)
    private val changes = Mutex()

    /** Null until the stored settings have been read. */
    val settings = settingsStore.data.stateIn(scope, SharingStarted.Eagerly, null)
    val events = eventStore.data.map { it.events }
    val engineState = client.state

    private val listener = object : IEngineListener.Stub() {
        override fun onEvents() {
            scope.launch { collectEvents() }
        }
    }

    init {
        scope.launch {
            settingsStore.data.map { it.access }.distinctUntilChanged().collect(client::connect)
        }
        scope.launch { ForceStopService.current.collect { client.onForceStopServiceChanged() } }
        scope.launch {
            engineState.collectLatest { state ->
                if (state == EngineState.Unavailable(AccessProblem.DISCONNECTED)) {
                    delay(RECONNECT_DELAY_MILLIS)
                    reconnect()
                }
            }
        }
        scope.launch {
            engineState.filterIsInstance<EngineState.Ready>().collectLatest { ready ->
                withEngineOrNull { setListener(listener) }
                collectEvents()
                settingsStore.data.map { EngineJson.encodeToString(it.engineConfig()) }.distinctUntilChanged()
                    .collect { config -> withEngineOrNull { configure(config) } }
            }
        }
    }

    suspend fun reconnect() = client.connect(settingsStore.data.first().access)

    /** The engine outlives an update of the app, so without this it would keep running the old code. */
    suspend fun restartEngine() {
        if (awaitEngine()) client.restart()
        awaitEngine()
    }

    suspend fun update(change: (Settings) -> Settings) {
        settingsStore.updateData { change(it) }
    }

    suspend fun chooseAccess(access: Access) {
        if (access == Access.BASIC) restoreForBasic()
        update { it.copy(access = access) }
    }

    /** Basic mode can't undo what root and Shizuku did, so it is undone while they still can. */
    private suspend fun restoreForBasic() = changes.withLock {
        withEngineOrNull {
            val apps = settingsStore.data.first().apps
            unfreeze(apps.map { it.packageName })
            apps.forEach { restoreSettings(it) }
            update { settings ->
                settings.copy(
                    apps = settings.apps.map { it.copy(limitBackground = it.limitedBefore, disabledListeners = emptyList()) },
                )
            }
        }
    }

    /** Adds the apps to the list. Returns the apps that could not be frozen. */
    suspend fun add(packages: List<String>, freezeNow: Boolean = true): List<String> = changes.withLock {
        withEngine {
            val known = settingsStore.data.first().apps.map { it.packageName }.toSet()
            val added = packages.filterNot(known::contains).map { name ->
                val before = EngineJson.decodeFromString<Inspection>(inspect(name))
                if (before.pausedBy.isNotEmpty()) takeOver(name)
                ManagedApp(name, limitBackground = before.backgroundLimited, limitedBefore = before.backgroundLimited)
            }
            // Saved first, so nothing is left frozen without being listed if the engine dies half-way.
            update { it.copy(apps = it.apps + added) }
            if (!freezeNow) return@withEngine emptyList()
            val failed = freeze(packages)
            // In basic mode a failure only means that someone interrupted it.
            if (this !is BasicEngine) added.filter { it.packageName in failed }.forEach { release(it) }
            failed
        }
    }

    /** Unfreezes the app, restores what Android used before, and takes it off the list. */
    suspend fun remove(packageName: String) = changes.withLock {
        withEngine {
            val app = settingsStore.data.first().apps.firstOrNull { it.packageName == packageName } ?: return@withEngine
            release(app)
        }
    }

    suspend fun freeze(packages: List<String>): List<String> = changes.withLock { withEngine { freeze(packages) } }

    suspend fun unfreeze(packages: List<String>): List<String> = changes.withLock { withEngine { unfreeze(packages) } }

    suspend fun setLimitBackground(packageName: String, limited: Boolean) = changes.withLock {
        withEngine {
            setBackgroundLimited(packageName, limited)
            update { it.updateApp(packageName) { app -> app.copy(limitBackground = limited) } }
        }
    }

    suspend fun notificationListeners(packageName: String): List<String> = withEngine {
        EngineJson.decodeFromString<Inspection>(inspect(packageName)).notificationListeners
    }

    suspend fun setNotificationAccess(packageName: String, components: List<String>, allowed: Boolean) = changes.withLock {
        withEngine {
            components.forEach { setNotificationAccess(it, allowed) }
            update { settings ->
                settings.updateApp(packageName) { app ->
                    app.copy(
                        disabledListeners = if (allowed) app.disabledListeners - components.toSet()
                        else (app.disabledListeners + components).distinct(),
                    )
                }
            }
        }
    }

    suspend fun clearEvents() {
        eventStore.updateData { EventHistory() }
    }

    /** Waits for a connection in progress, for work that runs while the app is closed. Never call it from a broadcast receiver. */
    suspend fun awaitEngine(): Boolean = withTimeoutOrNull(CONNECT_TIMEOUT_MILLIS) {
        engineState.first { it !is EngineState.Connecting }
    } is EngineState.Ready

    private suspend fun IEngine.release(app: ManagedApp) {
        unfreeze(listOf(app.packageName))
        restoreSettings(app)
        update { settings -> settings.copy(apps = settings.apps.filterNot { it.packageName == app.packageName }) }
    }

    private fun IEngine.restoreSettings(app: ManagedApp) {
        if (app.limitBackground != app.limitedBefore) setBackgroundLimited(app.packageName, app.limitedBefore)
        app.disabledListeners.forEach { setNotificationAccess(it, true) }
    }

    private suspend fun collectEvents() {
        val new = withEngineOrNull { EngineJson.decodeFromString<List<StartEvent>>(drainEvents()) }
        if (!new.isNullOrEmpty()) eventStore.updateData { it.plus(new) }
    }

    private suspend fun <T> withEngine(block: suspend IEngine.() -> T): T {
        val ready = engineState.value as? EngineState.Ready ?: throw EngineUnavailableException()
        return withContext(Dispatchers.IO) {
            try {
                ready.engine.block()
            } catch (e: RemoteException) {
                throw EngineUnavailableException().initCause(e)
            }
        }
    }

    private suspend fun <T> withEngineOrNull(block: suspend IEngine.() -> T): T? = try {
        withEngine(block)
    } catch (_: EngineUnavailableException) {
        null
    }

    private companion object {
        const val RECONNECT_DELAY_MILLIS = 2_000L
        const val CONNECT_TIMEOUT_MILLIS = 20_000L
    }
}
