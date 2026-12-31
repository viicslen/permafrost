package io.github.viicslen.permafrost.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.github.viicslen.permafrost.engine.EngineConfig
import io.github.viicslen.permafrost.engine.EngineJson
import io.github.viicslen.permafrost.engine.StartEvent
import io.github.viicslen.permafrost.engine.WatcherMode
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.serializer

@Serializable
enum class Access { UNSET, ROOT, SHIZUKU, BASIC }

@Serializable
enum class NewApps { ADD, ASK, SKIP }

@Serializable
data class ManagedApp(
    val packageName: String,
    val autoFreeze: Boolean = true,
    /** Also ends foreground services such as music or navigation, so it is off unless someone asks for it. */
    val limitBackground: Boolean = false,
    /** Whether the app was limited before it was added, restored when it is removed. */
    val limitedBefore: Boolean = false,
    /** Notification access that Permafrost turned off, restored when the app is removed. */
    val disabledListeners: List<String> = emptyList(),
)

@Serializable
data class Settings(
    val access: Access = Access.UNSET,
    val freezeOnLock: Boolean = true,
    val lockDelayMinutes: Int = 1,
    val skipActive: Boolean = true,
    val watcher: WatcherMode = WatcherMode.STOP,
    val newApps: NewApps = NewApps.SKIP,
    val apps: List<ManagedApp> = emptyList(),
) {
    fun engineConfig() = EngineConfig(
        packages = apps.map { it.packageName },
        autoFreezePackages = apps.filter { it.autoFreeze }.map { it.packageName },
        freezeOnLock = freezeOnLock,
        lockDelayMinutes = lockDelayMinutes,
        skipActive = skipActive,
        watcher = watcher,
        reportNewApps = newApps != NewApps.SKIP,
        limitsBefore = apps.filter { it.limitBackground != it.limitedBefore }.associate { it.packageName to it.limitedBefore },
        disabledListeners = apps.flatMap { it.disabledListeners },
    )

    fun updateApp(packageName: String, change: (ManagedApp) -> ManagedApp) =
        copy(apps = apps.map { if (it.packageName == packageName) change(it) else it })
}

private const val MAX_EVENTS = 500

@Serializable
data class EventHistory(val events: List<StartEvent> = emptyList()) {
    fun plus(new: List<StartEvent>) = EventHistory((events + new).takeLast(MAX_EVENTS))
}

private class JsonSerializer<T>(private val serializer: KSerializer<T>, override val defaultValue: T) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T = try {
        EngineJson.decodeFromString(serializer, input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable store", e)
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(EngineJson.encodeToString(serializer, t).encodeToByteArray())
    }
}

private inline fun <reified T> Context.jsonStore(name: String, default: T): DataStore<T> = DataStoreFactory.create(
    serializer = JsonSerializer(serializer<T>(), default),
    corruptionHandler = ReplaceFileCorruptionHandler { default },
    produceFile = { dataStoreFile(name) },
)

fun Context.settingsStore() = jsonStore("settings.json", Settings())

fun Context.eventStore() = jsonStore("events.json", EventHistory())
