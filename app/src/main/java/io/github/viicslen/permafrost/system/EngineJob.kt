package io.github.viicslen.permafrost.system

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.PersistableBundle
import io.github.viicslen.permafrost.data.Access
import io.github.viicslen.permafrost.data.EngineUnavailableException
import io.github.viicslen.permafrost.data.NewApps
import io.github.viicslen.permafrost.permafrost
import java.time.Duration
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Work that needs the engine while the app is closed. */
class EngineJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val packageName = params.extras.getString(PACKAGE)
        permafrost.scope.launch {
            val done = try {
                when (params.extras.getString(ACTION)) {
                    RESTART -> permafrost.repository.restartEngine()
                    HANDLE_NEW_APP -> packageName?.let { handleNewApp(it) }
                    ADD_APP -> packageName?.let { addApp(it) }
                    else -> permafrost.repository.awaitEngine()
                }
                true
            } catch (_: EngineUnavailableException) {
                false
            }
            jobFinished(params, !done)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    private suspend fun handleNewApp(packageName: String) {
        if (!permafrost.installedApps.isWorthFreezing(packageName)) return
        val settings = permafrost.repository.settings.filterNotNull().first()
        when (settings.newApps) {
            NewApps.ADD -> addApp(packageName)
            NewApps.ASK -> NewAppNotification.show(this, packageName, settings.access == Access.BASIC)
            NewApps.SKIP -> Unit
        }
    }

    /** Leaves the app unfrozen until the next lock, because people usually open what they just installed. */
    private suspend fun addApp(packageName: String) {
        permafrost.repository.awaitEngine()
        permafrost.repository.add(listOf(packageName), freezeNow = false)
        NewAppNotification.cancel(this, packageName)
    }

    companion object {
        const val CONNECT = "connect"
        const val RESTART = "restart"
        const val HANDLE_NEW_APP = "handle_new_app"
        const val ADD_APP = "add_app"

        private const val ACTION = "action"
        private const val PACKAGE = "package"
        private const val PERIODIC_ID = 1

        fun run(context: Context, action: String, packageName: String? = null) {
            val extras = PersistableBundle().apply {
                putString(ACTION, action)
                putString(PACKAGE, packageName)
            }
            val job = JobInfo.Builder((action + packageName).hashCode(), ComponentName(context, EngineJob::class.java))
                .setExtras(extras)
                .setExpedited(true)
                .build()
            context.getSystemService(JobScheduler::class.java).schedule(job)
        }

        /** Starts the app now and then, which reconnects the engine if both were killed. */
        fun schedulePeriodic(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            // Scheduling again would restart the interval on every launch.
            if (scheduler.getPendingJob(PERIODIC_ID) != null) return
            scheduler.schedule(
                JobInfo.Builder(PERIODIC_ID, ComponentName(context, EngineJob::class.java))
                    .setPeriodic(Duration.ofHours(1).toMillis())
                    .setPersisted(true)
                    .build(),
            )
        }
    }
}
