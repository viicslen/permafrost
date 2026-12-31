package io.github.viicslen.permafrost.engine

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Process
import android.os.RemoteException
import android.view.accessibility.AccessibilityManager
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ipc.RootService
import io.github.viicslen.permafrost.BuildConfig
import io.github.viicslen.permafrost.data.Access
import io.github.viicslen.permafrost.system.ForceStopService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

enum class AccessProblem { NOT_SET_UP, ROOT_DENIED, SHIZUKU_MISSING, SHIZUKU_STOPPED, SHIZUKU_DENIED, SERVICE_OFF, DISCONNECTED }

sealed interface EngineState {
    data object Connecting : EngineState
    data class Unavailable(val problem: AccessProblem) : EngineState
    data class Ready(val engine: IEngine, val access: Access, val uid: Int) : EngineState
}

/** Connects to the engine through the access method the user picked. */
class EngineClient(private val context: Context) {
    private val mutableState = MutableStateFlow<EngineState>(EngineState.Connecting)
    val state = mutableState.asStateFlow()

    private var access = Access.UNSET
    private var connection: Connection? = null

    init {
        // Shizuku also wakes the app through its provider when it starts, for example after a reboot.
        Shizuku.addBinderReceivedListener { if (access == Access.SHIZUKU) connectShizuku() }
        Shizuku.addRequestPermissionResultListener { _, result ->
            if (access != Access.SHIZUKU) return@addRequestPermissionResultListener
            if (result == PackageManager.PERMISSION_GRANTED) connectShizuku() else fail(AccessProblem.SHIZUKU_DENIED)
        }
    }

    suspend fun connect(access: Access) = withContext(Dispatchers.Main) {
        if (this@EngineClient.access == access && state.value is EngineState.Ready) return@withContext
        disconnect()
        this@EngineClient.access = access
        when (access) {
            Access.UNSET -> fail(AccessProblem.NOT_SET_UP)
            Access.ROOT -> connectRoot()
            Access.SHIZUKU -> connectShizuku()
            Access.BASIC -> connectBasic()
        }
    }

    /** Android starts and stops the accessibility service, so the connection follows it. */
    suspend fun onForceStopServiceChanged() = withContext(Dispatchers.Main) {
        if (access == Access.BASIC) connectBasic()
    }

    private fun connectBasic() {
        val service = ForceStopService.current.value
        val enabled = context.getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { it.resolveInfo.serviceInfo.packageName == context.packageName }
        mutableState.value = when {
            service != null -> EngineState.Ready(BasicEngine(context, service), Access.BASIC, Process.myUid())
            enabled -> EngineState.Connecting
            else -> EngineState.Unavailable(AccessProblem.SERVICE_OFF)
        }
    }

    suspend fun restart() {
        val current = access
        withContext(Dispatchers.Main) { disconnect() }
        // Binding again before the old process is gone would return the old engine.
        delay(EXIT_DELAY_MILLIS)
        connect(current)
    }

    /** Stops the running engine, so two engines never act on the same apps. */
    private fun disconnect() {
        val ready = state.value as? EngineState.Ready
        connection = null
        mutableState.value = EngineState.Connecting
        try {
            ready?.engine?.destroy()
        } catch (_: RemoteException) {
            // Expected: the engine exits before it can reply.
        }
    }

    private suspend fun connectRoot() {
        mutableState.value = EngineState.Connecting
        val isRoot = withContext(Dispatchers.IO) {
            // libsu keeps using a shell that was refused root until it is closed.
            Shell.getCachedShell()?.takeUnless { it.isRoot }?.close()
            runCatching { Shell.getShell().isRoot }.getOrDefault(false)
        }
        if (access != Access.ROOT) return
        if (!isRoot) return fail(AccessProblem.ROOT_DENIED)
        val intent = Intent(context, RootEngineService::class.java).addCategory(RootService.CATEGORY_DAEMON_MODE)
        RootService.bind(intent, Connection(Access.ROOT).also { connection = it })
    }

    private fun connectShizuku() {
        if (state.value is EngineState.Ready) return
        if (!Shizuku.pingBinder()) {
            return fail(if (shizukuPackages(context.packageManager).isEmpty()) AccessProblem.SHIZUKU_MISSING else AccessProblem.SHIZUKU_STOPPED)
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            fail(AccessProblem.SHIZUKU_DENIED)
            if (!Shizuku.shouldShowRequestPermissionRationale()) Shizuku.requestPermission(0)
            return
        }
        mutableState.value = EngineState.Connecting
        val args = Shizuku.UserServiceArgs(ComponentName(context, ShizukuEngine::class.java))
            .daemon(true)
            .processNameSuffix("engine")
            .tag("engine")
            .version(BuildConfig.VERSION_CODE)
        Shizuku.bindUserService(args, Connection(Access.SHIZUKU).also { connection = it })
    }

    private fun fail(problem: AccessProblem) {
        mutableState.value = EngineState.Unavailable(problem)
    }

    private inner class Connection(private val via: Access) : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            if (connection !== this) return
            val engine = IEngine.Stub.asInterface(binder)
            mutableState.value = runCatching { EngineState.Ready(engine, via, engine.uid()) }
                .getOrElse { EngineState.Unavailable(AccessProblem.DISCONNECTED) }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            if (connection === this) fail(AccessProblem.DISCONNECTED)
        }
    }

    companion object {
        private const val EXIT_DELAY_MILLIS = 1_000L
        private const val SHIZUKU_PERMISSION = "moe.shizuku.manager.permission.API_V23"

        private const val SHIZUKU_ACTIVITY = "moe.shizuku.manager.MainActivity"

        /**
         * Forks use their own package name, so this looks for what they keep. Some also install a second
         * app under Shizuku's name, which owns the permission but has no screen.
         */
        fun shizukuPackages(packageManager: PackageManager): Set<String> {
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val managers = packageManager.queryIntentActivities(launcher, 0).map { it.activityInfo }
                .filter { it.name == SHIZUKU_ACTIVITY }.map { it.packageName }
            val owner = runCatching { packageManager.getPermissionInfo(SHIZUKU_PERMISSION, 0).packageName }.getOrNull()
            return (managers + listOfNotNull(owner)).toSet()
        }
    }
}
