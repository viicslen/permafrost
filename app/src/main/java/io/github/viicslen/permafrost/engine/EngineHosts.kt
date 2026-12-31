package io.github.viicslen.permafrost.engine

import android.content.Context
import android.content.Intent
import androidx.annotation.Keep
import com.topjohnwu.superuser.ipc.RootService

private const val UIDS_PER_USER = 100_000

private fun Context.appUserId(): Int = applicationInfo.uid / UIDS_PER_USER

/** Shizuku creates this in its own process. */
@Keep
class ShizukuEngine(context: Context) : Engine(context, context.appUserId())

class RootEngineService : RootService() {
    override fun onBind(intent: Intent) = Engine(this, appUserId())
}
