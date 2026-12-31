package io.github.viicslen.permafrost.system

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import io.github.viicslen.permafrost.data.Access
import io.github.viicslen.permafrost.permafrost
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

/** Freezes apps without special access, by opening each app's page in Android's settings and tapping Force Stop. */
class ForceStopService : AccessibilityService() {
    /** Not every phone keeps this page in com.android.settings. */
    private val settingsPackage by lazy {
        packageManager.resolveActivity(detailsIntent(packageName), PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName ?: "com.android.settings"
    }
    private val forceStopLabel by lazy { settingsString("force_stop") }
    private val confirmLabel by lazy { settingsString("dlg_ok") ?: getString(android.R.string.ok) }

    /** Android keeps this service's process alive, so it hears about new apps while Permafrost is closed. */
    private val installs = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            if (permafrost.repository.settings.value?.access != Access.BASIC) return
            EngineJob.run(context, EngineJob.HANDLE_NEW_APP, intent.data?.schemeSpecificPart ?: return)
        }
    }

    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply { packageNames = arrayOf(settingsPackage) }
        val added = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply { addDataScheme("package") }
        ContextCompat.registerReceiver(this, installs, added, ContextCompat.RECEIVER_NOT_EXPORTED)
        mutableCurrent.value = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        mutableCurrent.value = null
        unregisterReceiver(installs)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

    override fun onInterrupt() = Unit

    /** Returns the apps that are still running. Gives up when someone leaves the settings page. */
    suspend fun forceStop(packages: List<String>): List<String> {
        val pending = packages.filterNot(::isStopped)
        if (pending.isEmpty()) return emptyList()
        performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        var lastWindow = NO_WINDOW
        for (name in pending) {
            withTimeoutOrNull(APP_TIMEOUT_MILLIS) { lastWindow = forceStop(name, lastWindow) }
            if (!isStopped(name) && settingsRoots().isEmpty()) break
        }
        if (settingsRoots().isNotEmpty()) performGlobalAction(GLOBAL_ACTION_BACK)
        return pending.filterNot(::isStopped)
    }

    private suspend fun forceStop(name: String, lastWindow: Int): Int {
        val label = packageManager.run { getApplicationInfo(name, 0).loadLabel(this) }.toString()
        startActivity(detailsIntent(name))
        // The page of the previous app can still be showing, and has the same button.
        val button = await {
            settingsRoots().filter { it.windowId != lastWindow && it.find(label) != null }
                .firstNotNullOfOrNull { root -> root.find(forceStopLabel ?: return@firstNotNullOfOrNull null) }
                ?.clickable()?.takeIf { it.isEnabled }
        }
        val page = button.windowId
        button.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        await {
            settingsRoots().filter { it.windowId != page }.firstNotNullOfOrNull { root ->
                root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull() ?: root.find(confirmLabel)
            }?.clickable()
        }.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        await { isStopped(name).takeIf { it } }
        return page
    }

    private fun settingsRoots(): List<AccessibilityNodeInfo> =
        windows.mapNotNull { it.root }.filter { it.packageName == settingsPackage }

    /** Android's own search by text finds nothing in Compose screens, which newer settings use. */
    private fun AccessibilityNodeInfo.find(text: String): AccessibilityNodeInfo? {
        if (this.text?.trim().contentEquals(text.trim(), ignoreCase = true)) return this
        return (0 until childCount).firstNotNullOfOrNull { getChild(it)?.find(text) }
    }

    private fun AccessibilityNodeInfo.clickable(): AccessibilityNodeInfo? =
        generateSequence(this) { it.parent }.firstOrNull { it.isClickable }

    private suspend fun <T : Any> await(find: () -> T?): T {
        while (true) {
            find()?.let { return it }
            delay(POLL_MILLIS)
        }
    }

    private fun isStopped(name: String): Boolean = try {
        packageManager.getApplicationInfo(name, 0).flags and ApplicationInfo.FLAG_STOPPED != 0
    } catch (_: PackageManager.NameNotFoundException) {
        true
    }

    private fun settingsString(name: String): String? {
        val resources = packageManager.getResourcesForApplication(settingsPackage)
        @Suppress("DiscouragedApi") // Another app's resources have no generated ids.
        val id = resources.getIdentifier(name, "string", settingsPackage)
        return if (id == 0) null else resources.getString(id)
    }

    private fun detailsIntent(name: String) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", name, null)).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
        )

    companion object {
        private const val APP_TIMEOUT_MILLIS = 8_000L
        private const val POLL_MILLIS = 50L
        private const val NO_WINDOW = -1

        private val mutableCurrent = MutableStateFlow<ForceStopService?>(null)

        /** The running service, or null while it is turned off. */
        val current: StateFlow<ForceStopService?> = mutableCurrent.asStateFlow()
    }
}
