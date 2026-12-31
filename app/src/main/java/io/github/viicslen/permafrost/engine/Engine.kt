package io.github.viicslen.permafrost.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.Process
import android.os.RemoteException
import android.util.Log
import io.github.viicslen.permafrost.BuildConfig
import io.github.viicslen.permafrost.system.NewAppReceiver
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/** Runs in a root or shell process and outlives the app, so it does the freezing on lock and the watching. */
open class Engine(private val context: Context, private val userId: Int) : IEngine.Stub() {
    private val suspender = PackageSuspender(userId)
    private val worker = Handler(HandlerThread("engine").apply { start() }.looper)
    private val power = context.getSystemService(PowerManager::class.java)
    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val freezeAll = Runnable(::freezeOnLock)
    private val pendingStops = mutableSetOf<String>()
    private val findNewApps = Runnable(::reportNewApps)
    private val exitIfUninstalled = Runnable { if (isUninstalled()) exitProcess(0) }
    private var knownPackages = emptySet<String>()
    private val events = ArrayDeque<StartEvent>()

    @Volatile private var config = EngineConfig()
    @Volatile private var watchedUids = emptyMap<Int, String>()
    @Volatile private var listener: IEngineListener? = null
    @Volatile private var budget = StopBudget()
    @Volatile private var configured = false

    init {
        Runtime.getRuntime().addShutdownHook(Thread { attempt("restore apps") { restoreIfUninstalled() } })
        worker.post { knownPackages = installedPackages() }
        thread(name = "event-log", isDaemon = true) { followEventLog() }
    }

    override fun destroy() {
        exitProcess(0)
    }

    override fun uid() = Process.myUid()

    override fun configure(config: String) {
        val parsed = EngineJson.decodeFromString<EngineConfig>(config)
        this.config = parsed
        watchedUids = parsed.packages.mapNotNull { name ->
            runCatching { context.packageManager.getPackageUid(name, 0) to name }.getOrNull()
        }.toMap()
        if (!configured) worker.post(::stopLeftovers)
        configured = true
    }

    override fun setListener(listener: IEngineListener?) {
        this.listener = listener
    }

    override fun freeze(packages: List<String>): List<String> = packages.filterNot(::freezeOne)

    override fun unfreeze(packages: List<String>): List<String> = packages.filterNot { name ->
        attempt("unfreeze $name") { suspender.set(name, false) }
        !isSuspended(name)
    }

    override fun inspect(packageName: String): String {
        val listeners = run("settings", "get", "--user", "$userId", "secure", "enabled_notification_listeners")
            .trim().split(':').filter { it.substringBefore('/') == packageName }
        return EngineJson.encodeToString(
            Inspection(
                backgroundLimited = parseBackgroundLimited(
                    run("cmd", "appops", "get", "--user", "$userId", packageName, BACKGROUND_OP),
                ),
                notificationListeners = listeners,
                pausedBy = otherSuspenders(packageName),
            ),
        )
    }

    /** Clears a pause set by another app, which only root may do. */
    override fun takeOver(packageName: String): Boolean {
        otherSuspenders(packageName).forEach { owner ->
            attempt("take over $packageName") { suspender.set(packageName, false, suspender = owner) }
        }
        return otherSuspenders(packageName).isEmpty()
    }

    override fun setBackgroundLimited(packageName: String, limited: Boolean) {
        run("cmd", "appops", "set", "--user", "$userId", packageName, BACKGROUND_OP, if (limited) "ignore" else "allow")
    }

    override fun setNotificationAccess(component: String, allowed: Boolean) {
        run("cmd", "notification", if (allowed) "allow_listener" else "disallow_listener", component, "$userId")
        val name = component.substringBefore('/')
        // Android keeps the listener's process running after its access is gone.
        if (!allowed && isSuspended(name)) forceStop(name)
    }

    override fun drainEvents(): String = synchronized(events) {
        EngineJson.encodeToString(events.toList()).also { events.clear() }
    }

    private fun freezeOne(name: String): Boolean {
        val accepted = attempt("freeze $name") { suspender.set(name, true, dialogMessage(name)) } ?: false
        // Stop it after suspending, so nothing can bring it back to the screen in between.
        if (accepted) forceStop(name)
        return accepted
    }

    private fun dialogMessage(name: String): String {
        val label = attempt("label $name") {
            context.packageManager.run { getApplicationInfo(name, 0).loadLabel(this) }
        } ?: name
        return "$label is frozen by Permafrost. Unpause it to use it again."
    }

    private fun freezeOnLock() {
        if (power.isInteractive) return
        budget = StopBudget()
        val current = config
        stopLeftovers()
        current.autoFreezePackages.filterNot(::isSuspended)
            .filterNot { current.skipActive && hasForegroundService(it) }
            .forEach(::freezeOne)
    }

    /** Frozen apps can be running if the watcher gave up on them, or if they started before the engine did. */
    private fun stopLeftovers() {
        if (config.watcher != WatcherMode.STOP) return
        val running = runningPackages()
        config.packages.filter { it in running && isSuspended(it) }.forEach(::forceStop)
    }

    private fun installedPackages(): Set<String> =
        context.packageManager.getInstalledPackages(0).map { it.packageName }.toSet()

