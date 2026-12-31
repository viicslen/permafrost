package io.github.viicslen.permafrost.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import io.github.viicslen.permafrost.R

object NewAppNotification {
    private const val CHANNEL = "new_apps"

    fun show(context: Context, packageName: String, isBasic: Boolean) {
        val packageManager = context.packageManager
        val app = try {
            packageManager.getApplicationInfo(packageName, 0)
        } catch (_: PackageManager.NameNotFoundException) {
            return
        }
        val add = PendingIntent.getBroadcast(
            context,
            packageName.hashCode(),
            Intent(context, AddAppReceiver::class.java).putExtra(NewAppReceiver.EXTRA_PACKAGE, packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_ac_unit)
            .setLargeIcon(app.loadIcon(packageManager).toBitmap())
            .setContentTitle(context.getString(R.string.new_app_title, app.loadLabel(packageManager)))
            .setContentText(context.getString(if (isBasic) R.string.new_app_body_basic else R.string.new_app_body))
            .addAction(R.drawable.ic_add, context.getString(R.string.new_app_add), add)
            .setAutoCancel(true)
            .build()
        manager(context).run {
            createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.settings_new_apps), NotificationManager.IMPORTANCE_DEFAULT),
            )
            // Android drops this silently when notifications are off, which Settings explains.
            notify(packageName, 0, notification)
        }
    }

    fun cancel(context: Context, packageName: String) = manager(context).cancel(packageName, 0)

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}
