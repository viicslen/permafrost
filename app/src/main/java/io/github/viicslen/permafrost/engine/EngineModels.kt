package io.github.viicslen.permafrost.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val EngineJson = Json { ignoreUnknownKeys = true }

@Serializable
enum class WatcherMode { OFF, LOG, STOP }

@Serializable
data class EngineConfig(
    val packages: List<String> = emptyList(),
    val autoFreezePackages: List<String> = emptyList(),
    val freezeOnLock: Boolean = true,
    val lockDelayMinutes: Int = 1,
    val skipActive: Boolean = true,
    val watcher: WatcherMode = WatcherMode.STOP,
    val reportNewApps: Boolean = false,
    /** What to put back if Permafrost is uninstalled: background limits by package, and notification access. */
    val limitsBefore: Map<String, Boolean> = emptyMap(),
    val disabledListeners: List<String> = emptyList(),
)

@Serializable
data class Inspection(
    val backgroundLimited: Boolean,
    val notificationListeners: List<String>,
    val pausedBy: List<String>,
)

@Serializable
enum class StartOutcome { LOGGED, STOPPED, GAVE_UP }

@Serializable
data class StartEvent(
    val time: Long,
    val packageName: String,
    val cause: String,
    val component: String,
    val outcome: StartOutcome,
)
