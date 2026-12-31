package io.github.viicslen.permafrost.engine

import android.content.Context
import android.os.Process
import io.github.viicslen.permafrost.system.ForceStopService
import kotlinx.coroutines.runBlocking

/** Runs inside the app, which can only stop other apps. Everything that needs root or Shizuku does nothing. */
class BasicEngine(private val context: Context, private val service: ForceStopService) : IEngine.Stub() {
    override fun destroy() = Unit

    override fun uid() = Process.myUid()

    override fun configure(config: String) = Unit

    override fun setListener(listener: IEngineListener?) = Unit

    override fun freeze(packages: List<String>): List<String> = runBlocking { service.forceStop(packages) }

    /** A stopped app is unfrozen by opening it. Only an app paused by something else needs more than that. */
    override fun unfreeze(packages: List<String>): List<String> = packages.filter { name ->
        runCatching { context.packageManager.isPackageSuspended(name) }.getOrDefault(false)
    }

    override fun inspect(packageName: String): String =
        EngineJson.encodeToString(Inspection(backgroundLimited = false, emptyList(), emptyList()))

    override fun takeOver(packageName: String) = false

    override fun setBackgroundLimited(packageName: String, limited: Boolean) = Unit

    override fun setNotificationAccess(component: String, allowed: Boolean) = Unit

    override fun drainEvents() = "[]"
}
