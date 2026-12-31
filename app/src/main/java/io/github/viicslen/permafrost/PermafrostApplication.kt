package io.github.viicslen.permafrost

import android.app.Application
import android.content.Context
import io.github.viicslen.permafrost.data.FreezeRepository
import io.github.viicslen.permafrost.data.InstalledApps
import io.github.viicslen.permafrost.system.EngineJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PermafrostApplication : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var repository: FreezeRepository
        private set
    val installedApps by lazy { InstalledApps(this) }

    override fun onCreate() {
        super.onCreate()
        // Creating it connects the engine, which is all a start in the background needs to do.
        repository = FreezeRepository(this, scope)
        EngineJob.schedulePeriodic(this)
    }
}

val Context.permafrost get() = applicationContext as PermafrostApplication
