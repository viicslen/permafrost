package io.github.viicslen.permafrost.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// These only schedule work. libsu connects to the root engine through a broadcast, and Android holds
// that back until the app has finished the broadcast it is already handling.

class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> EngineJob.run(context, EngineJob.CONNECT)
            Intent.ACTION_MY_PACKAGE_REPLACED -> EngineJob.run(context, EngineJob.RESTART)
        }
    }
}

/** The engine sends this when an app is installed, because Android no longer tells closed apps about it. */
class NewAppReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        EngineJob.run(context, EngineJob.HANDLE_NEW_APP, intent.getStringExtra(EXTRA_PACKAGE) ?: return)
    }

    companion object {
        const val EXTRA_PACKAGE = "package"
    }
}

/** Handles the button in the notification about a new app. */
class AddAppReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        EngineJob.run(context, EngineJob.ADD_APP, intent.getStringExtra(NewAppReceiver.EXTRA_PACKAGE) ?: return)
    }
}
