package io.github.viicslen.permafrost.data

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings.Secure
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import io.github.viicslen.permafrost.engine.EngineClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Why freezing an app would lock people out of their phone or of Permafrost. */
enum class Protection { PERMAFROST, ACCESS, HOME, KEYBOARD, PHONE, DEVICE_ADMIN }

data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    /** Paused by root or Shizuku. */
    val isSuspended: Boolean,
    /** Force-stopped, or not opened since it was installed. */
    val isStopped: Boolean,
    val protection: Protection?,
)

class InstalledApps(private val context: Context) {
    private val packageManager = context.packageManager

    /** Every installed app, updated whenever an app is installed, removed, frozen or unfrozen. */
    val apps: Flow<List<InstalledApp>> = changes().conflate().map { load() }.flowOn(Dispatchers.IO)

    private fun changes(): Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val suspension = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGES_SUSPENDED)
            addAction(Intent.ACTION_PACKAGES_UNSUSPENDED)
        }
        val packages = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_RESTARTED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) addAction(Intent.ACTION_PACKAGE_UNSTOPPED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, suspension, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(context, receiver, packages, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(Unit)
        awaitClose { context.unregisterReceiver(receiver) }
    }

    private fun load(): List<InstalledApp> {
        val protections = protections()
        return packageManager.getInstalledApplications(0)
            .filter { it.enabled }
            .map { info ->
                InstalledApp(
                    packageName = info.packageName,
                    label = info.loadLabel(packageManager).toString(),
                    isSystem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                    isSuspended = info.flags and ApplicationInfo.FLAG_SUSPENDED != 0,
                    isStopped = info.flags and ApplicationInfo.FLAG_STOPPED != 0,
                    protection = protections[info.packageName],
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    /** False for apps without an icon, such as plug-ins, and for apps that must keep running. */
    fun isWorthFreezing(packageName: String): Boolean =
        packageManager.getLaunchIntentForPackage(packageName) != null && packageName !in protections()

    private fun protections(): Map<String, Protection> = buildMap {
        context.getSystemService(DevicePolicyManager::class.java).activeAdmins.orEmpty()
            .forEach { put(it.packageName, Protection.DEVICE_ADMIN) }
        context.getSystemService(TelecomManager::class.java).defaultDialerPackage?.let { put(it, Protection.PHONE) }
        Secure.getString(context.contentResolver, Secure.DEFAULT_INPUT_METHOD)
            ?.let { put(it.substringBefore('/'), Protection.KEYBOARD) }
        packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )?.let { put(it.activityInfo.packageName, Protection.HOME) }
        runCatching { packageManager.getPermissionInfo(EngineClient.SHIZUKU_PERMISSION, 0) }.getOrNull()
            ?.let { put(it.packageName, Protection.ACCESS) }
        put(context.packageName, Protection.PERMAFROST)
    }
}