    private fun reportNewApps() {
        val installed = installedPackages()
        val added = installed - knownPackages
        knownPackages = installed
        if (!config.reportNewApps) return
        added.forEach { name ->
            run(
                "am", "broadcast", "--user", "$userId", "--include-stopped-packages",
                "-n", "${BuildConfig.APPLICATION_ID}/${NewAppReceiver::class.java.name}",
                "--es", NewAppReceiver.EXTRA_PACKAGE, name,
            )
        }
    }

    private fun isUninstalled() = BuildConfig.APPLICATION_ID !in installedPackages()

    /**
     * Puts everything back if Permafrost is gone, because nothing else could. Runs on every exit, since
     * libsu and Shizuku also stop the engine when the app is removed or updated.
     */
    private fun restoreIfUninstalled() {
        if (!isUninstalled()) return
        // An update can remove the app for a moment.
        Thread.sleep(UNINSTALL_DELAY_MILLIS)
        if (!isUninstalled()) return
        val last = config
        unfreeze(last.packages)
        last.limitsBefore.forEach(::setBackgroundLimited)
        last.disabledListeners.forEach { setNotificationAccess(it, true) }
    }

    private fun followEventLog() {
        while (true) {
            attempt("event log") {
                val process = ProcessBuilder(
                    "logcat", "-b", "events", "-T", "1", "-s", "am_proc_start:I", "screen_toggled:I", "commit_sys_config_file:I",
                ).redirectErrorStream(true).start()
                process.inputStream.bufferedReader().useLines { lines -> lines.forEach(::onEventLine) }
            }
            Thread.sleep(LOG_RETRY_MILLIS)
        }
    }

    private fun onEventLine(line: String) {
        parseProcessStart(line)?.let { start ->
            if (start.userId == userId) watchedUids[start.uid]?.let { name -> worker.post { onStart(name, start) } }
            return
        }
        if (isPackageListSaved(line)) {
            worker.removeCallbacks(findNewApps)
            worker.postDelayed(findNewApps, NEW_APPS_DELAY_MILLIS)
            worker.removeCallbacks(exitIfUninstalled)
            worker.postDelayed(exitIfUninstalled, UNINSTALL_DELAY_MILLIS)
            return
        }
        val screenOn = parseScreenToggle(line) ?: return
        worker.removeCallbacks(freezeAll)
        if (!screenOn && config.freezeOnLock) worker.postDelayed(freezeAll, config.lockDelayMinutes * 60_000L)
    }

    /**
     * Waits before stopping the app. Android restarts an app at once when it is stopped while the
     * caller that started it is still waiting for an answer.
     */
    private fun onStart(name: String, start: ProcessStart) {
        if (config.watcher == WatcherMode.OFF || !isSuspended(name) || !pendingStops.add(name)) return
        worker.postDelayed({ respond(name, start, System.currentTimeMillis()) }, STOP_DELAY_MILLIS)
    }

    private fun respond(name: String, start: ProcessStart, now: Long) {
        pendingStops.remove(name)
        // Someone may have unpaused it in the meantime.
        if (!isSuspended(name)) return
        val outcome = when {
            // Stopping an app during its backup would leave the backup incomplete.
            config.watcher != WatcherMode.STOP || start.cause == "backup" -> StartOutcome.LOGGED
            budget.tryStop(name, now) -> StartOutcome.STOPPED.also { forceStop(name) }
            else -> StartOutcome.GAVE_UP
        }
        synchronized(events) {
            events.addLast(StartEvent(now, name, start.cause, start.component, outcome))
            if (events.size > MAX_EVENTS) events.removeFirst()
        }
        try {
            listener?.onEvents()
        } catch (_: RemoteException) {
            listener = null
        }
    }

    private fun isSuspended(name: String): Boolean =
        attempt("suspended $name") { context.packageManager.isPackageSuspended(name) } ?: false

    private fun otherSuspenders(name: String): List<String> =
        parseSuspenders(run("dumpsys", "package", name)) - PackageSuspender.SHELL

    private fun runningPackages(): Set<String> =
        activityManager.runningAppProcesses.orEmpty().flatMap { it.pkgList.asIterable() }.toSet()

    private fun hasForegroundService(name: String): Boolean =
        "isForeground=true" in run("dumpsys", "activity", "services", name)

    private fun forceStop(name: String) {
        run("am", "force-stop", "--user", "$userId", name)
    }

    private fun run(vararg command: String): String {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        return process.inputStream.bufferedReader().readText().also { process.waitFor() }
    }

    private fun <T> attempt(action: String, block: () -> T): T? =
        runCatching(block).onFailure { Log.w(TAG, "Failed to $action", it) }.getOrNull()

    private companion object {
        const val TAG = "PermafrostEngine"
        const val BACKGROUND_OP = "RUN_ANY_IN_BACKGROUND"
        const val MAX_EVENTS = 200
        const val STOP_DELAY_MILLIS = 3_000L
        const val NEW_APPS_DELAY_MILLIS = 2_000L
        const val UNINSTALL_DELAY_MILLIS = 5_000L
        const val LOG_RETRY_MILLIS = 5_000L
    }
}
